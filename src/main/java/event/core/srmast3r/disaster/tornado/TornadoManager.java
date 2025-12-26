package event.core.srmast3r.disaster.tornado;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class TornadoManager {
    private static final Map<ServerWorld, List<TornadoDisaster>> ACTIVE_TORNADOES = new ConcurrentHashMap<>();

    public static void addTornado(ServerWorld world, TornadoDisaster tornado) {
        ACTIVE_TORNADOES.computeIfAbsent(world, k -> new ArrayList<>()).add(tornado);
    }

    public static void tickServer(ServerWorld world) {
        List<TornadoDisaster> tornadoes = ACTIVE_TORNADOES.get(world);
        if (tornadoes != null) {
            tornadoes.removeIf(tornado -> {
                boolean shouldRemove = tornado.tick(world);
                return shouldRemove || tornado.shouldRemove();
            });

            if (tornadoes.isEmpty()) {
                ACTIVE_TORNADOES.remove(world);
            }
        }
    }

    public static void tickClient(World world) {
        List<TornadoDisaster> tornadoes = ACTIVE_TORNADOES.get(world);
        if (tornadoes != null) {
            for (TornadoDisaster tornado : tornadoes) {
                tornado.spawnClientParticles(world);
            }
        }
    }

    public static boolean spawnTornado(ServerWorld world, double x, double y, double z) {
        try {
            TornadoDisaster tornado = new TornadoDisaster(x, y, z);
            addTornado(world, tornado);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean spawnTornado(ServerWorld world, net.minecraft.util.math.BlockPos pos) {
        return spawnTornado(world, pos.getX(), pos.getY(), pos.getZ());
    }

    public static List<TornadoDisaster> getTornadoes(ServerWorld world) {
        return ACTIVE_TORNADOES.getOrDefault(world, Collections.emptyList());
    }

    public static int getTornadoCount(ServerWorld world) {
        return getTornadoes(world).size();
    }

    public static void clearAllTornadoes(ServerWorld world) {
        ACTIVE_TORNADOES.remove(world);
    }
}