package event.core.srmast3r.game;

import event.core.srmast3r.network.payload.GameStatePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

public final class GameStateBroadcaster {
    private GameStateBroadcaster() {}

    public static void broadcast(MinecraftServer server, boolean active) {
        var payload = new GameStatePayload(active);
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            ServerPlayNetworking.send(p, payload);
        }
    }
}
