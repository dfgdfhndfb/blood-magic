package dev.bloodmagic.item;

import dev.bloodmagic.entity.BloodGlobEntity;
import dev.bloodmagic.registry.ModEntities;
import dev.bloodmagic.registry.ModParticles;
import dev.bloodmagic.registry.ModSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.server.world.ServerWorld;

/** Casts the selected blood ability directly from the player's bare hands. */
public final class BloodAbilityCaster {
    private BloodAbilityCaster() {}

    public static void castSelectedAbility(PlayerEntity player, int chargedTicks) {
        World world = player.getWorld();
        if (world.isClient || player.isSpectator()) return;
        int charged = Math.max(0, Math.min(36, chargedTicks));
        float charge = charged / 36.0F;
        if (BloodConvergenceItem.getMode(player) == BloodConvergenceItem.MODE_WAVE) {
            castWave(player, (ServerWorld) world, charge);
        } else {
            castGlobBarrage(player, (ServerWorld) world, charged);
        }
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.ABILITY_CAST, SoundCategory.PLAYERS, 1.0F,
                BloodConvergenceItem.getMode(player) == BloodConvergenceItem.MODE_WAVE ? 0.68F : 0.92F);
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
                44, 0.24, 0.20, 0.24, 0.12);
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
            for (int strand = 0; strand < 12; strand++) {
                double angle = strand * Math.PI * 2.0 / 12.0 + player.age * 0.18;
                Vec3d point = center.add(side.multiply(Math.cos(angle) * radius))
                        .add(up.multiply(Math.sin(angle) * radius));
                world.spawnParticles(ModParticles.BLOOD_MOTE, point.x, point.y, point.z,
                        2, 0.025, 0.025, 0.025, 0.008);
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
            target.damage(world.getDamageSources().magic(), 3.0F + charge * 5.0F);
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,
                    80 + (int)(charge * 80), 1, false, true, true));
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS,
                    50, 0, false, true, true));
        }
        world.spawnParticles(ModParticles.BLOOD_MOTE, origin.x, origin.y, origin.z,
                42, 0.24, 0.20, 0.24, 0.06);
    }
}
