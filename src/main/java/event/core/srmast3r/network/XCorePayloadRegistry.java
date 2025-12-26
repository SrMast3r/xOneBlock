package event.core.srmast3r.network;

import event.core.srmast3r.client.util.network.HudMessagePayload;
import event.core.srmast3r.client.util.network.ProgressBarPayload;
import event.core.srmast3r.network.payload.*;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

/**
 * Registro de tipos y receivers para los payloads del sistema HUD / ProgressBar.
 * Seguro contra doble registro (usa flag interno).
 */
public final class XCorePayloadRegistry {
    private XCorePayloadRegistry() {}

    // Evita registrar los tipos más de una vez (tanto en server como en client)
    private static volatile boolean TYPES_DONE = false;

    /** Registra los tipos de payload (solo una vez por JVM). */
    private static void registerCommonTypesOnce() {
        if (TYPES_DONE) return;
        TYPES_DONE = true;

        // Asegúrate de que los IDs de payload usen tu namespace real
        PayloadTypeRegistry.playS2C().register(HudMessagePayload.ID, HudMessagePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(ProgressBarPayload.ID, ProgressBarPayload.CODEC);

        PayloadTypeRegistry.playS2C().register(TeleportFXPayload.ID, TeleportFXPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(EventStatePayload.PACKET_ID, EventStatePayload.CODEC);

        PayloadTypeRegistry.playS2C().register(GameStatePayload.PACKET_ID, GameStatePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(LockMovementPayload.ID, LockMovementPayload.CODEC);


        // ⬇️ Tipo para sincronizar el texto del timer (S2C)
        PayloadTypeRegistry.playS2C().register(TimerSyncPayload.ID, TimerSyncPayload.CODEC);
    }

    /** Llamar desde el ModInitializer (lado servidor o común). */
    public static void registerServerPayloads() {
        registerCommonTypesOnce();
        // Nada de receivers aquí (solo tipos).
    }

    /** Llamar desde el ClientModInitializer (lado cliente). */
    public static void registerClientPayloads() {
        registerCommonTypesOnce();
        // Registrar solamente los receivers del lado cliente.
        XCoreS2CReceivers.register();
    }
}
