package event.core.srmast3r.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import event.core.srmast3r.server.game.event.EventService;
import event.core.srmast3r.server.game.event.OneBlockEvent;
import event.core.srmast3r.server.game.event.OneBlockEventManager;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

import java.util.stream.Collectors;

import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public final class EventCommand {

    private EventCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(
                literal("obevent")
                        .requires(src -> src.hasPermissionLevel(2)) // perm OP nivel 2+
                        .then(literal("list").executes(ctx -> list(ctx.getSource())))
                        .then(literal("status").executes(ctx -> status(ctx.getSource())))
                        .then(literal("random").executes(ctx -> startRandom(ctx.getSource())))
                        .then(literal("stopall").executes(ctx -> stopAll(ctx.getSource())))
                        .then(literal("start")
                                .then(argument("id", StringArgumentType.word())
                                        .suggests(ID_SUGGESTIONS)
                                        .executes(ctx -> start(ctx.getSource(), StringArgumentType.getString(ctx, "id")))))
                        .then(literal("stop")
                                .then(argument("id", StringArgumentType.word())
                                        .suggests(ACTIVE_ID_SUGGESTIONS)
                                        .executes(ctx -> stop(ctx.getSource(), StringArgumentType.getString(ctx, "id")))))
        );
    }

    // ===== Implementación =====

    private static int list(ServerCommandSource src) {
        EventService.ensureInitialized(src.getServer());
        OneBlockEventManager mgr = EventService.getManager();

        String all = mgr.registered().stream()
                .map(ev -> ev.id() + (ev.isActive() ? " §a[ACTIVO]" : " §7[inactivo]"))
                .collect(Collectors.joining("§r\n - ", " - ", ""));

        if (all.isBlank()) {
            src.sendFeedback(() -> Text.literal("§7No hay eventos registrados."), false);
        } else {
            src.sendFeedback(() -> Text.literal("§6Eventos registrados:\n§r" + all), false);
        }
        return 1;
    }

    private static int status(ServerCommandSource src) {
        EventService.ensureInitialized(src.getServer());
        OneBlockEventManager mgr = EventService.getManager();

        String actives = mgr.activeEvents().stream()
                .map(ev -> ev.id() + " (§eexpira tick§r " + ev.getExpireAtTick() + ")")
                .collect(Collectors.joining("§r\n - ", " - ", ""));

        if (actives.isBlank()) {
            src.sendFeedback(() -> Text.literal("§7No hay eventos activos."), false);
        } else {
            src.sendFeedback(() -> Text.literal("§aEventos activos:\n§r" + actives), false);
        }
        return 1;
    }

    private static int start(ServerCommandSource src, String id) {
        EventService.ensureInitialized(src.getServer());
        OneBlockEventManager mgr = EventService.getManager();

        var opt = mgr.get(id);
        if (opt.isEmpty()) {
            src.sendError(Text.literal("§cNo existe el evento: §f" + id));
            return 0;
        }
        if (mgr.isActive(id)) {
            src.sendFeedback(() -> Text.literal("§eEl evento ya está activo: §f" + id), false);
            return 1;
        }
        mgr.activate(id);
        src.sendFeedback(() -> Text.literal("§aActivado: §f" + id), false);
        return 1;
    }

    private static int stop(ServerCommandSource src, String id) {
        EventService.ensureInitialized(src.getServer());
        OneBlockEventManager mgr = EventService.getManager();

        if (!mgr.isActive(id)) {
            src.sendFeedback(() -> Text.literal("§7El evento no está activo: §f" + id), false);
            return 1;
        }
        mgr.deactivate(id);
        src.sendFeedback(() -> Text.literal("§cDesactivado: §f" + id), false);
        return 1;
    }

    private static int stopAll(ServerCommandSource src) {
        EventService.ensureInitialized(src.getServer());
        EventService.getManager().deactivateAll();
        src.sendFeedback(() -> Text.literal("§cTodos los eventos han sido desactivados."), false);
        return 1;
    }

    private static int startRandom(ServerCommandSource src) {
        EventService.ensureInitialized(src.getServer());
        OneBlockEventManager mgr = EventService.getManager();

        var pool = mgr.registered().stream().filter(ev -> !ev.isActive()).toList();
        if (pool.isEmpty()) {
            src.sendFeedback(() -> Text.literal("§7No hay eventos disponibles para activar."), false);
            return 1;
        }
        var chosen = pool.get(src.getServer().getOverworld().getRandom().nextInt(pool.size()));
        mgr.activate(chosen.id());
        src.sendFeedback(() -> Text.literal("§aActivado aleatorio: §f" + chosen.id()), false);
        return 1;
    }

    // ===== Sugerencias =====

    private static final SuggestionProvider<ServerCommandSource> ID_SUGGESTIONS = (ctx, builder) -> {
        EventService.ensureInitialized(ctx.getSource().getServer());
        var ids = EventService.getManager().registered().stream().map(OneBlockEvent::id).toList();
        for (String id : ids) builder.suggest(id);
        return builder.buildFuture();
    };

    private static final SuggestionProvider<ServerCommandSource> ACTIVE_ID_SUGGESTIONS = (ctx, builder) -> {
        EventService.ensureInitialized(ctx.getSource().getServer());
        var ids = EventService.getManager().activeEvents().stream().map(OneBlockEvent::id).toList();
        for (String id : ids) builder.suggest(id);
        return builder.buildFuture();
    };
}
