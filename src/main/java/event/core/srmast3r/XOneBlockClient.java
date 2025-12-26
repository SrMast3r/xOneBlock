package event.core.srmast3r;

import event.core.srmast3r.client.config.HudKeybinds;
import event.core.srmast3r.client.hud.RotationHud;
import event.core.srmast3r.client.hud.TeleportOverlayHud;
import event.core.srmast3r.client.util.HudOverlayUtil;
import event.core.srmast3r.client.hud.ProgressBarHud;
import event.core.srmast3r.disaster.tornado.ModTornadoParticles;
import event.core.srmast3r.disaster.tornado.TornadoDebrisParticle;
import event.core.srmast3r.disaster.tornado.TornadoManager;
import event.core.srmast3r.disaster.tornado.TornadoParticle;
import event.core.srmast3r.entity.ModEntityRenderers; // 👈 AÑADIR
import event.core.srmast3r.network.XCorePayloadRegistry;
import event.core.srmast3r.registry.ModBlocks;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.ItemGroups;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class XOneBlockClient implements ClientModInitializer {
    public static final String MOD_ID = "xoneblock";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID + "-client");

    @Override
    public void onInitializeClient() {
        LOGGER.info("[{}-client] Inicializando cliente…", MOD_ID);

        HudKeybinds.register();

        ParticleFactoryRegistry.getInstance().register(ModTornadoParticles.TORNADO_PARTICLE, TornadoParticle.Factory::new);
        ParticleFactoryRegistry.getInstance().register(ModTornadoParticles.TORNADO_DEBRIS_PARTICLE, TornadoDebrisParticle.Factory::new);

        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            if (client.world != null) {
                TornadoManager.tickClient(client.world);
            }
        });


        HudRenderCallback.EVENT.register(new TeleportOverlayHud());
        RotationHud.register();
        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> HudOverlayUtil.render(drawContext, tickCounter));
        HudRenderCallback.EVENT.register(new ProgressBarHud());

        XCorePayloadRegistry.registerClientPayloads();

        ModEntityRenderers.register(); // 👈 AÑADIR

        LOGGER.info("[{}-client] Cliente inicializado.", MOD_ID);
    }
}
