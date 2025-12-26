package event.core.srmast3r.item;

import event.core.srmast3r.entity.EndThrownEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.stat.Stats;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.world.World;

import java.util.List;

public class EndItem extends Item {

    private static final int MAX_USE_TICKS = 40;    // 2.0 s de carga
    private static final int MIN_CHARGE_TICKS = 10; // 0.5 s mínimo
    private static final float MAX_SPEED = 1.5f;    // velocidad máxima
    private static final int COOLDOWN_TICKS = 20;   // 1.0 s cooldown

    public EndItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        user.setCurrentHand(hand);

        if (!world.isClient) {
            world.playSound(null, user.getX(), user.getY(), user.getZ(),
                    SoundEvents.BLOCK_ENCHANTMENT_TABLE_USE, SoundCategory.PLAYERS, 0.3f, 1.3f);
        }

        return TypedActionResult.consume(stack);
    }


    @Override
    public UseAction getUseAction(ItemStack stack) {
        return UseAction.BOW; // animación de arco (carga)
    }

    // FIRMA CORRECTA EN 1.20.x (LivingEntity, no PlayerEntity)
    @Override
    public void onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
        if (world.isClient) return;

        int usedTicks = MAX_USE_TICKS - remainingUseTicks;
        if (usedTicks < MIN_CHARGE_TICKS) {
            world.playSound(null, user.getX(), user.getY(), user.getZ(),
                    SoundEvents.BLOCK_NOTE_BLOCK_BASS.value(), SoundCategory.PLAYERS, 0.4f, 0.6f);
            return;
        }

        float chargeRatio = Math.min(usedTicks / (float) MAX_USE_TICKS, 1.0f);
        float speed = 0.5f + (MAX_SPEED - 0.5f) * chargeRatio;

        // Spawnear proyectil
        EndThrownEntity projectile = new EndThrownEntity(world, user);
        projectile.setItem(stack.copy());
        // setVelocity(owner, pitch, yaw, roll, speed, inaccuracy)
        projectile.setVelocity(user, user.getPitch(), user.getYaw(), 0.0f, speed, 0.1f);
        world.spawnEntity(projectile);

        // Sonidos “release”
        world.playSound(null, user.getBlockPos(),
                SoundEvents.ENTITY_ENDER_PEARL_THROW, SoundCategory.PLAYERS, 0.6f, 1.1f + chargeRatio);
        world.playSound(null, user.getBlockPos(),
                SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 0.3f, 1.4f);

        if (user instanceof PlayerEntity player) {
            player.incrementStat(Stats.USED.getOrCreateStat(this));
            ItemCooldownManager cd = player.getItemCooldownManager();
            cd.set(this, COOLDOWN_TICKS);

            if (!player.getAbilities().creativeMode) {
                stack.decrement(1);
            }
        }
    }

}
