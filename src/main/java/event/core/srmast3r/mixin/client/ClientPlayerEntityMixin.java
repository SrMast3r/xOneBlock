package event.core.srmast3r.mixin.client;

import event.core.srmast3r.client.util.MovementLockUtil;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sólo recorta drift horizontal minúsculo si NO venimos de un impulso externo.
 * NO se toca vy para que teleports/explosiones/caídas funcionen normal.
 */
@Mixin(ClientPlayerEntity.class)
public abstract class ClientPlayerEntityMixin {

    @Inject(method = "tickMovement", at = @At("HEAD"))
    private void xhud$softDriftTrim(CallbackInfo ci) {
        if (!MovementLockUtil.isLocked()) return;

        ClientPlayerEntity self = (ClientPlayerEntity) (Object) this;

        // Si hay impulso externo reciente, no amortiguamos nada (dejamos knockback/teleport).
        if (MovementLockUtil.inImpulseWindow()) {
            if (MovementLockUtil.isBlockJump() && self.input != null) {
                self.input.jumping = false; // por si algún mod lo setea
            }
            self.setSprinting(false);
            self.setSneaking(false);
            return;
        }

        // Recortar sólo drift horizontal ínfimo (~0.05 m/s)
        Vec3d v = self.getVelocity();
        double horizSq = v.x * v.x + v.z * v.z;
        if (horizSq < 0.05 * 0.05) {
            double vx = v.x * 0.15; // freno leve para matar deslizamiento residual
            double vz = v.z * 0.15;
            self.setVelocity(vx, v.y, vz); // vy intacto
        }

        if (MovementLockUtil.isBlockJump() && self.input != null) {
            self.input.jumping = false;
        }
        self.setSprinting(false);
        self.setSneaking(false);
    }
}
