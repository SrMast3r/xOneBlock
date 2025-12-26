package event.core.srmast3r.network.payload;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

/**
 * Bloquea/desbloquea el movimiento del jugador en cliente.
 * - enabled: true = bloquear caminar/correr/agacharse (solo puede mover la cámara).
 * - blockJump: si true, también bloquea salto.
 */
public record LockMovementPayload(boolean enabled, boolean blockJump) implements CustomPayload {

    public static final Id<LockMovementPayload> ID = new Id<>(Identifier.of("xhud", "lock_movement"));

    public static final PacketCodec<PacketByteBuf, LockMovementPayload> CODEC = PacketCodec.of(
            (payload, buf) -> {
                buf.writeBoolean(payload.enabled);
                buf.writeBoolean(payload.blockJump);
            },
            buf -> new LockMovementPayload(buf.readBoolean(), buf.readBoolean())
    );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }

    public static LockMovementPayload enable(boolean blockJump) {
        return new LockMovementPayload(true, blockJump);
    }

    public static LockMovementPayload disable() {
        return new LockMovementPayload(false, false);
    }
}
