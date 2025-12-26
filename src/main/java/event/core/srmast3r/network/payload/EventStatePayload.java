package event.core.srmast3r.network.payload;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

public record EventStatePayload(
        long serverTimeMs,
        List<EventInfo> events
) implements CustomPayload {

    public static final Identifier ID = Identifier.of("xoneblock", "event_state");
    public static final CustomPayload.Id<EventStatePayload> PACKET_ID = new CustomPayload.Id<>(ID);

    public static final PacketCodec<RegistryByteBuf, EventStatePayload> CODEC = new PacketCodec<>() {
        @Override
        public EventStatePayload decode(RegistryByteBuf buf) {
            long serverTimeMs = buf.readVarLong();

            int size = buf.readVarInt();
            List<EventInfo> list = new ArrayList<>(Math.max(0, size));
            for (int i = 0; i < size; i++) {
                list.add(EventInfo.CODEC.decode(buf));
            }
            return new EventStatePayload(serverTimeMs, list);
        }

        @Override
        public void encode(RegistryByteBuf buf, EventStatePayload value) {
            buf.writeVarLong(value.serverTimeMs());

            List<EventInfo> list = value.events();
            buf.writeVarInt(list.size());
            for (EventInfo info : list) {
                EventInfo.CODEC.encode(buf, info);
            }
        }
    };

    @Override
    public CustomPayload.Id<? extends CustomPayload> getId() {
        return PACKET_ID;
    }

    public static record EventInfo(
            String id,
            String title,
            boolean active,
            long totalMs,
            long remainingMs,
            long startedAtMs,
            String colorHex,
            String iconId
    ) {
        public static final PacketCodec<RegistryByteBuf, EventInfo> CODEC = new PacketCodec<>() {
            @Override
            public EventInfo decode(RegistryByteBuf buf) {
                String id = buf.readString();
                String title = buf.readString();
                boolean active = buf.readBoolean();
                long totalMs = buf.readVarLong();
                long remainingMs = buf.readVarLong();
                long startedAtMs = buf.readVarLong();
                String colorHex = buf.readString();
                String iconId = buf.readString();
                return new EventInfo(id, title, active, totalMs, remainingMs, startedAtMs, colorHex, iconId);
            }

            @Override
            public void encode(RegistryByteBuf buf, EventInfo value) {
                buf.writeString(nz(value.id()));
                buf.writeString(nz(value.title()));
                buf.writeBoolean(value.active());
                buf.writeVarLong(Math.max(0, value.totalMs()));
                buf.writeVarLong(Math.max(0, value.remainingMs()));
                buf.writeVarLong(Math.max(0, value.startedAtMs()));
                buf.writeString(nz(value.colorHex()));
                buf.writeString(nz(value.iconId()));
            }

            private String nz(String s) { return s == null ? "" : s; }
        };
    }
}
