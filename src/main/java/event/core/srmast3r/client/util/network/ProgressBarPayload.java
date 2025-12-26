package event.core.srmast3r.client.util.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Payload para HUD de progreso OneBlock:
 *  - current/total definen el progreso (roturas / necesarias)
 *  - label es un título corto opcional (p.ej. "Nivel 5" o "OneBlock")
 *  - team permite variar colores ("red"/"blue" o lo que uses); opcional
 *  - durationMs controla cuánto tiempo queda visible si no llegan updates (keep-alive)
 *  - cancel=true es para ocultar
 */
public record ProgressBarPayload(
        long durationMs,
        String team,
        boolean cancel,
        int current,
        int total,
        String label
) implements CustomPayload {

    public static final Id<ProgressBarPayload> ID =
            new Id<>(Identifier.of("xoneblock", "progress_bar"));

    public static final PacketCodec<PacketByteBuf, ProgressBarPayload> CODEC =
            PacketCodec.of(
                    (payload, buf) -> {
                        buf.writeVarLong(payload.durationMs());
                        buf.writeString(payload.team() == null ? "" : payload.team());
                        buf.writeBoolean(payload.cancel());
                        buf.writeVarInt(payload.current());
                        buf.writeVarInt(payload.total());
                        buf.writeNullable(payload.label(), PacketByteBuf::writeString);
                    },
                    buf -> new ProgressBarPayload(
                            buf.readVarLong(),
                            buf.readString(),
                            buf.readBoolean(),
                            buf.readVarInt(),
                            buf.readVarInt(),
                            buf.readNullable(PacketByteBuf::readString)
                    )
            );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }

    // ===== Helpers =====

    /** Update normal de progreso (mantiene HUD visible ~1.2s si no hay nuevos updates). */
    public static ProgressBarPayload update(int current, int total, String label, String team) {
        long keepAliveMs = 1200; // cuánto tiempo queda visible sin nuevos updates
        return new ProgressBarPayload(keepAliveMs,
                team == null ? "" : team,
                false,
                Math.max(0, current),
                Math.max(1, total),
                (label == null || label.isBlank()) ? null : label);
    }

    /** Oculta la HUD. */
    public static ProgressBarPayload cancel(String team) {
        return new ProgressBarPayload(0, team == null ? "" : team, true, 0, 1, null);
    }
}
