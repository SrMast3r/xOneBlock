package event.core.srmast3r.client.state;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ClientTimerState {
    private static final Map<String, String> TIMERS = new ConcurrentHashMap<>();
    private static final String DEFAULT_TEXT = "00:00";

    private ClientTimerState() {}

    public static void update(String id, String text) {
        if (id == null) return;
        TIMERS.put(id.toLowerCase(), text == null ? DEFAULT_TEXT : text);
    }

    public static void clear(String id) {
        if (id != null) TIMERS.remove(id.toLowerCase());
    }

    public static String get(String id) {
        if (id == null) return DEFAULT_TEXT;
        return TIMERS.getOrDefault(id.toLowerCase(), DEFAULT_TEXT);
    }
}
