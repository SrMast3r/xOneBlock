package event.core.srmast3r.server.game;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.registry.RegistryKey;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/**
 * OneBlockParticles - versión "minimal & pretty" para TODAS las dimensiones
 *
 * Capas (muy austeras):
 *  - Anillo suave (HAPPY_VILLAGER) con 12 puntos
 *  - 4–6 twinkles END_ROD ascendentes cortos
 *  - Pulso radial eléctrico MUY ocasional (cada ~3s, 6 rayos)
 *  - 2–3 wisps PORTAL con leve subida
 *  - Nube central DRAGON_BREATH rara (cada ~6s, 3 puffs)
 *
 * Rendimiento:
 *  - Broadcast (spawnParticles global): no duplica por jugador
 *  - Early-bail si no hay jugadores cerca
 *  - Intervalo más largo
 *  - Muy pocos puntos por capa
 */
public final class OneBlockParticles {

    // ======= Tuning general =======
    private static final int    INTERVAL_TICKS  = 10;       // ~0.5s
    private static final double VIEW_RADIUS     = 48.0;     // jugadores cerca para renderizar
    private static final double BASE_Y_OFFSET   = 1.10;     // altura base sobre el bloque
    private static final boolean ONLY_OVERWORLD = false;    // CAMBIADO: ahora en todas las dimensiones

    // ======= Anillo =======
    private static final int    RING_POINTS   = 12;         // pocos puntos
    private static final double RING_RADIUS   = 0.85;
    private static final double RING_SPEED_DEG= 9.0;        // giro suave
    private static final double RING_JITTER   = 0.012;      // apenas imperfección
    private static final double RING_Y        = 0.02;       // leve offset vertical

    // ======= Twinkles (END_ROD) =======
    private static final int    TWINKLE_MIN   = 4;
    private static final int    TWINKLE_MAX   = 6;
    private static final double TWINKLE_R     = 0.32;
    private static final double TWINKLE_H_MIN = 0.10;
    private static final double TWINKLE_H_MAX = 0.70;
    private static final double TWINKLE_VY    = 0.005;      // subida sutil

    // ======= Pulso radial =======
    private static final int    PULSE_PERIOD  = 60;         // ~3s
    private static final int    PULSE_RAYS    = 6;
    private static final double PULSE_R       = 1.05;

    // ======= Wisps / Breath =======
    private static final int    WISP_COUNT    = 3;          // 2–3 en promedio
    private static final double WISP_R_MIN    = 0.20;
    private static final double WISP_R_MAX    = 0.65;
    private static final double WISP_VY_MIN   = 0.010;
    private static final double WISP_VY_MAX   = 0.018;

    private static final int    BREATH_PERIOD = 120;        // ~6s
    private static final int    BREATH_COUNT  = 3;

    // ======= Estado =======
    // NUEVO: Mapa de posiciones por dimensión
    private static final java.util.Map<RegistryKey<World>, BlockPos> DIMENSION_POSITIONS = new java.util.HashMap<>();
    private static MinecraftServer serverRef;
    private static boolean enabled   = false;
    private static int tickCounter   = 0;
    private static double ringPhase  = 0.0; // radianes

    // Tabla sin/cos
    private static final double[] COS = new double[RING_POINTS];
    private static final double[] SIN = new double[RING_POINTS];
    static {
        double step = (Math.PI * 2.0) / RING_POINTS;
        for (int i = 0; i < RING_POINTS; i++) {
            COS[i] = Math.cos(i * step);
            SIN[i] = Math.sin(i * step);
        }

        // NUEVO: Posiciones por defecto para cada dimensión
        DIMENSION_POSITIONS.put(World.OVERWORLD, new BlockPos(0, 64, 0));
        DIMENSION_POSITIONS.put(World.NETHER, new BlockPos(0, 64, 0));
        DIMENSION_POSITIONS.put(World.END, new BlockPos(0, 64, 0));
    }

    private OneBlockParticles() {}

    // ========== Lifecycle ==========
    public static void bootstrap(MinecraftServer server) {
        if (enabled) return;
        enabled = true;
        serverRef = server;

        ServerTickEvents.END_SERVER_TICK.register(srv -> {
            if (!enabled || serverRef == null) return;
            tickCounter++;
            if (tickCounter % INTERVAL_TICKS != 0) return;

            // NUEVO: Iterar sobre todas las dimensiones
            for (ServerWorld world : serverRef.getWorlds()) {
                if (world == null) continue;

                // Obtener la posición del OneBlock para esta dimensión
                RegistryKey<World> dimensionKey = world.getRegistryKey();
                BlockPos targetPos = DIMENSION_POSITIONS.get(dimensionKey);
                if (targetPos == null) continue;

                if (!world.isChunkLoaded(targetPos)) continue;

                // Early bail si no hay jugadores cerca
                if (!anyViewerNear(world, targetPos, VIEW_RADIUS)) continue;

                ringPhase += Math.toRadians(RING_SPEED_DEG);

                final double cx = targetPos.getX() + 0.5;
                final double cy = targetPos.getY() + BASE_Y_OFFSET;
                final double cz = targetPos.getZ() + 0.5;

                // 1) Anillo
                drawRing(world, ParticleTypes.HAPPY_VILLAGER, cx, cy + RING_Y, cz, RING_RADIUS, ringPhase);

                // 2) Twinkles verticales cortos
                drawTwinkles(world, ParticleTypes.END_ROD, cx, cy, cz);

                // 3) Pulso ocasional
                if ((tickCounter % PULSE_PERIOD) == 0) {
                    pulseRadial(world, ParticleTypes.ELECTRIC_SPARK, cx, cy + 0.06, cz);
                }

                // 4) Wisps PORTAL
                drawWisps(world, ParticleTypes.PORTAL, cx, cy, cz);

                // 5) Nube central rara
                if ((tickCounter % BREATH_PERIOD) == 0) {
                    world.spawnParticles(ParticleTypes.DRAGON_BREATH, cx, cy + 0.10, cz, BREATH_COUNT, 0.06, 0.03, 0.06, 0.0);
                }
            }
        });
    }

    public static void disable() {
        enabled = false;
        serverRef = null;
        tickCounter = 0;
        ringPhase = 0.0;
    }

    // NUEVO: Método para establecer posición en una dimensión específica
    public static void setTargetPos(RegistryKey<World> dimension, BlockPos pos) {
        DIMENSION_POSITIONS.put(dimension, pos);
    }

    // NUEVO: Método para establecer posición en todas las dimensiones
    public static void setTargetPosAllDimensions(BlockPos pos) {
        for (RegistryKey<World> dimension : DIMENSION_POSITIONS.keySet()) {
            DIMENSION_POSITIONS.put(dimension, pos);
        }
    }

    // NUEVO: Método para obtener posición de una dimensión
    public static BlockPos getTargetPos(RegistryKey<World> dimension) {
        return DIMENSION_POSITIONS.get(dimension);
    }

    public static void setEnabled(boolean value) {
        if (value && !enabled && serverRef != null) enabled = true;
        else if (!value) disable();
    }

    // ========== Helpers ==========
    private static boolean anyViewerNear(ServerWorld world, BlockPos pos, double radius) {
        for (ServerPlayerEntity p : world.getPlayers()) {
            if (p.getBlockPos().isWithinDistance(pos, radius)) return true;
        }
        return false;
    }

    private static void drawRing(ServerWorld world, ParticleEffect type,
                                 double cx, double cy, double cz,
                                 double radius, double phase) {
        final double cosP = Math.cos(phase);
        final double sinP = Math.sin(phase);

        for (int i = 0; i < RING_POINTS; i++) {
            // rotamos la base precomputada por la fase actual
            double rx = (COS[i] * cosP - SIN[i] * sinP) * radius;
            double rz = (SIN[i] * cosP + COS[i] * sinP) * radius;

            double x = cx + rx + (Math.random() - 0.5) * RING_JITTER;
            double z = cz + rz + (Math.random() - 0.5) * RING_JITTER;

            world.spawnParticles(type, x, cy, z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    private static void drawTwinkles(ServerWorld world, ParticleEffect type,
                                     double cx, double cy, double cz) {
        int n = TWINKLE_MIN + world.random.nextInt(TWINKLE_MAX - TWINKLE_MIN + 1);
        for (int i = 0; i < n; i++) {
            double a = world.random.nextDouble() * Math.PI * 2.0;
            double r = TWINKLE_R * (0.85 + world.random.nextDouble() * 0.3); // ±15%
            double h = TWINKLE_H_MIN + world.random.nextDouble() * (TWINKLE_H_MAX - TWINKLE_H_MIN);

            double x = cx + Math.cos(a) * r;
            double z = cz + Math.sin(a) * r;
            double y = cy + h;

            world.spawnParticles(type, x, y, z, 1, 0.0, TWINKLE_VY, 0.0, 0.0);
        }
    }

    private static void pulseRadial(ServerWorld world, ParticleEffect type,
                                    double cx, double cy, double cz) {
        double step = (Math.PI * 2.0) / PULSE_RAYS;
        for (int i = 0; i < PULSE_RAYS; i++) {
            double a = i * step + world.random.nextDouble() * 0.10;
            double x = cx + Math.cos(a) * PULSE_R;
            double z = cz + Math.sin(a) * PULSE_R;
            world.spawnParticles(type, x, cy, z, 1, 0.01, 0.01, 0.01, 0.0);
        }
    }

    private static void drawWisps(ServerWorld world, ParticleEffect type,
                                  double cx, double cy, double cz) {
        int count = Math.max(2, WISP_COUNT + (world.random.nextBoolean() ? 0 : -1)); // 2–3
        for (int i = 0; i < count; i++) {
            double a = world.random.nextDouble() * Math.PI * 2.0;
            double r = WISP_R_MIN + world.random.nextDouble() * (WISP_R_MAX - WISP_R_MIN);
            double vy = WISP_VY_MIN + world.random.nextDouble() * (WISP_VY_MAX - WISP_VY_MIN);

            double x = cx + Math.cos(a) * r;
            double z = cz + Math.sin(a) * r;
            double y = cy + 0.02 + world.random.nextDouble() * 0.15;

            world.spawnParticles(type, x, y, z, 1, 0.0, vy, 0.0, 0.0);
        }
    }
}