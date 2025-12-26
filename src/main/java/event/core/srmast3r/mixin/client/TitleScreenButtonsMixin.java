package event.core.srmast3r.mixin.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Drawable;
import net.minecraft.client.gui.screen.SplashTextRenderer;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.TextIconButtonWidget;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(TitleScreen.class)
public class TitleScreenButtonsMixin {

    @Shadow private SplashTextRenderer splashText;

    @Inject(method = "init", at = @At("HEAD"))
    private void xcore$removeSplash(CallbackInfo ci) {
        this.splashText = null; // quitar texto amarillo
    }

    @Inject(method = "init", at = @At("RETURN"))
    private void xcore$customizeButtons(CallbackInfo ci) {
        List<Drawable> drawables = ((ScreenAccessor) this).xcore$getDrawables();

        ClickableWidget mpOriginal = null;
        ClickableWidget btnOptions = null;
        ClickableWidget btnQuit    = null;

        for (Drawable d : drawables) {
            if (!(d instanceof ClickableWidget w)) continue;

            // Ocultar botón de Accesibilidad (icono 20x20 a la derecha)
            if (w instanceof TextIconButtonWidget && w.getWidth() == 20 && w.getHeight() == 20) {
                int centerX = MinecraftClient.getInstance().getWindow().getScaledWidth() / 2;
                if (w.getX() > centerX) { // derecha = accesibilidad
                    w.visible = false;
                    w.active  = false;
                    continue;
                }
            }

            Text msg = w.getMessage();
            String key = (msg.getContent() instanceof TranslatableTextContent tt) ? tt.getKey() : "";

            // Guardar referencias útiles
            if ("menu.multiplayer".equals(key)) {
                mpOriginal = w;
                continue;
            }
            if ("menu.options".equals(key)) {
                btnOptions = w;
                continue;
            }
            if ("menu.quit".equals(key)) {
                btnQuit = w;
                continue;
            }

            // Ocultar lo que no queremos
            if ("menu.singleplayer".equals(key) || "menu.online".equals(key) || "menu.realms".equals(key)) {
                w.visible = false;
                w.active  = false;
            }
        }

        if (mpOriginal == null) return;

        // Reemplazar “Multijugador” por “Entrar” que conecta directo
        mpOriginal.visible = false;
        mpOriginal.active  = false;

        // Dimensiones base (puedes ajustarlas si quieres otro ancho/alto)
        int ww = 200;
        int hh = mpOriginal.getHeight();

        ButtonWidget connectBtn = ButtonWidget.builder(Text.literal("Entrar"), b -> {
            MinecraftClient client = MinecraftClient.getInstance();
            ServerInfo info = new ServerInfo("Soaring", "66.181.33.120:25579", ServerInfo.ServerType.OTHER);
            // Forzar descarga del resource pack del servidor
            info.setResourcePackPolicy(ServerInfo.ResourcePackPolicy.ENABLED);

            ServerAddress addr = ServerAddress.parse("66.181.33.120:25579");
            ConnectScreen.connect((TitleScreen) (Object) this, client, addr, info, false, null);
        }).dimensions(0, 0, ww, hh).build();

        // Colocar “Entrar” arriba de Opciones/Cerrar Minecraft (centrado)
        int screenW = ((net.minecraft.client.gui.screen.Screen)(Object)this).width;
        int centerX = screenW / 2;

        // Y base: justo por encima de la fila inferior (si no hay refs, usamos la Y original)
        int belowRowY = (btnOptions != null ? btnOptions.getY() : (btnQuit != null ? btnQuit.getY() : mpOriginal.getY() + 24));
        int y = belowRowY - 28; // 28 px arriba de la fila de opciones/cerrar (ajústalo a gusto)

        connectBtn.setX(centerX - ww / 2);
        connectBtn.setY(y);

        ((ScreenAccessor) this).xcore$addDrawableChild(connectBtn);
    }
}
