package event.core.srmast3r.server.game.event;

import net.minecraft.text.Text;

import java.time.Duration;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Evento autocontenido. El Manager controla el ciclo de vida.
 */
public final class OneBlockEvent {
    private final String id;
    private final Text displayName;
    private final Duration duration;

    // Acciones del evento (pueden capturar Manager/Server por lambdas)
    private final Runnable startAction;
    private final Runnable endAction;

    // Callbacks opcionales por-tick (si necesitas lógica continua)
    private final Consumer<OneBlockEventManager.TickContext> tickAction; // puede ser null

    // Estado
    private boolean active = false;
    private long expireAtTick = -1L;

    public OneBlockEvent(
            String id,
            Text displayName,
            Duration duration,
            Runnable startAction,
            Runnable endAction
    ) {
        this(id, displayName, duration, startAction, endAction, null);
    }

    public OneBlockEvent(
            String id,
            Text displayName,
            Duration duration,
            Runnable startAction,
            Runnable endAction,
            Consumer<OneBlockEventManager.TickContext> tickAction
    ) {
        this.id = Objects.requireNonNull(id, "id");
        this.displayName = Objects.requireNonNull(displayName, "displayName");
        this.duration = Objects.requireNonNull(duration, "duration");
        this.startAction = startAction != null ? startAction : () -> {};
        this.endAction = endAction != null ? endAction : () -> {};
        this.tickAction = tickAction;
    }

    public String id() { return id; }
    public Text displayName() { return displayName; }
    public Duration duration() { return duration; }
    public Runnable startAction() { return startAction; }
    public Runnable endAction() { return endAction; }
    public Consumer<OneBlockEventManager.TickContext> tickAction() { return tickAction; }

    public boolean isActive() { return active; }
    void setActive(boolean active) { this.active = active; }

    public long getExpireAtTick() { return expireAtTick; }
    void setExpireAtTick(long expireAtTick) { this.expireAtTick = expireAtTick; }

    @Override public String toString() { return "OneBlockEvent[" + id + "]"; }
}
