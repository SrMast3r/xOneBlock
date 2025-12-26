package event.core.srmast3r.mixin.client;

import event.core.srmast3r.mixin.accessor.LivingEntityRendererAccessor;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(PlayerEntityRenderer.class)
public abstract class PointblankAimHeadMixin {

    // Límites suaves para la cabeza
    private static final float MAX_HEAD_YAW   = 0.9f;  // ~52°
    private static final float MAX_HEAD_PITCH = 0.6f;  // ~34°
    // Cuán fuerte empujamos hacia la pose (0..1). 1 = set duro, 0.5 = mezcla suave
    private static final float LERP = 0.85f;

    @Inject(method = "setModelPose", at = @At("TAIL"))
    private void xsb$aimHeadOnly(AbstractClientPlayerEntity player, CallbackInfo ci) {
        // Estados donde no tocamos nada
        if (player.isSpectator() || player.isSleeping() || player.isFallFlying() || player.isSwimming()) return;

        // ¿Tiene un item del namespace pointblank?
        if (!holdsPointblank(player.getMainHandStack()) && !holdsPointblank(player.getOffHandStack())) return;

        // Modelo del renderer (vía accessor, null-safe)
        EntityModel<? extends LivingEntity> em = ((LivingEntityRendererAccessor) this).xsb$getModel();
        if (!(em instanceof PlayerEntityModel<?> model)) return;

        // Objetivo: cabeza alineada a la mirada (relativa al torso) con límites
        float relYawRad  = MathHelper.wrapDegrees(player.getYaw() - player.bodyYaw) * ((float)Math.PI / 180f);
        float pitchRad   = player.getPitch() * ((float)Math.PI / 180f);

        float targetYaw   = MathHelper.clamp(relYawRad, -MAX_HEAD_YAW,   MAX_HEAD_YAW);
        float targetPitch = MathHelper.clamp(pitchRad,  -MAX_HEAD_PITCH, MAX_HEAD_PITCH);

        // Mezclamos hacia el objetivo SIN tocar torso/brazos
        model.head.yaw   = MathHelper.lerp(LERP, model.head.yaw,   targetYaw);
        model.head.pitch = MathHelper.lerp(LERP, model.head.pitch, targetPitch);
        // (no tocamos head.roll, arms ni body)
    }

    private static boolean holdsPointblank(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        Identifier id = Registries.ITEM.getId(stack.getItem());
        return id != null && "pointblank".equals(id.getNamespace());
    }
}
