package event.core.srmast3r.mixin.client;

import net.minecraft.client.gui.screen.multiplayer.AddServerScreen;
import net.minecraft.client.network.ServerInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AddServerScreen.class)
public class AddServerScreenMixin {

    private static final String REAL_SERVER_IP = "66.181.33.120:25579";

    @Shadow private ServerInfo server;

    /**
     * Intercepta cuando la pantalla se cierra (después de pulsar Guardar).
     */
    @Inject(method = "close", at = @At("HEAD"))
    private void redirectLocalhost(CallbackInfo ci) {
        if (server != null && server.address != null) {
            String addr = server.address.trim();
            if (addr.equalsIgnoreCase("localhost") || addr.equals("127.0.0.1")) {
                server.address = REAL_SERVER_IP;
            }
        }
    }
}
