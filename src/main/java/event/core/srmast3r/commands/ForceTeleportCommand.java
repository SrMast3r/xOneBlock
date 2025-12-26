package event.core.srmast3r.commands;

import com.mojang.brigadier.CommandDispatcher;

import event.core.srmast3r.server.game.OneBlockManager;
import event.core.srmast3r.util.AdventureUtil;
import gravity_changer.api.GravityChangerAPI;

import net.minecraft.block.Blocks;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

/**
 * /forcetp <jugador>
 * Reubica a un jugador en su pose exacta del OneBlock según gravedad y dimensión actual.
 */
public final class ForceTeleportCommand {

    private ForceTeleportCommand() {}

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(
                CommandManager.literal("forcetp")
                        .requires(src -> src.hasPermissionLevel(2)) // OP
                        .then(CommandManager.argument("jugador", EntityArgumentType.player())
                                .executes(ctx -> {
                                    ServerCommandSource src = ctx.getSource();
                                    ServerPlayerEntity target = EntityArgumentType.getPlayer(ctx, "jugador");
                                    return executeForceTp(src, target);
                                })
                        )
        );
    }

    private static int executeForceTp(ServerCommandSource src, ServerPlayerEntity target) {
        try {
            MinecraftServer server = src.getServer();
            ServerWorld currentWorld = target.getServerWorld();

            OneBlockManager.TipoDimension tipo = tipoFromWorld(currentWorld.getRegistryKey().getValue().toString());
            BlockPos oneBlock = OneBlockManager.getPos(tipo);

            // Asegura chunk y aire encima
            currentWorld.getChunk(oneBlock);
            BlockPos arriba = oneBlock.up();
            if (!currentWorld.getBlockState(arriba).isAir()) {
                currentWorld.setBlockState(arriba, Blocks.AIR.getDefaultState(), 3);
            }

            // Gravedad actual (fallback DOWN)
            Direction gdir;
            try {
                gdir = GravityChangerAPI.getBaseGravityDirection(target);
            } catch (Throwable t) {
                gdir = Direction.DOWN;
            }

            Pose pose = getExactPoseForGravity(gdir, oneBlock, currentWorld);
            target.teleport(currentWorld, pose.x, pose.y, pose.z, pose.yaw, pose.pitch);

            String dimName = switch (tipo) {
                case OVERWORLD -> "Overworld";
                case NETHER -> "Nether";
                case END -> "End";
            };
            AdventureUtil.sendChat(target, "<yellow>Has sido reubicado a tu punto exacto según tu gravedad.</yellow>");
            return 1;
        } catch (Exception e) {
            src.sendError(Text.literal("No se pudo ejecutar /forcetp: " + e.getMessage()));
            return 0;
        }
    }

    private static OneBlockManager.TipoDimension tipoFromWorld(String key) {
        if (key.endsWith("the_nether")) return OneBlockManager.TipoDimension.NETHER;
        if (key.endsWith("the_end"))    return OneBlockManager.TipoDimension.END;
        return OneBlockManager.TipoDimension.OVERWORLD;
    }

    private static Pose getExactPoseForGravity(Direction dir, BlockPos ob, ServerWorld world) {
        final double bx = ob.getX();
        final double by = ob.getY();
        final double bz = ob.getZ();

        final boolean isNether = world.getRegistryKey() == World.NETHER;

        if (isNether) {
            // Poses Nether (las que me diste)
            return switch (dir) {
                case DOWN   -> new Pose(bx + 0.52, by + 1.00, bz + 0.50,   0.30f, 46.05f);
                case WEST   -> new Pose(bx + 1.00, by - 0.49, bz + 0.52,  90.15f, 77.25f);
                case UP     -> new Pose(bx + 0.55, by - 1.00, bz + 0.52,   0.00f, 77.25f);
                case NORTH  -> new Pose(bx + 0.55, by - 0.61, bz + 0.00,  -1.95f, 75.00f);
                case SOUTH  -> new Pose(bx + 0.55, by - 0.59, bz + 1.00, -178.05f, 84.15f);
                case EAST   -> new Pose(bx + 0.00, by - 0.58, bz + 0.56, -179.10f,  6.90f);
                default     -> new Pose(bx + 0.52, by + 1.00, bz + 0.50,   0.30f, 46.05f);
            };
        } else {
            // Poses seguras genéricas (ajústalas si quieres exactitud por dimensión)
            return switch (dir) {
                case DOWN   -> new Pose(bx + 0.50, by + 1.00, bz + 0.50,   0.0f,    0.0f);
                case UP     -> new Pose(bx + 0.50, by - 1.00, bz + 0.50,   0.0f,  180.0f);
                case NORTH  -> new Pose(bx + 0.50, by + 0.50, bz - 0.75,   0.0f,    0.0f);
                case SOUTH  -> new Pose(bx + 0.50, by + 0.50, bz + 1.75, 180.0f,    0.0f);
                case WEST   -> new Pose(bx - 0.75, by + 0.50, bz + 0.50,  90.0f,    0.0f);
                case EAST   -> new Pose(bx + 1.75, by + 0.50, bz + 0.50, -90.0f,    0.0f);
                default     -> new Pose(bx + 0.50, by + 1.00, bz + 0.50,   0.0f,    0.0f);
            };
        }
    }

    private record Pose(double x, double y, double z, float yaw, float pitch) {}
}
