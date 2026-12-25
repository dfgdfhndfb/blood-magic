package dev.bloodmagic.registry;

import dev.bloodmagic.BloodMagic;
import dev.bloodmagic.item.BloodEssenceItem;
import dev.bloodmagic.item.BloodRelicItem;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModItems {
    public static final Item BLOOD_ESSENCE = Registry.register(Registries.ITEM,
            Identifier.of(BloodMagic.MOD_ID, "blood_essence"), new BloodEssenceItem(new Item.Settings()));
    public static final Item BLOOD_RELIC = Registry.register(Registries.ITEM,
            Identifier.of(BloodMagic.MOD_ID, "blood_relic"), new BloodRelicItem(new Item.Settings().maxCount(16)));
    private ModItems() {}
    public static void initialize() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT).register(entries -> {
            entries.add(BLOOD_ESSENCE);
            entries.add(BLOOD_RELIC);
        });
        BloodMagic.LOGGER.info("Registered Blood Essence and Blood Relic items.");
    }
}
