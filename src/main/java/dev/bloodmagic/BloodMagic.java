package dev.bloodmagic;

import dev.bloodmagic.engine.core.BloodMagicRuntime;
import dev.bloodmagic.item.BloodAbilityState;
import dev.bloodmagic.item.BloodAbilityCaster;
import dev.bloodmagic.item.BloodGraspHandler;
import dev.bloodmagic.item.BloodMutationManager;
import dev.bloodmagic.item.BloodTentacleAbility;
import dev.bloodmagic.network.CastBloodAbilityPayload;
import dev.bloodmagic.network.BloodGraspPayload;
import dev.bloodmagic.network.SelectBloodAbilityPayload;
import dev.bloodmagic.network.BloodTentacleLashPayload;
import dev.bloodmagic.network.BloodTentacleStatePayload;
import dev.bloodmagic.network.BloodGrappleVisualPayload;
import dev.bloodmagic.network.CombatImpactPayload;
import dev.bloodmagic.registry.ModEntities;
import dev.bloodmagic.registry.ModItems;
import dev.bloodmagic.registry.ModParticles;
import dev.bloodmagic.registry.ModSounds;
import dev.bloodmagic.entity.BloodThrallEntity;
import dev.bloodmagic.entity.BloodDoubleEntity;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;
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
        FabricDefaultAttributeRegistry.register(ModEntities.BLOOD_DOUBLE, VillagerEntity.createVillagerAttributes());

        // Very rare natural spawn in the Overworld. Its villager model and texture are vanilla.
        BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(),
                SpawnGroup.CREATURE, ModEntities.BLOOD_DOUBLE, 1, 1, 1);

        PayloadTypeRegistry.playC2S().register(SelectBloodAbilityPayload.ID, SelectBloodAbilityPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(SelectBloodAbilityPayload.ID, SelectBloodAbilityPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(CastBloodAbilityPayload.ID, CastBloodAbilityPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(BloodGraspPayload.ID, BloodGraspPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(BloodTentacleStatePayload.ID, BloodTentacleStatePayload.CODEC);
        PayloadTypeRegistry.playS2C().register(BloodGrappleVisualPayload.ID, BloodGrappleVisualPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(CombatImpactPayload.ID, CombatImpactPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(BloodTentacleLashPayload.ID, BloodTentacleLashPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(SelectBloodAbilityPayload.ID, (payload, context) ->
                context.server().execute(() -> {
                    int mode = payload.mode() == BloodAbilityState.MODE_TENTACLES ? BloodAbilityState.MODE_TENTACLES
                            : payload.mode() == BloodAbilityState.MODE_THRALL ? BloodAbilityState.MODE_THRALL
                            : payload.mode() == BloodAbilityState.MODE_WAVE ? BloodAbilityState.MODE_WAVE : BloodAbilityState.MODE_GLOBS;
                    BloodAbilityState.setMode(context.player(), mode);
                    ServerPlayNetworking.send(context.player(), new SelectBloodAbilityPayload(mode));
                }));

        ServerPlayNetworking.registerGlobalReceiver(BloodGraspPayload.ID, (payload, context) ->
                context.server().execute(() -> {
                    if (payload.grasp()) BloodGraspHandler.grasp(context.player());
                    else BloodGraspHandler.release(context.player());
                }));

        ServerPlayNetworking.registerGlobalReceiver(BloodTentacleLashPayload.ID, (payload, context) ->
                context.server().execute(() ->
                        BloodTentacleAbility.lash(context.player(), Math.max(0, Math.min(36, payload.chargeTicks())))));

        ServerPlayNetworking.registerGlobalReceiver(CastBloodAbilityPayload.ID, (payload, context) ->
                context.server().execute(() -> {
                    int charge = Math.max(0, Math.min(36, payload.chargeTicks()));
                    BloodAbilityCaster.castSelectedAbility(context.player(), charge);
                }));

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            int mode = BloodAbilityState.getMode(handler.player);
            ServerPlayNetworking.send(handler.player, new SelectBloodAbilityPayload(mode));
            BloodTentacleAbility.sync(handler.player);
            // The CI scenario is spawned automatically; no cheats or client-side command are needed.
            if (Boolean.getBoolean("bloodmagic.testMode")) {
                server.execute(() -> {
                    ServerPlayerEntity player = handler.player;
                    // Exercise the same creative-mode path used during visual debugging.
                    player.changeGameMode(net.minecraft.world.GameMode.CREATIVE);
                    LOGGER.info("Headless test player forced into creative mode to verify essence siphoning.");
                    var world = player.getServerWorld();
                    // The CI runner can spawn inside a cave. Build a tiny safe test dais on the surface.
                    int floorY = world.getTopY(Heightmap.Type.MOTION_BLOCKING, player.getBlockX(), player.getBlockZ());
                    int centerX = player.getBlockX();
                    int centerZ = player.getBlockZ();
                    for (int dx = -4; dx <= 4; dx++) {
                        for (int dz = -4; dz <= 4; dz++) {
                            world.setBlockState(new BlockPos(centerX + dx, floorY - 1, centerZ + dz), Blocks.STONE.getDefaultState());
                            for (int dy = 0; dy <= 3; dy++) {
                                world.setBlockState(new BlockPos(centerX + dx, floorY + dy, centerZ + dz), Blocks.AIR.getDefaultState());
                            }
                        }
                    }
                    player.refreshPositionAndAngles(centerX + 0.5, floorY, centerZ + 0.5, 0.0F, 0.0F);
                    Vec3d spawn = player.getPos().add(0.0, 0.0, 2.0);
                    BloodDoubleEntity bloodDouble = ModEntities.BLOOD_DOUBLE.create(world);
                    if (bloodDouble == null) throw new IllegalStateException("Could not create Blood Double test entity");
                    bloodDouble.refreshPositionAndAngles(spawn.x, floorY, spawn.z, player.getYaw(), 0.0F);
                    bloodDouble.forceRelicReadyForTest();
                    bloodDouble.setAiDisabled(true);
                    boolean spawned = world.spawnEntity(bloodDouble);
                    LOGGER.info("Headless test scenario spawned ready Blood Double {} for {} at {} (spawned={}).",
                            bloodDouble.getUuid(), player.getName().getString(), bloodDouble.getPos(), spawned);

                    // Also render two player-owned oozes in the client smoke-test frame.
                    int biomassCount = 0;
                    for (int side : new int[]{-1, 1}) {
                        BloodThrallEntity biomass = ModEntities.BLOOD_THRALL.create(world);
                        if (biomass == null) throw new IllegalStateException("Could not create Blood Biomass test entity");
                        biomass.refreshPositionAndAngles(centerX + 0.5 + side * 1.45, floorY, centerZ + 3.0,
                                player.getYaw() + side * 8.0F, 0.0F);
                        biomass.setOwner(player);
                        biomass.setTamed(true, true);
                        biomass.setPersistent();
                        if (world.spawnEntity(biomass)) biomassCount++;
                    }
                    LOGGER.info("Headless test scenario spawned {} blood biomasses.", biomassCount);
                });
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            BloodMagicRuntime.getInstance().tickServer();
            BloodGraspHandler.tick(server);
            BloodTentacleAbility.tick(server);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
                BloodGraspHandler.onDisconnect(handler.player));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (entity instanceof net.minecraft.entity.player.PlayerEntity) return;
            if (damageSource.getAttacker() instanceof ServerPlayerEntity player) {
                BloodMutationManager.absorb(player, entity, damageSource);
            } else if (damageSource.getAttacker() instanceof BloodThrallEntity biomass
                    && biomass.getOwner() instanceof ServerPlayerEntity owner) {
                BloodMutationManager.absorb(owner, entity, damageSource);
            }
        });
        LOGGER.info("Blood Magic initialized with persistent player ability selection.");
    }
}
