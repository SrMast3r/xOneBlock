package event.core.srmast3r.item;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModItems {

    public static final Item END_ITEM = Registry.register(
            Registries.ITEM,
            Identifier.of("xoneblock", "end_item"),
            new EndItem(new Item.Settings().maxCount(1))
    );

    // ===== NUEVO: NETHER_ITEM =====
    public static final Item NETHER_ITEM = Registry.register(
            Registries.ITEM,
            Identifier.of("xoneblock", "nether_item"),
            new NetherItem(new Item.Settings().maxCount(1))
    );

    private ModItems() {}

    public static void init() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.INGREDIENTS).register(entries -> {
            entries.add(END_ITEM);
            entries.add(NETHER_ITEM); // visible en creativo
        });
    }
}
