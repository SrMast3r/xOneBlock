package event.core.srmast3r.item;

import event.core.srmast3r.util.AdventureUtil;
import event.core.srmast3r.util.ServerScheduler;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.EndPortalFrameBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.EndermiteEntity;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;

public final class PortalSequence {
    private static final DirectionProperty FACING = EndPortalFrameBlock.FACING;
    private static final BooleanProperty EYE = EndPortalFrameBlock.EYE;

    // Anti-spam por “centro”
    private static final Map<Long, Long> COOLDOWN = new HashMap<>();
    private static final Set<Long> IN_PROGRESS = new HashSet<>();
    private static final long COOLDOWN_TICKS = 20L * 5; // 5 s

    private PortalSequence() {}

    // =================== ARRANQUE PÚBLICO ===================

    /** Compat legacy: usa Options.DEFAULT */
    public static void start(ServerPlayerEntity player, ServerWorld world, BlockPos center) {
        start(player, world, center, Options.DEFAULT);
    }

    /** Nuevo: control fino con Options */
    public static void start(ServerPlayerEntity player, ServerWorld world, BlockPos center, Options opt) {
        if (world == null || player == null || center == null) return;
        if (!isAreaLoaded(world, center)) return;

        final long key = posKey(center);
        final long now = world.getServer().getTicks();

        // cooldown + in-progress guard
        if (IN_PROGRESS.contains(key)) return;
        Long last = COOLDOWN.get(key);
        if (!opt.ignoreCooldown && last != null && (now - last) < COOLDOWN_TICKS) return;

        IN_PROGRESS.add(key);
        COOLDOWN.put(key, now);

        // Limpieza agresiva del área (borde 5x5 y centro 3x3 + espacio aéreo)
        forceClearRingAndCenter(world, center);

        Ring ring = computeRing(center); // 12 spots (sin esquinas)
        int delay = 0;

        // ===== Paso 1: colocar marcos (pares opuestos, sin esquinas) =====
        final int stepDelay = opt.stepDelayTicks;
        List<FrameSpot> symmetric = symmetricOrder(ring.frames);
        int idx = 0;
        for (FrameSpot spot : symmetric) {
            final BlockPos p = spot.pos;
            final Direction f = spot.facing;
            final int d = delay;
            final int idxx = idx;
            ServerScheduler.runLater(world.getServer(), () -> {
                double scale = scaleByPlayers(world, center, opt);
                placeFrameStepForced(world, p, f, idxx, opt, scale);
                haloAroundRing(world, center, 2.3, (int) Math.max(8, opt.haloPoints * scale), 0.0);
            }, d);
            delay += stepDelay;
            idx++;
        }

        delay += opt.extraDelayAfterFrames;


        delay += opt.extraDelayBeforePortal;

        // ===== Paso 3: generar portal 3×3 con patrón y grupos =====
        final List<BlockPos> orderWeave = portalWeaveOrder(center, opt.portalPattern);
        List<BlockPos> batch = new ArrayList<>(opt.portalGroupSize);

        for (BlockPos p : orderWeave) {
            batch.add(p);
            if (batch.size() == opt.portalGroupSize) {
                final List<BlockPos> toPlace = List.copyOf(batch);
                final int d = delay;
                ServerScheduler.runLater(world.getServer(), () -> {
                    double scale = scaleByPlayers(world, center, opt);
                    for (BlockPos bp : toPlace) placePortalBlockForced(world, bp, opt, scale);
                    ringPulse(world, center, 3.2, (int) Math.max(8, 8 * scale), ParticleTypes.REVERSE_PORTAL, 0.005);
                }, d);
                delay += opt.portalStepTicks;
                batch.clear();
            }
        }
        if (!batch.isEmpty()) {
            final List<BlockPos> toPlace = List.copyOf(batch);
            final int d = delay;
            ServerScheduler.runLater(world.getServer(), () -> {
                double scale = scaleByPlayers(world, center, opt);
                for (BlockPos bp : toPlace) placePortalBlockForced(world, bp, opt, scale);
                ringPulse(world, center, 3.4, (int) Math.max(9, 9 * scale), ParticleTypes.REVERSE_PORTAL, 0.004);
            }, d);
            delay += opt.portalStepTicks;
        }

        // ===== Finale =====
        final int finaleDelay = delay + 6;
        ServerScheduler.runLater(world.getServer(), () -> {
            try {
                finaleForced(world, center, player, opt);
            } finally {
                IN_PROGRESS.remove(key);
                COOLDOWN.put(key, Long.valueOf(world.getServer().getTicks()));

            }
        }, finaleDelay);
    }

    // ================= Pasos (FORZADOS) =================

    private static void placeFrameStepForced(ServerWorld world, BlockPos pos, Direction facing, int indexInLoop, Options opt, double scale) {
        forceReplaceBlock(world, pos, Blocks.END_PORTAL_FRAME.getDefaultState()
                .with(FACING, facing)
                .with(EYE, false));
        setAir(world, pos.up());

        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 1.05;
        double cz = pos.getZ() + 0.5;

        int ench = (int) Math.max(8, 14 * scale * opt.fxScale);
        int rods = (int) Math.max(6, 10 * scale * opt.fxScale);
        world.spawnParticles(ParticleTypes.ENCHANT, cx, cy, cz, ench, 0.25, 0.15, 0.25, 0.0);
        world.spawnParticles(ParticleTypes.END_ROD,  cx, cy + 0.02, cz, rods, 0.15, 0.10, 0.15, 0.01);

        float pitch = 1.0f + (indexInLoop / 12.0f) * 0.35f;
        world.playSound(null, pos, SoundEvents.BLOCK_AMETHYST_BLOCK_RESONATE, SoundCategory.BLOCKS, opt.sfxVolume * 0.7f, pitch);
        world.playSound(null, pos, SoundEvents.BLOCK_AMETHYST_CLUSTER_PLACE, SoundCategory.BLOCKS, opt.sfxVolume * 0.4f, pitch + 0.2f);
    }

    private static void fillEyeStepForced(ServerWorld world, BlockPos pos, int indexInLoop, Options opt, double scale, BlockPos center) {
        BlockState current = world.getBlockState(pos);
        Direction face = current.contains(FACING) ? current.get(FACING) : guessFacingFromCenter(center, pos);
        BlockState withEye = Blocks.END_PORTAL_FRAME.getDefaultState()
                .with(FACING, face)
                .with(EYE, true);
        forceReplaceBlock(world, pos, withEye);
        setAir(world, pos.up());

        Vec3d c = centerTop(pos);
        int portal = (int) Math.max(16, 26 * scale * opt.fxScale);
        int breath = (int) Math.max(8, 10 * scale * opt.fxScale);
        world.spawnParticles(ParticleTypes.PORTAL, c.x, c.y, c.z, portal, 0.32, 0.20, 0.32, 0.02);
        world.spawnParticles(ParticleTypes.DRAGON_BREATH, c.x, c.y, c.z, breath, 0.12, 0.06, 0.12, 0.03);

        float pitch = 0.95f + (indexInLoop / 12.0f) * 0.2f;
        world.playSound(null, BlockPos.ofFloored(c), SoundEvents.ENTITY_ENDER_EYE_DEATH, SoundCategory.BLOCKS, opt.sfxVolume * 0.8f, 1.0f);
        world.playSound(null, BlockPos.ofFloored(c), SoundEvents.BLOCK_AMETHYST_BLOCK_STEP, SoundCategory.BLOCKS, opt.sfxVolume * 0.5f, pitch + 0.3f);
    }

    private static void placePortalBlockForced(ServerWorld world, BlockPos pos, Options opt, double scale) {
        forceReplaceBlock(world, pos, Blocks.AIR.getDefaultState());
        setAir(world, pos.up());

        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 0.02;
        double cz = pos.getZ() + 0.5;

        int p1 = (int) Math.max(30, 50 * scale * opt.fxScale);
        int p2 = (int) Math.max(8, 12 * scale * opt.fxScale);
        world.spawnParticles(ParticleTypes.PORTAL, cx, cy, cz, p1, 0.55, 0.06, 0.55, 0.05);
        world.spawnParticles(ParticleTypes.REVERSE_PORTAL, cx, cy + 0.02, cz, p2, 0.20, 0.02, 0.20, 0.0);
        world.playSound(null, pos, SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.BLOCKS, opt.sfxVolume * 0.8f, 1.0f);
    }

    private static void finaleForced(ServerWorld world, BlockPos center, ServerPlayerEntity player, Options opt) {
        // 1) Piso “End” (7×7 en Y-1) — forzado opcional
        if (opt.transformFloor) transformFloorForced(world, center, opt);

        // 2) Vórtice y ráfagas + pequeño spiral
        double scale = scaleByPlayers(world, center, opt);
        Vec3d c = new Vec3d(center.getX() + 0.5, center.getY() + 1.3, center.getZ() + 0.5);

        int rodBurst = (int) Math.max(100, 160 * scale * opt.fxScale);
        int breathBurst = (int) Math.max(50, 80 * scale * opt.fxScale);
        world.spawnParticles(ParticleTypes.END_ROD, c.x, c.y, c.z, rodBurst, 1.3, 0.6, 1.3, 0.01);
        world.spawnParticles(ParticleTypes.DRAGON_BREATH, c.x, c.y, c.z, breathBurst, 1.0, 0.55, 1.0, 0.02);

        // 2.1: haces verticales breves
        for (int i = 0; i < 5; i++) {
            final double ang = i * (Math.PI * 2 / 5);
            final Vec3d from = c.add(Math.cos(ang) * 0.6, 0.0, Math.sin(ang) * 0.6);
            final Vec3d to   = from.add(0, 6.0, 0);
            final int delayBeam = i * 2;
            ServerScheduler.runLater(world.getServer(), () ->
                    drawParticleRay(world, from, to, 30, ParticleTypes.ELECTRIC_SPARK, 0.01), delayBeam);
        }

        // 3) Sonidos
        if (opt.playAmbience) {
            world.playSound(null, BlockPos.ofFloored(c), SoundEvents.BLOCK_CONDUIT_ACTIVATE, SoundCategory.AMBIENT, opt.sfxVolume * 0.6f, 0.8f);
            world.playSound(null, BlockPos.ofFloored(c), SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, SoundCategory.AMBIENT, opt.sfxVolume * 1.0f, 0.62f);
            world.playSound(null, BlockPos.ofFloored(c), SoundEvents.ENTITY_ENDERMAN_SCREAM, SoundCategory.AMBIENT, opt.sfxVolume * 0.55f, 0.82f);
            world.playSound(null, BlockPos.ofFloored(c), SoundEvents.ENTITY_ENDER_EYE_DEATH, SoundCategory.AMBIENT, opt.sfxVolume * 0.8f, 0.10f);
        }

        // 4) Onda de expansión decorativa del piso
        expandEndWaveDecor(world, center, opt);

        // 5) Endermites opcionales
        if (opt.spawnEndermites) {
            int count = ThreadLocalRandom.current().nextInt(opt.endermitesMin, opt.endermitesMax + 1);
            spawnEndermites(world, center, count, opt);
        }



        // 6) Título
        if (opt.sendTitle) {
            AdventureUtil.sendTitle(player,
                    "<#A6E3FF><bold>¡Portal activado!</bold></#A6E3FF>",
                    "<gray>Que comience el viaje...</gray>",
                    10, 40, 10);
        }
    }

    // ================= Helpers de colocación/efectos =================

    private static void forceClearRingAndCenter(ServerWorld world, BlockPos center) {
        for (BlockPos p : ring5x5(center)) {
            setAir(world, p);
            setAir(world, p.up());
        }
        for (BlockPos p : inner3x3(center)) {
            setAir(world, p);
            setAir(world, p.up());
        }
    }

    private static void forceReplaceBlock(ServerWorld world, BlockPos pos, BlockState state) {
        if (!world.getBlockState(pos).isAir()) {
            world.breakBlock(pos, false);
        }
        safeSet(world, pos, state);
    }

    private static void setAir(ServerWorld world, BlockPos pos) {
        BlockState s = world.getBlockState(pos);
        if (!s.isAir()) {
            world.breakBlock(pos, false);
            world.setBlockState(pos, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL | Block.REDRAW_ON_MAIN_THREAD);
        }
    }

    private static Direction guessFacingFromCenter(BlockPos center, BlockPos pos) {
        int cx = center.getX(), cz = center.getZ();
        int x = pos.getX(), z = pos.getZ();
        if (z == cz - 2) return Direction.SOUTH;
        if (x == cx + 2) return Direction.WEST;
        if (z == cz + 2) return Direction.NORTH;
        if (x == cx - 2) return Direction.EAST;
        return Direction.NORTH;
    }

    private static void safeSet(ServerWorld world, BlockPos pos, BlockState state) {
        world.setBlockState(pos, state, Block.NOTIFY_ALL | Block.REDRAW_ON_MAIN_THREAD);
    }

    private static Vec3d centerTop(BlockPos pos) {
        return new Vec3d(pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5);
    }

    /** 3×3 en crescendo: esquinas → aristas → centro */
    private static List<BlockPos> inner3x3Crescendo(BlockPos center) {
        int y = center.getY(), cx = center.getX(), cz = center.getZ();
        List<BlockPos> list = new ArrayList<>(9);
        list.add(new BlockPos(cx - 1, y, cz - 1));
        list.add(new BlockPos(cx + 1, y, cz - 1));
        list.add(new BlockPos(cx + 1, y, cz + 1));
        list.add(new BlockPos(cx - 1, y, cz + 1));
        list.add(new BlockPos(cx, y, cz - 1));
        list.add(new BlockPos(cx + 1, y, cz));
        list.add(new BlockPos(cx, y, cz + 1));
        list.add(new BlockPos(cx - 1, y, cz));
        list.add(new BlockPos(cx, y, cz));
        return list;
    }

    /** 3×3 simple (sin orden) */
    private static List<BlockPos> inner3x3(BlockPos center) {
        List<BlockPos> inner = new ArrayList<>(9);
        int y = center.getY(), cx = center.getX(), cz = center.getZ();
        for (int dz = -1; dz <= 1; dz++)
            for (int dx = -1; dx <= 1; dx++)
                inner.add(new BlockPos(cx + dx, y, cz + dz));
        return inner;
    }

    /** Borde 5×5 completo (para limpieza/colocación) */
    private static List<BlockPos> ring5x5(BlockPos center) {
        List<BlockPos> ring = new ArrayList<>(16);
        int y = center.getY(), cx = center.getX(), cz = center.getZ();
        int minX = cx - 2, maxX = cx + 2, minZ = cz - 2, maxZ = cz + 2;
        for (int x = minX; x <= maxX; x++) { ring.add(new BlockPos(x, y, minZ)); }
        for (int z = minZ + 1; z <= maxZ - 1; z++) { ring.add(new BlockPos(maxX, y, z)); }
        for (int x = maxX; x >= minX; x--) { ring.add(new BlockPos(x, y, maxZ)); }
        for (int z = maxZ - 1; z >= minZ + 1; z--) { ring.add(new BlockPos(minX, y, z)); }
        return ring;
    }

    /** 12 frames mirando hacia adentro (sin esquinas) */
    private static Ring computeRing(BlockPos center) {
        List<FrameSpot> frames = new ArrayList<>(12);
        int y = center.getY();
        int cx = center.getX();
        int cz = center.getZ();

        int minX = cx - 2, maxX = cx + 2;
        int minZ = cz - 2, maxZ = cz + 2;

        for (int x = minX + 1; x <= maxX - 1; x++) frames.add(new FrameSpot(new BlockPos(x, y, minZ), Direction.SOUTH));
        for (int z = minZ + 1; z <= maxZ - 1; z++) frames.add(new FrameSpot(new BlockPos(maxX, y, z), Direction.WEST));
        for (int x = maxX - 1; x >= minX + 1; x--) frames.add(new FrameSpot(new BlockPos(x, y, maxZ), Direction.NORTH));
        for (int z = maxZ - 1; z >= minZ + 1; z--) frames.add(new FrameSpot(new BlockPos(minX, y, z), Direction.EAST));

        return new Ring(frames);
    }

    /** Reordenado en pares opuestos (12 → 6 parejas) */
    private static List<FrameSpot> symmetricOrder(List<FrameSpot> inClockwise) {
        int n = inClockwise.size(); // 12
        List<FrameSpot> out = new ArrayList<>(n);
        int half = n / 2;           // 6
        for (int i = 0; i < half; i++) {
            out.add(inClockwise.get(i));
            out.add(inClockwise.get((i + half) % n));
        }
        return out;
    }

    /** Halo de END_ROD alrededor del ring */
    private static void haloAroundRing(ServerWorld world, BlockPos center, double radius, int points, double speed) {
        Vec3d c = new Vec3d(center.getX() + 0.5, center.getY() + 1.02, center.getZ() + 0.5);
        for (int i = 0; i < points; i++) {
            double a = (Math.PI * 2 / points) * i;
            double x = c.x + Math.cos(a) * radius;
            double z = c.z + Math.sin(a) * radius;
            world.spawnParticles(ParticleTypes.END_ROD, x, c.y, z, 1, 0.02, 0.01, 0.02, speed);
        }
    }

    /** Onda circular hacia afuera */
    private static void ringPulse(ServerWorld world, BlockPos center, double radius, int samples, ParticleEffect type, double speed) {
        Vec3d c = new Vec3d(center.getX() + 0.5, center.getY() + 0.90, center.getZ() + 0.5);
        for (int i = 0; i < samples; i++) {
            double a = (Math.PI * 2 / samples) * i;
            double x = c.x + Math.cos(a) * radius;
            double z = c.z + Math.sin(a) * radius;
            world.spawnParticles(type, x, c.y, z, 4, 0.03, 0.02, 0.03, speed);
        }
    }

    private static void transformFloorForced(ServerWorld world, BlockPos center, Options opt) {
        BlockPos yFloor = center.down();
        for (int dz = -3; dz <= 3; dz++) {
            for (int dx = -3; dx <= 3; dx++) {
                BlockPos p = yFloor.add(dx, 0, dz);
                if (!world.getBlockState(p).isOf(Blocks.END_PORTAL)) {
                    world.breakBlock(p, false);
                }
                int ax = Math.abs(dx), az = Math.abs(dz);
                boolean ring = (ax == 3 || az == 3) || (ax == 2 && az == 2);
                BlockState st = ring ? Blocks.END_STONE_BRICKS.getDefaultState() : Blocks.END_STONE.getDefaultState();
                safeSet(world, p, st);
                world.spawnParticles(ParticleTypes.POOF, p.getX() + 0.5, p.getY() + 1.02, p.getZ() + 0.5, 1, 0.1, 0.02, 0.1, 0.01);
            }
        }
        world.playSound(null, yFloor, SoundEvents.BLOCK_STONE_PLACE, SoundCategory.BLOCKS, opt.sfxVolume * 0.8f, 0.6f);
        world.playSound(null, yFloor, SoundEvents.BLOCK_END_PORTAL_FRAME_FILL, SoundCategory.BLOCKS, opt.sfxVolume * 0.6f, 1.1f);
    }

    private static void spawnEndermites(ServerWorld world, BlockPos center, int count, Options opt) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < count; i++) {
            double angle = r.nextDouble(0, Math.PI * 2);
            double rad = r.nextDouble(0.3, 1.4);
            double x = center.getX() + 0.5 + Math.cos(angle) * rad;
            double z = center.getZ() + 0.5 + Math.sin(angle) * rad;
            double y = center.getY() + 0.1;

            EndermiteEntity mite = EntityType.ENDERMITE.create(world);
            if (mite == null) continue;
            mite.refreshPositionAndAngles(x, y, z, r.nextFloat() * 360f, 0f);
            mite.setPersistent();
            world.spawnEntity(mite);

            world.spawnParticles(ParticleTypes.REVERSE_PORTAL, x, y + 0.2, z, 20, 0.15, 0.10, 0.15, 0.0);
            world.spawnParticles(ParticleTypes.PORTAL, x, y + 0.2, z, 18, 0.25, 0.15, 0.25, 0.03);

            BlockPos bp = BlockPos.ofFloored(x, y, z);
            world.playSound(null, bp, SoundEvents.ENTITY_ENDER_EYE_LAUNCH, SoundCategory.HOSTILE, opt.sfxVolume * 0.6f, 1.2f);
            world.playSound(null, bp, SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.HOSTILE, opt.sfxVolume * 0.5f, 1.1f);
            world.playSound(null, bp, SoundEvents.ENTITY_ENDER_EYE_DEATH, SoundCategory.AMBIENT, opt.sfxVolume * 0.7f, 0.85f);
        }
    }

    // ================= FX extras =================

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
    }

    /** Explosión tipo rayo en el marco con ojo y knockback a jugadores cercanos */
    private static void lightningBurstAndKnockback(ServerWorld world, BlockPos framePos, Options opt, BlockPos center) {
        Vec3d c = centerTop(framePos);
        // Partículas "eléctricas" + sonic boom sutil
        world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 40, 0.25, 0.20, 0.25, 0.2);
        world.spawnParticles(ParticleTypes.SONIC_BOOM, c.x, c.y + 0.1, c.z, 1, 0.0, 0.0, 0.0, 0.0);
        world.spawnParticles(ParticleTypes.CLOUD, c.x, c.y + 0.05, c.z, 10, 0.20, 0.10, 0.20, 0.02);
        // Sonidos
        world.playSound(null, BlockPos.ofFloored(c), SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.AMBIENT, opt.sfxVolume * 0.9f, 1.35f);
        world.playSound(null, BlockPos.ofFloored(c), SoundEvents.ENTITY_LIGHTNING_BOLT_IMPACT, SoundCategory.AMBIENT, opt.sfxVolume * 0.8f, 1.0f);

        // Knockback (radio 6.0 bloques)
        double radius = 6.0;
        Vec3d eye = new Vec3d(c.x, c.y, c.z);
        for (ServerPlayerEntity p : world.getPlayers(player -> player.squaredDistanceTo(eye) <= radius * radius)) {
            // Vector desde el ojo hacia el jugador (para takeKnockback usar dx, dz desde PERSPECTIVA DEL OJO)
            double dx = p.getX() - c.x;
            double dz = p.getZ() - c.z;
            double dist = Math.sqrt(dx*dx + dz*dz);
            if (dist < 0.001) continue;
            // Fuerza decreciente con la distancia
            double strength = 1.2 * (1.0 - Math.min(1.0, dist / radius)); // 0..1.2
            if (strength <= 0.05) continue;
            p.takeKnockback(strength, -dx, -dz); // aleja desde el ojo
        }
    }

    // ================= Utilidades extra =================

    private static boolean isAreaLoaded(ServerWorld world, BlockPos center) {
        return world.isChunkLoaded(center.getX() >> 4, center.getZ() >> 4);
    }

    private static List<ServerPlayerEntity> nearbyPlayers(ServerWorld world, BlockPos center, double radius) {
        Vec3d c = new Vec3d(center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5);
        return world.getPlayers(p -> p.squaredDistanceTo(c) <= radius * radius);
    }

    private static double scaleByPlayers(ServerWorld world, BlockPos center, Options opt) {
        int n = nearbyPlayers(world, center, opt.adaptiveRadius).size();
        // 1 jugador = 1.0, 4+ = 1.7 (clamped)
        return Math.min(1.7, 1.0 + (n - 1) * 0.25);
    }

    private static long posKey(BlockPos c) {
        return (((long)c.getX() & 0x3FFFFFF) << 38) | (((long)c.getZ() & 0x3FFFFFF) << 12) | (c.getY() & 0xFFF);
    }

    // ================= Weave del 3×3 =================

    private static List<BlockPos> portalWeaveOrder(BlockPos center, Options.Pattern pattern) {
        return switch (pattern) {
            case SPIRAL -> spiral3x3(center);
            case ARCS   -> arcs3x3(center);
            case RADIAL -> radial3x3(center);
        };
    }

    private static List<BlockPos> spiral3x3(BlockPos c) {
        int x=c.getX(), y=c.getY(), z=c.getZ();
        return List.of(
                new BlockPos(x-1,y,z-1), new BlockPos(x,y,z-1), new BlockPos(x+1,y,z-1),
                new BlockPos(x+1,y,z),   new BlockPos(x+1,y,z+1), new BlockPos(x,y,z+1),
                new BlockPos(x-1,y,z+1), new BlockPos(x-1,y,z),   new BlockPos(x,y,z)
        );
    }
    private static List<BlockPos> arcs3x3(BlockPos c) {
        int x=c.getX(), y=c.getY(), z=c.getZ();
        return List.of(
                new BlockPos(x-1,y,z-1), new BlockPos(x+1,y,z-1),
                new BlockPos(x-1,y,z+1), new BlockPos(x+1,y,z+1),
                new BlockPos(x,y,z-1),   new BlockPos(x+1,y,z),
                new BlockPos(x,y,z+1),   new BlockPos(x-1,y,z),
                new BlockPos(x,y,z)
        );
    }
    private static List<BlockPos> radial3x3(BlockPos c) {
        int x=c.getX(), y=c.getY(), z=c.getZ();
        return List.of(
                new BlockPos(x,y,z-1), new BlockPos(x+1,y,z), new BlockPos(x,y,z+1), new BlockPos(x-1,y,z),
                new BlockPos(x-1,y,z-1), new BlockPos(x+1,y,z-1), new BlockPos(x+1,y,z+1), new BlockPos(x-1,y,z+1),
                new BlockPos(x,y,z)
        );
    }

    // ================= Onda de expansión decorativa =================

    private static final BlockState[] PALETTE_CORE = new BlockState[]{
            Blocks.END_STONE.getDefaultState(),
            Blocks.END_STONE_BRICKS.getDefaultState()
    };
    private static final BlockState[] PALETTE_WALLS = new BlockState[]{
            Blocks.END_STONE_BRICK_WALL.getDefaultState()
    };
    private static final BlockState[] PALETTE_SLABS = new BlockState[]{
            Blocks.END_STONE_BRICK_SLAB.getDefaultState(), Blocks.END_STONE_BRICK_SLAB.getDefaultState()
    };

    private static void expandEndWaveDecor(ServerWorld world, BlockPos center, Options opt) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        int R = Math.max(2, opt.waveRadius);
        BlockPos base = center.down();

        for (int radius = 2; radius <= R; radius++) {
            final int ringDelay = (radius - 2) * 2;
            final int samples = (int) Math.ceil(2 * Math.PI * radius * 2);
            final List<BlockPos> ring = new ArrayList<>(samples);

            for (int i = 0; i < samples; i++) {
                double t = (i / (double) samples) * Math.PI * 2;
                double wobble = (r.nextDouble() - 0.5) * opt.waveNoise;
                int dx = (int) Math.round((radius + wobble) * Math.cos(t));
                int dz = (int) Math.round((radius + wobble) * Math.sin(t));
                BlockPos p = base.add(dx, 0, dz);
                ring.add(p);
            }

            // 🔽 agrega esta línea antes de la lambda
            final int rCopy = radius;

            ServerScheduler.runLater(world.getServer(), () -> {
                for (BlockPos p : ring) {
                    if (r.nextDouble() > opt.paletteDensity) continue;
                    if (world.getBlockState(p).isOf(Blocks.END_PORTAL)) continue;

                    double roll = r.nextDouble();
                    if (opt.placeEndRods && roll > 0.90) {
                        placeEndRodRadial(world, p, center);
                    } else if (opt.placeWallsSlabs && roll > 0.70) {
                        BlockState st = r.nextBoolean() ? randomOf(PALETTE_WALLS, r) : randomOf(PALETTE_SLABS, r);
                        safeSet(world, p, st);
                    } else {
                        BlockState st = randomOf(PALETTE_CORE, r);
                        safeSet(world, p, st);
                    }
                    world.spawnParticles(ParticleTypes.POOF, p.getX() + 0.5, p.getY() + 1.02, p.getZ() + 0.5, 1, 0.05, 0.02, 0.05, 0.01);
                }

                // usa rCopy en lugar de radius dentro de la lambda 👇
                haloAroundRing(world, center, rCopy + 0.5, Math.max(12, rCopy * 8), 0.002);
                world.playSound(null, center, SoundEvents.BLOCK_STONE_PLACE, SoundCategory.BLOCKS, 0.25f, 0.6f + rCopy * 0.02f);
            }, ringDelay);
        }

    }

    private static BlockState randomOf(BlockState[] arr, ThreadLocalRandom r) { return arr[r.nextInt(arr.length)]; }

    private static void placeEndRodRadial(ServerWorld world, BlockPos p, BlockPos center) {
        Direction dir = radialHorizontalFacing(center, p);
        BlockState st = Blocks.END_ROD.getDefaultState().with(Properties.FACING, dir);
        safeSet(world, p, st);
    }

    private static Direction radialHorizontalFacing(BlockPos origin, BlockPos target) {
        int dx = target.getX() - origin.getX();
        int dz = target.getZ() - origin.getZ();
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx >= 0 ? Direction.EAST : Direction.WEST;
        } else {
            return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
        }
    }

    // ================= Records =================

    private record Ring(List<FrameSpot> frames) {}
    private record FrameSpot(BlockPos pos, Direction facing) {}

    // ================= Options =================

    public static final class Options {
        // timings
        public final int stepDelayTicks;
        public final int extraDelayAfterFrames;
        public final int eyeStepTicks;
        public final int extraDelayBeforePortal;
        public final int portalStepTicks;

        // fx
        public final double fxScale;     // multiplicador global de partículas
        public final int haloPoints;     // puntos base del halo
        public final float sfxVolume;    // volumen global 0..1

        // behavior
        public final boolean transformFloor;
        public final boolean spawnEndermites;
        public final int endermitesMin;
        public final int endermitesMax;
        public final boolean playAmbience;
        public final boolean sendTitle;
        public final boolean ignoreCooldown;

        // adaptive
        public final double adaptiveRadius;

        // --- NUEVOS ---
        public final boolean eyeRayFromPlayer;   // el rayo parte del player si está cerca
        public final int eyeRayLeadTicks;        // ticks entre el rayo y el fill real
        public final int eyeRaySamples;          // densidad de partículas del rayo
        public final ParticleEffect eyeRayParticle;

        public final int portalGroupSize;        // tamaño de lote para el 3×3
        public final Pattern portalPattern;      // patrón del 3×3

        public final int waveRadius;             // radio de la onda de expansión
        public final double waveNoise;           // deformación 0..1
        public final boolean placeWallsSlabs;    // usar walls/slabs
        public final boolean placeEndRods;       // colocar end_rods radiales
        public final double paletteDensity;      // densidad de colocación 0..1

        public enum Pattern { SPIRAL, ARCS, RADIAL }

        public static final Options DEFAULT = new Options(
                6, 16, 5, 20, 2,
                1.0, 10, 1.0f,
                true, true, 4, 7, true, true, false,
                16.0,
                true, 4, 22, ParticleTypes.ELECTRIC_SPARK,
                2, Pattern.SPIRAL,
                6, 0.35, true, true, 0.9
        );

        public Options(
                int stepDelayTicks,
                int extraDelayAfterFrames,
                int eyeStepTicks,
                int extraDelayBeforePortal,
                int portalStepTicks,
                double fxScale,
                int haloPoints,
                float sfxVolume,
                boolean transformFloor,
                boolean spawnEndermites,
                int endermitesMin,
                int endermitesMax,
                boolean playAmbience,
                boolean sendTitle,
                boolean ignoreCooldown,
                double adaptiveRadius,
                boolean eyeRayFromPlayer,
                int eyeRayLeadTicks,
                int eyeRaySamples,
                ParticleEffect eyeRayParticle,
                int portalGroupSize,
                Pattern portalPattern,
                int waveRadius,
                double waveNoise,
                boolean placeWallsSlabs,
                boolean placeEndRods,
                double paletteDensity
        ) {
            this.stepDelayTicks = stepDelayTicks;
            this.extraDelayAfterFrames = extraDelayAfterFrames;
            this.eyeStepTicks = eyeStepTicks;
            this.extraDelayBeforePortal = extraDelayBeforePortal;
            this.portalStepTicks = portalStepTicks;
            this.fxScale = fxScale;
            this.haloPoints = haloPoints;
            this.sfxVolume = sfxVolume;
            this.transformFloor = transformFloor;
            this.spawnEndermites = spawnEndermites;
            this.endermitesMin = endermitesMin;
            this.endermitesMax = endermitesMax;
            this.playAmbience = playAmbience;
            this.sendTitle = sendTitle;
            this.ignoreCooldown = ignoreCooldown;
            this.adaptiveRadius = adaptiveRadius;

            this.eyeRayFromPlayer = eyeRayFromPlayer;
            this.eyeRayLeadTicks = eyeRayLeadTicks;
            this.eyeRaySamples = eyeRaySamples;
            this.eyeRayParticle = eyeRayParticle;

            this.portalGroupSize = portalGroupSize;
            this.portalPattern = portalPattern;

            this.waveRadius = waveRadius;
            this.waveNoise = waveNoise;
            this.placeWallsSlabs = placeWallsSlabs;
            this.placeEndRods = placeEndRods;
            this.paletteDensity = paletteDensity;
        }

        public static Builder builder() { return new Builder(DEFAULT); }

        public static final class Builder {
            private int stepDelayTicks, extraDelayAfterFrames, eyeStepTicks, extraDelayBeforePortal, portalStepTicks;
            private double fxScale; private int haloPoints; private float sfxVolume;
            private boolean transformFloor, spawnEndermites, playAmbience, sendTitle, ignoreCooldown;
            private int endermitesMin, endermitesMax; private double adaptiveRadius;

            private boolean eyeRayFromPlayer; private int eyeRayLeadTicks, eyeRaySamples; private ParticleEffect eyeRayParticle;
            private int portalGroupSize; private Pattern portalPattern;
            private int waveRadius; private double waveNoise; private boolean placeWallsSlabs, placeEndRods; private double paletteDensity;

            public Builder(Options base) {
                this.stepDelayTicks = base.stepDelayTicks;
                this.extraDelayAfterFrames = base.extraDelayAfterFrames;
                this.eyeStepTicks = base.eyeStepTicks;
                this.extraDelayBeforePortal = base.extraDelayBeforePortal;
                this.portalStepTicks = base.portalStepTicks;
                this.fxScale = base.fxScale; this.haloPoints = base.haloPoints; this.sfxVolume = base.sfxVolume;
                this.transformFloor = base.transformFloor; this.spawnEndermites = base.spawnEndermites;
                this.endermitesMin = base.endermitesMin; this.endermitesMax = base.endermitesMax;
                this.playAmbience = base.playAmbience; this.sendTitle = base.sendTitle;
                this.ignoreCooldown = base.ignoreCooldown; this.adaptiveRadius = base.adaptiveRadius;

                this.eyeRayFromPlayer = base.eyeRayFromPlayer; this.eyeRayLeadTicks = base.eyeRayLeadTicks;
                this.eyeRaySamples = base.eyeRaySamples; this.eyeRayParticle = base.eyeRayParticle;
                this.portalGroupSize = base.portalGroupSize; this.portalPattern = base.portalPattern;
                this.waveRadius = base.waveRadius; this.waveNoise = base.waveNoise;
                this.placeWallsSlabs = base.placeWallsSlabs; this.placeEndRods = base.placeEndRods; this.paletteDensity = base.paletteDensity;
            }
            public Builder fxScale(double v){ this.fxScale = v; return this; }
            public Builder sfxVolume(float v){ this.sfxVolume = v; return this; }
            public Builder transformFloor(boolean v){ this.transformFloor = v; return this; }
            public Builder spawnEndermites(boolean v){ this.spawnEndermites = v; return this; }
            public Builder ignoreCooldown(boolean v){ this.ignoreCooldown = v; return this; }
            public Builder delays(int stepDelay, int eyeStep, int portalStep){ this.stepDelayTicks=stepDelay; this.eyeStepTicks=eyeStep; this.portalStepTicks=portalStep; return this; }
            public Builder extra(int afterFrames, int beforePortal){ this.extraDelayAfterFrames=afterFrames; this.extraDelayBeforePortal=beforePortal; return this; }
            public Builder haloPoints(int v){ this.haloPoints = v; return this; }
            public Builder endermites(int min, int max){ this.endermitesMin=min; this.endermitesMax=max; return this; }
            public Builder adaptiveRadius(double r){ this.adaptiveRadius=r; return this; }

            public Builder eyeRay(boolean fromPlayer, int leadTicks, int samples, ParticleEffect particle){ this.eyeRayFromPlayer=fromPlayer; this.eyeRayLeadTicks=leadTicks; this.eyeRaySamples=samples; this.eyeRayParticle=particle; return this; }
            public Builder portalWeave(int groupSize, Pattern pattern){ this.portalGroupSize=groupSize; this.portalPattern=pattern; return this; }
            public Builder wave(int radius, double noise, boolean wallsSlabs, boolean endRods, double density){ this.waveRadius=radius; this.waveNoise=noise; this.placeWallsSlabs=wallsSlabs; this.placeEndRods=endRods; this.paletteDensity=density; return this; }

            public Options build(){ return new Options(
                    stepDelayTicks, extraDelayAfterFrames, eyeStepTicks, extraDelayBeforePortal, portalStepTicks,
                    fxScale, haloPoints, sfxVolume,
                    transformFloor, spawnEndermites, endermitesMin, endermitesMax, playAmbience, sendTitle, ignoreCooldown,
                    adaptiveRadius,
                    eyeRayFromPlayer, eyeRayLeadTicks, eyeRaySamples, eyeRayParticle,
                    portalGroupSize, portalPattern,
                    waveRadius, waveNoise, placeWallsSlabs, placeEndRods, paletteDensity
            ); }
        }
    }
}
