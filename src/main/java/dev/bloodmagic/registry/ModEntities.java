package dev.bloodmagic.registry;

import dev.bloodmagic.BloodMagic;
import dev.bloodmagic.entity.BloodGlobEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.EntityType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModEntities {
    public static final EntityType<BloodGlobEntity> BLOOD_GLOB = Registry.register(
            Registries.ENTITY_TYPE,
            Identifier.of(BloodMagic.MOD_ID, "blood_glob"),
            FabricEntityTypeBuilder.<BloodGlobEntity>create(SpawnGroup.MISC, BloodGlobEntity::new)
                    .dimensions(EntityDimensions.fixed(0.28F, 0.28F))
                    .trackRangeBlocks(64)
                    .trackedUpdateRate(2)
                    .build()
    );

    private ModEntities() {}

    public static void initialize() {
        BloodMagic.LOGGER.info("Registered Blood Magic projectile entities.");
    }
}
