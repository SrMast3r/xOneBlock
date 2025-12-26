package event.core.srmast3r.server.game.event;

import event.core.srmast3r.game.Timer.TimerManager;
import event.core.srmast3r.network.payload.EventStatePayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

public final class EventStateBroadcaster {
    private EventStateBroadcaster() {}

    public static void broadcastActiveState(MinecraftServer server, OneBlockEventManager mgr) {
        var payload = buildStatePayload(server, mgr);
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) {
            ServerPlayNetworking.send(p, payload);
        }
    }

    public static void broadcastActiveStateTo(MinecraftServer server, Iterable<ServerPlayerEntity> players, OneBlockEventManager mgr) {
        var payload = buildStatePayload(server, mgr);
        for (ServerPlayerEntity p : players) {
            ServerPlayNetworking.send(p, payload);
        }
    }

    private static EventStatePayload buildStatePayload(MinecraftServer server, OneBlockEventManager mgr) {
        long nowMs = System.currentTimeMillis();
        List<EventStatePayload.EventInfo> infos = new ArrayList<>();

        for (var ev : mgr.activeEvents()) {
            String timerId = "event:" + ev.id();

            long totalMs = safeMillis(ev.duration());
            long remainingMs = TimerManager.getInstance().get(timerId)
                    .map(t -> Math.max(0, t.remaining().toMillis()))
                    .orElse(0L);

            long startedAtMs = Math.max(0, nowMs - Math.max(0, totalMs - remainingMs));

            // Colores/íconos por ID sin helpers extras
            String colorHex = "#FFB900";
            String iconId   = "minecraft:clock";

            String id = ev.id();
            if (id.startsWith("haste_x")) {
                colorHex = "#FCD05C";
                iconId = "minecraft:golden_pickaxe";
            } else if ("luck_x2".equals(id)) {
                colorHex = "#4498DB";
                iconId = "minecraft:emerald";
            } else if ("luck_x3".equals(id)) {
                colorHex = "#00FF26";
                iconId = "minecraft:emerald";
            }

            infos.add(new EventStatePayload.EventInfo(
                    ev.id(),
                    ev.displayName().getString(),
                    true,
                    totalMs,
                    remainingMs,
                    startedAtMs,
                    colorHex,
                    iconId
            ));
        }

        return new EventStatePayload(nowMs, infos);
    }

    private static long safeMillis(Duration d) {
        return d == null ? 0L : Math.max(0, d.toMillis());
    }
}
