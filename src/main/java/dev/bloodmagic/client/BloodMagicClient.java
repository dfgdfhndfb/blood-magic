package dev.bloodmagic.client;

import dev.bloodmagic.BloodMagic;
import dev.bloodmagic.client.render.BloodGlobEntityRenderer;
import dev.bloodmagic.client.screen.BloodMagicScreen;
import dev.bloodmagic.engine.core.BloodMagicRuntime;
import dev.bloodmagic.network.SelectBloodAbilityPayload;
import dev.bloodmagic.registry.ModEntities;
import dev.bloodmagic.registry.ModParticles;
import dev.bloodmagic.client.particle.BloodMoteParticle;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public final class BloodMagicClient implements ClientModInitializer {
    private static KeyBinding openGrimoireKey;

    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(ModEntities.BLOOD_GLOB, BloodGlobEntityRenderer::new);
        ParticleFactoryRegistry.getInstance().register(ModParticles.BLOOD_MOTE, BloodMoteParticle.Factory::new);
        BloodConvergenceVisuals.register();
        openGrimoireKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.bloodmagic.open_grimoire", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, "category.bloodmagic"));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            BloodMagicRuntime.getInstance().tickClient(1.0);
            while (openGrimoireKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new BloodMagicScreen());
                else if (client.currentScreen instanceof BloodMagicScreen) client.setScreen(null);
            }
        });
        BloodMagic.LOGGER.info("Blood Magic grimoire and visible glob renderer initialized.");
    }

    public static void selectAbility(int mode) {
        ClientPlayNetworking.send(new SelectBloodAbilityPayload(mode));
    }
}