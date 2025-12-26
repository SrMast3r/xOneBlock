package event.core.srmast3r.client.util;

import event.core.srmast3r.network.payload.LockMovementPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;

public final class MovementLockUtil {
    private static volatile boolean initialized = false;
    private static volatile boolean locked = false;
    private static volatile boolean blockJump = true;

    // Ventana de “impulso externo”: mientras worldTime() < impulseUntilTick, no amortiguamos drift.
    private static volatile long impulseUntilTick = 0L;

    private MovementLockUtil() {}

    /** Llama una vez en el init del cliente (tu ClientModInitializer) */
    public static void clientInit() {
        if (initialized) return;
        initialized = true;

        // Payload del servidor → aplicar lock
        ClientPlayNetworking.registerGlobalReceiver(LockMovementPayload.ID, (payload, ctx) ->
                ctx.client().execute(() -> MovementLockUtil.apply(payload.enabled(), payload.blockJump())));

        // Capa de seguridad por tick: apagar teclas + flags; NO tocar velocidades (vy libre para caer)
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!locked || client == null) return;

            GameOptions opts = client.options;
            setPressedSafe(opts.forwardKey, false);
            setPressedSafe(opts.backKey, false);
            setPressedSafe(opts.leftKey, false);
            setPressedSafe(opts.rightKey, false);
            setPressedSafe(opts.sprintKey, false);
            setPressedSafe(opts.sneakKey, false);
            if (blockJump) setPressedSafe(opts.jumpKey, false);

            ClientPlayerEntity p = client.player;
            if (p != null) {
                // Forzar caída si estaba volando (creative) para evitar “quedarse flotando”
                if (p.getAbilities().flying && !p.isSpectator()) {
                    p.getAbilities().flying = false;
                    p.sendAbilitiesUpdate(); // sync con servidor
                }

                if (p.input != null) {
                    p.input.movementForward  = 0.0F;
                    p.input.movementSideways = 0.0F;
                    p.input.pressingForward  = false;
                    p.input.pressingBack     = false;
                    p.input.pressingLeft     = false;
                    p.input.pressingRight    = false;
                    p.input.sneaking         = false;
                    if (blockJump) p.input.jumping = false;
                }

                p.setSprinting(false);
                p.setSneaking(false);
            }
        });
    }

    public static void apply(boolean enabled, boolean blockJumpToo) {
        locked = enabled;
        blockJump = blockJumpToo;

        if (!initialized) clientInit();

        // Al desactivar el lock, limpia teclas pegadas
        if (!enabled) {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client != null) {
                GameOptions opts = client.options;
                setPressedSafe(opts.forwardKey, false);
                setPressedSafe(opts.backKey, false);
                setPressedSafe(opts.leftKey, false);
                setPressedSafe(opts.rightKey, false);
                setPressedSafe(opts.sprintKey, false);
                setPressedSafe(opts.sneakKey, false);
                setPressedSafe(opts.jumpKey, false);
            }
        }
    }

    public static boolean isLocked() {
        return locked;
    }

    public static boolean isBlockJump() {
        return blockJump;
    }

    // ---- Impulse window API (marcar empujes/teleports/explosiones) ----
    public static void markExternalImpulse(int ticks) {
        long now = worldTime();
        long candidate = now + Math.max(0, ticks);
        if (candidate > impulseUntilTick) {
            impulseUntilTick = candidate;
        }
    }

    public static boolean inImpulseWindow() {
        return worldTime() < impulseUntilTick;
    }

    private static long worldTime() {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c == null || c.world == null) return Long.MAX_VALUE / 4;
        return c.world.getTime();
    }

    private static void setPressedSafe(KeyBinding key, boolean pressed) {
        if (key != null) key.setPressed(pressed);
    }
}
