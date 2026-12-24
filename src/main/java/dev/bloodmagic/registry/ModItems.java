package dev.bloodmagic.registry;

import dev.bloodmagic.BloodMagic;
import dev.bloodmagic.item.BloodConvergenceItem;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModItems {
    public static final Item BLOOD_CONVERGENCE = Registry.register(
            Registries.ITEM,
            Identifier.of(BloodMagic.MOD_ID, "blood_convergence"),
            new BloodConvergenceItem(new Item.Settings())
    );

    private ModItems() {}

    public static void initialize() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.COMBAT)
                .register(entries -> entries.add(BLOOD_CONVERGENCE));
        BloodMagic.LOGGER.info("Registered Blood Convergence casting item.");
    }
}
