package event.core.srmast3r.listener;

import event.core.srmast3r.server.game.OneBlockManager;
import event.core.srmast3r.util.ServerScheduler;
import event.core.srmast3r.util.TeleportUtil;
import event.core.srmast3r.util.AdventureUtil;

import event.core.srmast3r.network.payload.LockMovementPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import gravity_changer.api.GravityChangerAPI;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;

import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import net.minecraft.world.GameRules;
import net.minecraft.world.World;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * PlayerDeathListener (Fabric 1.21.1) — MODIFICADO: End → Overworld forzado
 */
public final class PlayerDeathListener {

    private PlayerDeathListener() {}

    private static final Logger LOGGER = LogManager.getLogger("OneBlockDeathTP");
    private static final Mode MODE = Mode.MODO_ONEBLOCK;
    private static final boolean LOCK_BLOCK_JUMP = true;
    private static final int UNLOCK_AFTER_TICKS = 60;
    private static final Map<UUID, DeathRecord> PENDING = new ConcurrentHashMap<>();
    private static final Map<UUID, Pose> RECONFIRM = new ConcurrentHashMap<>();

    public static void register() {
        LOGGER.info("[OneBlockDeathTP] Registrando listeners…");

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof ServerPlayerEntity p)) return;

            final MinecraftServer server = p.getServer();
            if (server == null) return;

            final RegistryKey<World> deathDim = p.getWorld().getRegistryKey();

            // *** MODIFICACIÓN PRINCIPAL: Si murió en el End, usar Overworld ***
            final RegistryKey<World> respawnDim = (deathDim == World.END) ? World.OVERWORLD : deathDim;

            final ServerWorld deathWorld = server.getWorld(deathDim);
            final ServerWorld respawnWorld = server.getWorld(respawnDim);

            if (deathWorld == null || respawnWorld == null) return;

            // Fuerza respawn inmediato
            GameRules.BooleanRule rule = deathWorld.getGameRules().get(GameRules.DO_IMMEDIATE_RESPAWN);
            if (!rule.get()) {
                rule.set(true, server);
            }

            // Capturamos datos exactos de muerte
            final UUID id = p.getUuid();
            final Direction baseDir = safeGetBaseDir(p);
            final double baseStr    = safeGetBaseStrength(p);

            final Vec3d deathPos = p.getPos();
            final float deathYaw = p.getYaw();
            final float deathPitch = p.getPitch();

            // Pre-carga chunk del destino (usando respawnDim en lugar de deathDim)
            if (MODE == Mode.MODO_ONEBLOCK) {
                OneBlockManager.TipoDimension tipo = mapTipoDimension(respawnDim); // Cambiado a respawnDim
                BlockPos one = OneBlockManager.getPos(tipo);
                respawnWorld.getChunk(one); // Cambiado a respawnWorld
            } else {
                BlockPos bp = BlockPos.ofFloored(deathPos);
                respawnWorld.getChunk(bp); // Cambiado a respawnWorld
            }

            // Guardamos la dimensión de respawn, no la de muerte
            PENDING.put(id, new DeathRecord(
                    respawnDim, deathPos, deathYaw, deathPitch, baseDir, baseStr // Usamos respawnDim
            ));

            // Fallback si AFTER_RESPAWN no llega
            ServerScheduler.runLater(server, () -> {
                DeathRecord rec = PENDING.get(id);
                if (rec == null) return;
                tryTeleportNow(server, p, rec, true);
            }, 2);
        });

        ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> {
            if (newP == null) return;
            DeathRecord rec = PENDING.remove(newP.getUuid());
            if (rec == null) return;

            tryTeleportNow(newP.getServer(), newP, rec, false);
        });
    }

    private static void tryTeleportNow(MinecraftServer server, ServerPlayerEntity player, DeathRecord rec, boolean scheduleOneTick) {
        if (server == null || player == null || player.isRemoved() || player.isDisconnected()) {
            return;
        }

        final ServerWorld target = server.getWorld(rec.deathDim()); // Aquí deathDim es realmente respawnDim
        if (target == null) {
            return;
        }

        final Pose targetPose = switch (MODE) {
            case MODO_DEATH_POS -> {
                // Para deathPos, si estamos en Overworld (por redirección del End) usamos una posición segura
                if (rec.deathDim() == World.OVERWORLD) {
                    yield getSafeOverworldSpawn(server, rec.baseDir());
                } else {
                    yield new Pose(rec.deathPos().x, rec.deathPos().y, rec.deathPos().z, rec.deathYaw(), rec.deathPitch());
                }
            }
            case MODO_ONEBLOCK -> {
                // A OneBlock con POSE del Overworld (si venimos del End) o de la dimensión actual
                yield getPoseForOneBlock(target, rec.baseDir());
            }
        };

        Runnable doTp = () -> {
            try {
                sendLock(player, true);
                TeleportUtil.teleport(player, target, targetPose.x, targetPose.y, targetPose.z, targetPose.yaw, targetPose.pitch);
                player.setVelocity(Vec3d.ZERO);
                player.fallDistance = 0f;

                enforceGravity(player, rec.baseDir(), rec.baseStrength(), "t+0");

                RECONFIRM.put(player.getUuid(), targetPose);
                ServerScheduler.runLater(server, () -> {
                    Pose again = RECONFIRM.remove(player.getUuid());
                    if (again != null && player.networkHandler != null && player.isAlive()
                            && player.getServerWorld() == target) {
                        player.setVelocity(0, 0, 0);
                        player.fallDistance = 0f;
                        player.networkHandler.requestTeleport(again.x, again.y, again.z, again.yaw, again.pitch);
                        enforceGravity(player, rec.baseDir(), rec.baseStrength(), "t+1");
                    }
                }, 1);

                ServerScheduler.runLater(server, () -> enforceGravity(player, rec.baseDir(), rec.baseStrength(), "t+3"), 3);
                ServerScheduler.runLater(server, () -> enforceGravity(player, rec.baseDir(), rec.baseStrength(), "t+10"), 10);
                ServerScheduler.runLater(server, () -> sendLock(player, false), UNLOCK_AFTER_TICKS);

            } catch (Throwable t) {
                LOGGER.catching(t);
                sendLock(player, false);
            }
        };

        if (scheduleOneTick) {
            ServerScheduler.runLater(server, doTp, 1);
        } else {
            doTp.run();
        }
    }

    /** Nueva función: spawn seguro en Overworld cuando se redirige desde el End */
    private static Pose getSafeOverworldSpawn(MinecraftServer server, Direction gravityDir) {
        ServerWorld overworld = server.getWorld(World.OVERWORLD);
        if (overworld != null) {
            // Usar el spawn del mundo o una posición por defecto
            BlockPos spawnPos = overworld.getSpawnPos();
            return new Pose(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5, 0f, 0f);
        }
        // Fallback a una posición por defecto
        return new Pose(0.5, 65.0, 0.5, 0f, 0f);
    }

    /* Resto del código sin cambios... */
    private static void enforceGravity(ServerPlayerEntity p, Direction dir, double strength, String tag) {
        applyBaseGravity(p, dir, strength);
        final Direction nowDir = safeGetBaseDir(p);
        final double nowStr = safeGetBaseStrength(p);
    }

    private static OneBlockManager.TipoDimension mapTipoDimension(RegistryKey<World> key) {
        if (key == World.NETHER) return OneBlockManager.TipoDimension.NETHER;
        if (key == World.END)    return OneBlockManager.TipoDimension.END;
        return OneBlockManager.TipoDimension.OVERWORLD;
    }

    private static Direction safeGetBaseDir(ServerPlayerEntity p) {
        try { return GravityChangerAPI.getBaseGravityDirection(p); }
        catch (Throwable t) { return Direction.DOWN; }
    }

    private static double safeGetBaseStrength(ServerPlayerEntity p) {
        try { return GravityChangerAPI.getBaseGravityStrength(p); }
        catch (Throwable t) { return 1.0d; }
    }

    private static void applyBaseGravity(ServerPlayerEntity p, Direction dir, double strength) {
        try {
            GravityChangerAPI.setBaseGravityDirection(p, dir);
            GravityChangerAPI.setBaseGravityStrength(p, strength);
        } catch (Throwable t) {}
    }

    /** Poses OneBlock - Ahora el End nunca se usará directamente */
    private static Pose getPoseForOneBlock(ServerWorld dest, Direction dir) {
        // SOLO Overworld y Nether - El End se redirige al Overworld
        if (dest.getRegistryKey() == World.NETHER) {
            return switch (dir) {
                case DOWN  -> new Pose( 0.50, 66.00,  0.50,  -8.55f, -21.15f);
                case WEST  -> new Pose( 2.00, 64.59,  0.56,  88.20f,   2.70f);
                case UP    -> new Pose( 0.46, 63.00,  0.54, -177.73f, 86.15f);
                case SOUTH -> new Pose( 0.40, 64.21, -1.00, -182.98f, 81.80f);
                case NORTH -> new Pose( 0.53, 64.59,  1.00,   1.48f,  82.80f);
                case EAST  -> new Pose(-0.00, 64.47,  0.47,  -0.32f,  -9.90f);
                default    -> new Pose( 0.50, 66.00,  0.50,  -8.55f, -21.15f);
            };
        }

        // OVERWORLD (también usado cuando vienen del End)
        if (dest.getRegistryKey() == World.OVERWORLD) {
            return switch (dir) {
                case DOWN   -> new Pose( 0.53, 65.00, 0.49,  -92.25f,  89.25f);
                case EAST   -> new Pose(-1.00, 64.50, 0.50,  178.80f,  90.00f);
                case NORTH  -> new Pose( 0.50, 64.50, 1.00,  -91.05f,  89.10f);
                case SOUTH  -> new Pose( 0.50, 64.50,-1.00,   86.40f,  89.70f);
                case UP     -> new Pose( 0.50, 63.00, 0.50,  361.05f,  -5.70f);
                case WEST   -> new Pose( 2.00, 64.50, 0.50,  177.75f,  88.50f);
                default     -> new Pose( 0.53, 65.00, 0.49,  -92.25f,  89.25f);
            };
        }

        // Esto no debería ocurrir ya que el End se redirige al Overworld
        BlockPos base = OneBlockManager.getPos(OneBlockManager.TipoDimension.END);
        final double bx = base.getX() + 0.5;
        final double by = base.getY();
        final double bz = base.getZ() + 0.5;

        return switch (dir) {
            case DOWN   -> new Pose(bx + 0.00, by + 1.00, bz + 0.00,   0.0f,   0.0f);
            case UP     -> new Pose(bx + 0.00, by - 1.00, bz + 0.00,   0.0f, 180.0f);
            case NORTH  -> new Pose(bx + 0.00, by + 0.50, bz - 0.75,   0.0f,   0.0f);
            case SOUTH  -> new Pose(bx + 0.00, by + 0.50, bz + 1.75, 180.0f,   0.0f);
            case WEST   -> new Pose(bx - 0.75, by + 0.50, bz + 0.00,  90.0f,   0.0f);
            case EAST   -> new Pose(bx + 1.75, by + 0.50, bz + 0.00, -90.0f,   0.0f);
            default     -> new Pose(bx + 0.00, by + 1.00, bz + 0.00,   0.0f,   0.0f);
        };
    }

    private static String keyName(RegistryKey<World> k) { return k.getValue().toString(); }
    private static String name(ServerPlayerEntity p) { return p.getGameProfile().getName(); }

    private enum Mode { MODO_DEATH_POS, MODO_ONEBLOCK }
    private record Pose(double x, double y, double z, float yaw, float pitch) {}
    private record DeathRecord(
            RegistryKey<World> deathDim, // Ahora es realmente la dimensión de respawn
            Vec3d deathPos,
            float deathYaw,
            float deathPitch,
            Direction baseDir,
            double baseStrength
    ) {}

    private static void logBroadcast(String mini) {
        try { AdventureUtil.broadcast(mini); }
        catch (Throwable t) {}
    }

    private static void sendLock(ServerPlayerEntity p, boolean enable) {
        try {
            if (enable) ServerPlayNetworking.send(p, LockMovementPayload.enable(LOCK_BLOCK_JUMP));
            else ServerPlayNetworking.send(p, LockMovementPayload.disable());
        } catch (Throwable t) {}
    }
}