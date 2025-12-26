package event.core.srmast3r.client.state;

import event.core.srmast3r.network.payload.EventStatePayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;

import java.time.Instant;
import java.util.List;

/**
 * Estado del cliente sobre los eventos activos enviados por el servidor.
 * Se actualiza desde el payload S2C (EventStatePayload).
 */
public final class ClientEventState {

    // ====== Datos sincronizados ======
    private static long serverTimeMs = 0L;
    private static List<EventStatePayload.EventInfo> active = List.of();

    // ====== Cache del tiempo cliente ======
    private static long lastSyncAtClientMs = 0L;

    private ClientEventState() {}

    // === Métodos de sincronización (llamados desde el handler S2C) ===
    public static void update(EventStatePayload payload) {
        serverTimeMs = payload.serverTimeMs();
        active = payload.events() == null ? List.of() : payload.events();
        lastSyncAtClientMs = System.currentTimeMillis();
    }

    // === Métodos de consulta usados por el HUD ===

    /** Devuelve true si hay al menos un evento activo. */
    public static boolean hasActive() {
        return !active.isEmpty() && active.get(0).active();
    }

    /** Título del primer evento activo. */
    public static String getActiveTitle() {
        if (active.isEmpty()) return "";
        return active.get(0).title();
    }

    /** Tiempo restante formateado (MM:SS) del primer evento activo. */
    public static String getRemainingMMSS() {
        if (active.isEmpty()) return "--:--";

        var ev = active.get(0);
        long remaining = estimateRemainingMs(ev);
        if (remaining < 0) remaining = 0;

        long totalSec = remaining / 1000L;
        long mm = totalSec / 60L;
        long ss = totalSec % 60L;
        return String.format("%02d:%02d", mm, ss);
    }

    // === Cálculo de tiempo relativo cliente-servidor ===
    private static long estimateRemainingMs(EventStatePayload.EventInfo ev) {
        long nowClient = System.currentTimeMillis();
        long elapsedSinceSync = nowClient - lastSyncAtClientMs;
        long estimatedServerNow = serverTimeMs + elapsedSinceSync;

        long endAt = ev.startedAtMs() + ev.totalMs();
        return endAt - estimatedServerNow;
    }

    // === Opción: registrar tick para limpieza automática si quieres ===
    static {
        ClientTickEvents.END_CLIENT_TICK.register(client -> tick());
    }

    private static void tick() {
        // Limpieza: si un evento ya terminó, vaciamos
        if (!active.isEmpty()) {
            var ev = active.get(0);
            if (estimateRemainingMs(ev) <= 0) {
                active = List.of();
            }
        }
    }

    /** Debug opcional */
    public static void debugLog() {
        var mc = MinecraftClient.getInstance();
        if (mc != null && mc.player != null) {
            mc.player.sendMessage(
                    net.minecraft.text.Text.literal("[ClientEventState] Eventos activos: " + active.size())
            );
        }
    }
}
