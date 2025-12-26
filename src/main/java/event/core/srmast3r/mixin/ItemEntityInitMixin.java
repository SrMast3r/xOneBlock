package event.core.srmast3r.mixin;

import event.core.srmast3r.duck.OneblockAnchorTicksAccess;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Centra y anula velocidad para TODO ítem recién creado,
 * cubriendo explosiones, drops de mobs, /give con “trow”, etc.
 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityInitMixin implements OneblockAnchorTicksAccess {

    @Unique private int oneblock$anchorTicks = 0;

    @Inject(
            method = "<init>(Lnet/minecraft/world/World;DDDLnet/minecraft/item/ItemStack;)V",
            at = @At("TAIL")
    )
    private void onCtor(World world, double x, double y, double z, ItemStack stack, CallbackInfo ci) {
        ItemEntity self = (ItemEntity) (Object) this;

        double cx = Math.floor(x) + 0.5;
        double cy = Math.floor(y) + 0.5;
        double cz = Math.floor(z) + 0.5;

        self.setPosition(cx, cy, cz);
        self.setVelocity(Vec3d.ZERO);

        // Si no lo marcó ItemScatterer mixin, fija anclaje corto por defecto.
        if (oneblock$anchorTicks <= 0) {
            oneblock$anchorTicks = 10; // ~0.5s
        }
    }

    // --- Access impl ---
    @Override public void oneblock$setAnchorTicks(int ticks) { this.oneblock$anchorTicks = Math.max(ticks, 0); }
    @Override public int oneblock$getAnchorTicks() { return this.oneblock$anchorTicks; }
}
