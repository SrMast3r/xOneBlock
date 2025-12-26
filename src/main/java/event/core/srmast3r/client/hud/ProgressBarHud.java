package event.core.srmast3r.client.hud;

import event.core.srmast3r.client.config.ClientHudConfig;           // ⬅️ NUEVO (config cliente)
import event.core.srmast3r.client.state.ClientGameState;            // ya lo usabas
import event.core.srmast3r.client.util.network.ProgressBarPayload;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.sound.SoundEvents;

/**
 * HUD de progreso OneBlock (count-based: current/total).
 * - Muestra porcentaje, "roturas/total (faltan X)" y badge de equipo.
 * - Permanece visible mientras llegan updates; si no, hace fade out tras durationMs.
 * - Solo se muestra cuando el juego está activo (ClientGameState.isActive()).
 * - Respeta opciones cliente: showProgressHud y progressScale (ClientHudConfig).
 */
public class ProgressBarHud implements HudRenderCallback {

    // Colores base (ARGB)
    private static final int RED_COLOR    = 0xFFFF3B30;
    private static final int BLUE_COLOR   = 0xFF0A84FF;
    private static final int YELLOW_COLOR = 0xFFFFC500;
    private static final int GREEN_COLOR  = 0xFF30D158;
    private static final int WHITE_COLOR  = 0xFFFFFFFF;
    private static final int LIGHT_GRAY   = 0xFFB0B0B0;

    // Estado visible
    private static long   lastUpdateMs = -1;
    private static long   keepAliveMs  = 1200; // se refresca desde el payload
    private static final long FADE_OUT_MS = 300;

    private static int    current = 0;
    private static int    total   = 1;
    private static float  visualProgress = 0f;  // suavizado
    private static String label  = null;        // ej: "OneBlock" o "Nivel 5"
    private static String team   = "blue";      // "red" | "blue" ...

    private static boolean completedSoundPlayed = false;

    // === API (desde receiver) ===
    public static void handlePayload(ProgressBarPayload payload) {
        if (payload.cancel()) {
            reset();
            return;
        }
        lastUpdateMs = System.currentTimeMillis();
        keepAliveMs  = Math.max(200, payload.durationMs());
        team  = (payload.team() == null || payload.team().isBlank()) ? "blue" : payload.team();
        label = (payload.label() == null || payload.label().isBlank()) ? "OneBlock" : payload.label();

        total   = Math.max(1, payload.total());
        current = Math.max(0, Math.min(payload.current(), total));

        // reinicia señal de completado cuando baja el progreso
        if (progress() < 1.0f) {
            completedSoundPlayed = false;
        }
    }

    private static void reset() {
        lastUpdateMs = -1;
        visualProgress = 0f;
        completedSoundPlayed = false;
        current = 0;
        total = 1;
        label = null;
        team = "blue";
    }

    private static boolean isActiveHud() {
        if (lastUpdateMs < 0) return false;
        long now = System.currentTimeMillis();
        long elapsed = now - lastUpdateMs;
        return elapsed < (keepAliveMs + FADE_OUT_MS);
    }

    private static float progress() {
        return (float) current / (float) total;
    }

    @Override
    public void onHudRender(DrawContext context, RenderTickCounter tickCounter) {
        // juego debe estar activo
        if (!ClientGameState.isActive()) return;
        // HUD debe estar activo y permitido por config del cliente
        if (!isActiveHud()) return;

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden) return;

        // ⬅️ NUEVO: respetar visibilidad configurada por el usuario
        if (!ClientHudConfig.get().showProgressHud) return;

        // ⬅️ NUEVO: aplicar escala de usuario (centro estable)
        float s = ClientHudConfig.get().progressScale;
        context.getMatrices().push();
        context.getMatrices().scale(s, s, 1f);

        // usar un “canvas” virtual dividido por la escala para calcular layout centrado
        int sw = (int) (context.getScaledWindowWidth()  / s);
        int sh = (int) (context.getScaledWindowHeight() / s);

        long now = System.currentTimeMillis();
        long elapsed = now - lastUpdateMs;

        float target = progress();
        visualProgress = lerp(visualProgress, target, 0.15f);

        // Fade out si ya pasó el keepAlive
        float fade = 1.0f;
        if (elapsed > keepAliveMs) {
            float over = (float) (elapsed - keepAliveMs);
            fade = Math.max(0f, 1f - (over / FADE_OUT_MS));
        }

        // Layout (centrado en el canvas virtual escalado)
        int barWidth  = Math.max(180, Math.min(320, (int)(sw * 0.45f)));
        int barHeight = 10;
        int x = (sw - barWidth) / 2;
        int y = sh - 68;

        // Badge / encabezado
        boolean isRed = team.equalsIgnoreCase("red");
        int badgeColor = isRed ? RED_COLOR : BLUE_COLOR;
        String badgeText = (label == null ? "" : label);
        if (badgeText.isBlank()) badgeText = isRed ? "⚑ Bandera Roja" : "⚑ Bandera Azul";
        drawBadge(context, client, sw, y - 26, badgeColor, badgeText, fade);

        // Colores dinámicos según progreso
        int filled = (int) (barWidth * visualProgress);
        int c1 = blend(RED_COLOR, YELLOW_COLOR, clamp(visualProgress * 2.0f));            // 0..0.5
        int c2 = blend(YELLOW_COLOR, GREEN_COLOR, clamp((visualProgress - 0.5f) * 2.0f)); // 0.5..1
        int dynamicColor = (visualProgress < 0.5f) ? c1 : c2;

        // Relleno
        context.fill(x, y, x + filled, y + barHeight, withAlpha(dynamicColor, fade));

        // Rayas animadas
        int stripeW = 6;
        int stripesAlpha = (int)(90 * fade);
        int stripesColor = (stripesAlpha << 24) | (dynamicColor & 0x00FFFFFF);
        int phase = (int)((now / 30) % stripeW);
        for (int sx = x - phase; sx < x + filled; sx += stripeW) {
            context.fill(sx, y, Math.min(sx + 2, x + filled), y + barHeight, stripesColor);
        }

        // Borde + brillo superior
        drawBarBorderAndShine(context, x, y, barWidth, barHeight, fade);

        // Segmentos (10%)
        drawSegments(context, x, y, barWidth, barHeight, fade);

        // Marcador
        drawMarker(context, x, y, barWidth, barHeight, visualProgress, fade);

        // Textos: porcentaje centrado y línea “roturas/total (faltan X)”
        drawTexts(context, client, x, y, barWidth, barHeight, visualProgress, fade);

        // Sonido al completar (una vez)
        if (!completedSoundPlayed && target >= 1.0f) {
            completedSoundPlayed = true;
            client.player.playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, 0.7f, 1.0f);
            client.player.playSound(SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, 0.5f, 1.2f);
        }

        // ⬅️ NUEVO: cerrar la escala
        context.getMatrices().pop();
    }

    // ====== Dibujo y helpers ======

    private void drawTexts(DrawContext ctx, MinecraftClient client,
                           int x, int y, int barWidth, int barHeight,
                           float p, float fade) {
        // Porcentaje centrado dentro de la barra con contorno
        String percentage = String.format("%d%%", (int)(p * 100));
        int percentTextWidth = client.textRenderer.getWidth(percentage);
        int percentTextX = x + (barWidth - percentTextWidth) / 2;
        int percentTextY = y + (barHeight - 8) / 2;

        int outlineColor = withAlpha(0xC0000000, fade);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                if (dx != 0 || dy != 0) {
                    ctx.drawText(client.textRenderer, percentage, percentTextX + dx, percentTextY + dy, outlineColor, true);
                }
            }
        }
        ctx.drawText(client.textRenderer, percentage, percentTextX, percentTextY, withAlpha(WHITE_COLOR, fade), true);

        // Línea principal encima de la barra: "roturas/total (faltan X)"
        int faltan = Math.max(0, total - current);
        String main = current + "/" + total + " (faltan " + faltan + ")";
        int mainW = client.textRenderer.getWidth(main);
        int mainX = x + (barWidth - mainW) / 2;
        int mainY = y - 14;

        // Sombra suave
        ctx.drawText(client.textRenderer, main, mainX + 1, mainY + 1, withAlpha(0x80000000, fade), false);
        // Texto
        ctx.drawText(client.textRenderer, main, mainX, mainY, withAlpha(LIGHT_GRAY, fade), true);
    }

    private void drawBadge(DrawContext ctx, MinecraftClient client, int sw, int y, int color, String text, float fade) {
        int textW = client.textRenderer.getWidth(text);
        int padH = 6;

        int dot = 8;
        int w = dot + padH + textW;
        int x = (sw - w) / 2;

        int dotX = x;
        int dotY = y + 2;
        ctx.fill(dotX, dotY, dotX + dot, dotY + dot, withAlpha(color, fade));
        drawRectBorder(ctx, dotX, dotY, dot, dot, withAlpha(0x99FFFFFF, fade));

        int textX = dotX + dot + padH;
        int textY = y + 2 + (dot - 8) / 2;
        ctx.drawText(client.textRenderer, text, textX, textY, withAlpha(WHITE_COLOR, fade), true);
    }

    private void drawBarBorderAndShine(DrawContext ctx, int x, int y, int w, int h, float fade) {
        drawRectBorder(ctx, x, y, w, h, withAlpha(0x88FFFFFF, fade));
        int shineH = Math.max(1, h / 2);
        ctx.fill(x + 1, y + 1, x + w - 1, y + 1 + shineH, withAlpha(0x22FFFFFF, fade));
    }

    private void drawSegments(DrawContext ctx, int x, int y, int w, int h, float fade) {
        int steps = 10;
        int stepW = w / steps;
        int line = withAlpha(0x44FFFFFF, fade);
        for (int i = 1; i < steps; i++) {
            int lx = x + i * stepW;
            ctx.fill(lx, y + 1, lx + 1, y + h - 1, line);
        }
    }

    private void drawMarker(DrawContext ctx, int x, int y, int w, int h, float p, float fade) {
        int px = x + Math.max(1, Math.min(w - 2, (int)(w * p)));
        int marker = withAlpha(0xCCFFFFFF, fade);
        ctx.fill(px - 1, y - 2, px + 1, y + h + 2, marker);      // línea
        ctx.fill(px - 2, y + h + 3, px + 2, y + h + 7, marker);  // punto
    }

    private static void drawRectBorder(DrawContext ctx, int x, int y, int w, int h, int argb) {
        ctx.fill(x, y, x + w, y + 1, argb);
        ctx.fill(x, y + h - 1, x + w, y + h, argb);
        ctx.fill(x, y, x + 1, y + h, argb);
        ctx.fill(x + w - 1, y, x + w, y + h, argb);
    }

    private static int withAlpha(int argb, float mul) {
        int a = (int) (((argb >>> 24) & 0xFF) * mul);
        a = Math.max(0, Math.min(255, a));
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    private static float clamp(float v) {
        return v < 0 ? 0 : Math.min(1, v);
    }

    private static int blend(int c1, int c2, float t) {
        t = clamp(t);
        int r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
        int r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;
        int r = (int) (r1 + (r2 - r1) * t);
        int g = (int) (g1 + (g2 - g1) * t);
        int b = (int) (b1 + (b2 - b1) * t);
        return (0xFF << 24) | (r << 16) | (g << 8) | b;
    }

    private static float lerp(float a, float b, float s) {
        return a + (b - a) * s;
    }
}
