package event.core.srmast3r.network.payload;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record TeleportFXPayload(long durationMs) implements CustomPayload {
    public static final CustomPayload.Id<TeleportFXPayload> ID =
            new CustomPayload.Id<>(Identifier.of("xoneblock","teleport_fx"));

    public static final PacketCodec<RegistryByteBuf, TeleportFXPayload> CODEC =
            PacketCodec.tuple(PacketCodecs.VAR_LONG, TeleportFXPayload::durationMs, TeleportFXPayload::new);

    @Override public Id<? extends CustomPayload> getId() { return ID; }
}
