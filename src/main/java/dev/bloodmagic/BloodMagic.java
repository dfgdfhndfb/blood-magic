package dev.bloodmagic;

import dev.bloodmagic.engine.core.BloodMagicRuntime;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BloodMagic implements ModInitializer {
    public static final String MOD_ID = "bloodmagic";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        dev.bloodmagic.registry.ModSounds.initialize();
        dev.bloodmagic.registry.ModEntities.initialize();
        dev.bloodmagic.registry.ModItems.initialize();
        ServerTickEvents.END_SERVER_TICK.register(server ->
                BloodMagicRuntime.getInstance().tickServer());
        LOGGER.info("Blood Magic engine foundation initialized for Minecraft 1.21.1 (Fabric).");
    }
}
