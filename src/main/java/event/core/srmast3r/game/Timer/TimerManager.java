package event.core.srmast3r.game.Timer;

import event.core.srmast3r.util.ServerScheduler;
import net.minecraft.server.MinecraftServer;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * TimerManager v2:
 * - Timers con reinicio automático (loop).
 * - Acción de ciclo (callback) al reiniciar.
 * - Tiqueo interno (cada 20 ticks) usando ServerScheduler.runRepeating(server,...).
 */
public class TimerManager {

    private static final TimerManager INSTANCE = new TimerManager();
    public static TimerManager getInstance() { return INSTANCE; }
    private TimerManager() {}

    /** Representa un timer con soporte de loop y callback por ciclo. */
    public static final class Timer {
        private final String id;
        private final String template;       // MiniMessage opcional
        private final boolean loop;          // si true, al expirar se reinicia
        private final Duration baseDuration; // duración “por ciclo”
        private final Runnable onCycle;      // acción a ejecutar al reiniciar

        private volatile Instant endsAt;

        private Timer(String id, Instant endsAt, String template, boolean loop, Duration baseDuration, Runnable onCycle) {
            this.id = id;
            this.endsAt = endsAt;
            this.template = template;
            this.loop = loop;
            this.baseDuration = baseDuration;
            this.onCycle = onCycle;
        }

        public String id() { return id; }
        public Instant endsAt() { return endsAt; }
        public Optional<String> template() { return Optional.ofNullable(template); }
        public boolean loop() { return loop; }
        public Duration baseDuration() { return baseDuration; }

        public Duration remaining() {
            Instant now = Instant.now();
            if (now.isAfter(endsAt)) return Duration.ZERO;
            return Duration.between(now, endsAt);
        }

        private void setEndsAt(Instant endsAt) { this.endsAt = endsAt; }
        private void runCycleActionSafe() {
            if (onCycle == null) return;
            try { onCycle.run(); } catch (Throwable ignored) {}
        }
    }

    private final Map<String, Timer> timers = new ConcurrentHashMap<>();

    // === Ticker ===
    private volatile boolean tickerAttached = false;
    private ServerScheduler.ScheduledTask tickerTask = null;

    /**
     * Adjunta el “ticker” del TimerManager (cada 20 ticks ≈ 1s).
     * Debes pasar el server porque tu ServerScheduler requiere el parámetro.
     * Idempotente: si ya está adjunto, no vuelve a registrarse.
     */
    public synchronized void attachTicker(MinecraftServer server) {
        if (tickerAttached) return;
        tickerAttached = true;

        // Asegura que el scheduler esté inicializado
        ServerScheduler.init();

        // runRepeating(server, tarea, intervaloTicks, i) -> usamos 20 ticks (~1s)
        tickerTask = ServerScheduler.runRepeating(server, this::tick, 20, 0);
    }

    /** Revisa expiraciones y dispara onCycle + reinicio (si loop). */
    private void tick() {
        Instant now = Instant.now();
        for (Timer t : new ArrayList<>(timers.values())) {
            if (!now.isBefore(t.endsAt())) {
                t.runCycleActionSafe();
                if (t.loop) {
                    t.setEndsAt(Instant.now().plus(t.baseDuration));
                } else {
                    timers.remove(t.id.toLowerCase(Locale.ROOT));
                }
            }
        }
    }

    // === API básica (timers simples, sin loop) ===

    public boolean create(String id, Duration duration, String template) {
        Objects.requireNonNull(id, "id");
        if (duration == null || duration.isZero() || duration.isNegative()) return false;
        String key = id.toLowerCase(Locale.ROOT);
        return timers.putIfAbsent(key, new Timer(id, Instant.now().plus(duration), template, false, duration, null)) == null;
    }

    public Optional<Timer> get(String id) {
        if (id == null) return Optional.empty();
        return Optional.ofNullable(timers.get(id.toLowerCase(Locale.ROOT)));
    }

    public boolean edit(String id, Duration newDuration) {
        Objects.requireNonNull(id, "id");
        if (newDuration == null || newDuration.isZero() || newDuration.isNegative()) return false;
        Timer t = timers.get(id.toLowerCase(Locale.ROOT));
        if (t == null) return false;
        t.setEndsAt(Instant.now().plus(newDuration));
        return true;
    }

    public boolean delete(String id) {
        if (id == null) return false;
        return timers.remove(id.toLowerCase(Locale.ROOT)) != null;
    }

    public boolean upsertAndRestart(String id, Duration duration, String template) {
        Objects.requireNonNull(id, "id");
        if (duration == null || duration.isZero() || duration.isNegative()) return false;

        String key = id.toLowerCase(Locale.ROOT);
        Timer existing = timers.get(key);
        if (existing == null) {
            timers.put(key, new Timer(id, Instant.now().plus(duration), template, false, duration, null));
            return true;
        } else {
            existing.setEndsAt(Instant.now().plus(duration));
            return true;
        }
    }

    public boolean upsertAndRestart(String id, String durationText, String template) {
        return upsertAndRestart(id, parseDurationHms(durationText), template);
    }

    public boolean ensureExists(String id, Duration duration, String template) {
        Objects.requireNonNull(id, "id");
        if (duration == null || duration.isZero() || duration.isNegative()) return false;

        String key = id.toLowerCase(Locale.ROOT);
        return timers.putIfAbsent(key, new Timer(id, Instant.now().plus(duration), template, false, duration, null)) == null;
    }

    // === API con LOOP y ACCIÓN DE CICLO ===

    public void upsertLoopAndRestart(String id, Duration duration, String template, Runnable onCycle) {
        Objects.requireNonNull(id, "id");
        if (duration == null || duration.isZero() || duration.isNegative())
            throw new IllegalArgumentException("duration inválida");
        String key = id.toLowerCase(Locale.ROOT);
        Timer t = new Timer(id, Instant.now().plus(duration), template, true, duration, onCycle);
        timers.put(key, t); // upsert
    }

    public boolean manualRestart(String id, boolean fireCycleAction) {
        if (id == null) return false;
        Timer t = timers.get(id.toLowerCase(Locale.ROOT));
        if (t == null) return false;
        if (fireCycleAction) t.runCycleActionSafe();
        t.setEndsAt(Instant.now().plus(t.baseDuration));
        return true;
    }

    // === Utilidades de parseo / formato ===

    public static Duration parseDurationHms(String text) throws IllegalArgumentException {
        if (text == null) throw new IllegalArgumentException("Tiempo vacío");
        String[] p = text.split(":");
        if (p.length < 2 || p.length > 3) throw new IllegalArgumentException("Formato inválido. Usa HH:MM:SS o MM:SS");
        int h = 0, m, s;
        try {
            if (p.length == 3) {
                h = Integer.parseInt(p[0]);
                m = Integer.parseInt(p[1]);
                s = Integer.parseInt(p[2]);
            } else {
                m = Integer.parseInt(p[0]);
                s = Integer.parseInt(p[1]);
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Tiempo inválido: " + text);
        }
        if (h < 0 || m < 0 || m > 59 || s < 0 || s > 59) {
            throw new IllegalArgumentException("Rangos inválidos en el tiempo");
        }
        return Duration.ofHours(h).plusMinutes(m).plusSeconds(s);
    }

    public static String formatHMS(Duration d) {
        long total = Math.max(0, d.getSeconds());
        long h = total / 3600;
        long m = (total % 3600) / 60;
        long s = total % 60;
        return String.format("%02d:%02d:%02d", h, m, s);
    }

    public static String formatMS(Duration d) {
        long total = Math.max(0, d.getSeconds());
        long m = total / 60;
        long s = total % 60;
        return String.format("%02d:%02d", m, s);
    }

    public static String applyTimePlaceholders(String template, Duration remaining) {
        if (template == null) return null;
        return template
                .replace("<HH:MM:SS>", formatHMS(remaining))
                .replace("<MM:SS>", formatMS(remaining));
    }

    public Set<String> idSet() {
        return Set.copyOf(timers.keySet());
    }
}
