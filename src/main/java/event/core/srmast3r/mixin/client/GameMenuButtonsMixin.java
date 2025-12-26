package event.core.srmast3r.mixin.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Drawable;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(GameMenuScreen.class)
public class GameMenuButtonsMixin {

    @Inject(method = "init", at = @At("RETURN"))
    private void xcore$prunePauseMenu(CallbackInfo ci) {
        // Accede a la lista de drawables
        List<Drawable> drawables = ((ScreenAccessor) this).xcore$getDrawables();

        ClickableWidget btnResume = null;      // "Volver al juego"
        ClickableWidget btnOptions = null;     // "Opciones..."
        ClickableWidget btnDisconnect = null;  // "Desconectarse"

        // 1) Detecta los botones por translation key y oculta el resto
        for (Drawable d : drawables) {
            if (!(d instanceof ClickableWidget w)) continue;

            Text msg = w.getMessage();
            String key = (msg.getContent() instanceof TranslatableTextContent tt) ? tt.getKey() : "";

            switch (key) {
                case "menu.returnToGame" -> btnResume = w;
                case "menu.options"      -> btnOptions = w;
                case "menu.disconnect"   -> btnDisconnect = w;
                default -> {
                    // Oculta todos los demás
                    w.visible = false;
                    w.active  = false;
                }
            }
        }

        // 2) Si falta alguno, no tocamos posiciones
        if (btnResume == null || btnOptions == null || btnDisconnect == null) return;

        // 3) Reemplaza "Desconectarse" para volver DIRECTO al TitleScreen
        int discX = btnDisconnect.getX();
        int discY = btnDisconnect.getY();
        int discW = btnDisconnect.getWidth();
        int discH = btnDisconnect.getHeight();

        btnDisconnect.visible = false;
        btnDisconnect.active  = false;

        ButtonWidget myDisconnect = ButtonWidget.builder(btnDisconnect.getMessage(), b -> {
            MinecraftClient client = MinecraftClient.getInstance();
            // Cierra conexión y vuelve al título (no a la lista de servidores)
            if (client.world != null) client.world.disconnect();
            client.disconnect(); // limpia conexión/red
            client.setScreen(new TitleScreen(false));
        }).dimensions(discX, discY, discW, discH).build();

        ((ScreenAccessor) this).xcore$addDrawableChild(myDisconnect);

        // 4) Reposicionar más abajo:
        int screenW = ((net.minecraft.client.gui.screen.Screen)(Object)this).width;
        int screenH = ((net.minecraft.client.gui.screen.Screen)(Object)this).height;

        int centerX = screenW / 2;

        // ⬇️ ajusta este número para mover todo el bloque verticalmente
        int topY    = screenH / 4 + 80;  // antes 40; más abajo ahora
        int gapY    = 28;                // separación vertical entre filas

        // Anchos estándar
        int wideW   = 200;               // ancho "Volver al juego"
        int halfW   = 98;                // ancho botones inferiores

        // Volver al juego (centrado ancho 200)
        btnResume.setDimensions(wideW, btnResume.getHeight());
        btnResume.setX(centerX - wideW / 2);
        btnResume.setY(topY);

        // Segunda fila
        int rowY = topY + gapY;

        // Opciones a la izquierda (98x20)
        btnOptions.setDimensions(halfW, btnOptions.getHeight());
        btnOptions.setX(centerX - halfW - 2);
        btnOptions.setY(rowY);

        // Desconectarse a la derecha (98x20)
        myDisconnect.setDimensions(halfW, myDisconnect.getHeight());
        myDisconnect.setX(centerX + 2);
        myDisconnect.setY(rowY);
    }
}
