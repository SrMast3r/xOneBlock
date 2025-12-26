package event.core.srmast3r.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import event.core.srmast3r.util.AdventureUtil;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.entity.Entity;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.UUID;

public class EntityCommand {

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(
                CommandManager.literal("entity")
                        .requires(src -> src.hasPermissionLevel(2))

                        // =========================
                        // /entity rotate <uuid> <yaw>
                        // =========================
                        .then(CommandManager.literal("rotate")
                                .then(CommandManager.argument("uuid", StringArgumentType.string())
                                        .then(CommandManager.argument("yaw", FloatArgumentType.floatArg(-360f, 360f))
                                                .executes(ctx -> {
                                                    String uuidStr = StringArgumentType.getString(ctx, "uuid");
                                                    float yaw = FloatArgumentType.getFloat(ctx, "yaw");

                                                    UUID uuid;
                                                    try {
                                                        uuid = UUID.fromString(uuidStr);
                                                    } catch (IllegalArgumentException e) {
                                                        send(ctx.getSource(), "<red>UUID inválido.");
                                                        return 0;
                                                    }

                                                    Entity entity = findEntityByUuid(ctx.getSource(), uuid);
                                                    if (entity == null) {
                                                        send(ctx.getSource(), "<red>Entidad no encontrada.");
                                                        return 0;
                                                    }

                                                    applyYaw(entity, yaw);
                                                    send(ctx.getSource(),
                                                            "<green>Rotación establecida en <yellow>" + yaw + "°</yellow> para <gray>" + uuid + "</gray>.");
                                                    return 1;
                                                })
                                        )
                                )
                                // Variante: selector
                                .then(CommandManager.argument("target", EntityArgumentType.entity())
                                        .then(CommandManager.argument("yaw", FloatArgumentType.floatArg(-360f, 360f))
                                                .executes(ctx -> {
                                                    Entity entity = EntityArgumentType.getEntity(ctx, "target");
                                                    float yaw = FloatArgumentType.getFloat(ctx, "yaw");

                                                    applyYaw(entity, yaw);
                                                    send(ctx.getSource(),
                                                            "<green>Rotación establecida en <yellow>" + yaw + "°</yellow> para <gray>" + entity.getUuid() + "</gray>.");
                                                    return 1;
                                                })
                                        )
                                )
                        )
        );
    }

    // ---------- Helpers ----------

    private static void send(ServerCommandSource source, String mmText) {
        try {
            ServerPlayerEntity player = source.getPlayer();
            if (player != null) {
                AdventureUtil.sendChat(player, mmText);
                return;
            }
        } catch (Exception ignored) {
            // No es jugador (ejecutado desde consola)
        }
        source.sendFeedback(() -> Text.literal(mmText.replaceAll("<[^>]+>", "")), false);
    }

    private static Entity findEntityByUuid(ServerCommandSource source, UUID uuid) {
        for (var world : source.getServer().getWorlds()) {
            Entity e = world.getEntity(uuid);
            if (e != null) {
                return e;
            }
        }
        return null;
    }

    private static void applyYaw(Entity entity, float yawDegrees) {
        float yaw = yawDegrees;
        while (yaw <= -180f) yaw += 360f;
        while (yaw > 180f) yaw -= 360f;

        entity.setYaw(yaw);
        entity.setBodyYaw(yaw);
        entity.setHeadYaw(yaw);
    }
}
