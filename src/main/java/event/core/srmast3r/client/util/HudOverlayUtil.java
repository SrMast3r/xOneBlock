package event.core.srmast3r.client.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class HudOverlayUtil {
    private static final MinecraftClient client = MinecraftClient.getInstance();
    private static final Map<String, OverlayEntry> overlays = new LinkedHashMap<>();

    private static final int PADDING = 10;
    private static final int MAX_OVERLAYS_PER_POSITION = 8; // ya no se usa para stack, lo dejamos por compat
    private static final int LINE_SPACING = 2;
    private static final int FADE_DURATION_TICKS = 10;

    // Duración del slide-in (despliegue)
    private static final int ANIM_IN_TICKS = 12;

    // Espaciados para auto-layout
    private static final int LAYOUT_GAP_X = 8;
    private static final int LAYOUT_GAP_Y = 6;

    public enum Position {
        TOP_LEFT(true), TOP_CENTER(true), TOP_RIGHT(true),
        MIDDLE_LEFT(true), MIDDLE_CENTER(true), MIDDLE_RIGHT(true),
        BOTTOM_LEFT(true), BOTTOM_CENTER(true), BOTTOM_RIGHT(true),
        ACTION_BAR(false), CUSTOM(false);

        private final boolean stackable;
        Position(boolean stackable) { this.stackable = stackable; }
        public boolean isStackable() { return stackable; }
    }

    public record OverlayEntry(
            String id, Text message,
            int ticksRemaining,      // tiempo que falta
            int totalTicks,          // tiempo total inicial
            int ageTicks,            // ticks vividos (para animaciones)
            Position position,
            int customX, int customY, boolean isPercentagePosition, boolean showBackground,
            float scale, int verticalOffset, int horizontalOffset, int backgroundPadding,
            int backgroundColor, boolean animation,
            Map<Integer, Float> lineScaleOverrides
    ) {}

    // -------- API pública --------

    public static void showMessage(String id, Text message, int durationTicks, Position position,
                                   int x, int y, boolean isPercentagePosition, boolean showBackground,
                                   float scale, int verticalOffset, int horizontalOffset,
                                   int backgroundPadding, int backgroundColor, boolean animation) {
        showMessage(id, message, durationTicks, position, x, y, isPercentagePosition, showBackground,
                scale, verticalOffset, horizontalOffset, backgroundPadding, backgroundColor, animation, null);
    }

    public static void showMessage(String id, Text message, int durationTicks, Position position,
                                   int x, int y, boolean isPercentagePosition, boolean showBackground,
                                   float scale, int verticalOffset, int horizontalOffset,
                                   int backgroundPadding, int backgroundColor, boolean animation,
                                   Map<Integer, Float> lineScaleOverrides) {
        String finalId = (id == null) ? "auto_" + System.nanoTime() : id;
        if (Float.isNaN(scale) || scale <= 0f) scale = 1.0f;

        // === NUEVO COMPORTAMIENTO: reemplazar SIEMPRE al anterior en la misma Position (excepto CUSTOM) ===
        if (position != Position.CUSTOM) {
            replaceAllAt(position);
        } else {
            // Para CUSTOM mantenemos por ID. Si quieres que también reemplace por ID:
            // overlays.entrySet().removeIf(e -> e.getKey().equals(finalId));
        }

        int cx = x, cy = y;
        boolean isPct = isPercentagePosition && position == Position.CUSTOM;
        if (isPct) {
            cx = clampInt(x, 0, 100);
            cy = clampInt(y, 0, 100);
        }

        int total = (durationTicks <= 0) ? 1 : durationTicks;
        overlays.put(finalId, new OverlayEntry(
                finalId, message,
                durationTicks,              // ticksRemaining
                total,                      // totalTicks
                0,                          // ageTicks (empieza en 0)
                position,
                cx, cy, isPercentagePosition, showBackground, scale,
                verticalOffset, horizontalOffset, backgroundPadding, backgroundColor, animation,
                lineScaleOverrides == null ? Map.of() : Map.copyOf(lineScaleOverrides)
        ));
    }

    public static void showMessage(Text message, int durationTicks, Position position) {
        showMessage(null, message, durationTicks, position, 0,0,false,true,1.0f, 0,0, PADDING, 0x88000000, false);
    }

    public static void showStackedMessage(Text message, int durationTicks, Position position) {
        int offset = calculateStackOffset(position);
        showMessage(null, message, durationTicks, position, 0, offset, false, true, 1.0f, offset, 0, PADDING, 0x88000000, false);
    }

    public static void showPermanentMessage(String id, Text message, Position position) {
        // Permanece para siempre; igual se animará porque ageTicks aumenta
        showMessage(id, message, Integer.MAX_VALUE, position, 0,0,false,true,1.0f, 0,0, PADDING, 0x88000000, false);
    }

    public static void showAnimatedMessage(String id, Text message, int durationTicks, Position position,
                                           int x, int y, boolean isPercentagePosition, boolean showBackground,
                                           float scale, Boolean animation) {
        showMessage(id, message, durationTicks, position, x, y, isPercentagePosition, showBackground, scale, 0,0, PADDING, 0x88000000, animation != null && animation);
    }

    // -------- render --------
    public static void render(DrawContext context, RenderTickCounter tickCounter) {
        if (client == null || client.player == null || overlays.isEmpty()) return;
        int screenWidth = client.getWindow().getScaledWidth();
        int screenHeight = client.getWindow().getScaledHeight();

        overlays.entrySet().removeIf(e -> !e.getKey().startsWith("perm_") && e.getValue().ticksRemaining() <= 0);

        // === PRE-LAYOUT POR POSICIÓN PARA EVITAR SUPERPOSICIONES ===
        Map<Position, List<OverlayEntry>> byPos = overlays.values().stream()
                .collect(java.util.stream.Collectors.groupingBy(OverlayEntry::position, LinkedHashMap::new, java.util.stream.Collectors.toList()));

        Map<String, java.awt.Rectangle> computedRects = new LinkedHashMap<>();

        for (Map.Entry<Position, List<OverlayEntry>> bucket : byPos.entrySet()) {
            Position pos = bucket.getKey();
            List<OverlayEntry> list = bucket.getValue();

            if (!pos.isStackable()) {
                for (OverlayEntry entry : list) {
                    LayoutBox box = measureEntry(entry, screenWidth, screenHeight);
                    java.awt.Rectangle rect = new java.awt.Rectangle(box.x, box.y, box.w, box.h);
                    computedRects.put(entry.id(), rect);
                }
                continue;
            }

            int cursorY;
            boolean centerX = (pos == Position.TOP_CENTER || pos == Position.MIDDLE_CENTER || pos == Position.BOTTOM_CENTER);

            int baseX = switch (pos) {
                case TOP_LEFT, MIDDLE_LEFT, BOTTOM_LEFT -> PADDING;
                case TOP_CENTER, MIDDLE_CENTER, BOTTOM_CENTER -> screenWidth / 2;
                case TOP_RIGHT, MIDDLE_RIGHT, BOTTOM_RIGHT -> screenWidth - PADDING;
                default -> PADDING;
            };
            int baseY = switch (pos) {
                case TOP_LEFT, TOP_CENTER, TOP_RIGHT -> PADDING;
                case MIDDLE_LEFT, MIDDLE_CENTER, MIDDLE_RIGHT -> screenHeight / 2;
                case BOTTOM_LEFT, BOTTOM_CENTER, BOTTOM_RIGHT -> screenHeight - PADDING;
                default -> PADDING;
            };

            boolean advanceDown  = (pos == Position.TOP_LEFT || pos == Position.TOP_CENTER || pos == Position.TOP_RIGHT || centerX);

            cursorY = baseY;

            int flip = 1;
            int rowMaxH = 0;

            for (OverlayEntry entry : list) {
                LayoutBox box = measureEntry(entry, screenWidth, screenHeight);

                int placeX;
                if (centerX) {
                    final int cy  = cursorY;
                    final int cy2 = cursorY + box.h;
                    final boolean emptyRow = (rowMaxH == 0)
                            && computedRects.values().stream().noneMatch(r -> intersectsRow(r, cy, cy2));

                    if (emptyRow) {
                        placeX = baseX - (box.w / 2);
                    } else {
                        int offsetX = (box.w + LAYOUT_GAP_X) * flip;
                        placeX = baseX + offsetX - (flip > 0 ? 0 : box.w);
                        flip *= -1;
                    }

                } else if (pos == Position.TOP_RIGHT || pos == Position.MIDDLE_RIGHT || pos == Position.BOTTOM_RIGHT) {
                    int startX = (rowMaxH == 0) ? baseX - box.w : (rightmost(computedRects, cursorY, cursorY + rowMaxH) - LAYOUT_GAP_X - box.w);
                    placeX = Math.max(PADDING, startX);
                } else {
                    int startX = (rowMaxH == 0) ? baseX : (leftmost(computedRects, cursorY, cursorY + rowMaxH) + LAYOUT_GAP_X);
                    placeX = Math.min(screenWidth - PADDING - box.w, startX);
                }

                if (placeX < PADDING || placeX + box.w > screenWidth - PADDING) {
                    cursorY = nextRowY(computedRects, cursorY, box.h, advanceDown);
                    rowMaxH = 0;
                    if (centerX) {
                        placeX = baseX - (box.w / 2);
                        flip = -1;
                    } else if (pos == Position.TOP_RIGHT || pos == Position.MIDDLE_RIGHT || pos == Position.BOTTOM_RIGHT) {
                        placeX = screenWidth - PADDING - box.w;
                    } else {
                        placeX = PADDING;
                    }
                }

                java.awt.Rectangle rect = new java.awt.Rectangle(placeX, alignYFor(pos, cursorY, box.h, screenHeight), box.w, box.h);
                computedRects.put(entry.id(), rect);
                rowMaxH = Math.max(rowMaxH, box.h);
            }
        }

        // === RENDER con posiciones ya resueltas ===
        for (OverlayEntry entry : List.copyOf(overlays.values())) {
            renderSingleOverlayWithRect(context, entry, computedRects.get(entry.id()));
            // Actualización: siempre incrementamos ageTicks (incluye perm_*), y solo decrementamos remaining si no es perm_.
            int newRemaining = entry.id().startsWith("perm_") ? entry.ticksRemaining() : entry.ticksRemaining() - 1;
            int newAge       = entry.ageTicks() + 1;

            overlays.put(entry.id(), new OverlayEntry(
                    entry.id(), entry.message(),
                    newRemaining, entry.totalTicks(), newAge,
                    entry.position(), entry.customX(), entry.customY(),
                    entry.isPercentagePosition(), entry.showBackground(), entry.scale(),
                    entry.verticalOffset(), entry.horizontalOffset(), entry.backgroundPadding(),
                    entry.backgroundColor(), entry.animation(), entry.lineScaleOverrides()
            ));
        }
    }

    // ====== helpers de layout/medición ======
    private record LayoutBox(int x, int y, int w, int h) {}

    private static LayoutBox measureEntry(OverlayEntry entry, int screenWidth, int screenHeight) {
        List<OrderedText> lines = client.textRenderer.wrapLines(entry.message(), Integer.MAX_VALUE);

        float base = entry.scale();
        float maxScaledWidth = 0f;
        float totalScaledHeight = 0f;
        float lineStep = client.textRenderer.fontHeight + LINE_SPACING;

        int i = 0;
        for (OrderedText line : lines) {
            float lineAbs = entry.lineScaleOverrides().getOrDefault(i, base);
            lineAbs = (lineAbs <= 0f || Float.isNaN(lineAbs)) ? 1.0f : lineAbs;
            int w = client.textRenderer.getWidth(line);
            float scaledW = w * lineAbs;
            maxScaledWidth = Math.max(maxScaledWidth, scaledW);
            totalScaledHeight += lineStep * lineAbs;
            i++;
        }

        int textWidth = Math.round(maxScaledWidth);
        int textHeight = Math.round(totalScaledHeight);

        int x = calculateXPosition(screenWidth, entry, textWidth);
        int y = calculateYPosition(screenHeight, entry, textHeight);

        int pad = entry.backgroundPadding();
        int w = textWidth + pad * 2;
        int h = textHeight + pad;
        x -= pad;
        y -= pad / 2;

        return new LayoutBox(x, y, w, h);
    }

    private static boolean intersectsRow(java.awt.Rectangle r, int y1, int y2) {
        if (r == null) return false;
        return r.y < y2 && (r.y + r.height) > y1;
    }

    private static int rightmost(Map<String, java.awt.Rectangle> rects, int y1, int y2) {
        return rects.values().stream()
                .filter(r -> intersectsRow(r, y1, y2))
                .mapToInt(r -> r.x + r.width)
                .max().orElse(PADDING);
    }

    private static int leftmost(Map<String, java.awt.Rectangle> rects, int y1, int y2) {
        return rects.values().stream()
                .filter(r -> intersectsRow(r, y1, y2))
                .mapToInt(r -> r.x)
                .min().orElse(PADDING);
    }

    private static int nextRowY(Map<String, java.awt.Rectangle> rects, int currentY, int h, boolean down) {
        int rowH = rects.values().stream()
                .filter(r -> intersectsRow(r, currentY, currentY + h))
                .mapToInt(r -> r.height)
                .max().orElse(h);
        return down ? currentY + rowH + LAYOUT_GAP_Y : currentY - rowH - LAYOUT_GAP_Y;
    }

    private static int alignYFor(Position pos, int y, int h, int screenHeight) {
        return switch (pos) {
            case MIDDLE_LEFT, MIDDLE_CENTER, MIDDLE_RIGHT -> y - (h / 2);
            case BOTTOM_LEFT, BOTTOM_CENTER, BOTTOM_RIGHT -> y - h;
            default -> y; // TOP_*
        };
    }

    private static void renderSingleOverlayWithRect(DrawContext context, OverlayEntry entry, java.awt.Rectangle rect) {
        List<OrderedText> lines = client.textRenderer.wrapLines(entry.message(), Integer.MAX_VALUE);

        float base = entry.scale();
        float maxScaledWidth = 0f;
        float totalScaledHeight = 0f;
        float lineStep = client.textRenderer.fontHeight + LINE_SPACING;

        float[] lineEffectiveScales = new float[lines.size()];
        int i = 0;
        for (OrderedText line : lines) {
            float lineAbs = entry.lineScaleOverrides().getOrDefault(i, base);
            lineAbs = (lineAbs <= 0f || Float.isNaN(lineAbs)) ? 1.0f : lineAbs;

            int w = client.textRenderer.getWidth(line);
            float scaledW = w * lineAbs;
            maxScaledWidth = Math.max(maxScaledWidth, scaledW);
            totalScaledHeight += lineStep * lineAbs;

            lineEffectiveScales[i] = lineAbs;
            i++;
        }

        int textWidth = Math.round(maxScaledWidth);
        int textHeight = Math.round(totalScaledHeight);

        // Posición base del rectángulo (pre-layout)
        int baseRectX = rect.x;
        int baseRectY = rect.y;

        // ==== ANIMACIÓN SLIDE-IN PARA TOP_CENTER ====
        int drawRectY = baseRectY;
        if (entry.animation() && entry.position() == Position.TOP_CENTER) {
            float t = Math.min(1.0f, entry.ageTicks() / (float) ANIM_IN_TICKS);
            t = easeOutCubic(t);
            int startY = -rect.height - PADDING; // fuera de pantalla por arriba
            drawRectY = Math.round(lerp(startY, baseRectY, t));
        }

        int x = baseRectX + entry.backgroundPadding();
        int y = drawRectY + entry.backgroundPadding() / 2;

        int textAlpha = 255;
        if (entry.animation() && entry.ticksRemaining() < FADE_DURATION_TICKS && entry.ticksRemaining() != Integer.MAX_VALUE) {
            textAlpha = (int)((entry.ticksRemaining()/(float)FADE_DURATION_TICKS)*255);
            textAlpha = Math.max(0, Math.min(255, textAlpha));
        }
        int textColor = (textAlpha << 24) | 0xFFFFFF;

        int bgColor = entry.backgroundColor();
        if (entry.animation() && entry.ticksRemaining() < FADE_DURATION_TICKS && entry.ticksRemaining() != Integer.MAX_VALUE) {
            int baseAlpha = (entry.backgroundColor() >> 24) & 0xFF;
            int fadeAlpha = (int)((entry.ticksRemaining()/(float)FADE_DURATION_TICKS)*baseAlpha);
            fadeAlpha = Math.max(0, Math.min(255, fadeAlpha));
            bgColor = (fadeAlpha << 24) | (entry.backgroundColor() & 0x00FFFFFF);
        }

        if (entry.showBackground()) {
            context.fill(baseRectX, drawRectY, baseRectX + rect.width, drawRectY + rect.height, bgColor);
        }

        float yCursor = y;
        i = 0;
        for (OrderedText line : lines) {
            float s = lineEffectiveScales[i];
            int unscaledW = client.textRenderer.getWidth(line);
            int centeredX = Math.round((textWidth - unscaledW * s) / 2f);

            context.getMatrices().push();
            context.getMatrices().translate(x + centeredX, yCursor, 0);
            context.getMatrices().scale(s, s, 1.0f);
            context.drawTextWithShadow(client.textRenderer, line, 0, 0, textColor);
            context.getMatrices().pop();

            yCursor += (client.textRenderer.fontHeight + LINE_SPACING) * s;
            i++;
        }
    }

    // posiciones correctas
    private static int calculateXPosition(int screenWidth, OverlayEntry entry, int textWidth) {
        if (entry.position() == Position.CUSTOM) {
            if (entry.isPercentagePosition()) {
                int pctX = clampInt(entry.customX(), 0, 100);
                return Math.round((pctX / 100f) * screenWidth - (textWidth / 2f));
            } else {
                return entry.customX();
            }
        }
        int baseX = switch (entry.position()) {
            case TOP_LEFT, MIDDLE_LEFT, BOTTOM_LEFT -> entry.backgroundPadding();
            case TOP_CENTER, MIDDLE_CENTER, BOTTOM_CENTER, ACTION_BAR -> (screenWidth - textWidth) / 2;
            case TOP_RIGHT, MIDDLE_RIGHT, BOTTOM_RIGHT -> screenWidth - textWidth - entry.backgroundPadding();
            default -> 0;
        };
        return baseX + entry.horizontalOffset();
    }

    private static int calculateYPosition(int screenHeight, OverlayEntry entry, int textHeight) {
        if (entry.position() == Position.CUSTOM) {
            if (entry.isPercentagePosition()) {
                int pctY = clampInt(entry.customY(), 0, 100);
                return Math.round((pctY / 100f) * screenHeight - (textHeight / 2f));
            } else {
                return entry.customY();
            }
        }
        int baseY = switch (entry.position()) {
            case TOP_LEFT, TOP_CENTER, TOP_RIGHT -> entry.backgroundPadding();
            case MIDDLE_LEFT, MIDDLE_CENTER, MIDDLE_RIGHT -> (screenHeight - textHeight) / 2;
            case BOTTOM_LEFT, BOTTOM_CENTER, BOTTOM_RIGHT -> screenHeight - textHeight - entry.backgroundPadding();
            case ACTION_BAR -> screenHeight - 57 - textHeight;
            default -> 0;
        };
        return baseY + entry.verticalOffset();
    }

    private static int calculateStackOffset(Position position) {
        if (!position.isStackable()) return 0;
        return (int) overlays.values().stream()
                .filter(e -> e.position() == position)
                .count() * (client.textRenderer.fontHeight + LINE_SPACING + 2);
    }

    // Gestión pública
    public static void clearMessage(String id) { overlays.remove(id); }
    public static void removeById(String id) { clearMessage(id); }
    public static void clearAllMessages() { overlays.clear(); }
    public static void clearPositionMessages(Position position) {
        overlays.entrySet().removeIf(e -> e.getValue().position() == position);
    }
    public static boolean hasMessage(String id) { return overlays.containsKey(id); }
    public static int getMessageCount() { return overlays.size(); }
    public static int getMessageCountForPosition(Position position) {
        return (int) overlays.values().stream().filter(e -> e.position() == position).count();
    }

    // ---- helpers ----
    private static void replaceAllAt(Position pos) {
        overlays.entrySet().removeIf(e -> e.getValue().position() == pos);
    }

    private static int clampInt(int v, int min, int max) {
        return (v < min) ? min : (v > max) ? max : v;
    }
    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }
    private static float easeOutCubic(float t) {
        float u = 1.0f - t;
        return 1.0f - (u * u * u);
    }
}
