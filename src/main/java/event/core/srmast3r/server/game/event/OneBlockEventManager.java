package event.core.srmast3r.server.game.event;

import com.mojang.logging.LogUtils;
import event.core.srmast3r.game.Timer.TimerManager;
import event.core.srmast3r.util.AdventureUtil;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.*;
import java.util.function.Consumer;

public final class OneBlockEventManager {
    public record TickContext(MinecraftServer server, long tick) {}

    private static final org.slf4j.Logger LOGGER = LogUtils.getLogger();

    private static final String TIMER_PREFIX = "event:";
    // Plantilla con color directo
    private static final String TIMER_MM = "<gray></gray> <#FCD05C><MM:SS></#FCD05C>";

    private final MinecraftServer server;
    private final Map<String, OneBlockEvent> registry = new LinkedHashMap<>();
    private final Map<String, OneBlockEvent> active = new LinkedHashMap<>();

    private boolean ticking = false;

    public OneBlockEventManager(MinecraftServer server) {
        this.server = server;
    }

    public MinecraftServer server() { return server; }

    public void register(OneBlockEvent event) {
        if (registry.containsKey(event.id())) {
            throw new IllegalStateException("Evento ya registrado: " + event.id());
        }
        registry.put(event.id(), event);
    }

    public Optional<OneBlockEvent> get(String id) { return Optional.ofNullable(registry.get(id)); }
    public Collection<OneBlockEvent> registered() { return Collections.unmodifiableCollection(registry.values()); }
    public Collection<OneBlockEvent> activeEvents() { return Collections.unmodifiableCollection(active.values()); }
    public boolean isActive(String id) { return active.containsKey(id); }

    public void activate(String id) {
        OneBlockEvent ev = registry.get(id);
        if (ev == null) throw new IllegalArgumentException("No existe: " + id);
        if (ev.isActive()) return;

        // ⏱ Timer (reloj real)
        TimerManager.getInstance().upsertAndRestart(timerId(ev), ev.duration(), TIMER_MM);

        ev.setActive(true);
        active.put(ev.id(), ev);

        // Mensaje MiniMessage (gradiente moderado + nombre)
        AdventureUtil.broadcast(
                "<gradient:#F34500:#FFB900><b>✦ Nuevo Evento</b></gradient> "
                        + "<white>" + escape(ev.displayName().getString()) + "</white>"
        );

        // 🔊 Sonidos (ping agradable corto, sin helpers)
        var players = server.getPlayerManager().getPlayerList();
        AdventureUtil.playSoundToAll(players, "ui.toast.challenge_complete", 0.9f, 1.0f);
        AdventureUtil.playSoundToAll(players, "block.note_block.pling", 0.8f, 1.2f);

        // START: snapshot a clientes
        EventStateBroadcaster.broadcastActiveState(server, this);

        safeRun(ev.startAction(), "startAction", ev.id());
        ensureTickingHook();
    }

    public void deactivate(String id) {
        OneBlockEvent ev = active.remove(id);
        if (ev == null) return;

        ev.setActive(false);
        ev.setExpireAtTick(-1L);
        safeRun(ev.endAction(), "endAction", ev.id());

        // Limpia timer
        TimerManager.getInstance().delete(timerId(ev));

        AdventureUtil.broadcast(
                "  \n \n <#F34500>✖</#F34500> <gray>Evento finalizado:</gray> "
                        + "<white>" + escape(ev.displayName().getString()) + "</white> \n \n"
        );

        // 🔊 Sonidos cierre
        var players = server.getPlayerManager().getPlayerList();
        AdventureUtil.playSoundToAll(players, "block.note_block.bass", 0.8f, 0.9f);
        AdventureUtil.playSoundToAll(players, "block.note_block.bass", 0.7f, 0.8f);

        // END: snapshot a clientes
        EventStateBroadcaster.broadcastActiveState(server, this);
    }

    public void deactivateAll() {
        List<String> ids = new ArrayList<>(active.keySet());
        for (String id : ids) deactivate(id);
    }

    private void ensureTickingHook() {
        if (ticking) return;
        ticking = true;

        ServerTickEvents.END_SERVER_TICK.register(srv -> {
            if (active.isEmpty()) {
                ticking = false;
                return;
            }

            long nowTick = srv.getOverworld().getTime();
            TickContext ctx = new TickContext(srv, nowTick);

            for (OneBlockEvent ev : new ArrayList<>(active.values())) {
                // Por-tick del evento si aplica
                Consumer<TickContext> tick = ev.tickAction();
                if (tick != null) {
                    try { tick.accept(ctx); } catch (Throwable t) {
                        LOGGER.error("Error en tickAction de {}: {}", ev.id(), t.getMessage(), t);
                    }
                }

                // ⏱ Expiración por TimerManager (reloj real)
                var tOpt = TimerManager.getInstance().get(timerId(ev));
                if (tOpt.isEmpty() || tOpt.get().remaining().isZero()) {
                    deactivate(ev.id());
                }
            }

            // TICK: snapshot + HUD de action bar cada ~1s
            if ((nowTick % 20) == 0) {
                StringBuilder hud = new StringBuilder();
                for (OneBlockEvent e : active.values()) {
                    var topt = TimerManager.getInstance().get(timerId(e));
                    long remMs = topt.map(t -> Math.max(0, t.remaining().toMillis())).orElse(0L);
                    String mmss = formatMmSs(remMs);


                }

                if (hud.length() > 0) {
                    for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
                        AdventureUtil.sendActionBar(p, hud.toString());
                    }
                }

                EventStateBroadcaster.broadcastActiveState(server, this);
            }
        });
    }

    // ===== Helpers =====
    private String timerId(OneBlockEvent ev) { return TIMER_PREFIX + ev.id(); }

    private void safeRun(Runnable r, String phase, String id) {
        try { r.run(); } catch (Throwable t) { LOGGER.error("Error en {} de {}: {}", phase, id, t.getMessage(), t); }
    }

    /** Legacy (si algo aún quiere Text). */
    public void broadcast(Text text) {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            p.sendMessage(text);
        }
    }

    /** MiniMessage directo. */
    public void broadcastMini(String mm) {
        AdventureUtil.broadcast(mm);
    }

    private static String escape(String plain) {
        return plain.replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String formatMmSs(long millis) {
        long totalSec = Math.max(0, millis / 1000);
        long mm = totalSec / 60;
        long ss = totalSec % 60;
        return (mm < 10 ? "0" : "") + mm + ":" + (ss < 10 ? "0" : "") + ss;
    }
}
