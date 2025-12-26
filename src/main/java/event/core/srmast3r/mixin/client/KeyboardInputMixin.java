package event.core.srmast3r.mixin.client;

import event.core.srmast3r.client.util.MovementLockUtil;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin {

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void xhud$lockKeyboard(boolean slowDown, float slowDownFactor, CallbackInfo ci) {
        if (!MovementLockUtil.isLocked()) return;

        Input self = (Input) (Object) this;

        // Teclado muerto
        self.pressingForward  = false;
        self.pressingBack     = false;
        self.pressingLeft     = false;
        self.pressingRight    = false;
        self.sneaking         = false;
        if (MovementLockUtil.isBlockJump()) self.jumping = false;

        self.movementForward  = 0.0F;
        self.movementSideways = 0.0F;

        // Evita que el cuerpo original vuelva a leer teclas
        ci.cancel();
    }
}
