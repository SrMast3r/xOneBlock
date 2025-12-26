package event.core.srmast3r.server.game.event.list;

import event.core.srmast3r.server.game.event.OneBlockEvent;
import event.core.srmast3r.server.game.event.OneBlockEventManager;
import event.core.srmast3r.util.AdventureUtil;
import event.core.srmast3r.util.ServerScheduler;
import event.core.srmast3r.game.Timer.TimerManager;
import event.core.srmast3r.game.Timer.TimerSyncBroadcaster;
import event.core.srmast3r.game.GameManager;

import net.minecraft.server.MinecraftServer;
import net.minecraft.text.Text;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Evento: Barajada de Gravedad (hookea el timer "game").
 * - DURACIÓN TOTAL configurable (por defecto 5 min).
 * - Cada ciclo (30–120s): cuenta regresiva 3-2-1 y luego INTERCAMBIO (misma lógica que GameManager).
 * - Al finalizar: NO se toca la gravedad actual y se reanuda el loop de swap del juego.
 */
public final class GravityShuffleEvent implements IEventFactory {

    private static final String GAME_TIMER_ID = "game";

    private final Duration totalDuration;     // p.ej. 5 min
    private final int minIntervalSeconds;     // 30
    private final int maxIntervalSeconds;     // 120

    // HUD del timer "game" (actionbar) — MM:SS lo pinta el TimerManager.
    private static final String SUB_TIMER_MM = "<gray>⏱ Siguiente intercambio:</gray> <#56FF00><MM:SS></#56FF00>";

    public GravityShuffleEvent(Duration totalDuration) {
        this(totalDuration, 30, 120);
    }

    public GravityShuffleEvent(Duration totalDuration, int minIntervalSeconds, int maxIntervalSeconds) {
        this.totalDuration = (totalDuration == null || totalDuration.isNegative() || totalDuration.isZero())
                ? Duration.ofMinutes(5)
                : totalDuration;
        this.minIntervalSeconds = Math.max(1, Math.min(minIntervalSeconds, maxIntervalSeconds));
        this.maxIntervalSeconds = Math.max(this.minIntervalSeconds, maxIntervalSeconds);
    }

    @Override
    public OneBlockEvent create(MinecraftServer server, OneBlockEventManager manager) {
        return new OneBlockEvent(
                "gravity_shuffle",
                Text.literal("Barajada de Gravedad"),
                totalDuration,

                // ===== START =====
                () -> {
                    // Asegura infra
                    TimerManager.getInstance().attachTicker(server);
                    TimerSyncBroadcaster.attach(server);
                    ServerScheduler.init();

                    // TITLE de inicio + sonidos suaves
                    AdventureUtil.sendTitleToAll(
                            server.getPlayerManager().getPlayerList(),
                            "<gradient:#8A2BE2:#00BFFF><b>¡Barajada de Gravedad!</b></gradient>",
                            "<gray>Intercambios aleatorios cada </gray><white>" + minIntervalSeconds + "–" + maxIntervalSeconds + "s</white>",
                            10, 60, 20
                    );
                    AdventureUtil.playSoundToAll(server.getPlayerManager().getPlayerList(), "ui.toast.challenge_complete", 0.9f, 1.0f);
                    AdventureUtil.playSoundToAll(server.getPlayerManager().getPlayerList(), "block.beacon.activate", 0.8f, 1.0f);

                    // Primer ciclo inmediato con conteo 3-2-1 → swap
                    startCountdownAndSwap(server);

                    // Encadena siguientes ciclos aleatorios sobre el MISMO timer "game"
                    scheduleNextRandomCycleOnGameTimer(server);
                },

                // ===== END =====
                () -> {
                    // NO tocar la gravedad actual

                    AdventureUtil.playSoundToAll(server.getPlayerManager().getPlayerList(), "block.note_block.chime", 0.9f, 1.1f);

                    // Reanudar loop del juego (ajusta la duración a la que uses normalmente)
                    GameManager.get().resumeGameTimer(server, Duration.ofSeconds(300), "<#56FF00><MM:SS></#56FF00>");
                }
        );
    }

    /** Encadena el próximo ciclo aleatorio usando el timer "game". */
    private void scheduleNextRandomCycleOnGameTimer(MinecraftServer server) {
        int secs = ThreadLocalRandom.current().nextInt(minIntervalSeconds, maxIntervalSeconds + 1);
        Duration d = Duration.ofSeconds(secs);

        TimerManager.getInstance().upsertLoopAndRestart(
                GAME_TIMER_ID,
                d,
                SUB_TIMER_MM,
                () -> {
                    // Al expirar el timer: conteo suave + swap, y reprogramar otro random
                    startCountdownAndSwap(server);
                    scheduleNextRandomCycleOnGameTimer(server);
                }
        );
    }

    /**
     * Cuenta regresiva (TITLE + sonidos suaves) y luego llama al mismo
     * intercambio de posición+gravedad que usa GameManager (ciclo oficial).
     */
    private void startCountdownAndSwap(MinecraftServer server) {
        var players = server.getPlayerManager().getPlayerList();

        // 3
        AdventureUtil.sendTitleToAll(players, "<white><b>3</b></white>", "<gray>prepárate…</gray>", 2, 12, 6);
        AdventureUtil.playSoundToAll(players, "block.note_block.hat", 0.7f, 1.0f);

        // 2 (tras ~0.6s)
        ServerScheduler.runLater(server, () -> {
            AdventureUtil.sendTitleToAll(players, "<white><b>2</b></white>", "<gray>prepárate…</gray>", 2, 12, 6);
            AdventureUtil.playSoundToAll(players, "block.note_block.hat", 0.7f, 1.05f);
        }, 12);

        // 1 (tras ~1.2s)
        ServerScheduler.runLater(server, () -> {
            AdventureUtil.sendTitleToAll(players, "<white><b>1</b></white>", "<gray>prepárate…</gray>", 2, 12, 6);
            AdventureUtil.playSoundToAll(players, "block.note_block.hat", 0.7f, 1.1f);
        }, 24);

        // ¡SWITCH! (tras ~1.8s) → ejecutar intercambio oficial
        ServerScheduler.runLater(server, () -> {
            AdventureUtil.sendTitleToAll(players, "<#56FF00><b>¡SWITCH!</b></#56FF00>", "<gray>Intercambio de posición y gravedad</gray>", 2, 18, 8);
            // Sonido suave de confirmación
            AdventureUtil.playSoundToAll(players, "block.note_block.pling", 0.8f, 1.2f);

            // Misma lógica de GameManager (swap de posición + gravedad)
            GameManager.get().cycleSwapGravityAndPosition(server);
        }, 36);
    }
}
