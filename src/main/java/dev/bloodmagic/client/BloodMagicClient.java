package dev.bloodmagic.client;

import dev.bloodmagic.BloodMagic;
import dev.bloodmagic.engine.core.BloodMagicRuntime;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

public final class BloodMagicClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client ->
                BloodMagicRuntime.getInstance().tickClient(1.0));
        BloodMagic.LOGGER.info("Blood Magic client engine hooks initialized.");
    }
}
