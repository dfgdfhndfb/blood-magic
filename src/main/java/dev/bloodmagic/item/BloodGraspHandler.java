package dev.bloodmagic.item;

import dev.bloodmagic.registry.ModParticles;
import dev.bloodmagic.registry.ModSounds;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;

/**
 * A stylized, non-anatomical blood-magic grab. The villager is suspended in
 * a crimson aura; no body parts or anatomical damage are simulated.
 */
public final class BloodGraspHandler {
    private BloodGraspHandler() {}

    public static void grasp(ServerPlayerEntity player) {
        if (player.isSpectator() || player.isCreative()) return;
        ServerWorld world = player.getServerWorld();
        Vec3d look = player.getRotationVec(1.0F).normalize();
        VillagerEntity target = world.getEntitiesByClass(VillagerEntity.class,
                player.getBoundingBox().expand(6.0),
                villager -> villager.isAlive() && !villager.isRemoved()
                        && villager.getBoundingBox().getCenter().subtract(player.getEyePos()).length() <= 6.0
                        && villager.getBoundingBox().getCenter().subtract(player.getEyePos()).normalize().dotProduct(look) > 0.82)
                .stream()
                .min((a, b) -> Double.compare(
                        a.squaredDistanceTo(player), b.squaredDistanceTo(player)))
                .orElse(null);
        if (target == null) return;

        target.addStatusEffect(new StatusEffectInstance(StatusEffects.LEVITATION, 50, 1, false, true, true));
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 8, false, false, true));
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 60, 0, false, false, true));
        target.setVelocity(0.0, 0.16, 0.0);
        target.velocityModified = true;

        for (int i = 0; i < 28; i++) {
            double angle = i * Math.PI * 2.0 / 28.0;
            double x = target.getX() + Math.cos(angle) * 0.65;
            double z = target.getZ() + Math.sin(angle) * 0.65;
            world.spawnParticles(ModParticles.BLOOD_MOTE, x, target.getY() + 0.8, z,
                    2, 0.04, 0.08, 0.04, 0.025);
        }
        world.playSound(null, target.getX(), target.getY(), target.getZ(),
                ModSounds.BLOOD_RELEASE, SoundCategory.PLAYERS, 1.0F, 0.48F);
        player.sendMessage(net.minecraft.text.Text.literal("Кровавые путы схватили цель."), true);
    }

    public static void release(ServerPlayerEntity player) {
        player.sendMessage(net.minecraft.text.Text.literal("Кровавый захват отпущен."), true);
    }
}
