package dev.bloodmagic.item;

import dev.bloodmagic.entity.BloodThrallEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.World;

import java.util.Comparator;
import java.util.function.Predicate;

/** Shared line-of-sight targeting for blood siphons and their client visuals. */
public final class BloodTargeting {
    private BloodTargeting() {}

    public static LivingEntity findTarget(World world, PlayerEntity player, double range, double aimDot) {
        return findTarget(world, player, range, aimDot, target -> true);
    }

    public static LivingEntity findTarget(World world, PlayerEntity player, double range, double aimDot,
                                          Predicate<LivingEntity> filter) {
        var eye = player.getEyePos();
        var look = player.getRotationVec(1.0F).normalize();
        return world.getEntitiesByClass(LivingEntity.class, player.getBoundingBox().expand(range),
                        target -> target != player
                                && target instanceof MobEntity
                                && !(target instanceof BloodThrallEntity)
                                && target.isAlive() && !target.isRemoved()
                                && target.getBoundingBox().getCenter().subtract(eye).length() <= range
                                && target.getBoundingBox().getCenter().subtract(eye).normalize().dotProduct(look) >= aimDot
                                && filter.test(target))
                .stream()
                .min(Comparator.comparingDouble(target ->
                        target.getBoundingBox().getCenter().squaredDistanceTo(eye)))
                .orElse(null);
    }
}
