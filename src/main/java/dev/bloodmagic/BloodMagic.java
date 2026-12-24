package dev.bloodmagic;

import dev.bloodmagic.engine.core.BloodMagicRuntime;
import dev.bloodmagic.item.BloodConvergenceItem;
import dev.bloodmagic.item.BloodAbilityCaster;
import dev.bloodmagic.network.CastBloodAbilityPayload;
import dev.bloodmagic.network.SelectBloodAbilityPayload;
import dev.bloodmagic.registry.ModEntities;
import dev.bloodmagic.registry.ModItems;
import dev.bloodmagic.registry.ModParticles;
import dev.bloodmagic.registry.ModSounds;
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

        PayloadTypeRegistry.playC2S().register(SelectBloodAbilityPayload.ID, SelectBloodAbilityPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SelectBloodAbilityPayload.ID, SelectBloodAbilityPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(CastBloodAbilityPayload.ID, CastBloodAbilityPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(SelectBloodAbilityPayload.ID, (payload, context) ->
                context.server().execute(() -> {
                    int mode = payload.mode() == BloodConvergenceItem.MODE_WAVE
                            ? BloodConvergenceItem.MODE_WAVE : BloodConvergenceItem.MODE_GLOBS;
                    BloodConvergenceItem.setMode(context.player(), mode);
                    ServerPlayNetworking.send(context.player(), new SelectBloodAbilityPayload(mode));
                }));

        ServerPlayNetworking.registerGlobalReceiver(CastBloodAbilityPayload.ID, (payload, context) ->
                context.server().execute(() -> {
                    int charge = Math.max(0, Math.min(36, payload.chargeTicks()));
                    BloodAbilityCaster.castSelectedAbility(context.player(), charge);
                }));

        // Restore the player's last chosen spell when joining a world/server.
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            int mode = BloodConvergenceItem.getMode(handler.player);
            ServerPlayNetworking.send(handler.player, new SelectBloodAbilityPayload(mode));
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> BloodMagicRuntime.getInstance().tickServer());
        LOGGER.info("Blood Magic initialized with persistent player ability selection.");
    }
}