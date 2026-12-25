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

/** Player-owned semi-liquid blood biomass. It slides close to the ground rather than walking. */
public final class BloodThrallEntity extends TameableEntity {
    public BloodThrallEntity(EntityType<? extends BloodThrallEntity> type, World world) {
        super(type, world);
        this.experiencePoints = 8;
    }

    public static DefaultAttributeContainer.Builder createBloodAttributes() {
        return PathAwareEntity.createMobAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, 112.0)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, 0.34)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, 7.0)
                .add(EntityAttributes.GENERIC_ARMOR, 8.0)
                .add(EntityAttributes.GENERIC_ARMOR_TOUGHNESS, 4.0)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 32.0)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 0.88);
    }

    @Override
    public void tick() {
        super.tick();
        // The creature slowly knits itself back together between fights.
        if (!getWorld().isClient && isAlive() && age % 60 == 0 && getHealth() < getMaxHealth()) {
            heal(1.0F);
        }
        if (getWorld().isClient && !isRemoved()) {
            if (age % 8 == 0) {
                double x = getX() + (random.nextDouble() - 0.5) * 0.34;
                double z = getZ() + (random.nextDouble() - 0.5) * 0.34;
                getWorld().addParticle(ModParticles.BLOOD_VAPOR,
                        x, getY() + 0.20 + random.nextDouble() * 0.13, z,
                        (random.nextDouble() - 0.5) * 0.003, 0.008 + random.nextDouble() * 0.004,
                        (random.nextDouble() - 0.5) * 0.003);
            }
            if (age % 13 == 0) {
                double angle = age * 0.21;
                getWorld().addParticle(ModParticles.BLOOD_MOTE,
                        getX() + Math.cos(angle) * 0.26, getY() + 0.13,
                        getZ() + Math.sin(angle) * 0.26, 0, 0.008, 0);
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
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ENTITY_SLIME_SQUISH; }
    @Override protected SoundEvent getHurtSound(net.minecraft.entity.damage.DamageSource source) {
        return SoundEvents.ENTITY_SLIME_HURT;
    }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_SLIME_DEATH; }
    @Override protected float getSoundVolume() { return 0.35F; }
}
