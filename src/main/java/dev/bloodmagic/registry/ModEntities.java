package dev.bloodmagic.registry;

import dev.bloodmagic.BloodMagic;
import dev.bloodmagic.entity.BloodDoubleEntity;
import dev.bloodmagic.entity.BloodGlobEntity;
import dev.bloodmagic.entity.BloodThrallEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.EntityType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModEntities {
    public static final EntityType<BloodGlobEntity> BLOOD_GLOB = Registry.register(
            Registries.ENTITY_TYPE, Identifier.of(BloodMagic.MOD_ID, "blood_glob"),
            FabricEntityTypeBuilder.<BloodGlobEntity>create(SpawnGroup.MISC, BloodGlobEntity::new)
                    .dimensions(EntityDimensions.fixed(0.30F, 0.30F)).trackRangeBlocks(64).trackedUpdateRate(2).build());
    public static final EntityType<BloodThrallEntity> BLOOD_THRALL = Registry.register(
            Registries.ENTITY_TYPE, Identifier.of(BloodMagic.MOD_ID, "blood_thrall"),
            FabricEntityTypeBuilder.<BloodThrallEntity>create(SpawnGroup.CREATURE, BloodThrallEntity::new)
                    .dimensions(EntityDimensions.fixed(0.95F, 0.58F)).trackRangeBlocks(64).trackedUpdateRate(3).build());
    public static final EntityType<BloodDoubleEntity> BLOOD_DOUBLE = Registry.register(
            Registries.ENTITY_TYPE, Identifier.of(BloodMagic.MOD_ID, "blood_double"),
            FabricEntityTypeBuilder.<BloodDoubleEntity>create(SpawnGroup.CREATURE, BloodDoubleEntity::new)
                    .dimensions(EntityDimensions.fixed(0.6F, 1.95F)).trackRangeBlocks(64).trackedUpdateRate(3).build());
    private ModEntities() {}
    public static void initialize() { BloodMagic.LOGGER.info("Registered projectiles, blood biomass and Blood Double."); }
}
