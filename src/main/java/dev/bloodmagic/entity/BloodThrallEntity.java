package dev.bloodmagic.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.AttackWithOwnerGoal;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.RevengeGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.goal.TrackOwnerAttackerGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.world.World;
import dev.bloodmagic.registry.ModParticles;

/** Player-owned blood-forged thrall. It protects its summoner and follows across terrain. */
public final class BloodThrallEntity extends TameableEntity {
    public BloodThrallEntity(EntityType<? extends BloodThrallEntity> type, World world) {
        super(type, world);
        this.experiencePoints = 8;
    }

    public static DefaultAttributeContainer.Builder createBloodAttributes() {
        return PathAwareEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 38.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.29)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 7.0)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 28.0)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.35);
    }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient && age % 3 == 0) {
            double phase = age * 0.13;
            for (int i = 0; i < 2; i++) {
                double angle = phase + i * Math.PI;
                double x = getX() + Math.cos(angle) * 0.34;
                double z = getZ() + Math.sin(angle) * 0.34;
                double y = getY() + 1.10 + Math.sin(angle * 1.7) * 0.16;
                getWorld().addParticle(ModParticles.BLOOD_MOTE, x, y, z,
                        -Math.cos(angle) * 0.008, 0.012, -Math.sin(angle) * 0.008);
            }
        }
    }

    @Override
    protected void initGoals() {
        goalSelector.add(0, new SwimGoal(this));
        goalSelector.add(1, new MeleeAttackGoal(this, 1.18, true));
        goalSelector.add(2, new FollowOwnerGoal(this, 1.12, 8.0F, 2.5F));
        goalSelector.add(4, new WanderAroundFarGoal(this, 0.82));
        goalSelector.add(5, new LookAtEntityGoal(this, PlayerEntity.class, 8.0F));
        goalSelector.add(6, new LookAroundGoal(this));

        targetSelector.add(1, new TrackOwnerAttackerGoal(this));
        targetSelector.add(2, new AttackWithOwnerGoal(this));
        targetSelector.add(3, new RevengeGoal(this));
        targetSelector.add(4, new ActiveTargetGoal<>(this, HostileEntity.class, true));
    }

    @Override public boolean isBreedingItem(ItemStack stack) { return false; }
    @Override public PassiveEntity createChild(ServerWorld world, PassiveEntity entity) { return null; }

    @Override public boolean canAttackWithOwner(LivingEntity target, LivingEntity owner) {
        return target != owner && super.canAttackWithOwner(target, owner);
    }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ENTITY_WARDEN_HEARTBEAT; }
    @Override protected SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource source) {
        return SoundEvents.ENTITY_HUSK_HURT;
    }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_RAVAGER_DEATH; }
    @Override protected float getSoundVolume() { return 0.42F; }
}
