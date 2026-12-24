package dev.bloodmagic.entity;

import dev.bloodmagic.registry.ModItems;
import dev.bloodmagic.registry.ModSounds;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.sound.SoundCategory;
import net.minecraft.world.World;

/** Visible, pulsing blood projectile. The server owns collision and damage. */
public final class BloodGlobEntity extends ThrownItemEntity {
    private int age;

    public BloodGlobEntity(EntityType<? extends BloodGlobEntity> type, World world) {
        super(type, world);
    }

    public BloodGlobEntity(World world, LivingEntity owner) {
        super(dev.bloodmagic.registry.ModEntities.BLOOD_GLOB, owner, world);
    }

    @Override
    protected Item getDefaultItem() {
        return ModItems.BLOOD_ESSENCE;
    }

    @Override
    public void tick() {
        super.tick();
        age++;
        if (!getWorld().isClient) {
            for (var candidate : getWorld().getOtherEntities(this, getBoundingBox().expand(0.20),
                    e -> e instanceof LivingEntity && e.isAlive() && e != getOwner())) {
                LivingEntity target = (LivingEntity) candidate;
                target.damage(getDamageSources().magic(), 2.5F);
                target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 80, 1, false, true, true));
                target.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 40, 0, false, true, true));
                getWorld().playSound(null, getX(), getY(), getZ(), ModSounds.BLOOD_RELEASE,
                        SoundCategory.PLAYERS, 0.65F, 0.72F + random.nextFloat() * 0.18F);
                discard();
                return;
            }
            if (age > 55 || horizontalCollision || verticalCollision) discard();
        } else {
            double pulse = 0.13 + (Math.sin(age * 0.55) + 1.0) * 0.045;
            for (int i = 0; i < 7; i++) {
                double angle = age * 0.42 + i * (Math.PI * 2.0 / 7.0);
                getWorld().addParticle(net.minecraft.particle.ParticleTypes.CRIMSON_SPORE,
                        getX() + Math.cos(angle) * pulse,
                        getY() + Math.sin(angle * 1.7) * pulse,
                        getZ() + Math.sin(angle) * pulse, 0.0, 0.005, 0.0);
            }
        }
    }
}