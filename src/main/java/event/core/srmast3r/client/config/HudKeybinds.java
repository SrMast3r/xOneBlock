package event.core.srmast3r.client.config;

import event.core.srmast3r.client.config.ClientHudConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/**
 * Maneja teclas para mostrar/ocultar HUDs.
 * - Tecla I → alterna todos los HUDs (RotationHud y ProgressBarHud)
 */
public final class HudKeybinds {

    private static KeyBinding toggleHudKey;

    private HudKeybinds() {}

    public static void register() {
        toggleHudKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.xoneblock.toggle_hud",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_I, // tecla predeterminada: I
                "category.xoneblock"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleHudKey.wasPressed()) {
                var cfg = ClientHudConfig.get();

                // Si ambos HUDs están visibles → ocultar, si están ocultos → mostrar
                boolean newState = !(cfg.showRotationHud && cfg.showProgressHud);
                cfg.showRotationHud = newState;
                cfg.showProgressHud = newState;

                ClientHudConfig.save();

                if (client.player != null) {
                    client.player.sendMessage(
                            net.minecraft.text.Text.literal(
                                    "§bHUDs §7→ " + (newState ? "§aMostrados" : "§cOcultos")
                            ),
                            true // mensaje en action bar
                    );
                }
            }
        });
    }
}
