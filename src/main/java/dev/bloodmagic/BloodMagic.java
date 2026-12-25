package dev.bloodmagic;

import dev.bloodmagic.engine.core.BloodMagicRuntime;
import dev.bloodmagic.item.BloodAbilityState;
import dev.bloodmagic.item.BloodAbilityCaster;
import dev.bloodmagic.item.BloodGraspHandler;
import dev.bloodmagic.network.CastBloodAbilityPayload;
import dev.bloodmagic.network.BloodGraspPayload;
import dev.bloodmagic.network.SelectBloodAbilityPayload;
import dev.bloodmagic.registry.ModEntities;
import dev.bloodmagic.registry.ModItems;
import dev.bloodmagic.registry.ModParticles;
import dev.bloodmagic.registry.ModSounds;
import dev.bloodmagic.entity.BloodThrallEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BloodMagic implements ModInitializer {
    public static final String MOD_ID = "bloodmagic";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        ModSounds.initialize();
        ModParticles.initialize();
        ModItems.initialize();
        ModEntities.initialize();
        FabricDefaultAttributeRegistry.register(ModEntities.BLOOD_THRALL, BloodThrallEntity.createBloodAttributes());

        PayloadTypeRegistry.playC2S().register(SelectBloodAbilityPayload.ID, SelectBloodAbilityPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SelectBloodAbilityPayload.ID, SelectBloodAbilityPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(CastBloodAbilityPayload.ID, CastBloodAbilityPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(BloodGraspPayload.ID, BloodGraspPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(SelectBloodAbilityPayload.ID, (payload, context) ->
                context.server().execute(() -> {
                    int mode = payload.mode() == BloodAbilityState.MODE_THRALL ? BloodAbilityState.MODE_THRALL
                            : payload.mode() == BloodAbilityState.MODE_WAVE ? BloodAbilityState.MODE_WAVE : BloodAbilityState.MODE_GLOBS;
                    BloodAbilityState.setMode(context.player(), mode);
                    ServerPlayNetworking.send(context.player(), new SelectBloodAbilityPayload(mode));
                }));

        ServerPlayNetworking.registerGlobalReceiver(BloodGraspPayload.ID, (payload, context) ->
                context.server().execute(() -> {
                    if (payload.grasp()) BloodGraspHandler.grasp(context.player());
                    else BloodGraspHandler.release(context.player());
                }));

        ServerPlayNetworking.registerGlobalReceiver(CastBloodAbilityPayload.ID, (payload, context) ->
                context.server().execute(() -> {
                    int charge = Math.max(0, Math.min(36, payload.chargeTicks()));
                    BloodAbilityCaster.castSelectedAbility(context.player(), charge);
                }));

        // Restore the player's last chosen spell when joining a world/server.
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            int mode = BloodAbilityState.getMode(handler.player);
            ServerPlayNetworking.send(handler.player, new SelectBloodAbilityPayload(mode));
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {\n            BloodMagicRuntime.getInstance().tickServer();\n            BloodGraspHandler.tick(server);\n        });\n        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->\n                BloodGraspHandler.onDisconnect(handler.player));
        LOGGER.info("Blood Magic initialized with persistent player ability selection.");
    }
}