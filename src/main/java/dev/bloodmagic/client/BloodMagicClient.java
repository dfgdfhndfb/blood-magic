package dev.bloodmagic.client;

import dev.bloodmagic.BloodMagic;
import dev.bloodmagic.client.particle.BloodMoteParticle;
import dev.bloodmagic.client.render.BloodGlobEntityRenderer;
import dev.bloodmagic.client.screen.AbilityWheelScreen;
import dev.bloodmagic.client.screen.BloodMagicScreen;
import dev.bloodmagic.engine.core.BloodMagicRuntime;
import dev.bloodmagic.item.BloodConvergenceItem;
import dev.bloodmagic.network.SelectBloodAbilityPayload;
import dev.bloodmagic.registry.ModEntities;
import dev.bloodmagic.registry.ModParticles;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public final class BloodMagicClient implements ClientModInitializer {
    private static KeyBinding openGrimoireKey;
    private static KeyBinding abilityWheelKey;
    private static volatile int selectedAbility = BloodConvergenceItem.MODE_GLOBS;

    @Override
    public void onInitializeClient() {
        EntityRendererRegistry.register(ModEntities.BLOOD_GLOB, BloodGlobEntityRenderer::new);
        ParticleFactoryRegistry.getInstance().register(ModParticles.BLOOD_MOTE, BloodMoteParticle.Factory::new);
        BloodConvergenceVisuals.register();

        openGrimoireKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.bloodmagic.open_grimoire", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, "category.bloodmagic"));
        abilityWheelKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.bloodmagic.ability_wheel", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "category.bloodmagic"));

        ClientPlayNetworking.registerGlobalReceiver(SelectBloodAbilityPayload.ID, (payload, context) ->
                context.client().execute(() -> setSelectedAbility(payload.mode())));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            BloodMagicRuntime.getInstance().tickClient(1.0);
            while (openGrimoireKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new BloodMagicScreen());
                else if (client.currentScreen instanceof BloodMagicScreen) client.setScreen(null);
            }
            while (abilityWheelKey.wasPressed()) {
                if (client.player != null && client.currentScreen == null) {
                    client.setScreen(new AbilityWheelScreen());
                }
            }
        });
        BloodMagic.LOGGER.info("Blood Magic ability wheel registered on G.");
    }

    public static int getSelectedAbility() { return selectedAbility; }

    public static void setSelectedAbility(int mode) {
        selectedAbility = mode == BloodConvergenceItem.MODE_WAVE
                ? BloodConvergenceItem.MODE_WAVE : BloodConvergenceItem.MODE_GLOBS;
    }

    public static void selectAbility(int mode) {
        setSelectedAbility(mode);
        if (ClientPlayNetworking.canSend(SelectBloodAbilityPayload.ID)) {
            ClientPlayNetworking.send(new SelectBloodAbilityPayload(selectedAbility));
        }
    }
}