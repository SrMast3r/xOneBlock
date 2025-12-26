package event.core.srmast3r.client.hud;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.Identifier;

@Environment(EnvType.CLIENT)
public class TeleportOverlayHud implements HudRenderCallback {

    // ===== Estado =====
    private static boolean active = false;
    private static long startTimeMs = 0L;
    private static long totalDurationMs = 1600; // por defecto: 1.6s (400ms in, 800ms hold, 400ms out)

    // ===== Textura (namespace xoneblock) =====
    private static final Identifier VIGNETTE = Identifier.of("xoneblock", "textures/gui/teleport/vignette_mask.png");

    // ===== Tuning visual =====
    private static final float BASE_VIGNETTE = 0.35f; // opacidad máxima del viñeteado
    private static final long FADE_MS = 400L;          // duración de fade in/out

    // Forzar dibujo arriba de todo
    private static final float Z_TOP = 10_000f;

    // ===== API =====
    /** Muestra el overlay de viñeteado por el tiempo indicado (ms). */
    public static void show(long durationMs) {
        active = true;
        startTimeMs = System.currentTimeMillis();
        totalDurationMs = Math.max(durationMs, FADE_MS * 2); // al menos tiempo para in+out
    }

    public static boolean isActive() { return active; }

    @Override
    public void onHudRender(DrawContext ctx, RenderTickCounter tickCounter) {
        if (!active) return;

        long now = System.currentTimeMillis();
        long elapsed = now - startTimeMs;
        if (elapsed >= totalDurationMs) { active = false; return; }

        final MinecraftClient mc = MinecraftClient.getInstance();
        int w = mc.getWindow().getScaledWidth();
        int h = mc.getWindow().getScaledHeight();

        // ==== Calcular alpha según fase (solo vignette con fade in/out) ====
        float alphaTarget = BASE_VIGNETTE;
        float alpha;

        if (totalDurationMs <= FADE_MS * 2) {
            // Duración muy corta: triangular simétrico
            float half = totalDurationMs / 2f;
            if (elapsed <= half) {
                alpha = lerp(0f, alphaTarget, easeOutCubic(elapsed / half));
            } else {
                alpha = lerp(alphaTarget, 0f, easeOutCubic((elapsed - half) / half));
            }
        } else {
            // Fade in
            if (elapsed <= FADE_MS) {
                alpha = lerp(0f, alphaTarget, easeOutCubic(elapsed / (float)FADE_MS));
            }
            // Hold
            else if (elapsed < totalDurationMs - FADE_MS) {
                alpha = alphaTarget;
            }
            // Fade out
            else {
                long outElapsed = elapsed - (totalDurationMs - FADE_MS);
                alpha = lerp(alphaTarget, 0f, easeOutCubic(outElapsed / (float)FADE_MS));
            }
        }

        // ==== Dibujo arriba de todo ====
        RenderSystem.disableDepthTest();
        var m = ctx.getMatrices();
        m.push();
        m.translate(0, 0, Z_TOP); // asegurar que va por encima del HUD

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexProgram);

        drawFullscreenTex(ctx, VIGNETTE, w, h, 0f, 0f, 0f, clamp01(alpha));

        // Restaurar estado
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        m.pop();
    }

    // ===== Helpers =====
    private static void drawFullscreenTex(DrawContext ctx, Identifier tex, int w, int h,
                                          float r, float g, float b, float a) {
        RenderSystem.setShaderTexture(0, tex);
        RenderSystem.setShaderColor(r, g, b, a);
        ctx.drawTexture(tex, 0, 0, 0, 0, w, h, w, h);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    // Easing & util
    private static float clamp01(float v){ return Math.max(0f, Math.min(1f, v)); }
    private static float lerp(float a,float b,float t){ return a + (b-a)*clamp01(t); }
    private static float easeOutCubic(float x){ x=clamp01(x); return 1f - (float)Math.pow(1f-x,3); }
}
