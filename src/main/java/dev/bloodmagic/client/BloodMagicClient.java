package dev.bloodmagic.client;

import dev.bloodmagic.BloodMagic;
import dev.bloodmagic.client.render.BloodGlobEntityRenderer;
import dev.bloodmagic.engine.core.BloodMagicRuntime;
import dev.bloodmagic.registry.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

public final class BloodMagicClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(ModEntities.BLOOD_GLOB, BloodGlobEntityRenderer::new);
        BloodConvergenceVisuals.register();
        ClientTickEvents.END_CLIENT_TICK.register(client ->
                BloodMagicRuntime.getInstance().tickClient(1.0));
        BloodMagic.LOGGER.info("Blood Magic client engine hooks and projectile renderer initialized.");
    }
}
