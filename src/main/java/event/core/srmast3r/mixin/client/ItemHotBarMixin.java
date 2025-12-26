package event.core.srmast3r.mixin.client;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(InGameHud.class)
public abstract class ItemHotBarMixin {
    @Unique private boolean xsb$applied = false;

    // Ajustes del vaivén
    @Unique private static final float XSB_AMP_DEG = 8f;   // amplitud máxima (± grados)
    @Unique private static final float XSB_FREQ_HZ = 1.0f; // ciclos por segundo (L->0->R->0 = 1 ciclo)

    @Inject(method = "renderHotbarItem", at = @At("HEAD"))
    private void xsb$pre(DrawContext ctx, int x, int y, RenderTickCounter tc,
                         PlayerEntity player, ItemStack stack, int seed, CallbackInfo ci) {
        if (stack.isEmpty()) return;

        // Solo el slot seleccionado
        int sel = player.getInventory().selectedSlot;
        if (stack != player.getInventory().getStack(sel)) return;

        // Tiempo continuo (segundos)
        float tSec = (player.age + tc.getTickDelta(false)) / 20.0f;

        // Fase 0..1 del ciclo
        float cycles = tSec * XSB_FREQ_HZ;
        float p = cycles - (float)Math.floor(cycles); // 0..1

        // Easing suave (smoothstep)
        float angleDeg;
        if (p < 0.25f) {
            angleDeg = MathHelper.lerp(smooth(p / 0.25f), 0f,  XSB_AMP_DEG);     // 0 -> +amp
        } else if (p < 0.5f) {
            angleDeg = MathHelper.lerp(smooth((p - 0.25f) / 0.25f),  XSB_AMP_DEG, 0f); // +amp -> 0
        } else if (p < 0.75f) {
            angleDeg = MathHelper.lerp(smooth((p - 0.5f) / 0.25f),  0f, -XSB_AMP_DEG); // 0 -> -amp
        } else {
            angleDeg = MathHelper.lerp(smooth((p - 0.75f) / 0.25f), -XSB_AMP_DEG, 0f); // -amp -> 0
        }

        var m = ctx.getMatrices();
        m.push();
        xsb$applied = true;

        // Rotamos alrededor del centro del icono (16x16) sin desplazar su posición
        float cx = x + 8.0f, cy = y + 8.0f;
        m.translate(cx, cy, 0.0f);
        m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(angleDeg));
        m.translate(-cx, -cy, 0.0f);
    }

    @Inject(method = "renderHotbarItem", at = @At("RETURN"))
    private void xsb$post(DrawContext ctx, int x, int y, RenderTickCounter tc,
                          PlayerEntity player, ItemStack stack, int seed, CallbackInfo ci) {
        if (xsb$applied) {
            ctx.getMatrices().pop();
            xsb$applied = false;
        }
    }

    @Unique
    private static float smooth(float t) {
        // smoothstep(0,1,t)
        return t * t * (3f - 2f * t);
    }
}
