package dev.bloodmagic;

import dev.bloodmagic.engine.core.BloodMagicRuntime;
import dev.bloodmagic.item.BloodConvergenceItem;
import dev.bloodmagic.network.SelectBloodAbilityPayload;
import dev.bloodmagic.registry.ModEntities;
import dev.bloodmagic.registry.ModItems;
import dev.bloodmagic.registry.ModParticles;
import dev.bloodmagic.registry.ModSounds;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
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
        ServerPlayNetworking.registerGlobalReceiver(SelectBloodAbilityPayload.ID, (payload, context) ->
                context.server().execute(() -> {
                    int mode = payload.mode() == BloodConvergenceItem.MODE_WAVE
                            ? BloodConvergenceItem.MODE_WAVE : BloodConvergenceItem.MODE_GLOBS;
                    var player = context.player();
                    ItemStack main = player.getMainHandStack();
                    ItemStack off = player.getOffHandStack();
                    if (main.isOf(ModItems.BLOOD_CONVERGENCE)) BloodConvergenceItem.setMode(main, mode);
                    else if (off.isOf(ModItems.BLOOD_CONVERGENCE)) BloodConvergenceItem.setMode(off, mode);
                }));

        ServerTickEvents.END_SERVER_TICK.register(server -> BloodMagicRuntime.getInstance().tickServer());
        LOGGER.info("Blood Magic initialized: selectable abilities, projectiles and engine.");
    }
}