// src/main/java/event/core/srmast3r/server/game/event/EventCatalog.java
package event.core.srmast3r.server.game.event;

import event.core.srmast3r.server.game.event.list.*;
import net.minecraft.server.MinecraftServer;

import java.time.Duration;

/** Registra todos los eventos que viven en clases separadas. */
public final class EventCatalog {
    private EventCatalog() {}

    public static void registerAll(OneBlockEventManager mgr) {
        MinecraftServer server = mgr.server();

        mgr.register(new HasteEvent(1000).create(server, mgr));
        mgr.register(new TimeSpeedEvent(20, 45).create(server, mgr));  // Velocidad x20 por 45s
        mgr.register(new GravityShuffleEvent(Duration.ofMinutes(5)).create(server, mgr));
        mgr.register(new DoubleDropsEvent(Duration.ofMinutes(3)).create(server, mgr));
    }
}
