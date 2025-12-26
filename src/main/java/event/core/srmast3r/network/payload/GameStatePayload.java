package event.core.srmast3r.network.payload;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/** Estado simple del juego: activo o no. */
public record GameStatePayload(boolean active) implements CustomPayload {

    public static final Identifier ID = Identifier.of("xoneblock", "game_state");
    public static final CustomPayload.Id<GameStatePayload> PACKET_ID = new CustomPayload.Id<>(ID);

    public static final PacketCodec<RegistryByteBuf, GameStatePayload> CODEC = new PacketCodec<>() {
        @Override
        public GameStatePayload decode(RegistryByteBuf buf) {
            boolean active = buf.readBoolean();
            return new GameStatePayload(active);
        }

        @Override
        public void encode(RegistryByteBuf buf, GameStatePayload value) {
            buf.writeBoolean(value.active());
        }
    };

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return PACKET_ID;
    }
}
