package dev.bloodmagic.registry;

import dev.bloodmagic.BloodMagic;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.particle.DefaultParticleType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public final class ModParticles {
    public static final DefaultParticleType BLOOD_MOTE = Registry.register(
            Registries.PARTICLE_TYPE,
            Identifier.of(BloodMagic.MOD_ID, "blood_mote"),
            FabricParticleTypes.simple()
    );
    private ModParticles() {}
    public static void initialize() {
        BloodMagic.LOGGER.info("Registered original Blood Magic particle types.");
    }
}