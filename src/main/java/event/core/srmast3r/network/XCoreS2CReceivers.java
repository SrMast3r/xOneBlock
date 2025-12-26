package event.core.srmast3r.network;

import event.core.srmast3r.client.hud.TeleportOverlayHud;
import event.core.srmast3r.client.state.ClientEventState;
import event.core.srmast3r.client.state.ClientGameState;
import event.core.srmast3r.client.state.ClientTimerState;
import event.core.srmast3r.client.util.HudOverlayUtil;
import event.core.srmast3r.client.util.MiniMessageUtil;
import event.core.srmast3r.client.hud.ProgressBarHud;
import event.core.srmast3r.client.util.MovementLockUtil;
import event.core.srmast3r.client.util.network.HudMessagePayload;
import event.core.srmast3r.client.util.network.ProgressBarPayload;
import event.core.srmast3r.network.payload.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Receivers del lado cliente para payloads S2C. */
final class XCoreS2CReceivers {
    private XCoreS2CReceivers() {}

    private static final Pattern SCALE_TAG = Pattern.compile("^\\s*<scale:([0-9]+(?:\\.[0-9]+)?)>\\s*");

    static void register() {
        // ===== HUD Message (S2C) =====
        ClientPlayNetworking.registerGlobalReceiver(HudMessagePayload.ID, (payload, context) -> {
            var client = context.client();
            if (client == null) return;

            client.execute(() -> {
                if (payload.remove()) {
                    if (payload.id() != null) HudOverlayUtil.clearMessage(payload.id());
                    return;
                }

                boolean showBg    = payload.showBackground() == null ? true  : payload.showBackground();
                float   baseScale = payload.scale()          == null ? 1.0f  : payload.scale();
                boolean anim      = payload.animation()      == null ? false : payload.animation();

                HudOverlayUtil.Position[] vals = HudOverlayUtil.Position.values();
                int idx = payload.positionOrdinal();
                if (idx < 0 || idx >= vals.length) idx = HudOverlayUtil.Position.TOP_LEFT.ordinal();
                HudOverlayUtil.Position pos = vals[idx];

                String raw = payload.message();
                String[] rawLines = raw.split("\n", -1);
                Map<Integer, Float> lineScales = new HashMap<>();
                StringBuilder cleaned = new StringBuilder();

                for (int i = 0; i < rawLines.length; i++) {
                    String line = rawLines[i];
                    Matcher m = SCALE_TAG.matcher(line);
                    if (m.find()) {
                        float absScale = clampScale(parseFloatSafe(m.group(1), baseScale));
                        lineScales.put(i, absScale);
                        line = line.substring(m.end());
                    }
                    if (i > 0) cleaned.append('\n');
                    cleaned.append(line);
                }

                Text text = MiniMessageUtil.miniMessageToText(cleaned.toString());
                String id = payload.id();
                int duration = Math.max(0, payload.durationTicks());

                if (payload.isCustom()) {
                    HudOverlayUtil.showMessage(
                            id, text, duration, HudOverlayUtil.Position.CUSTOM,
                            payload.customX(), payload.customY(),
                            true, showBg, baseScale,
                            0, 0, 10, 0x88000000, anim,
                            lineScales
                    );
                } else {
                    HudOverlayUtil.showMessage(
                            id, text, duration, pos,
                            0, 0, false, showBg, baseScale,
                            0, 0, 10, 0x88000000, anim,
                            lineScales
                    );
                }
            });
        });

        ClientPlayNetworking.registerGlobalReceiver(
                GameStatePayload.PACKET_ID,
                (payload, context) -> ClientGameState.update(payload)
        );

        // ===== Event State (S2C) =====
        ClientPlayNetworking.registerGlobalReceiver(EventStatePayload.PACKET_ID, (payload, ctx) -> {
            // Actualiza estado para HUD
            ClientEventState.update(payload);

            // Debug opcional:
            // System.out.println("EVENT STATE @ " + payload.serverTimeMs() + " ms, n=" + payload.events().size());
        });

        // ===== Teleport FX (S2C) =====
        ClientPlayNetworking.registerGlobalReceiver(TeleportFXPayload.ID, (payload, context) -> {
            var client = context.client();
            if (client == null) return;
            client.execute(() -> TeleportOverlayHud.show(payload.durationMs()));
        });

        ClientPlayNetworking.registerGlobalReceiver(LockMovementPayload.ID, (payload, context) -> {
            var client = context.client();
            if (client == null) return;

            client.execute(() -> {
                MovementLockUtil.apply(payload.enabled(), payload.blockJump());
            });
        });

        // ===== Progress Bar (S2C) =====
        ClientPlayNetworking.registerGlobalReceiver(ProgressBarPayload.ID, (payload, context) -> {
            MinecraftClient client = context.client();
            if (client == null) return;
            client.execute(() -> ProgressBarHud.handlePayload(payload));
        });

        // ===== Timer Sync (S2C) =====
        ClientPlayNetworking.registerGlobalReceiver(TimerSyncPayload.ID, (payload, context) -> {
            var client = context.client();
            if (client == null) return;
            client.execute(() -> ClientTimerState.update(payload.timerId(), payload.text()));
        });
    }

    private static float parseFloatSafe(String s, float fallback) {
        try { return Float.parseFloat(s); } catch (Exception e) { return fallback; }
    }

    private static float clampScale(float s) {
        if (Float.isNaN(s) || s <= 0f) return 1.0f;
        return Math.min(s, 6.0f);
    }
}
