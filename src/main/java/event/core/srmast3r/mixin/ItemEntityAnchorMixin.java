package event.core.srmast3r.mixin;

import event.core.srmast3r.duck.OneblockAnchorTicksAccess;
import net.minecraft.entity.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * “Pega” el ítem al centro del bloque por unos ticks (anti-caída).
 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityAnchorMixin implements OneblockAnchorTicksAccess {

    @Unique private int oneblock$anchorTicks;

    @Inject(method = "tick", at = @At("HEAD"))
    private void onTick(CallbackInfo ci) {
        ItemEntity self = (ItemEntity) (Object) this;

        if (oneblock$anchorTicks > 0) {
            double cx = Math.floor(self.getX()) + 0.5;
            double cy = Math.floor(self.getY()) + 0.5;
            double cz = Math.floor(self.getZ()) + 0.5;

            self.setPos(cx, cy, cz);
            self.setVelocity(0.0, 0.0, 0.0);
            self.setNoGravity(true);

            oneblock$anchorTicks--;
        } else {
            self.setNoGravity(false);
        }
    }

    // --- Access impl ---
    @Override public void oneblock$setAnchorTicks(int ticks) { this.oneblock$anchorTicks = Math.max(ticks, 0); }
    @Override public int oneblock$getAnchorTicks() { return this.oneblock$anchorTicks; }
}
