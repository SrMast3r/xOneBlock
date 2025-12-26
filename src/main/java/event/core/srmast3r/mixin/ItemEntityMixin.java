package event.core.srmast3r.mixin;

import event.core.srmast3r.item.NetherItem;
import event.core.srmast3r.item.EndItem;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public class ItemEntityMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void onTick(CallbackInfo ci) {
        ItemEntity entity = (ItemEntity)(Object)this;
        ItemStack stack = entity.getStack();
        World world = entity.getWorld();

        // Verificar si el item es NetherItem O EndItem
        if (stack.getItem() instanceof NetherItem || stack.getItem() instanceof EndItem) {
            // Aplicar glowing (lado servidor)
            if (!entity.isGlowing()) {
                entity.setGlowing(true);
            }

            // Generar partículas (solo en cliente)
            if (world.isClient) {
                addParticles(entity, stack);
            }
        }
    }

    private void addParticles(ItemEntity entity, ItemStack stack) {
        World world = entity.getWorld();

        // Generar partículas ocasionalmente (cada 3-5 ticks)
        if (world.getTime() % 4 == 0) {
            if (stack.getItem() instanceof NetherItem) {
                // Partículas del Nether (portal, lava, fuego)
                world.addParticle(
                        ParticleTypes.PORTAL,
                        entity.getX() + (world.random.nextDouble() - 0.5) * 0.5,
                        entity.getY() + 0.2 + world.random.nextDouble() * 0.3,
                        entity.getZ() + (world.random.nextDouble() - 0.5) * 0.5,
                        (world.random.nextDouble() - 0.5) * 0.02,
                        0.05,
                        (world.random.nextDouble() - 0.5) * 0.02
                );

                // Partículas de lava/fuego ocasionales
                if (world.random.nextInt(5) == 0) {
                    world.addParticle(
                            ParticleTypes.FLAME,
                            entity.getX() + (world.random.nextDouble() - 0.5) * 0.3,
                            entity.getY() + 0.1,
                            entity.getZ() + (world.random.nextDouble() - 0.5) * 0.3,
                            0, 0.02, 0
                    );
                }
            }
            else if (stack.getItem() instanceof EndItem) {
                // Partículas del End (purpur, end rod, portal del end)
                world.addParticle(
                        ParticleTypes.REVERSE_PORTAL,
                        entity.getX() + (world.random.nextDouble() - 0.5) * 0.5,
                        entity.getY() + 0.2 + world.random.nextDouble() * 0.3,
                        entity.getZ() + (world.random.nextDouble() - 0.5) * 0.5,
                        (world.random.nextDouble() - 0.5) * 0.02,
                        0.05,
                        (world.random.nextDouble() - 0.5) * 0.02
                );

                // Partículas púrpuras ocasionales
                if (world.random.nextInt(5) == 0) {
                    world.addParticle(
                            ParticleTypes.DRAGON_BREATH,
                            entity.getX() + (world.random.nextDouble() - 0.5) * 0.3,
                            entity.getY() + 0.1,
                            entity.getZ() + (world.random.nextDouble() - 0.5) * 0.3,
                            0, 0.02, 0
                    );
                }
            }
        }
    }
}
