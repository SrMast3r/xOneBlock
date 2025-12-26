package event.core.srmast3r.game.Timer;

import event.core.srmast3r.network.payload.TimerSyncPayload;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.concurrent.atomic.AtomicBoolean;

public final class TimerSyncBroadcaster {
    private static final AtomicBoolean ATTACHED = new AtomicBoolean(false);
    private static final String TIMER_ID = "game";
    private static int tick = 0;

    private TimerSyncBroadcaster() {}

    public static void attach(MinecraftServer server) {
        if (ATTACHED.compareAndSet(false, true)) {
            ServerTickEvents.END_SERVER_TICK.register(s -> {
                if (++tick % 20 != 0) return; // 1s
                var opt = TimerManager.getInstance().get(TIMER_ID);
                String text = "00:00";
                if (opt.isPresent()) {
                    var rem = opt.get().remaining();
                    // usa MM:SS por defecto; cambia a formatHMS si quieres HH:MM:SS
                    text = TimerManager.formatMS(rem);
                }
                for (ServerPlayerEntity p : s.getPlayerManager().getPlayerList()) {
                    TimerSyncPayload.send(p, TIMER_ID, text);
                }
            });
        }
    }

    public static void detach(MinecraftServer server) {
        // (opcional) si quieres desregistrar, necesitarías un manejador más complejo.
        // Con Fabric suele dejarse el tick registrado; basta con no enviar si no hay timer.
    }
}
