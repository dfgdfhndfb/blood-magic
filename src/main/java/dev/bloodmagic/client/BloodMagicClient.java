package dev.bloodmagic.client;

import dev.bloodmagic.BloodMagic;
import dev.bloodmagic.client.particle.BloodMoteParticle;
import dev.bloodmagic.client.render.BloodGlobEntityRenderer;
import dev.bloodmagic.client.render.BloodThrallRenderer;
import dev.bloodmagic.client.render.BloodVascularTetherRenderer;
import dev.bloodmagic.client.render.BloodThrallModelLayer;
import dev.bloodmagic.client.render.BloodDoubleModelLayer;
import dev.bloodmagic.client.render.BloodDoubleRenderer;
import dev.bloodmagic.client.model.BloodDoubleModel;
import dev.bloodmagic.client.model.BloodThrallModel;
import dev.bloodmagic.client.model.BloodThrallGeometry;
import dev.bloodmagic.engine.model.BloodModelDefinition;
import dev.bloodmagic.engine.texture.BloodTextureMaterial;
import dev.bloodmagic.client.screen.AbilityWheelScreen;
import dev.bloodmagic.client.screen.BloodMagicScreen;
import dev.bloodmagic.engine.core.BloodMagicRuntime;
import dev.bloodmagic.item.BloodAbilityState;
import dev.bloodmagic.item.BloodTentacleTiming;
import dev.bloodmagic.item.BloodTargeting;
import dev.bloodmagic.entity.BloodDoubleEntity;
import net.minecraft.entity.LivingEntity;
import dev.bloodmagic.network.SelectBloodAbilityPayload;
import dev.bloodmagic.network.CastBloodAbilityPayload;
import dev.bloodmagic.network.BloodGraspPayload;
import dev.bloodmagic.network.BloodTentacleLashPayload;
import dev.bloodmagic.network.BloodTentacleStatePayload;
import dev.bloodmagic.network.BloodGrappleVisualPayload;
import dev.bloodmagic.network.CombatImpactPayload;
import dev.bloodmagic.client.particle.BloodVaporParticle;
import dev.bloodmagic.registry.ModEntities;
import dev.bloodmagic.registry.ModParticles;
import dev.bloodmagic.registry.ModSounds;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import java.util.UUID;

public final class BloodMagicClient implements ClientModInitializer {
    private static KeyBinding openGrimoireKey;
    private static KeyBinding abilityWheelKey;
    private static KeyBinding castAbilityKey;
    private static KeyBinding bloodGraspKey;
    private static KeyBinding tentacleLashKey;
    private static boolean bloodGrasping;
    private static volatile boolean tentacleFormActive;
    private static volatile int grappleTargetEntityId = -1;
    private static volatile float grappleTension;
    private static int tentacleLashTicks;
    private static int bloodGraspTicks;
    private static UUID bloodGraspTargetId;
    private static boolean bloodGraspRelicTarget;
    private static int summonImpactTicks;
    private static boolean chargingAbility;
    private static int abilityChargeTicks;
    private static volatile int selectedAbility = BloodAbilityState.MODE_GLOBS;

    @Override
    public void onInitializeClient() {
        dev.bloodmagic.client.render.BloodPbrRenderLayer.register();
        EntityRendererRegistry.register(ModEntities.BLOOD_GLOB, BloodGlobEntityRenderer::new);
        BloodMagicRuntime.getInstance().getModels().registerGeometry(BloodThrallGeometry.create());
        BloodMagicRuntime.getInstance().getModels().registerModel(
                new BloodModelDefinition("blood_thrall", "blood_thrall", "blood_thrall", 0.34F, 1.0F));
        BloodMagicRuntime.getInstance().getTextures().register(new BloodTextureMaterial(
                "blood_thrall",
                Identifier.of(BloodMagic.MOD_ID, "textures/entity/blood_thrall.png"),
                Identifier.of(BloodMagic.MOD_ID, "textures/entity/blood_thrall_emissive.png"),
                0xFFFFFFFF, 0xFFFF6B82, 1.0F));
        EntityModelLayerRegistry.registerModelLayer(BloodThrallModelLayer.LAYER, BloodThrallModel::getTexturedModelData);
        EntityModelLayerRegistry.registerModelLayer(BloodDoubleModelLayer.LAYER, BloodDoubleModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.BLOOD_THRALL, BloodThrallRenderer::new);
        EntityRendererRegistry.register(ModEntities.BLOOD_DOUBLE, BloodDoubleRenderer::new);
        ParticleFactoryRegistry.getInstance().register(ModParticles.BLOOD_MOTE, BloodMoteParticle.Factory::new);
        ParticleFactoryRegistry.getInstance().register(ModParticles.BLOOD_VAPOR, BloodVaporParticle.Factory::new);
        BloodConvergenceVisuals.register();
        BloodVascularTetherRenderer.register();

        openGrimoireKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.bloodmagic.open_grimoire", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, "category.bloodmagic"));
        abilityWheelKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.bloodmagic.ability_wheel", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "category.bloodmagic"));
        castAbilityKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.bloodmagic.cast_ability", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_R, "category.bloodmagic"));
        bloodGraspKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.bloodmagic.blood_grasp", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, "category.bloodmagic"));
        tentacleLashKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.bloodmagic.tentacle_lash", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_V, "category.bloodmagic"));

        ClientPlayNetworking.registerGlobalReceiver(SelectBloodAbilityPayload.ID, (payload, context) ->
                context.client().execute(() -> setSelectedAbility(payload.mode())));
        ClientPlayNetworking.registerGlobalReceiver(BloodTentacleStatePayload.ID, (payload, context) ->
                context.client().execute(() -> {
                    tentacleFormActive = payload.active();
                    if (!payload.active()) clearGrappleVisual();
                }));
        ClientPlayNetworking.registerGlobalReceiver(BloodGrappleVisualPayload.ID, (payload, context) ->
                context.client().execute(() -> {
                    grappleTargetEntityId = payload.targetEntityId();
                    grappleTension = payload.tension();
                }));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            BloodMagicRuntime.getInstance().tickClient(1.0);
            if (tentacleLashTicks > 0) tentacleLashTicks--;
            if (summonImpactTicks > 0) summonImpactTicks--;
            while (openGrimoireKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new BloodMagicScreen());
                else if (client.currentScreen instanceof BloodMagicScreen) client.setScreen(null);
            }
            while (abilityWheelKey.wasPressed()) {
                if (client.player != null && client.currentScreen == null && !chargingAbility) {
                    client.setScreen(new AbilityWheelScreen());
                }
            }
            while (tentacleLashKey.wasPressed()) {
                if (client.player != null && client.currentScreen == null && tentacleFormActive
                        && ClientPlayNetworking.canSend(BloodTentacleLashPayload.ID)) {
                    if (tentacleLashTicks > 0) continue;
                    tentacleLashTicks = BloodTentacleTiming.DURATION;
                    client.player.swingHand(Hand.MAIN_HAND);
                    ClientPlayNetworking.send(new BloodTentacleLashPayload(18));
                }
            }
            boolean graspDown = client.player != null && client.currentScreen == null && bloodGraspKey.isPressed();
            if (graspDown && !bloodGrasping && client.player != null) {
                client.player.swingHand(Hand.MAIN_HAND);
                LivingEntity selected = client.world == null ? null
                        : BloodTargeting.findTarget(client.world, client.player, 8.0, 0.72);
                bloodGraspTargetId = selected == null ? null : selected.getUuid();
                bloodGraspRelicTarget = selected instanceof BloodDoubleEntity;
            }
            if (graspDown != bloodGrasping) {
                bloodGrasping = graspDown;
                if (graspDown) bloodGraspTicks = 0;
                else {
                    bloodGraspTargetId = null;
                    bloodGraspRelicTarget = false;
                }
                BloodMagic.LOGGER.info("Blood grasp key state changed: {} target={}",
                        graspDown, bloodGraspTargetId);
                if (ClientPlayNetworking.canSend(BloodGraspPayload.ID)) {
                    ClientPlayNetworking.send(new BloodGraspPayload(graspDown));
                }
            }
            if (graspDown) bloodGraspTicks = Math.min(60, bloodGraspTicks + 1);
            else bloodGraspTicks = 0;
            boolean castDown = client.player != null && client.currentScreen == null && castAbilityKey.isPressed();
            if (castDown) {
                if (!chargingAbility) {
                    abilityChargeTicks = 0;
                    client.player.playSound(ModSounds.BLOOD_CHARGE, 0.75F, 0.86F);
                }
                chargingAbility = true;
                abilityChargeTicks = Math.min(36, abilityChargeTicks + 1);
            } else if (chargingAbility) {
                chargingAbility = false;
                if (client.player != null && abilityChargeTicks > 0
                        && ClientPlayNetworking.canSend(CastBloodAbilityPayload.ID)) {
                    if (selectedAbility == BloodAbilityState.MODE_THRALL) summonImpactTicks = 11;
                    ClientPlayNetworking.send(new CastBloodAbilityPayload(abilityChargeTicks));
                }
            }
        });
        BloodMagic.LOGGER.info("Blood Magic ability wheel registered on G.");
    }

    public static int getSelectedAbility() { return selectedAbility; }
    public static boolean isChargingAbility() { return chargingAbility; }
    public static boolean isBloodGrasping() { return bloodGrasping; }
    public static boolean isTentacleFormActive() { return tentacleFormActive; }
    public static int getGrappleTargetEntityId() { return grappleTargetEntityId; }
    public static float getGrappleTension() { return grappleTension; }
    private static void clearGrappleVisual() {
        grappleTargetEntityId = -1;
        grappleTension = 0.0F;
    }
    public static int getTentacleLashTicks() { return tentacleLashTicks; }
    public static boolean isTentacleLashing() { return tentacleLashTicks > 0; }
    public static float getTentacleLashProgress() {
        return 1.0F - Math.min(BloodTentacleTiming.DURATION, tentacleLashTicks)
                / (float)BloodTentacleTiming.DURATION;
    }
    public static int getBloodGraspTicks() { return bloodGraspTicks; }
    public static float getBloodGraspProgress() { return Math.min(1.0F, bloodGraspTicks / 60.0F); }
    public static UUID getBloodGraspTargetId() { return bloodGraspTargetId; }
    public static boolean isBloodGraspTarget(LivingEntity entity) {
        return bloodGrasping && !bloodGraspRelicTarget && bloodGraspTicks >= 32
                && bloodGraspTargetId != null && bloodGraspTargetId.equals(entity.getUuid());
    }
    public static boolean isBloodGraspRelicTarget() { return bloodGraspRelicTarget; }
    public static boolean isSummonImpactAnimation() { return summonImpactTicks > 0; }
    public static float getSummonImpactProgress() { return 1.0F - Math.min(11, summonImpactTicks) / 11.0F; }
    public static int getAbilityChargeTicks() { return abilityChargeTicks; }

    public static void setSelectedAbility(int mode) {
        selectedAbility = mode == BloodAbilityState.MODE_TENTACLES ? BloodAbilityState.MODE_TENTACLES
                : mode == BloodAbilityState.MODE_THRALL ? BloodAbilityState.MODE_THRALL
                : mode == BloodAbilityState.MODE_WAVE ? BloodAbilityState.MODE_WAVE : BloodAbilityState.MODE_GLOBS;
    }

    public static void selectAbility(int mode) {
        setSelectedAbility(mode);
        if (ClientPlayNetworking.canSend(SelectBloodAbilityPayload.ID)) {
            ClientPlayNetworking.send(new SelectBloodAbilityPayload(selectedAbility));
        }
    }
}
