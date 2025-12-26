package event.core.srmast3r.server.game;

import event.core.srmast3r.client.util.HudOverlayUtil;
import event.core.srmast3r.client.util.network.HudMessagePayload;
import event.core.srmast3r.network.payload.LockMovementPayload;
import event.core.srmast3r.util.AdventureUtil;
import event.core.srmast3r.util.ServerScheduler;
import event.core.srmast3r.util.TeleportUtil;

import gravity_changer.api.GravityChangerAPI;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.minecraft.block.Blocks;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Hook de portal OneBlock:
 * - END: SOLO DOS GRAVEDADES (UP / DOWN) - cualquier otra se fuerza a DOWN
 */
public final class OneBlockPortalHook {

    private static final String HEX_TEXT = "#E6F1FF";
    private static final String HEX_DIM  = "#FF6BFF";
    private static final String HUD_ID   = "oneblock_dimension";

    // Para reconfirmar TP al siguiente tick
    private static final Map<UUID, Pose> PENDING_RECONFIRM = new HashMap<>();

    // Track de última dimensión conocida de cada jugador
    private static final Map<UUID, RegistryKey<World>> LAST_KNOWN_DIM = new HashMap<>();

    // Poses fijas para el END (SOLO UP y DOWN)
    private static final Pose END_UP_POSE = new Pose(
            100.76, 45.13, 0.29,
            -450.45f, 88.50f
    );

    private static final Pose END_DOWN_POSE = new Pose(
            100.76, 51.13, 0.27,
            12.34f, 74.85f
    );

    // Opciones de lock de movimiento
    private static final boolean LOCK_BLOCK_JUMP = true;
    private static final int UNLOCK_AFTER_TICKS = 60;

    private OneBlockPortalHook() {}

    public static void bootstrap() {
        ServerTickEvents.END_SERVER_TICK.register(OneBlockPortalHook::onServerTick);
    }

    private static void onServerTick(MinecraftServer server) {
        long tick = server.getOverworld().getTime();

        // Reconfirmación (tick siguiente)
        if (!PENDING_RECONFIRM.isEmpty()) {
            Iterator<Map.Entry<UUID, Pose>> it = PENDING_RECONFIRM.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, Pose> e = it.next();
                ServerPlayerEntity sp = server.getPlayerManager().getPlayer(e.getKey());
                if (sp != null && sp.networkHandler != null && sp.isAlive()) {
                    Pose p = e.getValue();
                    sp.setVelocity(0, 0, 0);
                    sp.fallDistance = 0.0f;
                    sp.networkHandler.requestTeleport(p.x, p.y, p.z, p.yaw, p.pitch);

                    // ENFORCE GRAVEDAD EN RECONFIRMACIÓN (especialmente para End)
                    enforceEndGravity(sp);
                }
                it.remove();
            }
        }

        // Recorremos los jugadores
        for (ServerPlayerEntity sp : server.getPlayerManager().getPlayerList()) {
            if (sp == null || sp.networkHandler == null || !sp.isAlive()) continue;

            UUID id = sp.getUuid();
            RegistryKey<World> currentDim = sp.getWorld().getRegistryKey();
            RegistryKey<World> lastDim = LAST_KNOWN_DIM.get(id);

            // Primera vez que lo vemos: solo se registra la dimensión
            if (lastDim == null) {
                LAST_KNOWN_DIM.put(id, currentDim);
                continue;
            }

            // ¿Cambió de dimensión desde el último tick?
            if (lastDim != currentDim) {
                handleDimensionChange(server, sp, lastDim, currentDim, tick);
                LAST_KNOWN_DIM.put(id, currentDim);
            }

            // ENFORCE CONTINUO EN EL END: asegurar que solo hay UP/DOWN
            if (currentDim == World.END) {
                enforceEndGravity(sp);
            }
        }
    }

    /**
     * ENFORCE GRAVEDAD END: Solo UP o DOWN, cualquier otra → DOWN
     */
    private static void enforceEndGravity(ServerPlayerEntity sp) {
        if (sp.getWorld().getRegistryKey() != World.END) return;

        try {
            Direction currentGravity = GravityChangerAPI.getBaseGravityDirection(sp);

            // SOLO permitir UP o DOWN
            if (currentGravity != Direction.UP && currentGravity != Direction.DOWN) {
                // Cualquier otra gravedad se fuerza a DOWN
                GravityChangerAPI.setBaseGravityDirection(sp, Direction.DOWN);
                GravityChangerAPI.setBaseGravityStrength(sp, 1.0d);

                // Notificar al jugador
                AdventureUtil.sendActionBar(sp, "<red>⚠ Gravedad no permitida en el End. Forzado a DOWN.</red>");
            }
        } catch (Throwable t) {
            // Fallback seguro
            try {
                GravityChangerAPI.setBaseGravityDirection(sp, Direction.DOWN);
                GravityChangerAPI.setBaseGravityStrength(sp, 1.0d);
            } catch (Throwable ignored) {}
        }
    }

    /**
     * Se llama SIEMPRE que un jugador cambia de dimensión.
     */
    private static void handleDimensionChange(MinecraftServer server,
                                              ServerPlayerEntity sp,
                                              RegistryKey<World> from,
                                              RegistryKey<World> toKey,
                                              long tick) {

        ServerWorld dest = server.getWorld(toKey);
        if (dest == null) return;

        // Determinar tipo de dimensión destino para textos/HUD
        OneBlockManager.TipoDimension toTipo;

        if (toKey == World.OVERWORLD) {
            toTipo = OneBlockManager.TipoDimension.OVERWORLD;
        } else if (toKey == World.NETHER) {
            toTipo = OneBlockManager.TipoDimension.NETHER;
        } else if (toKey == World.END) {
            toTipo = OneBlockManager.TipoDimension.END;
        } else {
            toTipo = OneBlockManager.TipoDimension.OVERWORLD;
        }

        // Gravedad actual (fallback DOWN)
        Direction gdir;
        try {
            gdir = GravityChangerAPI.getBaseGravityDirection(sp);
        } catch (Throwable t) {
            gdir = Direction.DOWN;
        }

        // === CASO ESPECIAL: DESTINO = END (SOLO UP / DOWN) ===
        if (toKey == World.END) {

            // *** ENFORCE: Solo UP o DOWN, cualquier otra → DOWN ***
            Direction targetGravity;
            if (gdir == Direction.UP) {
                targetGravity = Direction.UP;
            } else {
                targetGravity = Direction.DOWN; // Cualquier otra gravedad se fuerza a DOWN
            }

            // Asegurar chunks y aire en las posiciones objetivo
            BlockPos upBase   = BlockPos.ofFloored(END_UP_POSE.x,   END_UP_POSE.y,   END_UP_POSE.z);
            BlockPos downBase = BlockPos.ofFloored(END_DOWN_POSE.x, END_DOWN_POSE.y, END_DOWN_POSE.z);
            dest.getChunk(upBase);
            dest.getChunk(downBase);

            if (!dest.getBlockState(upBase).isAir()) {
                dest.setBlockState(upBase, Blocks.AIR.getDefaultState(), 3);
            }
            if (!dest.getBlockState(downBase).isAir()) {
                dest.setBlockState(downBase, Blocks.AIR.getDefaultState(), 3);
            }

            // Elegimos la pose según la gravedad target
            final Pose pose = (targetGravity == Direction.UP)
                    ? END_UP_POSE
                    : END_DOWN_POSE;

            // Forzar gravedad base completa
            try {
                GravityChangerAPI.setBaseGravityDirection(sp, targetGravity);
                GravityChangerAPI.setBaseGravityStrength(sp, 1.0d);
            } catch (Throwable ignored) {}

            // Congelar ANTES del TP
            sendLock(sp, true);

            // TP y fijación
            sp.setVelocity(0, 0, 0);
            sp.fallDistance = 0.0f;
            TeleportUtil.teleport(sp, dest, pose.x, pose.y, pose.z, pose.yaw, pose.pitch);

            PENDING_RECONFIRM.put(sp.getUuid(), pose);

            // Liberar DESPUÉS (UNLOCK_AFTER_TICKS)
            ServerScheduler.runLater(server, () -> sendLock(sp, false), UNLOCK_AFTER_TICKS);

            // HUD especial para End
            String gravityText = (targetGravity == Direction.UP) ? "UP" : "DOWN";
            String msg = "<" + HEX_DIM + ">OneBlock — End\n<" + HEX_TEXT + ">Gravedad " + gravityText + " asignada\n<gray>Solo UP/DOWN permitidas</gray>";
            ServerPlayNetworking.send(sp, HudMessagePayload.createWithId(
                    HUD_ID, msg, 700, HudOverlayUtil.Position.TOP_CENTER, false, 1.0f, true
            ));

            // Anuncio épico (title + sonidos)
            announceDimensionChange(sp, toTipo);

            return; // END manejado
        }

        // === CASO NETHER / OVERWORLD (gravedades normales) ===
        final boolean isNether = toKey == World.NETHER;

        // Base: Nether fijo (0,64,0) — demás: OneBlockManager
        BlockPos basePos = isNether ? new BlockPos(0, 64, 0) : OneBlockManager.getPos(toTipo);

        // Asegura chunk y un bloque de aire arriba por seguridad mínima
        dest.getChunk(basePos);
        if (!dest.getBlockState(basePos.up()).isAir()) {
            dest.setBlockState(basePos.up(), Blocks.AIR.getDefaultState(), 3);
        }

        // Pose exacta (Nether = ABSOLUTA; Overworld = relativa)
        Pose pose = getExactPoseForGravity(gdir, basePos, dest);

        // Forzar gravedad base en destino (misma dirección)
        try {
            GravityChangerAPI.setBaseGravityDirection(sp, gdir);
            GravityChangerAPI.setBaseGravityStrength(sp, 1.0d);
        } catch (Throwable ignored) {}

        // Congelar ANTES del TP
        sendLock(sp, true);

        // TP usando TeleportUtil + fijación de física
        sp.setVelocity(0, 0, 0);
        sp.fallDistance = 0.0f;
        TeleportUtil.teleport(sp, dest, pose.x, pose.y, pose.z, pose.yaw, pose.pitch);

        PENDING_RECONFIRM.put(sp.getUuid(), pose);

        // Liberar DESPUÉS (UNLOCK_AFTER_TICKS)
        ServerScheduler.runLater(server, () -> sendLock(sp, false), UNLOCK_AFTER_TICKS);

        // HUD
        String nombreDim = switch (toTipo) {
            case OVERWORLD -> "Overworld";
            case NETHER    -> "Nether";
            case END       -> "End";
        };
        String msg = "<" + HEX_DIM + ">OneBlock — " + nombreDim + "\n<" + HEX_TEXT + ">¡Bienvenido a tu bloque!";
        ServerPlayNetworking.send(sp, HudMessagePayload.createWithId(
                HUD_ID, msg, 500, HudOverlayUtil.Position.TOP_CENTER, false, 1.0f, true
        ));

        // Anuncio épico (title + sonidos)
        announceDimensionChange(sp, toTipo);
    }

    /**
     * Poses por gravedad:
     * - Nether: coordenadas ABSOLUTAS EXACTAS (OneBlock en 0,64,0).
     * - Overworld: relativas al OneBlock de esa dimensión.
     */
    private static Pose getExactPoseForGravity(Direction dir, BlockPos ob, ServerWorld dest) {
        if (dest.getRegistryKey() == World.NETHER) {
            // NETHER (ABSOLUTAS)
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

        // OVERWORLD (RELATIVAS)
        final double bx = ob.getX() + 0.5;
        final double by = ob.getY();
        final double bz = ob.getZ() + 0.5;

        return switch (dir) {
            case DOWN   -> new Pose(bx,        by + 1.00, bz,          0.0f,   0.0f);
            case UP     -> new Pose(bx,        by - 1.00, bz,          0.0f, 180.0f);
            case NORTH  -> new Pose(bx,        by + 0.50, bz - 0.75,   0.0f,   0.0f);
            case SOUTH  -> new Pose(bx,        by + 0.50, bz + 1.75, 180.0f,   0.0f);
            case WEST   -> new Pose(bx - 0.75, by + 0.50, bz,         90.0f,   0.0f);
            case EAST   -> new Pose(bx + 1.75, by + 0.50, bz,        -90.0f,   0.0f);
            default     -> new Pose(bx,        by + 1.00, bz,          0.0f,   0.0f);
        };
    }

    private record Pose(double x, double y, double z, float yaw, float pitch) {}

    // Anuncio de cambio de dimensión (title + sonidos épicos)
    private static void announceDimensionChange(ServerPlayerEntity sp, OneBlockManager.TipoDimension toTipo) {
        String nombreDim = switch (toTipo) {
            case OVERWORLD -> "Overworld";
            case NETHER    -> "Nether";
            case END       -> "End";
        };

        String title = "<gradient:#7CF7FF:#4A90E2><b>✦ OneBlock ✦</b></gradient>";
        String subtitle = "<gradient:#A2FFCE:#66FF99><b>Dimensión Cambiada</b></gradient>";

        AdventureUtil.sendTitle(sp, title, subtitle, 10, 70, 10);

        switch (toTipo) {
            case OVERWORLD -> {
                AdventureUtil.playSound(sp, "minecraft:block.note_block.chime", 0.8f, 1.2f);
                AdventureUtil.playSound(sp, "minecraft:ambient.cave", 0.5f, 1.0f);
            }
            case NETHER -> {
                AdventureUtil.playSound(sp, "minecraft:ambient.nether_wastes.loop", 0.7f, 0.9f);
                AdventureUtil.playSound(sp, "minecraft:block.fire.extinguish", 0.6f, 1.1f);
                AdventureUtil.playSound(sp, "minecraft:entity.blaze.ambient", 0.5f, 1.3f);
            }
            case END -> {
                AdventureUtil.playSound(sp, "minecraft:block.portal.travel", 0.6f, 0.5f);
                AdventureUtil.playSound(sp, "minecraft:entity.enderman.teleport", 0.7f, 1.0f);
                AdventureUtil.playSound(sp, "minecraft:block.conduit.ambient", 0.8f, 1.2f);
            }
        }

        String actionBar = switch (toTipo) {
            case OVERWORLD -> "<#A2FFCE>Has vuelto al Overworld - ¡Tu isla te espera!</#A2FFCE>";
            case NETHER    -> "<#FFB347>Has entrado al Nether - ¡Cuidado con el peligro!</#FFB347>";
            case END       -> "<#FF6BFF>Has entrado al End - ¡Solo gravedad UP/DOWN!</#FF6BFF>";
        };
        AdventureUtil.sendActionBar(sp, actionBar);

        String nombreJugador = sp.getName().getString();
        String emoji = switch (toTipo) {
            case OVERWORLD -> "🌳";
            case NETHER    -> "🔥";
            case END       -> "🌌";
        };

        String chat = " \n"
                + "<gradient:#FFD700:#FFA500>" + emoji + " <b>Cambio de Dimensión</b> " + emoji + "</gradient>\n"
                + "<white>" + nombreJugador + "</white> "
                + "<gray>ha viajado al</gray> "
                + "<#FFD36F><b>" + nombreDim + "</b></#FFD36F>" + "\n ";
        AdventureUtil.broadcast(chat);
    }

    // Helper lock/unlock movimiento
    private static void sendLock(ServerPlayerEntity p, boolean enable) {
        try {
            if (enable) {
                ServerPlayNetworking.send(p, LockMovementPayload.enable(LOCK_BLOCK_JUMP));
            } else {
                ServerPlayNetworking.send(p, LockMovementPayload.disable());
            }
        } catch (Throwable ignored) {}
    }
}