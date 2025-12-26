package event.core.srmast3r.item;

import event.core.srmast3r.util.AdventureUtil;
import event.core.srmast3r.util.ServerScheduler;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Direction.Axis;
import net.minecraft.util.math.Vec3d;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public final class NetherPortalSequence {

    private NetherPortalSequence() {}

    // Anti-spam por “base”
    private static final Map<Long, Long> COOLDOWN = new HashMap<>();
    private static final Set<Long> IN_PROGRESS = new HashSet<>();
    private static final long COOLDOWN_TICKS = 20L * 5; // 5s

    // =================== ARRANQUE ===================

    public static void start(ServerPlayerEntity player, ServerWorld world, BlockPos baseCenter) {
        start(player, world, baseCenter, Options.DEFAULT);
    }

    public static void start(ServerPlayerEntity player, ServerWorld world, BlockPos baseCenter, Options opt) {
        if (player == null || world == null || baseCenter == null) return;
        if (!isAreaLoaded(world, baseCenter)) return;

        long key = posKey(baseCenter);
        long now = world.getServer().getTicks();
        if (IN_PROGRESS.contains(key)) return;
        Long last = COOLDOWN.get(key);
        if (!opt.ignoreCooldown && last != null && (now - last) < COOLDOWN_TICKS) return;

        IN_PROGRESS.add(key);
        COOLDOWN.put(key, now);

        // Limpia volumen alrededor + interior 2×3
        forceClearPrism(world, baseCenter, opt);

        // Geometría del marco e interior (orientación correcta)
        FrameGeometry geo = computeFrame(baseCenter, opt.facing);
        int delay = 0;

        // ===== Paso 1: construir MARCO (obsidiana) con rayos =====
        int idx = 0;
        for (BlockPos p : geo.frameOrder) {
            final int d = delay;
            final int idxx = idx;
            ServerScheduler.runLater(world.getServer(), () -> {
                Vec3d to = centerTop(p);
                Vec3d from = opt.eyeRayFromPlayer && player.squaredDistanceTo(to) < 64.0
                        ? player.getEyePos()
                        : geo.centerTop;

                drawParticleRay(world, from, to, opt.eyeRaySamples, opt.rayParticle, 0.02);
                // whoosh + chisporroteo suave
                world.playSound(null, BlockPos.ofFloored(from), SoundEvents.BLOCK_BEACON_AMBIENT, SoundCategory.AMBIENT, opt.sfxVolume * 0.45f, 1.12f);
                world.playSound(null, BlockPos.ofFloored(to),   SoundEvents.BLOCK_FIRE_AMBIENT,   SoundCategory.AMBIENT, opt.sfxVolume * 0.30f, 1.35f);

                placeObsidianStep(world, p, idxx, opt);
                groundHalo(world, geo.groundCenter, 2.2, Math.max(10, opt.haloPoints), ParticleTypes.FLAME, 0.005);
            }, d);
            delay += opt.frameStepTicks;
            idx++;
        }

        delay += opt.extraDelayAfterFrame;

        // ===== Paso 2: encender interior (2×3) por grupos + explosión/knockback =====
        List<BlockPos> weave = interiorWeaveOrder(geo, opt.weavePattern);
        List<BlockPos> batch = new ArrayList<>(opt.portalGroupSize);

        for (BlockPos p : weave) {
            batch.add(p);
            if (batch.size() == opt.portalGroupSize) {
                final List<BlockPos> toIgnite = List.copyOf(batch);
                final int d = delay;
                ServerScheduler.runLater(world.getServer(), () -> {
                    // rayo previo desde el centro a cada celda
                    for (BlockPos ip : toIgnite) {
                        drawParticleRay(world, geo.centerTop, centerTop(ip), Math.max(14, opt.eyeRaySamples / 2), ParticleTypes.SOUL_FIRE_FLAME, 0.01);
                    }
                    ignitePortalBatch(world, toIgnite, opt, geo.axis);
                    // explosión “nether” + knockback radial
                    lavaShockAndKnockback(world, geo.groundCenter, opt, 6.0);
                    groundHalo(world, geo.groundCenter, 2.6, Math.max(14, opt.haloPoints + 4), ParticleTypes.SOUL, 0.006);
                }, d);
                delay += opt.portalStepTicks;
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            final List<BlockPos> toIgnite = List.copyOf(batch);
            final int d = delay;
            ServerScheduler.runLater(world.getServer(), () -> {
                for (BlockPos ip : toIgnite) {
                    drawParticleRay(world, geo.centerTop, centerTop(ip), Math.max(14, opt.eyeRaySamples / 2), ParticleTypes.SOUL_FIRE_FLAME, 0.01);
                }
                ignitePortalBatch(world, toIgnite, opt, geo.axis);
                lavaShockAndKnockback(world, geo.groundCenter, opt, 6.0);
                groundHalo(world, geo.groundCenter, 2.8, Math.max(16, opt.haloPoints + 5), ParticleTypes.SOUL, 0.006);
            }, d);
            delay += opt.portalStepTicks;
        }

        // ===== Finale: onda de expansión nether + título opcional =====
        int finaleDelay = delay + 6;
        ServerScheduler.runLater(world.getServer(), () -> {
            try {
                // Picos de chispas verticales
                for (int i = 0; i < 4; i++) {
                    final int di = i;
                    ServerScheduler.runLater(world.getServer(), () -> {
                        Vec3d from = geo.centerTop.add(Math.cos(di * 1.57) * 0.5, 0, Math.sin(di * 1.57) * 0.5);
                        Vec3d to = from.add(0, 5.5, 0);
                        drawParticleRay(world, from, to, 28, ParticleTypes.LAVA, 0.0);
                    }, di * 2);
                }

                // Onda en el piso con paleta nether
                expandNetherWaveDecor(world, geo.groundCenter, opt);

                if (opt.sendTitle) {
                    AdventureUtil.sendTitle(player,
                            "<#FFB86C><bold>¡Portal del Nether activado!</bold></#FFB86C>",
                            "<dark_red>El abismo responde...</dark_red>",
                            10, 40, 10);
                }

                if (opt.playAmbience) {
                    world.playSound(null, geo.groundCenter, SoundEvents.BLOCK_RESPAWN_ANCHOR_DEPLETE.value(), SoundCategory.AMBIENT, opt.sfxVolume * 0.8f, 0.6f);
                    world.playSound(null, geo.groundCenter, SoundEvents.BLOCK_NETHER_GOLD_ORE_FALL, SoundCategory.AMBIENT, opt.sfxVolume * 0.7f, 0.75f);
                    world.playSound(null, geo.groundCenter, SoundEvents.BLOCK_PORTAL_TRAVEL, SoundCategory.AMBIENT, opt.sfxVolume * 0.45f, 1.0f);
                }
            } finally {
                IN_PROGRESS.remove(key);
                COOLDOWN.put(key, (long) world.getServer().getTicks());
            }
        }, finaleDelay);
    }

    // =================== GEOMETRÍA ===================

    /** AXIS correcto para Nether Portal:
     *  mirando NORTH/SOUTH → AXIS.X ; mirando EAST/WEST → AXIS.Z */
    private static Axis axisFromFacing(Direction facing) {
        return (facing.getAxis() == Axis.Z) ? Axis.X : Axis.Z;
    }

    /** Definición correcta del portal:
     *  baseCenter = centro del bloque interior inferior del portal
     *  Marco 4×5 con columnas en ±2 y top/bottom internos en ±1
     *  Interior 2×3 (±1, y=1..3)
     */
    private static FrameGeometry computeFrame(BlockPos baseCenter, Direction facing) {
        Axis axis = axisFromFacing(facing);

        // offsets relativos al facing
        Direction left = facing.rotateYCounterclockwise();
        Direction right = facing.rotateYClockwise();

        BlockPos groundCenter = baseCenter; // piso frente a la boca
        Vec3d centerTop = new Vec3d(baseCenter.getX() + 0.5, baseCenter.getY() + 1.5, baseCenter.getZ() + 0.5);

        // === Columnas laterales (±2), y=0..4
        List<BlockPos> columnsL = new ArrayList<>(5);
        List<BlockPos> columnsR = new ArrayList<>(5);
        BlockPos colL = baseCenter.offset(left, 2);
        BlockPos colR = baseCenter.offset(right, 2);
        for (int dy = 0; dy <= 4; dy++) {
            columnsL.add(colL.up(dy));
            columnsR.add(colR.up(dy));
        }

        // === Travesaños internos (±1) en y=0 y y=4
        BlockPos bottomL = baseCenter.offset(left, 1).up(0);
        BlockPos bottomR = baseCenter.offset(right, 1).up(0);
        BlockPos topL = baseCenter.offset(left, 1).up(4);
        BlockPos topR = baseCenter.offset(right, 1).up(4);

        // Orden: alterna columnas bottom→top y luego añade bottom inner (L,R) y top inner (L,R)
        List<BlockPos> frameOrder = new ArrayList<>(14);
        for (int dy = 0; dy <= 4; dy++) {
            frameOrder.add(columnsL.get(dy));
            frameOrder.add(columnsR.get(dy));
        }
        frameOrder.add(bottomL);
        frameOrder.add(bottomR);
        frameOrder.add(topL);
        frameOrder.add(topR);

        // === Interior 2×3: columnas interiores ±1, y=1..3
        List<BlockPos> interior = new ArrayList<>(6);
        BlockPos inA = baseCenter.offset(left, 1);
        BlockPos inB = baseCenter.offset(right, 1);
        for (int dy = 1; dy <= 3; dy++) {
            interior.add(inA.up(dy));
            interior.add(inB.up(dy));
        }

        return new FrameGeometry(frameOrder, interior, groundCenter, centerTop, axis);
    }

    // =================== PASOS ===================

    private static void placeObsidianStep(ServerWorld world, BlockPos pos, int index, Options opt) {
        forceSet(world, pos, Blocks.OBSIDIAN.getDefaultState());
        world.spawnParticles(ParticleTypes.ASH, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.25, 0.25, 0.25, 0.01);
        world.spawnParticles(ParticleTypes.DRIPPING_LAVA, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5, 8, 0.12, 0.15, 0.12, 0.00);

        float pitch = 0.9f + (index % 6) * 0.03f;
        world.playSound(null, pos, SoundEvents.BLOCK_STONE_PLACE, SoundCategory.BLOCKS, opt.sfxVolume * 0.60f, pitch);
        world.playSound(null, pos, SoundEvents.BLOCK_NETHERITE_BLOCK_PLACE, SoundCategory.BLOCKS, opt.sfxVolume * 0.35f, pitch - 0.10f);
        world.playSound(null, pos, SoundEvents.BLOCK_BASALT_PLACE, SoundCategory.BLOCKS, opt.sfxVolume * 0.40f, 0.70f + (index % 3) * 0.05f);
    }

    private static void ignitePortalBatch(ServerWorld world, List<BlockPos> cells, Options opt, Axis axis) {
        for (BlockPos ip : cells) {
            // coloca bloque de portal con eje correcto
            BlockState portal = Blocks.NETHER_PORTAL.getDefaultState().with(Properties.AXIS, axis);
            forceSet(world, ip, portal);

            // Partículas "nether" más ricas
            world.spawnParticles(ParticleTypes.SMALL_FLAME, ip.getX() + 0.5, ip.getY() + 0.55, ip.getZ() + 0.5, 22, 0.35, 0.45, 0.35, 0.01);
            world.spawnParticles(ParticleTypes.SMOKE, ip.getX() + 0.5, ip.getY() + 0.60, ip.getZ() + 0.5, 14, 0.25, 0.35, 0.25, 0.02);
            world.spawnParticles(ParticleTypes.ASH, ip.getX() + 0.5, ip.getY() + 0.40, ip.getZ() + 0.5, 10, 0.30, 0.30, 0.30, 0.01);
            world.spawnParticles(ParticleTypes.FALLING_LAVA, ip.getX() + 0.5, ip.getY() + 0.80, ip.getZ() + 0.5, 6, 0.12, 0.20, 0.12, 0.00);

            // Sonido: trigger + ambiente + toque “mineral nether” + crepitar fuego
            world.playSound(null, ip, SoundEvents.BLOCK_PORTAL_TRIGGER, SoundCategory.BLOCKS, opt.sfxVolume * 0.90f, 1.00f);
            world.playSound(null, ip, SoundEvents.BLOCK_PORTAL_AMBIENT, SoundCategory.AMBIENT, opt.sfxVolume * 0.60f, 1.00f);
            world.playSound(null, ip, SoundEvents.BLOCK_GILDED_BLACKSTONE_PLACE, SoundCategory.BLOCKS, opt.sfxVolume * 0.40f, 0.85f);
            world.playSound(null, ip, SoundEvents.BLOCK_FIRE_AMBIENT, SoundCategory.AMBIENT, opt.sfxVolume * 0.45f, 1.35f);
        }
    }

    private static void lavaShockAndKnockback(ServerWorld world, BlockPos center, Options opt, double radius) {
        Vec3d c = new Vec3d(center.getX() + 0.5, center.getY() + 0.2, center.getZ() + 0.5);
        world.spawnParticles(ParticleTypes.FLASH, c.x, c.y + 0.3, c.z, 1, 0, 0, 0, 0);
        world.spawnParticles(ParticleTypes.LAVA, c.x, c.y + 0.2, c.z, 60, 1.2, 0.4, 1.2, 0.0);
        world.spawnParticles(ParticleTypes.SOUL, c.x, c.y + 0.1, c.z, 50, 1.0, 0.35, 1.0, 0.01);

        world.playSound(null, BlockPos.ofFloored(c), SoundEvents.ITEM_FIRECHARGE_USE, SoundCategory.AMBIENT, opt.sfxVolume * 0.90f, 0.82f);
        world.playSound(null, BlockPos.ofFloored(c), SoundEvents.BLOCK_LAVA_EXTINGUISH, SoundCategory.AMBIENT, opt.sfxVolume * 0.85f, 1.35f);

        for (ServerPlayerEntity p : world.getPlayers(pp -> pp.squaredDistanceTo(c) <= radius * radius)) {
            double dx = p.getX() - c.x;
            double dz = p.getZ() - c.z;
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist < 0.001) continue;
            double strength = 1.1 * (1.0 - Math.min(1.0, dist / radius));
            if (strength <= 0.05) continue;
            p.takeKnockback(strength, -dx, -dz);
        }
    }

    // =================== EFECTOS/UTILS ===================

    private static void drawParticleRay(ServerWorld world, Vec3d from, Vec3d to, int samples, ParticleEffect type, double speed) {
        double dx = to.x - from.x, dy = to.y - from.y, dz = to.z - from.z;
        for (int i = 0; i <= samples; i++) {
            double t = i / (double) samples;
            double x = from.x + dx * t;
            double y = from.y + dy * t;
            double z = from.z + dz * t;
            world.spawnParticles(type, x, y, z, 1, 0.01, 0.01, 0.01, speed);
        }
        world.spawnParticles(ParticleTypes.FLASH, to.x, to.y, to.z, 1, 0, 0, 0, 0.0);
        world.spawnParticles(ParticleTypes.SMOKE, to.x, to.y, to.z, 4, 0.08, 0.08, 0.08, 0.01);
    }

    private static void groundHalo(ServerWorld world, BlockPos groundCenter, double radius, int pts, ParticleEffect type, double speed) {
        Vec3d c = new Vec3d(groundCenter.getX() + 0.5, groundCenter.getY() + 0.1, groundCenter.getZ() + 0.5);
        for (int i = 0; i < pts; i++) {
            double a = (Math.PI * 2 / pts) * i;
            double x = c.x + Math.cos(a) * radius;
            double z = c.z + Math.sin(a) * radius;
            world.spawnParticles(type, x, c.y, z, 1, 0.02, 0.01, 0.02, speed);
        }
    }

    private static void forceClearPrism(ServerWorld world, BlockPos baseCenter, Options opt) {
        // limpia un volumen 5x6x5 alrededor del portal evitando romper obsidiana/portal existentes
        int half = 3;
        for (int y = 0; y <= 6; y++) {
            for (int dx = -half; dx <= half; dx++) {
                for (int dz = -half; dz <= half; dz++) {
                    BlockPos p = baseCenter.add(dx, y, dz);
                    BlockState s = world.getBlockState(p);
                    if (!s.isAir()
                            && !s.isOf(Blocks.BEDROCK)
                            && !s.isOf(Blocks.OBSIDIAN)
                            && !s.isOf(Blocks.NETHER_PORTAL)) {
                        world.breakBlock(p, false);
                    }
                }
            }
        }

        // Interior 2×3 despejado: offsets ±1, y=1..3
        Direction left = opt.facing.rotateYCounterclockwise();
        Direction right = opt.facing.rotateYClockwise();
        BlockPos a = baseCenter.offset(left, 1);
        BlockPos b = baseCenter.offset(right, 1);
        for (int dy = 1; dy <= 3; dy++) {
            setAir(world, a.up(dy));
            setAir(world, b.up(dy));
        }
    }

    private static void setAir(ServerWorld world, BlockPos pos) {
        BlockState s = world.getBlockState(pos);
        if (!s.isAir()) {
            world.breakBlock(pos, false);
            world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL); // 3
        }
    }

    private static void forceSet(ServerWorld world, BlockPos pos, BlockState state) {
        world.setBlockState(pos, state, Block.NOTIFY_ALL); // sin REDRAW_ON_MAIN_THREAD
    }

    private static Vec3d centerTop(BlockPos pos) {
        return new Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }

    private static long posKey(BlockPos c) {
        return (((long) c.getX() & 0x3FFFFFF) << 38) | (((long) c.getZ() & 0x3FFFFFF) << 12) | (c.getY() & 0xFFF);
    }

    private static boolean isAreaLoaded(ServerWorld world, BlockPos c) {
        int minX = c.getX() - 3, maxX = c.getX() + 3;
        int minZ = c.getZ() - 3, maxZ = c.getZ() + 3;
        return world.isRegionLoaded(minX, minZ, maxX, maxZ);
    }

    // ============ Interior weave (2×3) ============

    private static List<BlockPos> interiorWeaveOrder(FrameGeometry geo, Options.Pattern pattern) {
        // 6 celdas: (col A y B) * (y=1..3). Creamos órdenes diferentes
        List<BlockPos> a = new ArrayList<>(6);
        List<BlockPos> b = new ArrayList<>(6);

        // separar por Y y decidir izquierda/derecha por axis
        Map<Integer, List<BlockPos>> byY = new TreeMap<>();
        for (BlockPos p : geo.interior) {
            byY.computeIfAbsent(p.getY(), k -> new ArrayList<>()).add(p);
        }
        for (List<BlockPos> layer : byY.values()) {
            if (layer.size() == 2) {
                BlockPos p0 = layer.get(0), p1 = layer.get(1);
                boolean p0Left = (geo.axis == Axis.X) ? (p0.getZ() < p1.getZ()) : (p0.getX() < p1.getX());
                BlockPos L = p0Left ? p0 : p1;
                BlockPos R = p0Left ? p1 : p0;
                a.add(L);
                b.add(R);
            }
        }

        return switch (pattern) {
            case SPIRAL -> List.of(a.get(0), b.get(0), b.get(1), a.get(1), a.get(2), b.get(2));
            case ARCS   -> List.of(a.get(0), a.get(1), a.get(2), b.get(0), b.get(1), b.get(2));
            case RADIAL -> List.of(a.get(1), b.get(1), a.get(0), b.get(0), a.get(2), b.get(2));
        };
    }

    // ============ Onda de expansión en piso (paleta nether) ============

    private static final BlockState[] PALETTE_CORE = new BlockState[]{
            Blocks.NETHERRACK.getDefaultState(),
            Blocks.NETHER_BRICKS.getDefaultState(),
            Blocks.BLACKSTONE.getDefaultState(),
            Blocks.BASALT.getDefaultState()
    };
    private static final BlockState[] PALETTE_WALLS = new BlockState[]{
            Blocks.NETHER_BRICK_WALL.getDefaultState(),
            Blocks.BLACKSTONE_WALL.getDefaultState()
    };
    private static final BlockState[] PALETTE_SLABS = new BlockState[]{
            Blocks.NETHER_BRICK_SLAB.getDefaultState(),
            Blocks.BLACKSTONE_SLAB.getDefaultState()
    };

    private static void expandNetherWaveDecor(ServerWorld world, BlockPos groundCenter, Options opt) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int R = Math.max(2, opt.waveRadius);

        for (int radius = 2; radius <= R; radius++) {
            final int rd = (radius - 2) * 2;
            final int samples = (int) Math.ceil(2 * Math.PI * radius * 2);
            final List<BlockPos> ring = new ArrayList<>(samples);

            for (int i = 0; i < samples; i++) {
                double t = (i / (double) samples) * Math.PI * 2;
                double wobble = (r.nextDouble() - 0.5) * opt.waveNoise;
                int dx = (int) Math.round((radius + wobble) * Math.cos(t));
                int dz = (int) Math.round((radius + wobble) * Math.sin(t));
                ring.add(groundCenter.add(dx, 0, dz));
            }

            final int rCopy = radius;
            ServerScheduler.runLater(world.getServer(), () -> {
                for (BlockPos p : ring) {
                    if (r.nextDouble() > opt.paletteDensity) continue;
                    if (world.getBlockState(p).isOf(Blocks.NETHER_PORTAL)) continue;

                    double roll = r.nextDouble();
                    if (opt.placeChains && roll > 0.90) {
                        placeChainRadial(world, p, groundCenter);
                    } else if (opt.placeWallsSlabs && roll > 0.70) {
                        BlockState st = r.nextBoolean() ? randomOf(PALETTE_WALLS, r) : randomOf(PALETTE_SLABS, r);
                        forceSet(world, p, st);
                    } else {
                        forceSet(world, p, randomOf(PALETTE_CORE, r));
                    }

                    world.spawnParticles(ParticleTypes.SMOKE, p.getX() + 0.5, p.getY() + 0.1, p.getZ() + 0.5, 1, 0.05, 0.02, 0.05, 0.01);
                }
                groundHalo(world, groundCenter, rCopy + 0.4, Math.max(12, rCopy * 8), ParticleTypes.ASH, 0.002);
                world.playSound(null, groundCenter, SoundEvents.BLOCK_STONE_PLACE, SoundCategory.BLOCKS, 0.22f, 0.6f + rCopy * 0.02f);
            }, rd);
        }
    }

    private static void placeChainRadial(ServerWorld world, BlockPos p, BlockPos center) {
        // orienta cadena horizontal hacia afuera (X/Z)
        int dx = p.getX() - center.getX();
        int dz = p.getZ() - center.getZ();
        Axis axis = Math.abs(dx) >= Math.abs(dz) ? Axis.X : Axis.Z;
        BlockState st = Blocks.CHAIN.getDefaultState().with(Properties.AXIS, axis);
        forceSet(world, p, st);
    }

    private static BlockState randomOf(BlockState[] arr, ThreadLocalRandom r) {
        return arr[r.nextInt(arr.length)];
    }

    // =================== RECORDS ===================

    private record FrameGeometry(List<BlockPos> frameOrder,
                                 List<BlockPos> interior,
                                 BlockPos groundCenter,
                                 Vec3d centerTop,
                                 Axis axis) {}

    // =================== OPTIONS ===================

    public static final class Options {
        // Construcción del marco
        public final int frameStepTicks;       // delay entre bloques del marco
        public final int extraDelayAfterFrame;

        // Encendido del interior
        public final int portalStepTicks;      // delay entre lotes 2×3
        public final int portalGroupSize;      // tamaño del lote (1..6)
        public final Pattern weavePattern;     // orden de 2×3

        // Orientación
        public final Direction facing;         // NORTH/SOUTH/EAST/WEST
        public final boolean ignoreCooldown;

        // FX generales
        public final float sfxVolume;
        public final int haloPoints;
        public final boolean playAmbience;
        public final boolean sendTitle;

        // Rayos
        public final boolean eyeRayFromPlayer;
        public final int eyeRaySamples;
        public final ParticleEffect rayParticle;

        // Onda de piso
        public final int waveRadius;
        public final double waveNoise;
        public final boolean placeWallsSlabs;
        public final boolean placeChains;
        public final double paletteDensity;

        public enum Pattern { SPIRAL, ARCS, RADIAL }

        public static final Options DEFAULT = new Options(
                3, 10,
                3, 2, Pattern.SPIRAL,
                Direction.NORTH, false,
                1.0f, 12, true, true,
                true, 24, ParticleTypes.SOUL_FIRE_FLAME,
                6, 0.35, true, true, 0.90
        );

        public Options(int frameStepTicks, int extraDelayAfterFrame,
                       int portalStepTicks, int portalGroupSize, Pattern weavePattern,
                       Direction facing, boolean ignoreCooldown,
                       float sfxVolume, int haloPoints, boolean playAmbience, boolean sendTitle,
                       boolean eyeRayFromPlayer, int eyeRaySamples, ParticleEffect rayParticle,
                       int waveRadius, double waveNoise, boolean placeWallsSlabs, boolean placeChains, double paletteDensity) {
            this.frameStepTicks = frameStepTicks;
            this.extraDelayAfterFrame = extraDelayAfterFrame;
            this.portalStepTicks = portalStepTicks;
            this.portalGroupSize = portalGroupSize;
            this.weavePattern = weavePattern;
            this.facing = facing;
            this.ignoreCooldown = ignoreCooldown;
            this.sfxVolume = sfxVolume;
            this.haloPoints = haloPoints;
            this.playAmbience = playAmbience;
            this.sendTitle = sendTitle;
            this.eyeRayFromPlayer = eyeRayFromPlayer;
            this.eyeRaySamples = eyeRaySamples;
            this.rayParticle = rayParticle;
            this.waveRadius = waveRadius;
            this.waveNoise = waveNoise;
            this.placeWallsSlabs = placeWallsSlabs;
            this.placeChains = placeChains;
            this.paletteDensity = paletteDensity;
        }

        public static Builder builder() { return new Builder(DEFAULT); }
        public static final class Builder {
            private int frameStepTicks, extraDelayAfterFrame;
            private int portalStepTicks, portalGroupSize; private Pattern weavePattern;
            private Direction facing; private boolean ignoreCooldown;
            private float sfxVolume; private int haloPoints; private boolean playAmbience, sendTitle;
            private boolean eyeRayFromPlayer; private int eyeRaySamples; private ParticleEffect rayParticle;
            private int waveRadius; private double waveNoise; private boolean placeWallsSlabs, placeChains; private double paletteDensity;

            public Builder(Options base) {
                this.frameStepTicks = base.frameStepTicks; this.extraDelayAfterFrame = base.extraDelayAfterFrame;
                this.portalStepTicks = base.portalStepTicks; this.portalGroupSize = base.portalGroupSize; this.weavePattern = base.weavePattern;
                this.facing = base.facing; this.ignoreCooldown = base.ignoreCooldown;
                this.sfxVolume = base.sfxVolume; this.haloPoints = base.haloPoints; this.playAmbience = base.playAmbience; this.sendTitle = base.sendTitle;
                this.eyeRayFromPlayer = base.eyeRayFromPlayer; this.eyeRaySamples = base.eyeRaySamples; this.rayParticle = base.rayParticle;
                this.waveRadius = base.waveRadius; this.waveNoise = base.waveNoise; this.placeWallsSlabs = base.placeWallsSlabs; this.placeChains = base.placeChains; this.paletteDensity = base.paletteDensity;
            }
            public Builder facing(Direction f){ this.facing = f; return this; }
            public Builder ignoreCooldown(boolean v){ this.ignoreCooldown = v; return this; }
            public Builder frame(int stepTicks, int after){ this.frameStepTicks=stepTicks; this.extraDelayAfterFrame=after; return this; }
            public Builder portal(int stepTicks, int group, Pattern pattern){ this.portalStepTicks=stepTicks; this.portalGroupSize=group; this.weavePattern=pattern; return this; }
            public Builder fx(float vol, int halo, boolean ambience, boolean title){ this.sfxVolume=vol; this.haloPoints=halo; this.playAmbience=ambience; this.sendTitle=title; return this; }
            public Builder ray(boolean fromPlayer, int samples, ParticleEffect p){ this.eyeRayFromPlayer=fromPlayer; this.eyeRaySamples=samples; this.rayParticle=p; return this; }
            public Builder wave(int radius, double noise, boolean wallsSlabs, boolean chains, double density){ this.waveRadius=radius; this.waveNoise=noise; this.placeWallsSlabs=wallsSlabs; this.placeChains=chains; this.paletteDensity=density; return this; }

            public Options build(){ return new Options(
                    frameStepTicks, extraDelayAfterFrame,
                    portalStepTicks, portalGroupSize, weavePattern,
                    facing, ignoreCooldown,
                    sfxVolume, haloPoints, playAmbience, sendTitle,
                    eyeRayFromPlayer, eyeRaySamples, rayParticle,
                    waveRadius, waveNoise, placeWallsSlabs, placeChains, paletteDensity
            ); }
        }
    }
}
