package event.core.srmast3r.client.state;

import event.core.srmast3r.network.payload.GameStatePayload;

public final class ClientGameState {

    private static volatile boolean active = false;

    private ClientGameState() {}

    public static void update(GameStatePayload payload) {
        active = payload.active();
    }

    public static boolean isActive() {
        return active;
    }
}
