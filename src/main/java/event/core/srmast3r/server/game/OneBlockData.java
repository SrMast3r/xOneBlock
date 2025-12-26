package event.core.srmast3r.server.game;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.entity.EntityType;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.LootTable;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;

import java.util.HashMap;
import java.util.Map;

import event.core.srmast3r.server.game.OneBlockManager.TipoDimension;

public final class OneBlockData {

    // Enum para tipos de dimensión
    public enum DimensionType {
        OVERWORLD,
        NETHER,
        END
    }

    // Niveles máximos por dimensión - 10 niveles balanceados
    private static final int MAX_LEVEL_OVERWORLD = 10;
    private static final int MAX_LEVEL_NETHER = 10;
    private static final int MAX_LEVEL_END = 10;

    private static int getMaxLevelForDimension(DimensionType dimension) {
        return switch (dimension) {
            case OVERWORLD -> MAX_LEVEL_OVERWORLD;
            case NETHER    -> MAX_LEVEL_NETHER;
            case END       -> MAX_LEVEL_END;
        };
    }


    // Overworld - Progresión completa
    private static final String[] NOMBRES_OVERWORLD = {
            "Época Primitiva - Inicio",
            "Era de la Madera - Bosques",
            "Edad de Piedra - Minerales Básicos",
            "Civilización Agrícola - Cultivos",
            "Arquitectura Clásica - Ladrillos",
            "Mineralogía Avanzada - Gemas",
            "Exploración Subterránea - Deepslate",
            "Cultura Oceánica - Corales",
            "Arte y Decoración - Bloques Decorativos",
            "Tecnología Suprema - Endgame"
    };

    // Nether - Progresión infernal
    private static final String[] NOMBRES_NETHER = {
            "Reino Infernal - Netherrack",
            "Luz en la Oscuridad - Cuarzo y Glowstone",
            "Almas Perdidas - Soul y Magma",
            "Arquitectura Demoníaca - Basalto",
            "Fortalezas Malditas - Nether Bricks",
            "Bosque Carmesí - Crimson",
            "Bosque Distorsionado - Warped",
            "Tesoro Piglin - Bastiones",
            "Fiebre del Oro - Nether Dorado",
            "Forja Infernal - Netherite"
    };

    // End - Progresión mística
    private static final String[] NOMBRES_END = {
            "Umbral del Vacío - End Stone",
            "Arquitectura Púrpura - Purpur",
            "Ciudades Ancestrales - End Cities",
            "Guardianes Dimensionales - Shulkers",
            "Portales Eternos - Obsidiana",
            "Islas Flotantes - Coro",
            "Reliquias Antiguas - Tesoros",
            "Cristalización - End Crystals",
            "Legado del Dragón - Cabezas",
            "Ascensión Final - Elytra"
    };

    public static String nombreTemaPorDimension(DimensionType dimension, int nivel) {
        int index = Math.max(1, nivel) - 1;

        return switch (dimension) {
            case OVERWORLD -> {
                if (index >= 0 && index < NOMBRES_OVERWORLD.length) yield NOMBRES_OVERWORLD[index];
                yield "Maestría del Overworld";
            }
            case NETHER -> {
                if (index >= 0 && index < NOMBRES_NETHER.length) yield NOMBRES_NETHER[index];
                yield "Dominio del Nether";
            }
            case END -> {
                if (index >= 0 && index < NOMBRES_END.length) yield NOMBRES_END[index];
                yield "Trascendencia del End";
            }
        };
    }


    // Bloques específicos por dimensión y nivel - SISTEMA COMPLETO
    private static final Map<Integer, String[]> BLOQUES_OVERWORLD_POR_NIVEL = new HashMap<>();
    private static final Map<Integer, String[]> BLOQUES_NETHER_POR_NIVEL = new HashMap<>();
    private static final Map<Integer, String[]> BLOQUES_END_POR_NIVEL = new HashMap<>();

    // Drops por dimensión y nivel
    private static final Map<Integer, String[]> DROPS_OVERWORLD_POR_NIVEL = new HashMap<>();
    private static final Map<Integer, String[]> DROPS_NETHER_POR_NIVEL = new HashMap<>();
    private static final Map<Integer, String[]> DROPS_END_POR_NIVEL = new HashMap<>();

    // Entidades por dimensión y nivel
    private static final Map<Integer, String[]> ENTIDADES_OVERWORLD_POR_NIVEL = new HashMap<>();
    private static final Map<Integer, String[]> ENTIDADES_NETHER_POR_NIVEL = new HashMap<>();
    private static final Map<Integer, String[]> ENTIDADES_END_POR_NIVEL = new HashMap<>();

    // Sistema de cantidades variables para items
    private static final Map<String, int[]> CANTIDADES_ITEMS = new HashMap<>();

    static {
        // ===========================
        //     CONFIGURACIÓN DE CANTIDADES COMPLETA
        // ===========================
        configurarCantidadesCompletas();

        // ====================================================================
        //     OVERWORLD - SISTEMA COMPLETO DE 10 NIVELES PROGRESIVOS
        // ====================================================================

        // NIVEL 1: Época Primitiva - Solo bloques básicos de supervivencia
        BLOQUES_OVERWORLD_POR_NIVEL.put(1, arr(
                // Suelo y naturaleza básica (70%)
                "minecraft:grass_block", "minecraft:grass_block", "minecraft:grass_block", "minecraft:grass_block",
                "minecraft:dirt", "minecraft:dirt", "minecraft:dirt", "minecraft:dirt", "minecraft:dirt",
                "minecraft:stone", "minecraft:stone", "minecraft:stone", "minecraft:stone",
                "minecraft:oak_log", "minecraft:oak_log", "minecraft:oak_log",
                "minecraft:oak_leaves", "minecraft:oak_leaves",

                // Recursos primitivos (30%)
                "minecraft:coal_ore", "minecraft:coal_ore",
                "minecraft:oak_planks", "minecraft:oak_planks",
                "minecraft:cobblestone", "minecraft:cobblestone",
                "minecraft:sand", "minecraft:gravel"
        ));

        // NIVEL 2: Era de la Madera - Expansión forestal y recursos básicos
        BLOQUES_OVERWORLD_POR_NIVEL.put(2, arr(
                // Maderas variadas (50%)
                "minecraft:oak_log", "minecraft:birch_log", "minecraft:spruce_log",
                "minecraft:jungle_log", "minecraft:acacia_log", "minecraft:dark_oak_log",
                "minecraft:oak_leaves", "minecraft:birch_leaves", "minecraft:spruce_leaves",
                "minecraft:jungle_leaves", "minecraft:acacia_leaves", "minecraft:dark_oak_leaves",
                "minecraft:oak_planks", "minecraft:birch_planks", "minecraft:spruce_planks",
                "minecraft:jungle_planks", "minecraft:acacia_planks", "minecraft:dark_oak_planks",

                // Piedras y minerales básicos (40%)
                "minecraft:stone", "minecraft:cobblestone", "minecraft:coal_ore", "minecraft:iron_ore",
                "minecraft:andesite", "minecraft:diorite", "minecraft:granite",
                "minecraft:sandstone", "minecraft:cut_sandstone",

                // Suelos variados (10%)
                "minecraft:podzol", "minecraft:coarse_dirt", "minecraft:rooted_dirt"
        ));

        // NIVEL 3: Edad de Piedra - Minerales y construcción básica
        BLOQUES_OVERWORLD_POR_NIVEL.put(3, arr(
                // Minerales esenciales (40%)
                "minecraft:coal_ore", "minecraft:coal_ore", "minecraft:iron_ore", "minecraft:iron_ore",
                "minecraft:copper_ore", "minecraft:copper_ore", "minecraft:gold_ore",
                "minecraft:redstone_ore", "minecraft:lapis_ore",

                // Piedras decorativas (30%)
                "minecraft:stone_bricks", "minecraft:stone_bricks", "minecraft:mossy_cobblestone",
                "minecraft:mossy_stone_bricks", "minecraft:cracked_stone_bricks",
                "minecraft:chiseled_stone_bricks", "minecraft:polished_andesite",
                "minecraft:polished_diorite", "minecraft:polished_granite",

                // Bloques utilitarios (20%)
                "minecraft:furnace", "minecraft:crafting_table", "minecraft:chest",
                "minecraft:bookshelf", "minecraft:loom", "minecraft:composter",

                // Suelos especiales (10%)
                "minecraft:clay", "minecraft:gravel", "minecraft:sand", "minecraft:red_sand"
        ));

        // NIVEL 4: Civilización Agrícola - Agricultura y cultivos
        BLOQUES_OVERWORLD_POR_NIVEL.put(4, arr(
                // Agricultura y cultivos (40%)
                "minecraft:farmland", "minecraft:farmland", "minecraft:hay_block", "minecraft:hay_block",
                "minecraft:wheat", "minecraft:carrots", "minecraft:potatoes", "minecraft:beetroots",
                "minecraft:pumpkin", "minecraft:melon", "minecraft:sugar_cane", "minecraft:cactus",
                "minecraft:bamboo", "minecraft:sweet_berry_bush",

                // Flores y naturaleza (30%)
                "minecraft:dandelion", "minecraft:poppy", "minecraft:blue_orchid", "minecraft:allium",
                "minecraft:azure_bluet", "minecraft:red_tulip", "minecraft:orange_tulip",
                "minecraft:white_tulip", "minecraft:pink_tulip", "minecraft:oxeye_daisy",
                "minecraft:cornflower", "minecraft:lily_of_the_valley", "minecraft:sunflower",
                "minecraft:lilac", "minecraft:rose_bush", "minecraft:peony",

                // Bloques de terracotta básicos (20%)
                "minecraft:terracotta", "minecraft:white_terracotta", "minecraft:orange_terracotta",
                "minecraft:magenta_terracotta", "minecraft:light_blue_terracotta",
                "minecraft:yellow_terracotta", "minecraft:lime_terracotta", "minecraft:pink_terracotta",

                // Otros bloques (10%)
                "minecraft:bee_nest", "minecraft:beehive", "minecraft:honeycomb_block"
        ));

        // NIVEL 5: Arquitectura Clásica - Ladrillos y construcción avanzada
        BLOQUES_OVERWORLD_POR_NIVEL.put(5, arr(
                // Ladrillos y materiales de construcción (50%)
                "minecraft:bricks", "minecraft:bricks", "minecraft:brick_slab", "minecraft:brick_stairs",
                "minecraft:stone_bricks", "minecraft:stone_bricks", "minecraft:mossy_stone_bricks",
                "minecraft:cracked_stone_bricks", "minecraft:chiseled_stone_bricks",
                "minecraft:deepslate_bricks", "minecraft:deepslate_tiles",
                "minecraft:polished_blackstone_bricks", "minecraft:nether_bricks",

                // Minerales avanzados (30%)
                "minecraft:diamond_ore", "minecraft:emerald_ore", "minecraft:gold_ore",
                "minecraft:redstone_ore", "minecraft:lapis_ore", "minecraft:iron_ore",
                "minecraft:copper_ore", "minecraft:coal_ore",

                // Bloques decorativos (20%)
                "minecraft:quartz_block", "minecraft:quartz_pillar", "minecraft:chiseled_quartz_block",
                "minecraft:smooth_quartz", "minecraft:purpur_block", "minecraft:purpur_pillar"
        ));

        // NIVEL 6: Mineralogía Avanzada - Gemas y recursos valiosos
        BLOQUES_OVERWORLD_POR_NIVEL.put(6, arr(
                // Gemas y minerales valiosos (50%)
                "minecraft:diamond_ore", "minecraft:diamond_ore", "minecraft:emerald_ore", "minecraft:emerald_ore",
                "minecraft:gold_ore", "minecraft:gold_ore", "minecraft:lapis_ore", "minecraft:lapis_ore",
                "minecraft:redstone_ore", "minecraft:redstone_ore", "minecraft:iron_ore", "minecraft:iron_ore",
                "minecraft:copper_ore", "minecraft:coal_ore",

                // Bloques de minerales (30%)
                "minecraft:diamond_block", "minecraft:emerald_block", "minecraft:gold_block",
                "minecraft:iron_block", "minecraft:lapis_block", "minecraft:redstone_block",
                "minecraft:copper_block", "minecraft:coal_block",

                // Bloques especiales (20%)
                "minecraft:obsidian", "minecraft:crying_obsidian", "minecraft:respawn_anchor",
                "minecraft:lodestone", "minecraft:beacon"
        ));

        // NIVEL 7: Exploración Subterránea - Deepslate y cuevas
        BLOQUES_OVERWORLD_POR_NIVEL.put(7, arr(
                // Deepslate y minerales profundos (60%)
                "minecraft:deepslate", "minecraft:deepslate", "minecraft:cobbled_deepslate",
                "minecraft:polished_deepslate", "minecraft:deepslate_bricks", "minecraft:deepslate_tiles",
                "minecraft:chiseled_deepslate", "minecraft:deepslate_coal_ore", "minecraft:deepslate_iron_ore",
                "minecraft:deepslate_copper_ore", "minecraft:deepslate_gold_ore", "minecraft:deepslate_redstone_ore",
                "minecraft:deepslate_lapis_ore", "minecraft:deepslate_diamond_ore", "minecraft:deepslate_emerald_ore",

                // Bloques de cuevas (25%)
                "minecraft:tuff", "minecraft:calcite", "minecraft:dripstone_block",
                "minecraft:pointed_dripstone", "minecraft:amethyst_block", "minecraft:budding_amethyst",
                "minecraft:small_amethyst_bud", "minecraft:medium_amethyst_bud", "minecraft:large_amethyst_bud",
                "minecraft:amethyst_cluster",

                // Sculk y bloques oscuros (15%)
                "minecraft:sculk", "minecraft:sculk_vein", "minecraft:sculk_catalyst",
                "minecraft:sculk_sensor", "minecraft:sculk_shrieker"
        ));

        // NIVEL 8: Cultura Oceánica - Océanos y corales
        BLOQUES_OVERWORLD_POR_NIVEL.put(8, arr(
                // Prismarine y bloques oceánicos (40%)
                "minecraft:prismarine", "minecraft:prismarine_bricks", "minecraft:dark_prismarine",
                "minecraft:sea_lantern", "minecraft:prismarine_slab", "minecraft:prismarine_stairs",
                "minecraft:prismarine_wall",

                // Corales y bloques marinos (35%)
                "minecraft:tube_coral_block", "minecraft:brain_coral_block", "minecraft:bubble_coral_block",
                "minecraft:fire_coral_block", "minecraft:horn_coral_block", "minecraft:tube_coral",
                "minecraft:brain_coral", "minecraft:bubble_coral", "minecraft:fire_coral",
                "minecraft:horn_coral", "minecraft:tube_coral_fan", "minecraft:brain_coral_fan",
                "minecraft:bubble_coral_fan", "minecraft:fire_coral_fan", "minecraft:horn_coral_fan",
                "minecraft:sea_pickle", "minecraft:seagrass", "minecraft:kelp",

                // Bloques de arena y concreto (25%)
                "minecraft:blue_ice", "minecraft:packed_ice", "minecraft:white_concrete",
                "minecraft:light_blue_concrete", "minecraft:blue_concrete", "minecraft:cyan_concrete"
        ));

        // NIVEL 9: Arte y Decoración - Bloques decorativos avanzados
        BLOQUES_OVERWORLD_POR_NIVEL.put(9, arr(
                // Cobre y sus variantes (30%)
                "minecraft:copper_block", "minecraft:exposed_copper", "minecraft:weathered_copper",
                "minecraft:oxidized_copper", "minecraft:cut_copper", "minecraft:exposed_cut_copper",
                "minecraft:weathered_cut_copper", "minecraft:oxidized_cut_copper",
                "minecraft:waxed_copper_block", "minecraft:waxed_exposed_copper",
                "minecraft:waxed_weathered_copper", "minecraft:waxed_oxidized_copper",

                // Bloques decorativos modernos (35%)
                "minecraft:spore_blossom", "minecraft:flowering_azalea", "minecraft:azalea_leaves",
                "minecraft:moss_block", "minecraft:moss_carpet", "minecraft:rooted_dirt",
                "minecraft:hanging_roots", "minecraft:big_dripleaf", "minecraft:small_dripleaf",
                "minecraft:glow_lichen", "minecraft:cave_vines", "minecraft:glow_berries",

                // Bloques de colores y concreto (35%)
                "minecraft:white_concrete", "minecraft:orange_concrete", "minecraft:magenta_concrete",
                "minecraft:light_blue_concrete", "minecraft:yellow_concrete", "minecraft:lime_concrete",
                "minecraft:pink_concrete", "minecraft:gray_concrete", "minecraft:light_gray_concrete",
                "minecraft:cyan_concrete", "minecraft:purple_concrete", "minecraft:blue_concrete",
                "minecraft:brown_concrete", "minecraft:green_concrete", "minecraft:red_concrete",
                "minecraft:black_concrete"
        ));

        // NIVEL 10: Tecnología Suprema - Endgame y bloques supremos
        BLOQUES_OVERWORLD_POR_NIVEL.put(10, arr(
                // Bloques supremos y raros (60%)
                "minecraft:netherite_block", "minecraft:ancient_debris", "minecraft:beacon",
                "minecraft:enchanted_golden_apple", "minecraft:totem_of_undying",
                "minecraft:dragon_egg", "minecraft:elytra", "minecraft:nether_star",
                "minecraft:heart_of_the_sea", "minecraft:conduit", "minecraft:trident",
                "minecraft:nautilus_shell", "minecraft:experience_bottle",

                // Bloques de comandos y técnicos (25%)
                "minecraft:command_block", "minecraft:chain_command_block", "minecraft:repeating_command_block",
                "minecraft:structure_block", "minecraft:jigsaw", "minecraft:light",

                // Bloques decorativos finales (15%)
                "minecraft:gilded_blackstone", "minecraft:crying_obsidian", "minecraft:respawn_anchor",
                "minecraft:lodestone", "minecraft:spawner"
        ));

        // ====================================================================
        //     NETHER - SISTEMA COMPLETO DE 10 NIVELES INFERNALES
        // ====================================================================

        // NIVEL 1: Reino Infernal - Netherrack básico
        BLOQUES_NETHER_POR_NIVEL.put(1, arr(
                "minecraft:netherrack", "minecraft:netherrack", "minecraft:netherrack", "minecraft:netherrack",
                "minecraft:netherrack", "minecraft:netherrack", "minecraft:nether_quartz_ore",
                "minecraft:nether_gold_ore", "minecraft:glowstone", "minecraft:soul_sand"
        ));

        // NIVEL 2: Luz en la Oscuridad - Cuarzo y Glowstone
        BLOQUES_NETHER_POR_NIVEL.put(2, arr(
                "minecraft:nether_quartz_ore", "minecraft:nether_quartz_ore", "minecraft:glowstone", "minecraft:glowstone",
                "minecraft:quartz_block", "minecraft:quartz_block", "minecraft:chiseled_quartz_block",
                "minecraft:quartz_pillar", "minecraft:quartz_bricks", "minecraft:smooth_quartz",
                "minecraft:soul_sand", "minecraft:soul_soil"
        ));

        // NIVEL 3: Almas Perdidas - Soul y Magma
        BLOQUES_NETHER_POR_NIVEL.put(3, arr(
                "minecraft:soul_sand", "minecraft:soul_soil", "minecraft:magma_block", "minecraft:magma_block",
                "minecraft:soul_torch", "minecraft:soul_lantern", "minecraft:soul_campfire",
                "minecraft:nether_wart_block", "minecraft:warped_wart_block", "minecraft:shroomlight"
        ));

        // NIVEL 4: Arquitectura Demoníaca - Basalto
        BLOQUES_NETHER_POR_NIVEL.put(4, arr(
                "minecraft:basalt", "minecraft:basalt", "minecraft:polished_basalt", "minecraft:smooth_basalt",
                "minecraft:blackstone", "minecraft:blackstone", "minecraft:polished_blackstone",
                "minecraft:polished_blackstone_bricks", "minecraft:cracked_polished_blackstone_bricks",
                "minecraft:chiseled_polished_blackstone", "minecraft:gilded_blackstone"
        ));

        // NIVEL 5: Fortalezas Malditas - Nether Bricks
        BLOQUES_NETHER_POR_NIVEL.put(5, arr(
                "minecraft:nether_bricks", "minecraft:nether_bricks", "minecraft:red_nether_bricks",
                "minecraft:cracked_nether_bricks", "minecraft:chiseled_nether_bricks",
                "minecraft:nether_brick_fence", "minecraft:nether_brick_stairs", "minecraft:nether_brick_slab",
                "minecraft:nether_wart", "minecraft:nether_wart_block"
        ));

        // NIVEL 6: Bosque Carmesí - Crimson
        BLOQUES_NETHER_POR_NIVEL.put(6, arr(
                "minecraft:crimson_nylium", "minecraft:crimson_stem", "minecraft:crimson_hyphae",
                "minecraft:crimson_planks", "minecraft:crimson_fungus", "minecraft:shroomlight",
                "minecraft:weeping_vines", "minecraft:weeping_vines_plant", "minecraft:crimson_trapdoor",
                "minecraft:crimson_door", "minecraft:crimson_pressure_plate", "minecraft:crimson_button"
        ));

        // NIVEL 7: Bosque Distorsionado - Warped
        BLOQUES_NETHER_POR_NIVEL.put(7, arr(
                "minecraft:warped_nylium", "minecraft:warped_stem", "minecraft:warped_hyphae",
                "minecraft:warped_planks", "minecraft:warped_fungus", "minecraft:warped_roots",
                "minecraft:warped_wart_block", "minecraft:twisting_vines", "minecraft:twisting_vines_plant",
                "minecraft:warped_trapdoor", "minecraft:warped_door", "minecraft:warped_pressure_plate",
                "minecraft:warped_button", "minecraft:nether_sprouts"
        ));

        // NIVEL 8: Tesoro Piglin - Bastiones
        BLOQUES_NETHER_POR_NIVEL.put(8, arr(
                "minecraft:blackstone", "minecraft:gilded_blackstone", "minecraft:polished_blackstone_bricks",
                "minecraft:chain", "minecraft:lantern", "minecraft:soul_lantern", "minecraft:anvil",
                "minecraft:chipped_anvil", "minecraft:damaged_anvil", "minecraft:blast_furnace",
                "minecraft:smoker", "minecraft:grindstone"
        ));

        // NIVEL 9: Fiebre del Oro - Nether Dorado
        BLOQUES_NETHER_POR_NIVEL.put(9, arr(
                "minecraft:gold_block", "minecraft:raw_gold_block", "minecraft:gilded_blackstone",
                "minecraft:light_weighted_pressure_plate", "minecraft:bell", "minecraft:clock",
                "minecraft:gold_ore", "minecraft:nether_gold_ore", "minecraft:gold_nugget"
        ));

        // NIVEL 10: Forja Infernal - Netherite
        BLOQUES_NETHER_POR_NIVEL.put(10, arr(
                "minecraft:ancient_debris", "minecraft:ancient_debris", "minecraft:netherite_block",
                "minecraft:netherite_scrap", "minecraft:netherite_ingot", "minecraft:respawn_anchor",
                "minecraft:lodestone", "minecraft:beacon", "minecraft:enchanting_table",
                "minecraft:anvil"
        ));

        // ====================================================================
        //     END - SISTEMA COMPLETO DE 10 NIVELES MÍSTICOS
        // ====================================================================

        // NIVEL 1: Umbral del Vacío - End Stone básico
        BLOQUES_END_POR_NIVEL.put(1, arr(
                "minecraft:end_stone", "minecraft:end_stone", "minecraft:end_stone", "minecraft:end_stone",
                "minecraft:end_stone_bricks", "minecraft:end_stone_bricks", "minecraft:obsidian",
                "minecraft:purpur_block", "minecraft:purpur_pillar"
        ));

        // NIVEL 2: Arquitectura Púrpura - Purpur
        BLOQUES_END_POR_NIVEL.put(2, arr(
                "minecraft:purpur_block", "minecraft:purpur_pillar", "minecraft:purpur_stairs",
                "minecraft:purpur_slab", "minecraft:end_rod", "minecraft:end_stone_bricks",
                "minecraft:chorus_plant", "minecraft:chorus_flower", "minecraft:chorus_fruit"
        ));

        // NIVEL 3: Ciudades Ancestrales - End Cities
        BLOQUES_END_POR_NIVEL.put(3, arr(
                "minecraft:end_stone_bricks", "minecraft:purpur_block", "minecraft:purpur_pillar",
                "minecraft:end_rod", "minecraft:magenta_glazed_terracotta", "minecraft:purple_glazed_terracotta",
                "minecraft:black_glazed_terracotta", "minecraft:light_blue_glazed_terracotta",
                "minecraft:white_glazed_terracotta", "minecraft:gray_glazed_terracotta"
        ));

        // NIVEL 4: Guardianes Dimensionales - Shulkers
        BLOQUES_END_POR_NIVEL.put(4, arr(
                "minecraft:shulker_box", "minecraft:white_shulker_box", "minecraft:orange_shulker_box",
                "minecraft:magenta_shulker_box", "minecraft:light_blue_shulker_box", "minecraft:yellow_shulker_box",
                "minecraft:lime_shulker_box", "minecraft:pink_shulker_box", "minecraft:gray_shulker_box",
                "minecraft:light_gray_shulker_box", "minecraft:cyan_shulker_box", "minecraft:purple_shulker_box",
                "minecraft:blue_shulker_box", "minecraft:brown_shulker_box", "minecraft:green_shulker_box",
                "minecraft:red_shulker_box", "minecraft:black_shulker_box"
        ));

        // NIVEL 5: Portales Eternos - Obsidiana
        BLOQUES_END_POR_NIVEL.put(5, arr(
                "minecraft:obsidian", "minecraft:obsidian", "minecraft:crying_obsidian",
                "minecraft:iron_bars", "minecraft:chain", "minecraft:lantern", "minecraft:soul_lantern"
        ));

        // NIVEL 6: Islas Flotantes - Coro
        BLOQUES_END_POR_NIVEL.put(6, arr(
                "minecraft:chorus_plant", "minecraft:chorus_flower", "minecraft:popped_chorus_fruit",
                "minecraft:end_stone", "minecraft:obsidian", "minecraft:purpur_block",
                "minecraft:dragon_head", "minecraft:dragon_egg", "minecraft:end_crystal"
        ));

        // NIVEL 7: Reliquias Antiguas - Tesoros
        BLOQUES_END_POR_NIVEL.put(7, arr(
                "minecraft:diamond_block", "minecraft:emerald_block", "minecraft:gold_block",
                "minecraft:iron_block", "minecraft:lapis_block", "minecraft:redstone_block",
                "minecraft:coal_block", "minecraft:copper_block", "minecraft:netherite_block",
                "minecraft:beacon", "minecraft:enchanting_table", "minecraft:anvil"
        ));

        // NIVEL 8: Cristalización - End Crystals
        BLOQUES_END_POR_NIVEL.put(8, arr(
                "minecraft:end_crystal", "minecraft:respawn_anchor", "minecraft:lodestone",
                "minecraft:beacon", "minecraft:conduit", "minecraft:sea_lantern",
                "minecraft:glowstone", "minecraft:shroomlight", "minecraft:jack_o_lantern"
        ));

        // NIVEL 9: Legado del Dragón - Cabezas
        BLOQUES_END_POR_NIVEL.put(9, arr(
                "minecraft:dragon_head", "minecraft:player_head", "minecraft:creeper_head",
                "minecraft:zombie_head", "minecraft:skeleton_skull", "minecraft:wither_skeleton_skull",
                "minecraft:dragon_egg", "minecraft:beacon", "minecraft:nether_star"
        ));

        // NIVEL 10: Ascensión Final - Elytra
        BLOQUES_END_POR_NIVEL.put(10, arr(
                "minecraft:elytra", "minecraft:netherite_block", "minecraft:beacon",
                "minecraft:enchanted_golden_apple", "minecraft:totem_of_undying",
                "minecraft:experience_bottle", "minecraft:heart_of_the_sea", "minecraft:conduit",
                "minecraft:trident", "minecraft:nautilus_shell", "minecraft:dragon_breath"
        ));

        // ===========================
        //     CONFIGURACIÓN DE DROPS COMPLETA
        // ===========================
        configurarDropsCompletos();

        // ===========================
        //     CONFIGURACIÓN DE ENTIDADES COMPLETA
        // ===========================
        configurarEntidadesCompletas();
    }

    /* ==========================================================
     *           SISTEMA DE CANTIDADES VARIABLES COMPLETO
     * ========================================================== */

    private static void configurarCantidadesCompletas() {
        // Materiales básicos
        CANTIDADES_ITEMS.put("minecraft:stick", new int[]{3, 8});
        CANTIDADES_ITEMS.put("minecraft:coal", new int[]{3, 8});
        CANTIDADES_ITEMS.put("minecraft:iron_ingot", new int[]{2, 6});
        CANTIDADES_ITEMS.put("minecraft:copper_ingot", new int[]{3, 7});
        CANTIDADES_ITEMS.put("minecraft:gold_ingot", new int[]{2, 5});
        CANTIDADES_ITEMS.put("minecraft:redstone", new int[]{4, 12});
        CANTIDADES_ITEMS.put("minecraft:lapis_lazuli", new int[]{4, 10});
        CANTIDADES_ITEMS.put("minecraft:diamond", new int[]{1, 3});
        CANTIDADES_ITEMS.put("minecraft:emerald", new int[]{1, 3});
        CANTIDADES_ITEMS.put("minecraft:netherite_scrap", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:netherite_ingot", new int[]{1, 1});

        // Materiales crudos
        CANTIDADES_ITEMS.put("minecraft:raw_iron", new int[]{3, 7});
        CANTIDADES_ITEMS.put("minecraft:raw_copper", new int[]{3, 8});
        CANTIDADES_ITEMS.put("minecraft:raw_gold", new int[]{2, 5});
        CANTIDADES_ITEMS.put("minecraft:coal", new int[]{3, 8});

        // Comida y agricultura
        CANTIDADES_ITEMS.put("minecraft:apple", new int[]{3, 8});
        CANTIDADES_ITEMS.put("minecraft:bread", new int[]{3, 6});
        CANTIDADES_ITEMS.put("minecraft:cooked_porkchop", new int[]{3, 7});
        CANTIDADES_ITEMS.put("minecraft:cooked_beef", new int[]{3, 7});
        CANTIDADES_ITEMS.put("minecraft:cooked_chicken", new int[]{3, 7});
        CANTIDADES_ITEMS.put("minecraft:cooked_mutton", new int[]{3, 7});
        CANTIDADES_ITEMS.put("minecraft:cooked_rabbit", new int[]{3, 7});
        CANTIDADES_ITEMS.put("minecraft:cooked_cod", new int[]{3, 7});
        CANTIDADES_ITEMS.put("minecraft:cooked_salmon", new int[]{3, 7});
        CANTIDADES_ITEMS.put("minecraft:carrot", new int[]{4, 9});
        CANTIDADES_ITEMS.put("minecraft:potato", new int[]{4, 9});
        CANTIDADES_ITEMS.put("minecraft:beetroot", new int[]{4, 9});
        CANTIDADES_ITEMS.put("minecraft:golden_carrot", new int[]{1, 3});
        CANTIDADES_ITEMS.put("minecraft:enchanted_golden_apple", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:melon_slice", new int[]{5, 12});
        CANTIDADES_ITEMS.put("minecraft:cookie", new int[]{4, 10});
        CANTIDADES_ITEMS.put("minecraft:pumpkin_pie", new int[]{2, 4});
        CANTIDADES_ITEMS.put("minecraft:honey_bottle", new int[]{2, 4});
        CANTIDADES_ITEMS.put("minecraft:glow_berries", new int[]{3, 7});
        CANTIDADES_ITEMS.put("minecraft:sweet_berries", new int[]{3, 7});

        // Semillas y cultivos
        CANTIDADES_ITEMS.put("minecraft:wheat_seeds", new int[]{4, 10});
        CANTIDADES_ITEMS.put("minecraft:beetroot_seeds", new int[]{4, 10});
        CANTIDADES_ITEMS.put("minecraft:melon_seeds", new int[]{3, 8});
        CANTIDADES_ITEMS.put("minecraft:pumpkin_seeds", new int[]{3, 8});
        CANTIDADES_ITEMS.put("minecraft:potato", new int[]{4, 9});
        CANTIDADES_ITEMS.put("minecraft:carrot", new int[]{4, 9});

        // Nether items
        CANTIDADES_ITEMS.put("minecraft:nether_wart", new int[]{4, 10});
        CANTIDADES_ITEMS.put("minecraft:blaze_rod", new int[]{2, 5});
        CANTIDADES_ITEMS.put("minecraft:blaze_powder", new int[]{3, 8});
        CANTIDADES_ITEMS.put("minecraft:magma_cream", new int[]{3, 7});
        CANTIDADES_ITEMS.put("minecraft:ghast_tear", new int[]{1, 3});
        CANTIDADES_ITEMS.put("minecraft:quartz", new int[]{4, 12});
        CANTIDADES_ITEMS.put("minecraft:glowstone_dust", new int[]{5, 12});
        CANTIDADES_ITEMS.put("minecraft:gold_nugget", new int[]{6, 15});
        CANTIDADES_ITEMS.put("minecraft:wither_skeleton_skull", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:ancient_debris", new int[]{1, 2});

        // End items
        CANTIDADES_ITEMS.put("minecraft:chorus_fruit", new int[]{4, 10});
        CANTIDADES_ITEMS.put("minecraft:popped_chorus_fruit", new int[]{3, 8});
        CANTIDADES_ITEMS.put("minecraft:ender_pearl", new int[]{2, 5});
        CANTIDADES_ITEMS.put("minecraft:shulker_shell", new int[]{1, 3});
        CANTIDADES_ITEMS.put("minecraft:dragon_breath", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:end_crystal", new int[]{1, 1});

        // Items especiales y únicos
        CANTIDADES_ITEMS.put("minecraft:elytra", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:totem_of_undying", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:dragon_egg", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:nether_star", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:heart_of_the_sea", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:trident", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:nautilus_shell", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:conduit", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:sponge", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:wet_sponge", new int[]{1, 2});

        // Bloques utilitarios
        CANTIDADES_ITEMS.put("minecraft:tnt", new int[]{2, 4});
        CANTIDADES_ITEMS.put("minecraft:torch", new int[]{8, 16});
        CANTIDADES_ITEMS.put("minecraft:soul_torch", new int[]{6, 12});
        CANTIDADES_ITEMS.put("minecraft:redstone_torch", new int[]{4, 8});
        CANTIDADES_ITEMS.put("minecraft:chest", new int[]{2, 4});
        CANTIDADES_ITEMS.put("minecraft:trapped_chest", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:ender_chest", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:lantern", new int[]{2, 4});
        CANTIDADES_ITEMS.put("minecraft:soul_lantern", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:furnace", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:blast_furnace", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:smoker", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:crafting_table", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:enchanting_table", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:anvil", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:chipped_anvil", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:damaged_anvil", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:grindstone", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:stonecutter", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:loom", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:cartography_table", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:fletching_table", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:smithing_table", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:composter", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:beehive", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:bee_nest", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:shulker_box", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:barrel", new int[]{2, 4});
        CANTIDADES_ITEMS.put("minecraft:beacon", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:respawn_anchor", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:lodestone", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:conduit", new int[]{1, 1});


        CANTIDADES_ITEMS.put("minecraft:wooden_hoe", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:stone_hoe", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:iron_hoe", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:golden_hoe", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:diamond_hoe", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:netherite_hoe", new int[]{1, 1});

        CANTIDADES_ITEMS.put("minecraft:shield", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:bow", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:crossbow", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:arrow", new int[]{12, 24});
        CANTIDADES_ITEMS.put("minecraft:spectral_arrow", new int[]{6, 12});
        CANTIDADES_ITEMS.put("minecraft:tipped_arrow", new int[]{8, 16});
        CANTIDADES_ITEMS.put("minecraft:fire_charge", new int[]{3, 6});

        // Armaduras
        CANTIDADES_ITEMS.put("minecraft:leather_helmet", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:leather_chestplate", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:leather_leggings", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:leather_boots", new int[]{1, 1});

        CANTIDADES_ITEMS.put("minecraft:chainmail_helmet", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:chainmail_chestplate", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:chainmail_leggings", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:chainmail_boots", new int[]{1, 1});

        CANTIDADES_ITEMS.put("minecraft:iron_helmet", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:iron_chestplate", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:iron_leggings", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:iron_boots", new int[]{1, 1});

        CANTIDADES_ITEMS.put("minecraft:golden_helmet", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:golden_chestplate", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:golden_leggings", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:golden_boots", new int[]{1, 1});

        CANTIDADES_ITEMS.put("minecraft:diamond_helmet", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:diamond_chestplate", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:diamond_leggings", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:diamond_boots", new int[]{1, 1});

        CANTIDADES_ITEMS.put("minecraft:netherite_helmet", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:netherite_chestplate", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:netherite_leggings", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:netherite_boots", new int[]{1, 1});

        CANTIDADES_ITEMS.put("minecraft:turtle_helmet", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:elytra", new int[]{1, 1});

        // Cubos y líquidos
        CANTIDADES_ITEMS.put("minecraft:bucket", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:water_bucket", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:lava_bucket", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:milk_bucket", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:powder_snow_bucket", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:axolotl_bucket", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:cod_bucket", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:salmon_bucket", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:tropical_fish_bucket", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:pufferfish_bucket", new int[]{1, 1});

        // Encendedores y fuego
        CANTIDADES_ITEMS.put("minecraft:flint_and_steel", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:fire_charge", new int[]{3, 6});

        // Varas y objetos mágicos
        CANTIDADES_ITEMS.put("minecraft:blaze_rod", new int[]{2, 5});
        CANTIDADES_ITEMS.put("minecraft:ender_pearl", new int[]{2, 5});
        CANTIDADES_ITEMS.put("minecraft:eye_of_ender", new int[]{2, 4});
        CANTIDADES_ITEMS.put("minecraft:experience_bottle", new int[]{3, 8});

        // Música y curiosidades
        CANTIDADES_ITEMS.put("minecraft:music_disc_13", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:music_disc_cat", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:music_disc_blocks", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:music_disc_chirp", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:music_disc_far", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:music_disc_mall", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:music_disc_mellohi", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:music_disc_stal", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:music_disc_strad", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:music_disc_ward", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:music_disc_11", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:music_disc_wait", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:music_disc_pigstep", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:music_disc_otherside", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:spyglass", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:clock", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:compass", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:recovery_compass", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:name_tag", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:lead", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:saddle", new int[]{1, 1});

        // Huevos de spawn
        CANTIDADES_ITEMS.put("minecraft:cow_spawn_egg", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:pig_spawn_egg", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:sheep_spawn_egg", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:chicken_spawn_egg", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:zombie_spawn_egg", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:skeleton_spawn_egg", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:creeper_spawn_egg", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:enderman_spawn_egg", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:blaze_spawn_egg", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:ghast_spawn_egg", new int[]{1, 2});

        // Libros encantados
        CANTIDADES_ITEMS.put("minecraft:enchanted_book", new int[]{1, 1});

        // Pociones
        CANTIDADES_ITEMS.put("minecraft:potion", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:splash_potion", new int[]{1, 2});
        CANTIDADES_ITEMS.put("minecraft:lingering_potion", new int[]{1, 1});

        // Cabezas y trofeos
        CANTIDADES_ITEMS.put("minecraft:skeleton_skull", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:wither_skeleton_skull", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:zombie_head", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:creeper_head", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:dragon_head", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:player_head", new int[]{1, 1});

        // Minerales en bloque
        CANTIDADES_ITEMS.put("minecraft:coal_block", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:iron_block", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:copper_block", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:gold_block", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:diamond_block", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:emerald_block", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:lapis_block", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:redstone_block", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:netherite_block", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:raw_iron_block", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:raw_copper_block", new int[]{1, 1});
        CANTIDADES_ITEMS.put("minecraft:raw_gold_block", new int[]{1, 1});
    }

    private static void configurarDropsCompletos() {
        // Overworld Drops por nivel
        DROPS_OVERWORLD_POR_NIVEL.put(1, arr("minecraft:apple", "minecraft:stick", "minecraft:bread", "minecraft:coal"));
        DROPS_OVERWORLD_POR_NIVEL.put(2, arr("minecraft:raw_iron", "minecraft:wheat_seeds", "minecraft:carrot", "minecraft:potato"));
        DROPS_OVERWORLD_POR_NIVEL.put(3, arr("minecraft:iron_ingot", "minecraft:raw_copper", "minecraft:redstone", "minecraft:lapis_lazuli"));
        DROPS_OVERWORLD_POR_NIVEL.put(4, arr("minecraft:gold_ingot", "minecraft:diamond", "minecraft:emerald", "minecraft:experience_bottle"));
        DROPS_OVERWORLD_POR_NIVEL.put(5, arr("minecraft:enchanted_golden_apple", "minecraft:totem_of_undying", "minecraft:name_tag", "minecraft:saddle"));
        DROPS_OVERWORLD_POR_NIVEL.put(6, arr("minecraft:amethyst_shard", "minecraft:spyglass", "minecraft:nautilus_shell", "minecraft:heart_of_the_sea"));
        DROPS_OVERWORLD_POR_NIVEL.put(7, arr("minecraft:trident", "minecraft:conduit", "minecraft:elytra", "minecraft:netherite_scrap"));
        DROPS_OVERWORLD_POR_NIVEL.put(8, arr("minecraft:beacon", "minecraft:nether_star", "minecraft:dragon_egg", "minecraft:enchanted_book"));
        DROPS_OVERWORLD_POR_NIVEL.put(9, arr("minecraft:music_disc_pigstep", "minecraft:music_disc_otherside", "minecraft:goat_horn", "minecraft:recovery_compass"));

        // Nether Drops por nivel
        DROPS_NETHER_POR_NIVEL.put(1, arr("minecraft:quartz", "minecraft:glowstone_dust"));
        DROPS_NETHER_POR_NIVEL.put(2, arr("minecraft:magma_cream", "minecraft:fire_charge"));
        DROPS_NETHER_POR_NIVEL.put(3, arr("minecraft:blaze_rod", "minecraft:blaze_powder"));
        DROPS_NETHER_POR_NIVEL.put(4, arr("minecraft:ghast_tear", "minecraft:nether_wart"));
        DROPS_NETHER_POR_NIVEL.put(5, arr("minecraft:wither_skeleton_skull", "minecraft:soul_sand"));
        DROPS_NETHER_POR_NIVEL.put(6, arr("minecraft:crimson_fungus", "minecraft:warped_fungus"));
        DROPS_NETHER_POR_NIVEL.put(7, arr("minecraft:shroomlight", "minecraft:weeping_vines"));
        DROPS_NETHER_POR_NIVEL.put(8, arr("minecraft:gold_ingot", "minecraft:gold_nugget"));
        DROPS_NETHER_POR_NIVEL.put(9, arr("minecraft:netherite_scrap", "minecraft:ancient_debris"));
        DROPS_NETHER_POR_NIVEL.put(10, arr("minecraft:netherite_ingot", "minecraft:enchanted_golden_apple"));

        // End Drops por nivel
        DROPS_END_POR_NIVEL.put(1, arr("minecraft:ender_pearl", "minecraft:chorus_fruit"));
        DROPS_END_POR_NIVEL.put(2, arr("minecraft:popped_chorus_fruit", "minecraft:end_rod"));
        DROPS_END_POR_NIVEL.put(3, arr("minecraft:shulker_shell", "minecraft:purpur_block"));
        DROPS_END_POR_NIVEL.put(4, arr("minecraft:dragon_breath", "minecraft:experience_bottle"));
        DROPS_END_POR_NIVEL.put(5, arr("minecraft:elytra", "minecraft:dragon_head"));
        DROPS_END_POR_NIVEL.put(6, arr("minecraft:nether_star", "minecraft:beacon"));
        DROPS_END_POR_NIVEL.put(7, arr("minecraft:enchanted_golden_apple", "minecraft:totem_of_undying"));
        DROPS_END_POR_NIVEL.put(8, arr("minecraft:heart_of_the_sea", "minecraft:nautilus_shell"));
        DROPS_END_POR_NIVEL.put(9, arr("minecraft:trident", "minecraft:conduit"));
        DROPS_END_POR_NIVEL.put(10, arr("minecraft:dragon_egg", "minecraft:command_block"));
    }

    private static void configurarEntidadesCompletas() {
        // Overworld Entidades por nivel
        ENTIDADES_OVERWORLD_POR_NIVEL.put(1, arr("minecraft:cow", "minecraft:pig", "minecraft:sheep", "minecraft:chicken"));
        ENTIDADES_OVERWORLD_POR_NIVEL.put(2, arr("minecraft:rabbit", "minecraft:fox", "minecraft:wolf", "minecraft:cat"));
        ENTIDADES_OVERWORLD_POR_NIVEL.put(3, arr("minecraft:zombie", "minecraft:skeleton", "minecraft:spider", "minecraft:creeper"));
        ENTIDADES_OVERWORLD_POR_NIVEL.put(4, arr("minecraft:enderman", "minecraft:witch", "minecraft:slime", "minecraft:phantom"));
        ENTIDADES_OVERWORLD_POR_NIVEL.put(5, arr("minecraft:iron_golem", "minecraft:snow_golem", "minecraft:bat", "minecraft:parrot"));
        ENTIDADES_OVERWORLD_POR_NIVEL.put(6, arr("minecraft:dolphin", "minecraft:turtle", "minecraft:cod", "minecraft:salmon"));
        ENTIDADES_OVERWORLD_POR_NIVEL.put(7, arr("minecraft:axolotl", "minecraft:glow_squid", "minecraft:bee", "minecraft:panda"));
        ENTIDADES_OVERWORLD_POR_NIVEL.put(8, arr("minecraft:ravager", "minecraft:pillager", "minecraft:vindicator", "minecraft:evoker"));
        ENTIDADES_OVERWORLD_POR_NIVEL.put(9, arr("minecraft:zombie", "minecraft:elder_guardian", "minecraft:witch", "minecraft:illusioner"));

        // Nether Entidades por nivel
        ENTIDADES_NETHER_POR_NIVEL.put(1, arr("minecraft:zombified_piglin", "minecraft:magma_cube"));
        ENTIDADES_NETHER_POR_NIVEL.put(2, arr("minecraft:ghast", "minecraft:blaze"));
        ENTIDADES_NETHER_POR_NIVEL.put(3, arr("minecraft:wither_skeleton", "minecraft:skeleton"));
        ENTIDADES_NETHER_POR_NIVEL.put(4, arr("minecraft:piglin", "minecraft:hoglin"));
        ENTIDADES_NETHER_POR_NIVEL.put(5, arr("minecraft:piglin_brute", "minecraft:strider"));
        ENTIDADES_NETHER_POR_NIVEL.put(6, arr("minecraft:enderman", "minecraft:witch"));
        ENTIDADES_NETHER_POR_NIVEL.put(7, arr("minecraft:evoker", "minecraft:vex"));
        ENTIDADES_NETHER_POR_NIVEL.put(8, arr("minecraft:ravager", "minecraft:pillager"));
        ENTIDADES_NETHER_POR_NIVEL.put(10, arr("minecraft:zombie", "minecraft:elder_guardian"));

        // End Entidades por nivel
        ENTIDADES_END_POR_NIVEL.put(1, arr("minecraft:enderman", "minecraft:endermite"));
        ENTIDADES_END_POR_NIVEL.put(2, arr("minecraft:shulker", "minecraft:phantom"));
        ENTIDADES_END_POR_NIVEL.put(4, arr("minecraft:zombie", "minecraft:wither_skeleton"));
        ENTIDADES_END_POR_NIVEL.put(5, arr("minecraft:evoker", "minecraft:vex"));
        ENTIDADES_END_POR_NIVEL.put(6, arr("minecraft:ravager", "minecraft:pillager"));
        ENTIDADES_END_POR_NIVEL.put(7, arr("minecraft:elder_guardian", "minecraft:guardian"));
        ENTIDADES_END_POR_NIVEL.put(8, arr("minecraft:zombie", "minecraft:husk"));
        ENTIDADES_END_POR_NIVEL.put(9, arr("minecraft:stray", "minecraft:drowned"));
        ENTIDADES_END_POR_NIVEL.put(10, arr("minecraft:giant", "minecraft:illusioner"));
    }

    // Método para obtener la cantidad de un item
    public static int getCantidadParaItem(String itemId, Random rnd) {
        int[] rango = CANTIDADES_ITEMS.get(itemId);
        if (rango != null && rango.length == 2) {
            int min = rango[0];
            int max = rango[1];
            if (min == max) return min;
            return min + rnd.nextInt(max - min + 1);
        }
        return 1 + rnd.nextInt(3); // Por defecto 1-3
    }

    // Método para agregar cantidades personalizadas fácilmente
    public static void configurarCantidad(String itemId, int min, int max) {
        CANTIDADES_ITEMS.put(itemId, new int[]{min, max});
    }

    // Método para obtener información de cantidades
    public static String getInfoCantidades() {
        StringBuilder sb = new StringBuilder("Configuración de cantidades:\n");
        CANTIDADES_ITEMS.forEach((item, rango) -> {
            sb.append(String.format("  %s: %d-%d\n", item, rango[0], rango[1]));
        });
        return sb.toString();
    }

    /* ==========================================================
     *                API PRINCIPAL — POR DIMENSIÓN Y NIVEL
     * ========================================================== */

    public static BlockState elegirBloquePorDimension(ServerWorld sw, DimensionType dimension, int nivel, Random rnd, BlockState fallback) {
        // LIMITAR ESTRICTAMENTE EL NIVEL AL MÁXIMO DE LA DIMENSIÓN
        int nivelMax = getMaxLevelForDimension(dimension);
        int nivelActual = Math.min(nivel, nivelMax); // NUNCA superar el nivel máximo

        // Obtener la pool específica para el nivel actual
        String[] pool = getPoolParaNivel(dimension, nivelActual);

        if (pool != null && pool.length > 0) {
            String id = pool[rnd.nextInt(pool.length)];
            Block b = getBlock(id);
            if (b != null) return b.getDefaultState();
        }

        // Si no hay pool para este nivel, usar el bloque inicial de la dimensión
        return getBloqueInicial(dimension);
    }

    public static ItemStack elegirDropRaroPorDimension(ServerWorld sw, DimensionType dimension, int nivel, Random rnd, ItemStack fallback) {
        // LIMITAR NIVEL AL MÁXIMO
        int nivelMax = getMaxLevelForDimension(dimension);
        int nivelActual = Math.min(nivel, nivelMax);

        String[] pool = getDropPoolParaNivel(dimension, nivelActual);
        if (pool != null && pool.length > 0) {
            String id = pool[rnd.nextInt(pool.length)];
            Item it = getItem(id);
            if (it != null) return new ItemStack(it);
        }
        return fallback;
    }

    public static EntityType<?> elegirEntidadRaraPorDimension(ServerWorld sw, DimensionType dimension, int nivel, Random rnd, EntityType<?> fallback) {
        // LIMITAR NIVEL AL MÁXIMO
        int nivelMax = getMaxLevelForDimension(dimension);
        int nivelActual = Math.min(nivel, nivelMax);

        String[] pool = getEntidadPoolParaNivel(dimension, nivelActual);
        if (pool != null && pool.length > 0) {
            String id = pool[rnd.nextInt(pool.length)];
            EntityType<?> et = getEntityType(id);
            if (et != null) return et;
        }
        return fallback;
    }


    // Métodos auxiliares para obtener las pools correctas
    private static String[] getPoolParaNivel(DimensionType dimension, int nivel) {
        return switch (dimension) {
            case OVERWORLD -> BLOQUES_OVERWORLD_POR_NIVEL.get(nivel);
            case NETHER -> BLOQUES_NETHER_POR_NIVEL.get(nivel);
            case END -> BLOQUES_END_POR_NIVEL.get(nivel);
        };
    }

    private static String[] getDropPoolParaNivel(DimensionType dimension, int nivel) {
        return switch (dimension) {
            case OVERWORLD -> DROPS_OVERWORLD_POR_NIVEL.get(nivel);
            case NETHER -> DROPS_NETHER_POR_NIVEL.get(nivel);
            case END -> DROPS_END_POR_NIVEL.get(nivel);
        };
    }

    private static String[] getEntidadPoolParaNivel(DimensionType dimension, int nivel) {
        return switch (dimension) {
            case OVERWORLD -> ENTIDADES_OVERWORLD_POR_NIVEL.get(nivel);
            case NETHER -> ENTIDADES_NETHER_POR_NIVEL.get(nivel);
            case END -> ENTIDADES_END_POR_NIVEL.get(nivel);
        };
    }

    // Bloque inicial por dimensión
    private static BlockState getBloqueInicial(DimensionType dimension) {
        return switch (dimension) {
            case OVERWORLD -> Blocks.GRASS_BLOCK.getDefaultState();
            case NETHER -> Blocks.NETHERRACK.getDefaultState();
            case END -> Blocks.END_STONE.getDefaultState();
        };
    }

    /* ==========================================================
     *              SISTEMA DE COFRES POR DIMENSIÓN
     * ========================================================== */

    public enum VanillaChest {
        // Overworld
        SIMPLE_DUNGEON("minecraft:chests/simple_dungeon"),
        ABANDONED_MINESHAFT("minecraft:chests/abandoned_mineshaft"),
        // Nether
        NETHER_BRIDGE("minecraft:chests/nether_bridge"),
        BASTION_TREASURE("minecraft:chests/bastion_treasure"),
        // End
        END_CITY_TREASURE("minecraft:chests/end_city_treasure");

        private final Identifier id;
        VanillaChest(String lootId) { this.id = Identifier.of(lootId); }
        public Identifier id() { return id; }
    }

    public static VanillaChest pickVanillaChestForDimension(DimensionType dimension, int nivel, Random rnd) {
        return switch (dimension) {
            case OVERWORLD -> rnd.nextBoolean() ? VanillaChest.SIMPLE_DUNGEON : VanillaChest.ABANDONED_MINESHAFT;
            case NETHER    -> rnd.nextBoolean() ? VanillaChest.NETHER_BRIDGE : VanillaChest.BASTION_TREASURE;
            case END       -> VanillaChest.END_CITY_TREASURE;
        };
    }

    // Métodos helper para spawn de cofres
    public static void spawnVanillaLootChest(ServerWorld sw, BlockPos pos, VanillaChest table, Random rnd) {
        placeLootable(sw, pos, Blocks.CHEST.getDefaultState(), table.id(), rnd);
    }

    public static void spawnVanillaLootTrapped(ServerWorld sw, BlockPos pos, VanillaChest table, Random rnd) {
        placeLootable(sw, pos, Blocks.TRAPPED_CHEST.getDefaultState(), table.id(), rnd);
    }

    public static void spawnVanillaLootBarrel(ServerWorld sw, BlockPos pos, VanillaChest table, Random rnd) {
        placeLootable(sw, pos, Blocks.BARREL.getDefaultState(), table.id(), rnd);
    }

    private static void placeLootable(ServerWorld sw, BlockPos pos, BlockState state, Identifier lootId, Random rnd) {
        sw.setBlockState(pos, state, Block.NOTIFY_ALL);
        BlockEntity be = sw.getBlockEntity(pos);
        if (be instanceof LootableContainerBlockEntity c) {
            long seed = sw.getTime() ^ rnd.nextLong();
            RegistryKey<LootTable> key = RegistryKey.of(RegistryKeys.LOOT_TABLE, lootId);
            c.setLootTable(key, seed);
            c.markDirty();
        }
    }

    /* ==========================================================
     *                  OVERLOADS DE COMPATIBILIDAD
     *          (para OneBlockManager.TipoDimension)
     * ========================================================== */

    // Adaptador: TipoDimension (manager) -> DimensionType (data)
    private static DimensionType map(TipoDimension t) {
        return switch (t) {
            case OVERWORLD -> DimensionType.OVERWORLD;
            case NETHER    -> DimensionType.NETHER;
            case END       -> DimensionType.END;
        };
    }

    // Bloques
    public static BlockState elegirBloquePorDimension(ServerWorld sw,
                                                      TipoDimension tipo,
                                                      int nivel,
                                                      Random rnd,
                                                      BlockState fallback) {
        return elegirBloquePorDimension(sw, map(tipo), nivel, rnd, fallback);
    }

    // Drops raros
    public static ItemStack elegirDropRaroPorDimension(ServerWorld sw,
                                                       TipoDimension tipo,
                                                       int nivel,
                                                       Random rnd,
                                                       ItemStack fallback) {
        return elegirDropRaroPorDimension(sw, map(tipo), nivel, rnd, fallback);
    }

    // Entidades raras
    public static EntityType<?> elegirEntidadRaraPorDimension(ServerWorld sw,
                                                              TipoDimension tipo,
                                                              int nivel,
                                                              Random rnd,
                                                              EntityType<?> fallback) {
        return elegirEntidadRaraPorDimension(sw, map(tipo), nivel, rnd, fallback);
    }

    // Cofres vanilla
    public static VanillaChest pickVanillaChestForDimension(TipoDimension tipo,
                                                            int nivel,
                                                            Random rnd) {
        return pickVanillaChestForDimension(map(tipo), nivel, rnd);
    }

    // Nombre de tema
    public static String nombreTemaPorDimension(TipoDimension tipo, int nivel) {
        return nombreTemaPorDimension(map(tipo), nivel);
    }

    /* ==========================================================
     *                       HELPERS
     * ========================================================== */

    private static String[] arr(String... a) { return a; }

    private static Block getBlock(String id) {
        if (id == null) return null;
        Identifier ident = Identifier.tryParse(id.toLowerCase());
        return ident != null ? Registries.BLOCK.getOrEmpty(ident).orElse(null) : null;
    }

    private static Item getItem(String id) {
        if (id == null) return null;
        Identifier ident = Identifier.tryParse(id.toLowerCase());
        return ident != null ? Registries.ITEM.getOrEmpty(ident).orElse(null) : null;
    }

    private static EntityType<?> getEntityType(String id) {
        if (id == null) return null;
        Identifier ident = Identifier.tryParse(id.toLowerCase());
        return ident != null ? Registries.ENTITY_TYPE.getOrEmpty(ident).orElse(null) : null;
    }

    private OneBlockData() {}
}
