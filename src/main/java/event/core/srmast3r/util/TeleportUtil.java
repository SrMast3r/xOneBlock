package event.core.srmast3r.util;

import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

public final class TeleportUtil {

    private TeleportUtil() {}

    public static void teleport(ServerPlayerEntity player,
                                ServerWorld world,
                                double x, double y, double z,
                                float yaw, float pitch) {
        if (player == null || world == null) return;
        if (!player.isAlive() || player.isDisconnected() || player.isRemoved()) return;

        player.teleport(world, x, y, z, yaw, pitch);
    }
}
