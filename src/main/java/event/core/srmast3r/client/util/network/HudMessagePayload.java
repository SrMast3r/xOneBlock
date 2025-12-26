package event.core.srmast3r.client.util.network;

import event.core.srmast3r.client.util.HudOverlayUtil;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record HudMessagePayload(
        String id,
        String message,
        int durationTicks,
        int positionOrdinal,
        int customX,
        int customY,
        boolean isCustom,
        boolean remove,
        Boolean showBackground,
        Float scale,
        Boolean animation
) implements CustomPayload {

    public static final Id<HudMessagePayload> ID = new Id<>(Identifier.of("xoneblock", "hud_message"));

    public static final PacketCodec<PacketByteBuf, HudMessagePayload> CODEC = PacketCodec.of(
            (payload, buf) -> {
                buf.writeNullable(payload.id, PacketByteBuf::writeString);
                buf.writeString(payload.message);
                buf.writeInt(payload.durationTicks);
                buf.writeInt(payload.positionOrdinal);
                buf.writeInt(payload.customX);
                buf.writeInt(payload.customY);
                buf.writeBoolean(payload.isCustom);
                buf.writeBoolean(payload.remove);
                buf.writeBoolean(payload.showBackground != null ? payload.showBackground : true);
                buf.writeFloat(payload.scale != null ? payload.scale : 1.0f);
                buf.writeBoolean(payload.animation != null ? payload.animation : false);
            },
            buf -> new HudMessagePayload(
                    buf.readNullable(PacketByteBuf::readString),
                    buf.readString(),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    buf.readBoolean(),
                    buf.readFloat(),
                    buf.readBoolean()
            )
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }

    public static HudMessagePayload createWithId(String id, String message, int durationTicks, HudOverlayUtil.Position pos) {
        return new HudMessagePayload(id, message, durationTicks, pos.ordinal(), 0, 0, false, false, null, null, null);
    }

    public static HudMessagePayload createWithId(String id, String message, int durationTicks, HudOverlayUtil.Position pos, boolean showBackground, float scale, boolean animation) {
        return new HudMessagePayload(id, message, durationTicks, pos.ordinal(), 0, 0, false, false, showBackground, scale, animation);
    }

    public static HudMessagePayload createCustomWithId(String id, String message, int durationTicks, int x, int y) {
        // FIX: usar CUSTOM en lugar de TOP_LEFT
        return new HudMessagePayload(id, message, durationTicks, HudOverlayUtil.Position.CUSTOM.ordinal(), x, y, true, false, null, null, null);
    }

    public static HudMessagePayload removeById(String id) {
        return new HudMessagePayload(id, "", 0, 0, 0, 0, false, true, null, null, null);
    }
}
