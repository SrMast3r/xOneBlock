package event.core.srmast3r.registry;

import event.core.srmast3r.XOneBlock;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;

import java.util.function.Function;

public final class ModBlocks {

    private static Block register(String name,
                                  Function<AbstractBlock.Settings, Block> factory,
                                  AbstractBlock.Settings settings,
                                  boolean withItem) {

        Block block = factory.apply(settings);

        Registry.register(Registries.BLOCK, Identifier.of(XOneBlock.MOD_ID, name), block);

        if (withItem) {
            BlockItem blockItem = new BlockItem(block, new Item.Settings());
            Registry.register(Registries.ITEM, Identifier.of((XOneBlock.MOD_ID), name), blockItem);
        }


        return block;
    }

    public static final Block LUCKY_BLOCK = register(
            "lucky_block",
            Block::new,
            AbstractBlock.Settings.create()
                    .strength(0.6f)
                    .sounds(BlockSoundGroup.METAL),
            true
    );

    public static void initialize() {}
}
