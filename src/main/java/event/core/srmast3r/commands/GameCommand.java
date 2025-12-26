package event.core.srmast3r.commands;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import event.core.srmast3r.game.GameManager;
import event.core.srmast3r.game.GameStateBroadcaster;
import event.core.srmast3r.game.Timer.TimerManager;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.time.Duration;

public final class GameCommand {
    private GameCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(
                CommandManager.literal("game")
                        // /game start [seconds]
                        .then(CommandManager.literal("start")
                                .then(CommandManager.argument("seconds", IntegerArgumentType.integer(1))
                                        .executes(ctx -> start(ctx, IntegerArgumentType.getInteger(ctx, "seconds"))))
                                .executes(ctx -> start(ctx, 300)))
                        // /game stop
                        .then(CommandManager.literal("stop")
                                .executes(GameCommand::stop))
                        // /game forcejoin <jugador>
                        .then(CommandManager.literal("forcejoin")
                                .then(CommandManager.argument("target", EntityArgumentType.player())
                                        .executes(ctx -> forceJoin(ctx)))
                        )
        );
    }

    // ===== /game start =====

    private static int start(CommandContext<ServerCommandSource> ctx, int seconds) {
        var src = ctx.getSource();

        if (seconds <= 0) {
            src.sendError(Text.literal("§cEl tiempo debe ser mayor que cero."));
            return 0;
        }

        Duration duration = Duration.ofSeconds(seconds);
        GameManager.get().start(src.getServer(), duration);

        // Marcar juego ACTIVO en clientes
        GameStateBroadcaster.broadcast(src.getServer(), true);

        String formatted = (seconds >= 3600)
                ? TimerManager.formatHMS(duration)
                : TimerManager.formatMS(duration);

        src.sendMessage(Text.literal(
                "§aPartida iniciada por §e" + formatted + "§a. Teletransporte cinematográfico en curso…"
        ));
        return Command.SINGLE_SUCCESS;
    }

    // ===== /game stop =====

    private static int stop(CommandContext<ServerCommandSource> ctx) {
        var src = ctx.getSource();
        GameManager.get().stop(src.getServer());

        // Marcar juego INACTIVO en clientes
        GameStateBroadcaster.broadcast(src.getServer(), false);

        src.sendMessage(Text.literal("§cPartida detenida."));
        return Command.SINGLE_SUCCESS;
    }

    // ===== /game forcejoin <jugador> =====

    private static int forceJoin(CommandContext<ServerCommandSource> ctx) throws CommandSyntaxException {
        ServerCommandSource src = ctx.getSource();
        ServerPlayerEntity target = EntityArgumentType.getPlayer(ctx, "target");

        GameManager.get().forceJoinPlayer(src.getServer(), target);

        src.sendMessage(Text.literal(
                "§aHas metido a §e" + target.getName().getString() + " §aal juego."
        ));
        return Command.SINGLE_SUCCESS;
    }
}
