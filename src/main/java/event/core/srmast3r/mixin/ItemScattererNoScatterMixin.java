package event.core.srmast3r.mixin;

import event.core.srmast3r.duck.OneblockAnchorTicksAccess;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.ItemEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cancela el “scatter” de vanilla y spawnea centrado, sin velocidad.
 */
@Mixin(ItemScatterer.class)
public abstract class ItemScattererNoScatterMixin {

    @Inject(
            method = "spawn(Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/inventory/Inventory;)V",
            at = @At("HEAD"), cancellable = true
    )
    private static void onSpawnInventory(World world, BlockPos pos, Inventory inv, CallbackInfo ci) {
        ci.cancel();
        final double cx = pos.getX() + 0.5;
        final double cy = pos.getY() + 0.5;
        final double cz = pos.getZ() + 0.5;

        for (int i = 0; i < inv.size(); i++) {
            ItemStack stack = inv.getStack(i);
            if (!stack.isEmpty()) {
                ItemEntity e = new ItemEntity(world, cx, cy, cz, stack.copy());
                e.setVelocity(Vec3d.ZERO);
                // Señal para el anclaje inicial (ver mixin 3)
                ((OneblockAnchorTicksAccess) e).oneblock$setAnchorTicks(20);
                world.spawnEntity(e);
                inv.setStack(i, ItemStack.EMPTY);
            }
        }
        inv.markDirty();
    }

    @Inject(
            method = "spawn(Lnet/minecraft/world/World;DDDLnet/minecraft/item/ItemStack;)V",
            at = @At("HEAD"), cancellable = true
    )
    private static void onSpawnSingle(World world, double x, double y, double z, ItemStack stack, CallbackInfo ci) {
        ci.cancel();
        if (stack.isEmpty()) return;

        double cx = Math.floor(x) + 0.5;
        double cy = Math.floor(y) + 0.5;
        double cz = Math.floor(z) + 0.5;

        ItemEntity e = new ItemEntity(world, cx, cy, cz, stack.copy());
        e.setVelocity(Vec3d.ZERO);
        ((OneblockAnchorTicksAccess) e).oneblock$setAnchorTicks(20);
        world.spawnEntity(e);

        stack.setCount(0);
    }
}
