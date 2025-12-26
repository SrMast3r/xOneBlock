package event.core.srmast3r;

import event.core.srmast3r.commands.CommandRegistry;
import event.core.srmast3r.commands.OneBlockCommands;
import event.core.srmast3r.disaster.tornado.ModTornadoParticles;
import event.core.srmast3r.disaster.tornado.TornadoManager;
import event.core.srmast3r.entity.ModEntities;
import event.core.srmast3r.item.ModItems;
import event.core.srmast3r.listener.PlayerDeathListener;
import event.core.srmast3r.listener.PlayerPickaxeListener;
import event.core.srmast3r.network.XCorePayloadRegistry;
import event.core.srmast3r.registry.ModBlocks;
import event.core.srmast3r.server.game.OneBlockManager;
import event.core.srmast3r.server.game.OneBlockPortalHook;
import event.core.srmast3r.server.game.event.EventService;
import event.core.srmast3r.util.AdventureUtil;
import event.core.srmast3r.util.ServerScheduler;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;

import net.minecraft.item.ItemGroups;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.world.ServerWorld;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class XOneBlock implements ModInitializer {
	public static final String MOD_ID = "xoneblock";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		LOGGER.info("[{}] Mod cargado correctamente.", MOD_ID);

		ModEntities.init();   // Entidades
		ModItems.init();      // Ítems
		ModBlocks.initialize();

		ItemGroupEvents
				.modifyEntriesEvent(ItemGroups.BUILDING_BLOCKS)
				.register(entries -> entries.add(ModBlocks.LUCKY_BLOCK.asItem()));

		ModTornadoParticles.register();

		ServerTickEvents.START_SERVER_TICK.register(server -> {
			server.getWorlds().forEach(world -> {
				if (world instanceof ServerWorld serverWorld) {
					TornadoManager.tickServer(serverWorld);
				}
			});
		});

		PlayerPickaxeListener.init();

		XCorePayloadRegistry.registerServerPayloads();

		OneBlockCommands.register();
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			CommandRegistry.registerAll(dispatcher);
		});

		ServerLifecycleEvents.SERVER_STARTED.register(this::onServerStarted);
		ServerLifecycleEvents.SERVER_STOPPING.register(this::onServerStopping);

		OneBlockManager.bootstrap();

		OneBlockPortalHook.bootstrap();

	}

	private void onServerStarted(MinecraftServer server) {
		LOGGER.info("[{}] Iniciando utilidades…", MOD_ID);

		AdventureUtil.init(server);
		ServerScheduler.init();
		EventService.init(server);

		OneBlockManager.onServerStart(server);

		PlayerDeathListener.register();

	}

	private void onServerStopping(MinecraftServer server) {
		OneBlockManager.onServerStopping();
	}
}
