package event.core.srmast3r.commands;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.server.command.ServerCommandSource;

public class CommandRegistry {

    public static void registerAll(CommandDispatcher<ServerCommandSource> dispatcher) {
        EntityCommand.register(dispatcher);
        GameCommand.register(dispatcher);
        EventCommand.register(dispatcher);
        PortalCommand.register(dispatcher);
        ForceTeleportCommand.register(dispatcher);
    }
}
