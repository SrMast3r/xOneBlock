package event.core.srmast3r.mixin.client;

import com.mojang.authlib.GameProfile;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.gui.hud.PlayerListHud;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.scoreboard.ReadableScoreboardScore;
import net.minecraft.scoreboard.ScoreHolder;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.GameMode;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Comparator;
import java.util.List;

@Environment(EnvType.CLIENT)
@Mixin(PlayerListHud.class)
public abstract class PlayerListModernMixin {

    // ---------- vanilla shadows ----------
    @Shadow @Final private MinecraftClient client;
    @Shadow @Final private InGameHud inGameHud;
    @Shadow @Nullable private Text footer;
    @Shadow @Nullable private Text header;
    @Shadow @Final private static Comparator<PlayerListEntry> ENTRY_ORDERING;
    @Shadow protected abstract Text getPlayerName(PlayerListEntry entry);

    // ---------- escalado global ----------
    @Unique private static final float UI_SCALE   = 0.88f; // tamaño general
    @Unique private static final float TEXT_SCALE = 0.92f; // tamaño de texto

    @Unique private static int s(int v) { return Math.max(1, Math.round(v * UI_SCALE)); }
    @Unique private int wScaled(String s) { return Math.round(this.client.textRenderer.getWidth(s) * TEXT_SCALE); }
    @Unique private int hScaled() { return Math.round(this.client.textRenderer.fontHeight * TEXT_SCALE); }

    // ---------- layout (compacto, con ancho fijo de "Jugadores") ----------
    @Unique private static final int ROW_H   = s(18);
    @Unique private static final int AVATAR  = s(14);
    @Unique private static final int PAD_Y   = s(8);
    @Unique private static final int MAX_ROWS = 20;

    // Gutters / separaciones
    @Unique private static final int OUTER_GUTTER_X = s(4);
    @Unique private static final int CELL_GAP       = s(6);
    @Unique private static final int CELL_PAD_X     = s(6);
    @Unique private static final int CELL_GUTTER_Y  = s(3);
    @Unique private static final int ROW_LINE       = 0x66000000;

    // Ancho de columnas derechas (cajitas)
    @Unique private static final int COL_PING  = s(52);
    @Unique private static final int COL_K     = s(30);
    @Unique private static final int COL_A     = s(30);
    @Unique private static final int COL_CP    = s(38);
    @Unique private static final int COL_SCORE = s(52);

    // NUEVO: tope de ancho para la celda "Jugadores" (¡más corta!)
    @Unique private static final int NAME_W_TARGET = s(220); // ← “aprox. la mitad”
    @Unique private static final int NAME_W_MIN    = s(120); // ancho mínimo
    @Unique private static final int NAME_W_MAX    = s(260); // ancho máximo opcional

    // ---------- palette ----------
    @Unique private static final int HEADER_A = 0xE00F0F0E;
    @Unique private static final int HEADER_B = 0xE01B1A17;
    @Unique private static final int TEXT_HEADER = 0xFFCFCFCF;

    @Unique private static final int ROW_ODD_A  = 0x00100E0B;
    @Unique private static final int ROW_ODD_B  = 0x002A2218;
    @Unique private static final int ROW_EVEN_A = 0x0014110D;
    @Unique private static final int ROW_EVEN_B = 0x0033271B;

    @Unique private static final int CELL_BG        = 0x1A151511;
    @Unique private static final int CELL_BORDER    = 0x262C2A25;
    @Unique private static final int H_CELL_BG      = 0x2020201C;
    @Unique private static final int H_CELL_BORDER  = 0x3A2C2A25;

    @Unique private static final int NAME_ACCENT = 0xFFD8CF7B;
    @Unique private static final int STAT_ACCENT = 0xFFA8AF6A;

    @Unique private static final String NAME_PREFIX = "不 ";

    // ---------- render ----------
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void xcore$renderModern(DrawContext ctx, int screenWidth, Scoreboard sb, @Nullable ScoreboardObjective ignored, CallbackInfo ci) {
        if (this.client.player == null || this.client.player.networkHandler == null) return;

        List<PlayerListEntry> entries = this.client.player.networkHandler
                .getListedPlayerListEntries()
                .stream()
                .sorted(ENTRY_ORDERING)
                .limit(MAX_ROWS)
                .toList();
        if (entries.isEmpty()) { ci.cancel(); return; }

        // Objetivos: K / A / CP / SCORE
        ScoreboardObjective objKills   = orObjective(sb, "kills", "bajas", "k");
        ScoreboardObjective objAssists = orObjective(sb, "assists", "asistencias", "a");
        ScoreboardObjective objCp      = orObjective(sb, "cp", "captures", "capturas");
        ScoreboardObjective objScore   = orObjective(sb, "score", "points", "puntaje", "puntos");

        // --- Cálculo del ancho total (interior) usando un ancho fijo para "Jugadores"
        int rightColsW = COL_PING + COL_K + COL_A + COL_CP + COL_SCORE + CELL_GAP * 5;
        int innerAvailMax = Math.min(screenWidth - s(40), s(680)) - OUTER_GUTTER_X * 2;
        int nameCellW = MathHelper.clamp(NAME_W_TARGET, NAME_W_MIN, Math.max(NAME_W_MIN, Math.min(NAME_W_MAX, innerAvailMax - rightColsW)));

        int innerUsed = nameCellW + rightColsW;                // ancho interior exacto que usaremos
        int panelW    = innerUsed + OUTER_GUTTER_X * 2;        // ancho del panel con gutters

        // Bordes del panel centrado
        int rightEdge = screenWidth / 2 + panelW / 2 - OUTER_GUTTER_X;
        int leftEdge  = screenWidth / 2 - panelW / 2 + OUTER_GUTTER_X;

        // Posiciones de columnas (de izquierda a derecha)
        int nameCellLeft = leftEdge;
        int colPingX = nameCellLeft + nameCellW + CELL_GAP;
        int colKX    = colPingX + COL_PING + CELL_GAP;
        int colAX    = colKX    + COL_K    + CELL_GAP;
        int colCpX   = colAX    + COL_A    + CELL_GAP;
        int colScoreX= colCpX   + COL_CP   + CELL_GAP;

        // HEADER -------------------------------------------------------
        int headerH = s(22);
        int headerTop = PAD_Y;
        ctx.fillGradient(leftEdge, headerTop, rightEdge, headerTop + headerH, HEADER_A, HEADER_B);

        int hY = headerTop + CELL_GUTTER_Y - 1;
        int hH = headerH - (CELL_GUTTER_Y - 1) * 2;

        drawHeaderCell(ctx, nameCellLeft, hY, nameCellW, hH);
        drawHeaderCell(ctx, colPingX,     hY, COL_PING,  hH);
        drawHeaderCell(ctx, colKX,        hY, COL_K,     hH);
        drawHeaderCell(ctx, colAX,        hY, COL_A,     hH);
        drawHeaderCell(ctx, colCpX,       hY, COL_CP,    hH);
        drawHeaderCell(ctx, colScoreX,    hY, COL_SCORE, hH);

        int ty = headerTop + (headerH - hScaled()) / 2;
        drawText(ctx, "Jugadores", nameCellLeft + CELL_PAD_X, ty, TEXT_HEADER);
        centerHeader(ctx, "Latencia",  colPingX,  COL_PING,  ty, TEXT_HEADER);
        centerHeader(ctx, "K",         colKX,     COL_K,     ty, TEXT_HEADER);
        centerHeader(ctx, "A",         colAX,     COL_A,     ty, TEXT_HEADER);
        centerHeader(ctx, "CP",        colCpX,    COL_CP,    ty, TEXT_HEADER);
        centerHeader(ctx, "SCORE",     colScoreX, COL_SCORE, ty, TEXT_HEADER);

        // ROWS ---------------------------------------------------------
        int rowY = headerTop + headerH;
        boolean encrypted = this.client.isInSingleplayer()
                || this.client.getNetworkHandler().getConnection().isEncrypted();

        for (int i = 0; i < entries.size(); i++) {
            PlayerListEntry ple = entries.get(i);
            int rowTop = rowY + i * ROW_H;

            ctx.fill(leftEdge, rowTop, rightEdge, rowTop + 1, ROW_LINE);
            ctx.fill(leftEdge, rowTop + ROW_H - 1, rightEdge, rowTop + ROW_H, ROW_LINE);

            int c1 = (i % 2 == 0) ? ROW_ODD_A : ROW_EVEN_A;
            int c2 = (i % 2 == 0) ? ROW_ODD_B : ROW_EVEN_B;
            ctx.fillGradient(leftEdge, rowTop + 1, rightEdge, rowTop + ROW_H - 1, c1, c2);

            int cy = rowTop + CELL_GUTTER_Y;
            int ch = ROW_H - CELL_GUTTER_Y * 2;

            // celdas
            drawCell(ctx, nameCellLeft, cy, nameCellW, ch);
            drawCell(ctx, colPingX,     cy, COL_PING,  ch);
            drawCell(ctx, colKX,        cy, COL_K,     ch);
            drawCell(ctx, colAX,        cy, COL_A,     ch);
            drawCell(ctx, colCpX,       cy, COL_CP,    ch);
            drawCell(ctx, colScoreX,    cy, COL_SCORE, ch);

            // avatar + nombre (con elipsis si no cabe)
            int ax = nameCellLeft + CELL_PAD_X;
            int ay = rowTop + (ROW_H - AVATAR) / 2;
            drawHead(ctx, ple, ax, ay, encrypted);

            Text base = getPlayerName(ple);
            MutableText name = Text.literal(NAME_PREFIX).append(base.copy());
            if (ple.getGameMode() == GameMode.SPECTATOR) {
                name = name.styled(sx -> sx.withItalic(true));
            }

            int nameX = ax + AVATAR + s(6);
            int nameY = rowTop + (ROW_H - hScaled()) / 2;

            // espacio disponible para el texto dentro de la celda "Jugadores"
            int maxNamePx = nameCellW - (nameX - nameCellLeft) - s(6); // padding derecho suave
            String trimmed = ellipsize(name.getString(), Math.max(s(40), maxNamePx));

            drawTextScaled(ctx, Text.literal(trimmed).setStyle(name.getStyle()), nameX, nameY, NAME_ACCENT, TEXT_SCALE);

            // stats
            String pingStr = String.valueOf(Math.max(0, ple.getLatency()));
            int k  = readScore(sb, objKills,   ple);
            int a  = readScore(sb, objAssists, ple);
            int cp = readScore(sb, objCp,      ple);
            int sc = readScore(sb, objScore,   ple);

            drawCentered(ctx, pingStr, colPingX, rowTop, COL_PING,  STAT_ACCENT);
            drawCentered(ctx, String.valueOf(k),  colKX,     rowTop, COL_K,     STAT_ACCENT);
            drawCentered(ctx, String.valueOf(a),  colAX,     rowTop, COL_A,     STAT_ACCENT);
            drawCentered(ctx, String.valueOf(cp), colCpX,    rowTop, COL_CP,    STAT_ACCENT);
            drawCentered(ctx, String.valueOf(sc), colScoreX, rowTop, COL_SCORE, STAT_ACCENT);
        }

        ci.cancel(); // bloqueamos el render vanilla
    }

    // ---------- helpers ----------
    @Unique
    private static ScoreboardObjective orObjective(Scoreboard sb, String... names) {
        for (String n : names) {
            ScoreboardObjective o = sb.getNullableObjective(n);
            if (o != null) return o;
        }
        return null;
    }

    @Unique
    private static int readScore(Scoreboard sb, @Nullable ScoreboardObjective obj, PlayerListEntry ple) {
        if (obj == null) return 0;
        ScoreHolder holder = ScoreHolder.fromProfile(ple.getProfile());
        ReadableScoreboardScore s = sb.getScore(holder, obj);
        return s != null ? s.getScore() : 0;
    }

    // ---- texto (con escala) ----
    @Unique
    private void drawText(DrawContext ctx, String s, int x, int y, int color) {
        drawTextScaled(ctx, Text.literal(s), x, y, color, TEXT_SCALE);
    }

    @Unique
    private void centerHeader(DrawContext ctx, String s, int left, int w, int y, int color) {
        int xo = left + (w - wScaled(s)) / 2;
        drawText(ctx, s, xo, y, color);
    }

    @Unique
    private void drawCentered(DrawContext ctx, String s, int left, int rowTop, int w, int color) {
        int xo = left + (w - wScaled(s)) / 2;
        int yo = rowTop + (ROW_H - hScaled()) / 2;
        drawTextScaled(ctx, Text.literal(s), xo, yo, color, TEXT_SCALE);
    }

    @Unique
    private void drawTextScaled(DrawContext ctx, Text text, float x, float y, int color, float scale) {
        var matrices = ctx.getMatrices();
        matrices.push();
        matrices.translate(x, y, 0);
        matrices.scale(scale, scale, 1.0f);
        ctx.drawTextWithShadow(this.client.textRenderer, text, 0, 0, color);
        matrices.pop();
    }

    // ---- elipsis para nombres largos ----
    @Unique
    private String ellipsize(String s, int maxPx) {
        if (this.client.textRenderer.getWidth(s) <= maxPx) return s;
        String dots = "…";
        int lo = 0, hi = s.length();
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            String sub = s.substring(0, mid) + dots;
            if (this.client.textRenderer.getWidth(sub) <= maxPx) lo = mid + 1; else hi = mid;
        }
        int cut = Math.max(0, lo - 1);
        return (cut <= 0) ? dots : s.substring(0, cut) + dots;
    }

    // ---- celdas/headers ----
    @Unique
    private void drawCell(DrawContext ctx, int x, int y, int w, int h) {
        ctx.fill(x, y, x + w, y + h, CELL_BG);
        ctx.fill(x, y, x + w, y + 1, CELL_BORDER);
        ctx.fill(x, y + h - 1, x + w, y + h, CELL_BORDER);
        ctx.fill(x, y, x + 1, y + h, CELL_BORDER);
        ctx.fill(x + w - 1, y, x + w, y + h, CELL_BORDER);
    }

    @Unique
    private void drawHeaderCell(DrawContext ctx, int x, int y, int w, int h) {
        ctx.fill(x, y, x + w, y + h, H_CELL_BG);
        ctx.fill(x, y, x + w, y + 1, H_CELL_BORDER);
        ctx.fill(x, y + h - 1, x + w, y + h, H_CELL_BORDER);
        ctx.fill(x, y, x + 1, y + h, H_CELL_BORDER);
        ctx.fill(x + w - 1, y, x + w, y + h, H_CELL_BORDER);
    }

    // ---- avatar ----
    @Unique
    private void drawHead(DrawContext ctx, PlayerListEntry entry, int x, int y, boolean secure) {
        GameProfile profile = entry.getProfile();
        boolean flip = false;
        boolean hat  = true;
        if (secure) {
            PlayerEntity p = this.client.world != null ? this.client.world.getPlayerByUuid(profile.getId()) : null;
            flip = p != null && LivingEntityRenderer.shouldFlipUpsideDown(p);
            hat  = p != null && p.isPartVisible(PlayerModelPart.HAT);
        }
        PlayerSkinDrawer.draw(ctx, entry.getSkinTextures().texture(), x, y, AVATAR, hat, flip);
    }
}
