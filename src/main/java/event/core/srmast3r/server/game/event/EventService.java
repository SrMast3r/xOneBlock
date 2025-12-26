package event.core.srmast3r.server.game.event;

import event.core.srmast3r.server.game.event.OneBlockEventManager;
import net.minecraft.server.MinecraftServer;

public final class EventService {

    private static OneBlockEventManager MANAGER;

    private EventService() {}

    /** Inicializa el sistema de eventos si aún no existe. Idempotente. */
    public static synchronized void init(MinecraftServer server) {
        if (MANAGER != null) return;
        MANAGER = new OneBlockEventManager(server);
        EventCatalog.registerAll(MANAGER);
    }

    /** Para usos donde quizá aún no se inicializó: asegura init con el server actual. */
    public static synchronized void ensureInitialized(MinecraftServer server) {
        if (MANAGER == null) init(server);
    }

    public static OneBlockEventManager getManager() {
        if (MANAGER == null) {
            throw new IllegalStateException("EventService no inicializado. Llama ensureInitialized(server) primero.");
        }
        return MANAGER;
    }
}
