package event.core.srmast3r.network.payload;

import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.network.packet.s2c.common.CustomPayloadS2CPacket;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;

public record TimerSyncPayload(String timerId, String text) implements CustomPayload {
    public static final Id<TimerSyncPayload> ID =
            new Id<>(Identifier.of("xoneblock", "timer_sync"));
    public static final PacketCodec<RegistryByteBuf, TimerSyncPayload> CODEC =
            PacketCodec.tuple(
                    PacketCodecs.STRING, TimerSyncPayload::timerId,
                    PacketCodecs.STRING, TimerSyncPayload::text,
                    TimerSyncPayload::new
            );

    @Override
    public Id<? extends CustomPayload> getId() { return ID; }

    public static void send(ServerPlayerEntity player, String timerId, String text) {
        player.networkHandler.sendPacket(new CustomPayloadS2CPacket(new TimerSyncPayload(timerId, text)));
    }
}
