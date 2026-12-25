package dev.bloodmagic.registry;

import dev.bloodmagic.BloodMagic;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModParticles {
    public static final SimpleParticleType BLOOD_MOTE = Registry.register(
            Registries.PARTICLE_TYPE,
            Identifier.of(BloodMagic.MOD_ID, "blood_mote"),
            FabricParticleTypes.simple()
    );
    public static final SimpleParticleType BLOOD_VAPOR = Registry.register(
            Registries.PARTICLE_TYPE,
            Identifier.of(BloodMagic.MOD_ID, "blood_vapor"),
            FabricParticleTypes.simple()
    );
    private ModParticles() {}
    public static void initialize() {
        BloodMagic.LOGGER.info("Registered original Blood Magic particles, including thin blood vapour.");
    }
}