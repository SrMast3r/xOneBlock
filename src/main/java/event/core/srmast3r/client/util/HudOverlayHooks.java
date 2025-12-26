package event.core.srmast3r.client.util;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

public final class HudOverlayHooks {
    private HudOverlayHooks() {}

    public static void register() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            HudOverlayUtil.clearAllMessages();
        });


        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            HudOverlayUtil.clearAllMessages();
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            HudOverlayUtil.clearAllMessages();
        });
    }
}
