// src/main/java/event/core/srmast3r/listener/PlayerPickaxeListener.java
package event.core.srmast3r.listener;

import event.core.srmast3r.server.game.OneBlockManager;
import event.core.srmast3r.server.game.event.EventService;
import event.core.srmast3r.util.AdventureUtil;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

import gravity_changer.api.GravityChangerAPI;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.context.LootContextParameterSet;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/**
 * PlayerPickaxeListener (Fabric 1.21.1)
 * - Autoloot global: todo lo minado entra directo al inventario.
 * - Remanentes (si no hay espacio) se sueltan con la misma gravedad del jugador.
 * - Hook central de ruptura OneBlock en handlePlayerBrokeBlock(...).
 * - Integrado con el sistema de eventos:
 *     - Si el evento "double_drops" está activo → todos los drops se multiplican ×2.
 * - Añadido:
 *     - Sonido satisfactorio bajo volumen cuando el jugador recibe al menos 1 ítem en el inventario.
 */
public final class PlayerPickaxeListener {

    private PlayerPickaxeListener() {}

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTED.register(server ->
                PlayerBlockBreakEvents.BEFORE.register(PlayerPickaxeListener::onBreakBefore)
        );
    }

    private static boolean onBreakBefore(net.minecraft.world.World w,
                                         net.minecraft.entity.player.PlayerEntity player,
                                         BlockPos pos,
                                         BlockState state,
                                         BlockEntity be) {
        if (w.isClient || !(player instanceof ServerPlayerEntity sp) || !(w instanceof ServerWorld world)) {
            return true; // cliente o no-Server: vanilla
        }

        // En creativo no hay drops igualmente; deja vanilla
        if (sp.isCreative()) {
            return true;
        }

        // ==========================
        // 1) ¿Evento "double_drops" activo?
        // ==========================
        boolean doubleDropsActive = false;
        MinecraftServer server = world.getServer();
        if (server != null) {
            try {
                EventService.ensureInitialized(server);
                var mgr = EventService.getManager();
                doubleDropsActive = mgr.isActive("double_drops");
            } catch (Exception ignored) {
                // En caso de que aún no esté inicializado o haya algo raro,
                // simplemente no aplicamos x2 y seguimos como normal.
            }
        }

        // ==========================
        // 2) AUTOPICKUP PARA CUALQUIER HERRAMIENTA O MANO
        // ==========================
        ItemStack tool = sp.getMainHandStack();

        LootContextParameterSet.Builder ctxBuilder = new LootContextParameterSet.Builder(world)
                .add(LootContextParameters.ORIGIN, Vec3d.ofCenter(pos))
                .add(LootContextParameters.TOOL, tool)
                .addOptional(LootContextParameters.BLOCK_ENTITY, be);

        List<ItemStack> vanillaDrops = state.getDroppedStacks(ctxBuilder);

        // Aplicar x2 si el evento está activo
        List<ItemStack> drops;
        if (doubleDropsActive) {
            drops = new ArrayList<>();
            for (ItemStack stack : vanillaDrops) {
                if (stack.isEmpty()) continue;

                int total = stack.getCount() * 2;
                int max = stack.getMaxCount();

                while (total > 0) {
                    int c = Math.min(max, total);
                    ItemStack part = stack.copy();
                    part.setCount(c);
                    drops.add(part);
                    total -= c;
                }
            }
        } else {
            drops = vanillaDrops;
        }

        // Remueve el bloque ahora (evita drops vanilla)
        boolean removed = world.removeBlock(pos, false);
        if (!removed) {
            return false; // no se pudo remover, cancela ruptura
        }

        // Desgaste de la herramienta y hooks de minería
        tool.postMine(world, state, pos, sp);

        final Direction playerGravityDir = GravityChangerAPI.getGravityDirection(sp);

        // Trackeamos si el jugador recibió algo en el inventario
        boolean gotSomethingInInventory = false;

        for (ItemStack stack : drops) {
            if (stack.isEmpty()) continue;
            boolean inserted = insertOrDropWithGravity(world, sp, stack, playerGravityDir);
            if (inserted) {
                gotSomethingInInventory = true;
            }
        }

        // Sonido satisfactorio cuando realmente se entregó al menos un ítem al inventario
        if (gotSomethingInInventory) {
            // Volumen bajo, pitch un poco alto para que se sienta "clean"
            AdventureUtil.playSound(
                    sp,
                    "minecraft:block.amethyst_block.place", // puedes cambiarlo por otro SFX
                    0.25f, // volumen bajo
                    1.15f  // pitch algo más agudo
            );
        }

        // === HOOK central OneBlock ===
        handlePlayerBrokeBlock(world, sp, pos, state);

        return false; // cancelamos vanilla (ya manejamos todo)
    }

    /**
     * Inserta 'stack' al inventario; si hay remanente, lo suelta con la misma gravedad del jugador.
     *
     * @return true si al menos 1 ítem se insertó en el inventario del jugador.
     */
    private static boolean insertOrDropWithGravity(ServerWorld world,
                                                   ServerPlayerEntity sp,
                                                   ItemStack stack,
                                                   Direction playerGravityDir) {
        if (stack.isEmpty()) return false;

        ItemStack toInsert = stack.copy();
        int before = toInsert.getCount();

        sp.getInventory().insertStack(toInsert); // muta 'toInsert' dejando el remanente

        int remaining = toInsert.getCount();
        int insertedAmount = before - remaining;
        boolean insertedSomething = insertedAmount > 0;

        if (remaining > 0) {
            ItemStack remainder = toInsert.copy();
            remainder.setCount(remaining);

            ItemEntity ent = sp.dropItem(remainder, true, true);
            if (ent != null) {
                // Mantén la velocidad en marco mundo y aplica la misma gravedad que el jugador
                Vec3d worldVel = GravityChangerAPI.getWorldVelocity(ent);
                GravityChangerAPI.setBaseGravityDirection(ent, playerGravityDir);
                GravityChangerAPI.setWorldVelocity(ent, worldVel);
            }
        }

        return insertedSomething;
    }

    // ============================================================
    // ========== HOOK CENTRAL DE RUPTURA ONEBLOCK AQUÍ ===========
    // ============================================================
    public static void handlePlayerBrokeBlock(ServerWorld sw,
                                              ServerPlayerEntity sp,
                                              BlockPos pos,
                                              BlockState state) {
        // 1) ¿Es uno de los OneBlock? (usa helpers del manager)
        var dimData = OneBlockManager.getDimData(sw, pos);
        MinecraftServer server = OneBlockManager.server();
        if (dimData == null || server == null) return;

        // 2) Contabilidad y progresión base
        OneBlockManager.addRoturaTotal();
        dimData.incrementarRoturas();

        // 3) Timers globales (drop/entity/chest)
        OneBlockManager.setDesdeUltDrop(OneBlockManager.getDesdeUltDrop() + 1);
        OneBlockManager.setDesdeUltEntidad(OneBlockManager.getDesdeUltEntidad() + 1);
        OneBlockManager.setDesdeUltCofre(OneBlockManager.getDesdeUltCofre() + 1);

        int nivel = dimData.getNivel();

        // 4) DROP raro
        int dropMin = 16, dropMax = 32;
        int intervaloDrop = intervaloProgresivo(nivel, dropMin, dropMax);
        if (intervaloDrop > 0 && OneBlockManager.getDesdeUltDrop() >= intervaloDrop) {
            OneBlockManager.setDesdeUltDrop(0);
            OneBlockManager.soltarDropRaro(sw, sp, dimData);
        }

        // 5) ENTIDAD rara
        int entMin = 10, entMax = 50;
        int intervaloEnt = intervaloProgresivo(nivel, entMin, entMax);
        if (intervaloEnt > 0 && OneBlockManager.getDesdeUltEntidad() >= intervaloEnt) {
            OneBlockManager.setDesdeUltEntidad(0);
            OneBlockManager.spawnearEntidadRara(sw, sp, dimData);
        }

        // 6) COFRE
        if (OneBlockManager.getDesdeUltCofre() >= 22) {
            double chance = chestChance(nivel);
            if (OneBlockManager.rng().nextFloat() < chance) {
                OneBlockManager.setDesdeUltCofre(0);
                OneBlockManager.spawnearCofreVanilla(sw, sp, dimData);
            }
        }

        // 7) RESPAWN del bloque
        if (!OneBlockManager.hayContenedorEnPos(sw, dimData.getPos())) {
            OneBlockManager.respawnOneBlock(sw, dimData);
            OneBlockManager.healIfAir(sw, dimData);
            if (sp != null) {
                sp.playSound(net.minecraft.sound.SoundEvent.of(Identifier.of(OneBlockManager.sndRespawn())), 0.55f, 1.0f);
                OneBlockManager.enviarBarra(sp, dimData);
            }
        } else if (sp != null) {
            OneBlockManager.enviarBarra(sp, dimData);
        }

        // 8) Subida de nivel + HUD global
        OneBlockManager.comprobarSubidaNivel(dimData);
    }

    // ====== Helpers locales ======
    private static int intervaloProgresivo(int nivel, int min, int max) {
        if (max <= min) return min;
        double k = Math.log10(Math.max(10, 9 + nivel)) / Math.log10(100.0);
        k = Math.min(1.0, k);
        double valor = max - (max - min) * k;
        return (int) Math.max(min, Math.round(valor));
    }

    private static double chestChance(int nivel) {
        double base = 0.015, max = 0.060;
        double k = Math.log10(Math.max(10, 9 + nivel)) / Math.log10(100.0);
        k = Math.min(1.0, Math.max(0.0, k));
        return base + (max - base) * k;
    }
}
