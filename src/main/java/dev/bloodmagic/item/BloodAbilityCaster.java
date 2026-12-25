package dev.bloodmagic.item;

import dev.bloodmagic.entity.BloodGlobEntity;
import dev.bloodmagic.entity.BloodThrallEntity;
import dev.bloodmagic.registry.ModEntities;
import dev.bloodmagic.registry.ModParticles;
import dev.bloodmagic.registry.ModSounds;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.text.Text;
import net.minecraft.server.world.ServerWorld;

/** Casts the selected blood ability directly from the player's bare hands. */
public final class BloodAbilityCaster {
    private BloodAbilityCaster() {}

    public static void castSelectedAbility(PlayerEntity player, int chargedTicks) {
        World world = player.getWorld();
        if (world.isClient || player.isSpectator()) return;
        int charged = Math.max(0, Math.min(36, chargedTicks));
        float charge = charged / 36.0F;
        int mode = BloodAbilityState.getMode(player);
        if (mode == BloodAbilityState.MODE_TENTACLES) {
            if (player instanceof ServerPlayerEntity serverPlayer) BloodTentacleAbility.toggle(serverPlayer);
        } else if (mode == BloodAbilityState.MODE_THRALL) {
            summonThralls(player, (ServerWorld) world, charged);
        } else if (mode == BloodAbilityState.MODE_WAVE) {
            castWave(player, (ServerWorld) world, charge);
        } else {
            castGlobBarrage(player, (ServerWorld) world, charged);
        }
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.ABILITY_CAST, SoundCategory.PLAYERS, 1.0F,
                mode == BloodAbilityState.MODE_TENTACLES ? 0.52F
                        : mode == BloodAbilityState.MODE_THRALL ? 0.58F
                        : mode == BloodAbilityState.MODE_WAVE ? 0.68F : 0.92F);
    }

    private static void summonThralls(PlayerEntity player, ServerWorld world, int charged) {
        int owned = world.getEntitiesByClass(BloodThrallEntity.class,
                player.getBoundingBox().expand(48.0),
                thrall -> thrall.isAlive() && thrall.getOwner() == player).size();
        int amount = Math.min(3 - owned, 1 + charged / 18);
        if (amount <= 0) {
            player.sendMessage(Text.literal("Кровавые биомассы уже достигли предела (3)."), true);
            return;
        }
        for (int i = 0; i < amount; i++) {
            double angle = player.getYaw() * Math.PI / 180.0 + Math.PI + (i - (amount - 1) / 2.0) * 0.92;
            double distance = 1.18 + i * 0.52;
            double x = player.getX() + Math.sin(angle) * distance;
            double z = player.getZ() + Math.cos(angle) * distance;
            BloodThrallEntity thrall = new BloodThrallEntity(ModEntities.BLOOD_THRALL, world);
            thrall.refreshPositionAndAngles(x, player.getY(), z, player.getYaw() + 180.0F, 0.0F);
            thrall.setOwner(player);
            thrall.setTamed(true, true);
            thrall.setPersistent();
            thrall.setHealth(thrall.getMaxHealth());
            world.spawnEntity(thrall);
            world.spawnParticles(ModParticles.BLOOD_MOTE, x, player.getY() + 0.05, z,
                    12, 0.18, 0.07, 0.18, 0.028);
            world.spawnParticles(ModParticles.BLOOD_VAPOR, x, player.getY() + 0.10, z,
                    3, 0.10, 0.05, 0.10, 0.006);
        }
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.BLOOD_RELEASE, SoundCategory.PLAYERS, 1.2F, 0.55F);
    }

    private static void castGlobBarrage(PlayerEntity player, ServerWorld world, int charged) {
        int globCount = Math.min(11, 3 + charged / 4);
        Vec3d look = player.getRotationVec(1.0F).normalize();
        Vec3d origin = player.getEyePos().add(look.multiply(0.62));
        for (int i = 0; i < globCount; i++) {
            BloodGlobEntity glob = new BloodGlobEntity(ModEntities.BLOOD_GLOB, world);
            glob.setOwner(player);
            glob.refreshPositionAndAngles(origin.x, origin.y, origin.z, player.getYaw(), player.getPitch());
            double spread = charged >= 20 ? 0.105 : 0.16;
            Vec3d direction = new Vec3d(
                    look.x + (player.getRandom().nextDouble() - 0.5) * spread,
                    look.y + (player.getRandom().nextDouble() - 0.5) * spread,
                    look.z + (player.getRandom().nextDouble() - 0.5) * spread).normalize();
            glob.setVelocity(direction.multiply(0.82 + player.getRandom().nextDouble() * 0.12));
            world.spawnEntity(glob);
        }
        world.spawnParticles(ModParticles.BLOOD_MOTE, origin.x, origin.y, origin.z,
                14, 0.11, 0.09, 0.11, 0.045);
        world.spawnParticles(ModParticles.BLOOD_VAPOR, origin.x, origin.y, origin.z,
                5, 0.07, 0.06, 0.07, 0.008);
    }

    private static void castWave(PlayerEntity player, ServerWorld world, float charge) {
        Vec3d look = player.getRotationVec(1.0F).normalize();
        Vec3d origin = player.getEyePos().add(look.multiply(0.65));
        double reach = 5.0 + charge * 7.0;
        double halfWidth = 0.55 + charge * 0.75;
        Vec3d end = origin.add(look.multiply(reach));
        Vec3d side = look.crossProduct(new Vec3d(0, 1, 0)).normalize();
        if (side.lengthSquared() < 0.001) side = new Vec3d(1, 0, 0);
        Vec3d up = look.crossProduct(side).normalize();

        for (int step = 1; step <= 24; step++) {
            double t = step / 24.0;
            Vec3d center = origin.add(look.multiply(reach * t));
            double radius = halfWidth * t + 0.06;
            if (step % 2 == 0) for (int strand = 0; strand < 5; strand++) {
                double angle = strand * Math.PI * 2.0 / 12.0 + player.age * 0.18;
                Vec3d point = center.add(side.multiply(Math.cos(angle) * radius))
                        .add(up.multiply(Math.sin(angle) * radius));
                world.spawnParticles(ModParticles.BLOOD_MOTE, point.x, point.y, point.z,
                        1, 0.012, 0.012, 0.012, 0.003);
            }
            world.spawnParticles(ModParticles.BLOOD_MOTE, center.x, center.y, center.z,
                    3, 0.10, 0.10, 0.10, 0.012);
        }

        Box area = new Box(origin, end).expand(halfWidth + 0.6);
        for (Entity entity : world.getOtherEntities(player, area, e -> e instanceof LivingEntity && e.isAlive())) {
            LivingEntity target = (LivingEntity) entity;
            Vec3d toTarget = target.getBoundingBox().getCenter().subtract(origin);
            double distance = toTarget.length();
            if (distance > reach || distance < 0.01
                    || toTarget.normalize().dotProduct(look) < 0.88 - charge * 0.12) continue;
            target.damage(world.getDamageSources().playerAttack(player), 3.0F + charge * 5.0F);
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,
                    80 + (int)(charge * 80), 1, false, true, true));
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS,
                    50, 0, false, true, true));
        }
        world.spawnParticles(ModParticles.BLOOD_MOTE, origin.x, origin.y, origin.z,
                18, 0.14, 0.12, 0.14, 0.035);
    }
}
