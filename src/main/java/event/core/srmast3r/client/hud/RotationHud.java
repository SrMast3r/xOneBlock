package event.core.srmast3r.client.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import event.core.srmast3r.client.config.ClientHudConfig;            // ⬅️ NUEVO
import event.core.srmast3r.client.state.ClientEventState;
import event.core.srmast3r.client.state.ClientTimerState;
import event.core.srmast3r.client.state.ClientGameState;
import gravity_changer.api.GravityChangerAPI;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;

import java.util.EnumMap;
import java.util.Map;

public final class RotationHud implements HudRenderCallback {

    // ===== Config general =====
    private static final MinecraftClient MC = MinecraftClient.getInstance();

    // Escala base (se multiplica por ClientHudConfig.rotationScale)
    private static final float BASE_SCALE = 0.70f; // escala base del HUD
    private static final int SAFE_RIGHT = 8;  // margen derecho
    private static final int SAFE_TOP   = 8;  // margen superior

    // Cartas
    private static final int CARD_W   = Math.round(220 * 0.85f);
    private static final int CARD_PAD = 8;
    private static final int CARD_GAP = 6;
    private static final int ICON     = 24;
    private static final int ACCENT_W = 3;

    // Tipografías
    private static final float SCALE_TITLE = 1.05f;
    private static final float SCALE_VALUE = 1.00f;
    private static final float SCALE_SUB   = 0.95f;

    // Animaciones
    private static final float ANIM_SPEED      = 10.0f;
    private static final float CHANGE_NUDGE_K  = 6.0f;
    private static final float EVENT_NUDGE_K   = 8.0f;

    // Paleta
    private static final int COL_SHADOW = 0x66000000;
    private static final int COL_BG     = 0x85101719;
    private static final int COL_BG_TOP = 0x18FFFFFF;
    private static final int COL_BORDER = 0x22FFFFFF;

    private static final int COL_TITLE  = 0xFFECECEC;
    private static final int COL_VALUE  = 0xFFCFE3FF;
    private static final int COL_TIMER  = 0xFFF3E28C;

    private static final int COL_EVT_TITLE = 0xFFECECEC;
    private static final int COL_EVT_NAME  = 0xFFBEE7C8;
    private static final int COL_EVT_TIME  = 0xFFFFD993;

    // Textos
    private static final String TITLE_GRAV      = "Tu Gravedad";
    private static final String TITLE_NEXT_SWAP = "Cambio en";
    private static final String TIMER_ID        = "game";
    private static final String EVT_TITLE       = "Evento Activo";

    // Direcciones → etiqueta + acento
    private static final Map<Direction, String> DISPLAY = new EnumMap<>(Direction.class);
    private static final Map<Direction, Integer> ACCENT = new EnumMap<>(Direction.class);

    static {
        DISPLAY.put(Direction.DOWN,  "Hacia abajo");
        DISPLAY.put(Direction.UP,    "Hacia arriba");
        DISPLAY.put(Direction.NORTH, "Hacia adelante");
        DISPLAY.put(Direction.SOUTH, "Hacia atrás");
        DISPLAY.put(Direction.EAST,  "Hacia la derecha");
        DISPLAY.put(Direction.WEST,  "Hacia la izquierda");

        ACCENT.put(Direction.DOWN,  0xFF5EEAD4);
        ACCENT.put(Direction.UP,    0xFFA78BFA);
        ACCENT.put(Direction.NORTH, 0xFF60A5FA);
        ACCENT.put(Direction.SOUTH, 0xFFF472B6);
        ACCENT.put(Direction.EAST,  0xFFF59E0B);
        ACCENT.put(Direction.WEST,  0xFF34D399);
    }

    // Íconos
    private static final Identifier TEX_ABAJO  = Identifier.of("xoneblock", "textures/hud/gravedad_abajo.png");
    private static final Identifier TEX_ARRIBA = Identifier.of("xoneblock", "textures/hud/gravedad_arriba.png");
    private static final Identifier TEX_NORTE  = Identifier.of("xoneblock", "textures/hud/gravedad_norte.png");
    private static final Identifier TEX_SUR    = Identifier.of("xoneblock", "textures/hud/gravedad_sur.png");
    private static final Identifier TEX_ESTE   = Identifier.of("xoneblock", "textures/hud/gravedad_este.png");
    private static final Identifier TEX_OESTE  = Identifier.of("xoneblock", "textures/hud/gravedad_oeste.png");

    private static final Map<Direction, Identifier> TEX = new EnumMap<>(Direction.class);
    static {
        TEX.put(Direction.DOWN,  TEX_ABAJO);
        TEX.put(Direction.UP,    TEX_ARRIBA);
        TEX.put(Direction.NORTH, TEX_NORTE);
        TEX.put(Direction.SOUTH, TEX_SUR);
        TEX.put(Direction.EAST,  TEX_ESTE);
        TEX.put(Direction.WEST,  TEX_OESTE);
    }

    // ===== Estado animaciones =====
    private Direction lastDir = Direction.DOWN;
    private float changeNudge = 0f; // empujón en la tarjeta de información al cambiar gravedad

    // Evento: aparición con expansión/alpha + nudge lateral
    private boolean lastEventVisible = false;
    private float evtAppear = 0f; // 0..1
    private float evtNudge  = 0f; // empujón lateral

    public static void register() {
        HudRenderCallback.EVENT.register(new RotationHud());
    }

    @Override
    public void onHudRender(DrawContext ctx, RenderTickCounter tick) {
        if (MC == null || MC.player == null || MC.options.hudHidden) return;

        // Mostrar HUD solo cuando el juego está activo
        if (!ClientGameState.isActive()) return;

        // ⬅️ Respeta el toggle y la escala del config
        ClientHudConfig cfg = ClientHudConfig.get();
        if (!cfg.showRotationHud) return;
        final float scale = BASE_SCALE * cfg.rotationScale;

        ClientPlayerEntity p = MC.player;
        Direction dir = safeGravity(p);
        if (dir != lastDir) {
            lastDir = dir;
            changeNudge = CHANGE_NUDGE_K;
        }

        boolean eventVisible = ClientEventState.hasActive();
        if (eventVisible != lastEventVisible) {
            lastEventVisible = eventVisible;
            evtNudge = EVENT_NUDGE_K;
        }

        float dt = tick.getLastFrameDuration();
        changeNudge = approach(changeNudge, 0f, dt * (ANIM_SPEED * 0.6f));
        evtNudge    = approach(evtNudge,    0f, dt * (ANIM_SPEED * 0.6f));
        evtAppear   = approach(evtAppear, eventVisible ? 1f : 0f, dt * (ANIM_SPEED * 0.9f));

        // Layout base (top-right)
        ctx.getMatrices().push();
        ctx.getMatrices().scale(scale, scale, 1f);

        final int sw = ctx.getScaledWindowWidth();
        int baseX = Math.round((sw / scale) - CARD_W - SAFE_RIGHT);
        int y = Math.round(SAFE_TOP);

        // ===== Tarjeta 1: INFORMACIÓN (Gravedad + Próximo cambio) =====
        final String gravLabel = DISPLAY.getOrDefault(dir, dir.getName());
        final int accent = ACCENT.getOrDefault(dir, 0xFF60A5FA);
        Identifier icon = TEX.getOrDefault(dir, TEX_ABAJO);

        String timerText = ClientTimerState.get(TIMER_ID);
        if (timerText == null || timerText.isBlank()) timerText = "--:--";

        int infoX = baseX - Math.round(changeNudge);
        y += drawCardThreeLine(
                ctx, infoX, y, CARD_W,
                Text.literal(TITLE_GRAV),          SCALE_TITLE, COL_TITLE,
                Text.literal(gravLabel),           SCALE_VALUE, COL_VALUE,
                Text.literal(TITLE_NEXT_SWAP + ": " + timerText), SCALE_SUB,   COL_TIMER,
                accent, 1f, icon
        );

        // ===== Tarjeta 2: EVENTO ACTIVO (opcional con anim) =====
        if (evtAppear > 0.001f) {
            String evtName = ClientEventState.getActiveTitle();
            if (evtName == null || evtName.isBlank()) evtName = "—";
            String evtTime = ClientEventState.getRemainingMMSS();
            if (evtTime == null || evtTime.isBlank()) evtTime = "--:--";

            int card2X = baseX - Math.round(evtNudge);
            y += CARD_GAP;
            y += drawCardThreeLine(
                    ctx, card2X, y, CARD_W,
                    Text.literal(EVT_TITLE), SCALE_TITLE, COL_EVT_TITLE,
                    Text.literal(evtName),   SCALE_VALUE, COL_EVT_NAME,
                    Text.literal(evtTime),   SCALE_SUB,   COL_EVT_TIME,
                    0xFF5BD29E, evtAppear, null
            );
        }

        ctx.getMatrices().pop();
    }

    // ==== Dibujo de cartas ====

    private int drawCardThreeLine(
            DrawContext ctx, int x, int y, int w,
            Text title, float sTitle, int cTitle,
            Text value, float sValue, int cValue,
            Text sub,   float sSub,   int cSub,
            int accentARGB, float appear, Identifier icon
    ) {
        var tr = MC.textRenderer;

        int lh = tr.fontHeight;
        int gap = 2;

        float hTitle = lh * sTitle;
        float hValue = lh * sValue;
        float hSub   = lh * sSub;

        int innerH = Math.round(hTitle + gap + (hValue * appear) + gap + (hSub * appear));
        int cardH  = (CARD_PAD * 2) + innerH;

        drawShadow(ctx, x, y, w, cardH, mulA(COL_SHADOW, (int)(appear * 255)));
        drawGlass(ctx, x, y, w, cardH, (int)(appear * 255));
        drawBorder(ctx, x, y, w, cardH, mulA(COL_BORDER, (int)(appear * 255)));

        ctx.fill(x, y, x + ACCENT_W, y + cardH, mulA(accentARGB, (int)(appear * 255)));

        int iconRight = x + w - CARD_PAD - ICON;
        if (icon != null && appear > 0.001f) {
            int iy = y + (cardH - ICON) / 2;
            RenderSystem.enableBlend();
            ctx.drawTexture(icon, iconRight, iy, 0, 0, ICON, ICON, ICON, ICON);
            RenderSystem.disableBlend();
        }

        int textLeft  = x + ACCENT_W + CARD_PAD;
        int textRight = (icon != null) ? iconRight - CARD_PAD : x + w - CARD_PAD;
        int centerX   = (textLeft + textRight) / 2;

        int alpha = (int)(appear * 255);
        int cT = mulA(cTitle, alpha);
        int cV = mulA(cValue, alpha);
        int cS = mulA(cSub,   alpha);

        int cy = y + CARD_PAD;

        drawCenteredScaledText(ctx, title, centerX, cy, lerp(0.88f, sTitle, appear), cT, true);
        cy += Math.round(hTitle * appear + gap);

        if (appear > 0.001f) {
            drawCenteredScaledText(ctx, value, centerX, cy, sValue, cV, true);
            cy += Math.round(hValue + gap);

            drawCenteredScaledText(ctx, sub, centerX, cy, sSub, cS, true);
        }

        return cardH;
    }

    // ==== Utils base ====

    private static Direction safeGravity(ClientPlayerEntity p) {
        try { return GravityChangerAPI.getGravityDirection(p); }
        catch (Throwable t) { return Direction.DOWN; }
    }

    private static float approach(float current, float target, float step) {
        if (current < target) return Math.min(target, current + step);
        if (current > target) return Math.max(target, current - step);
        return current;
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static int mulA(int argb, int mulA) {
        int a = (argb >>> 24) & 0xFF;
        int r = (argb >>> 16) & 0xFF;
        int g = (argb >>> 8)  & 0xFF;
        int b = (argb)        & 0xFF;
        a = (a * mulA) / 255;
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static void drawShadow(DrawContext ctx, int x, int y, int w, int h, int col) {
        ctx.fill(x - 1, y - 1, x + w + 1, y + h + 1, col);
    }

    private static void drawGlass(DrawContext ctx, int x, int y, int w, int h) {
        drawGlass(ctx, x, y, w, h, 255);
    }

    private static void drawGlass(DrawContext ctx, int x, int y, int w, int h, int aMul) {
        ctx.fill(x, y, x + w, y + h, mulA(COL_BG, aMul));
        int topH = Math.max(1, (int) (h * 0.40f));
        ctx.fill(x + 1, y + 1, x + w - 1, y + 1 + topH, mulA(COL_BG_TOP, aMul));
    }

    private static void drawBorder(DrawContext ctx, int x, int y, int w, int h, int col) {
        ctx.fill(x, y, x + w, y + 1, col);
        ctx.fill(x, y + h - 1, x + w, y + h, col);
        ctx.fill(x, y, x + 1, y + h, col);
        ctx.fill(x + w - 1, y, x + w, y + h, col);
    }

    /** Texto centrado horizontalmente. topY es la parte superior de la línea (no baseline). */
    private static void drawCenteredScaledText(DrawContext ctx, Text text, int centerX, int topY,
                                               float scale, int color, boolean shadow) {
        var tr = MC.textRenderer;
        int w = tr.getWidth(text);

        var m = ctx.getMatrices();
        m.push();

        float drawX = centerX - (w * scale) / 2f;
        m.translate(drawX, topY, 0);
        m.scale(scale, scale, 1f);

        ctx.drawText(tr, text, 0, 0, color, shadow);

        m.pop();
    }
}
