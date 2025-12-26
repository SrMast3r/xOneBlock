package event.core.srmast3r.mixin.client;

import event.core.srmast3r.client.util.MovementLockUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.network.packet.s2c.play.ExplosionS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public abstract class ClientPlayNetworkHandlerMixin {

    @Inject(method = "onEntityVelocityUpdate", at = @At("TAIL"))
    private void xhud$markImpulseOnVelocity(EntityVelocityUpdateS2CPacket packet, CallbackInfo ci) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c != null && c.player != null && packet.getEntityId() == c.player.getId()) {
            // Knockback / pistón / empuje
            MovementLockUtil.markExternalImpulse(8); // ~0.4s
        }
    }

    @Inject(method = "onPlayerPositionLook", at = @At("TAIL"))
    private void xhud$markImpulseOnTeleport(PlayerPositionLookS2CPacket packet, CallbackInfo ci) {
        // Teleports / correcciones bruscas
        MovementLockUtil.markExternalImpulse(10); // ~0.5s
    }

    @Inject(method = "onExplosion", at = @At("TAIL"))
    private void xhud$markImpulseOnExplosion(ExplosionS2CPacket packet, CallbackInfo ci) {
        // Explosiones empujan al cliente
        MovementLockUtil.markExternalImpulse(10); // ~0.5s
    }
}
