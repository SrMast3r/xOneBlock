package event.core.srmast3r.server.game.event.list;

import event.core.srmast3r.server.game.event.OneBlockEvent;
import event.core.srmast3r.server.game.event.OneBlockEventManager;
import net.minecraft.server.MinecraftServer;

/**
 * Cada evento (clase propia) implementa esta interfaz y entrega
 * un OneBlockEvent listo para registrar en el manager.
 */
public interface IEventFactory {
    OneBlockEvent create(MinecraftServer server, OneBlockEventManager manager);
}
