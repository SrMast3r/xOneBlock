package event.core.srmast3r.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import event.core.srmast3r.disaster.tornado.TornadoManager;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;

import static net.minecraft.server.command.CommandManager.*;

public class TornadoCommand {

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(literal("tornado")
                    .requires(source -> source.hasPermissionLevel(2))
                    .then(literal("spawn")
                            .executes(TornadoCommand::spawnAtPlayer)
                            .then(argument("x", IntegerArgumentType.integer())
                                    .then(argument("y", IntegerArgumentType.integer())
                                            .then(argument("z", IntegerArgumentType.integer())
                                                    .executes(TornadoCommand::spawnAtCoordinates)
                                            )
                                    )
                            )
                    )
                    .then(literal("clear")
                            .executes(TornadoCommand::clearAll)
                    )
                    .then(literal("count")
                            .executes(TornadoCommand::getCount)
                    )
            );
        });
    }

    private static int spawnAtPlayer(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        ServerPlayerEntity player = source.getPlayer();

        if (player == null) {
            source.sendError(Text.literal("Este comando debe ser ejecutado por un jugador"));
            return 0;
        }

        BlockPos playerPos = player.getBlockPos();
        boolean success = TornadoManager.spawnTornado(source.getServer().getOverworld(), playerPos);

        if (success) {
            source.sendFeedback(() -> Text.literal("§6¡Tornado spawnedo en tu posición!")
                    .formatted(Formatting.GREEN), true);
            return Command.SINGLE_SUCCESS;
        } else {
            source.sendError(Text.literal("Error al spawnear el tornado"));
            return 0;
        }
    }

    private static int spawnAtCoordinates(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        int x = IntegerArgumentType.getInteger(context, "x");
        int y = IntegerArgumentType.getInteger(context, "y");
        int z = IntegerArgumentType.getInteger(context, "z");

        boolean success = TornadoManager.spawnTornado(source.getServer().getOverworld(), x, y, z);

        if (success) {
            source.sendFeedback(() -> Text.literal("§6¡Tornado spawnedo en §e" + x + " " + y + " " + z + "!")
                    .formatted(Formatting.GREEN), true);
            return Command.SINGLE_SUCCESS;
        } else {
            source.sendError(Text.literal("Error al spawnear el tornado en las coordenadas especificadas"));
            return 0;
        }
    }

    private static int clearAll(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        TornadoManager.clearAllTornadoes(source.getServer().getOverworld());

        source.sendFeedback(() -> Text.literal("§6Todos los tornados han sido removidos")
                .formatted(Formatting.YELLOW), true);
        return Command.SINGLE_SUCCESS;
    }

    private static int getCount(CommandContext<ServerCommandSource> context) {
        ServerCommandSource source = context.getSource();
        int count = TornadoManager.getTornadoCount(source.getServer().getOverworld());

        source.sendFeedback(() -> Text.literal("§6Tornados activos: §e" + count)
                .formatted(Formatting.YELLOW), true);
        return count;
    }
}