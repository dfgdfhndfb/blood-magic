package dev.bloodmagic.entity;

import dev.bloodmagic.registry.ModItems;
import dev.bloodmagic.registry.ModParticles;
import dev.bloodmagic.registry.ModSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.World;
import net.minecraft.server.world.ServerWorld;

/** Textured, pulsing blood projectile with authoritative collision handling. */
public final class BloodGlobEntity extends ThrownItemEntity {
    private int age;

    public BloodGlobEntity(EntityType<? extends BloodGlobEntity> type, World world) { super(type, world); }
    public BloodGlobEntity(World world, LivingEntity owner) {
        super(dev.bloodmagic.registry.ModEntities.BLOOD_GLOB, owner, world);
    }

    @Override protected Item getDefaultItem() { return ModItems.BLOOD_ESSENCE; }

    @Override
    public void tick() {
        super.tick();
        age++;
        if (getWorld().isClient && !isRemoved()) {
            double pulse = 0.12 + (Math.sin(age * 0.58) + 1.0) * 0.055;
            if (age % 2 == 0) for (int i = 0; i < 2; i++) {
                double angle = age * 0.48 + i * Math.PI * 2.0 / 5.0;
                getWorld().addParticle(ModParticles.BLOOD_MOTE,
                        getX() + Math.cos(angle) * pulse,
                        getY() + Math.sin(angle * 1.35) * pulse,
                        getZ() + Math.sin(angle) * pulse,
                        -Math.sin(angle) * 0.008, 0.006, Math.cos(angle) * 0.008);
            }
        }
        if (!getWorld().isClient && age > 65) discard();
    }

    @Override
    protected void onCollision(HitResult hitResult) {
        if (!getWorld().isClient) {
            if (hitResult instanceof EntityHitResult entityHit) {
                Entity hit = entityHit.getEntity();
                if (hit instanceof LivingEntity target && target != getOwner() && target.isAlive()) {
                    target.damage(getDamageSources().thrown(this, getOwner()), 3.0F);
                    target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 90, 1, false, true, true));
                    target.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 55, 0, false, true, true));
                    getWorld().playSound(null, getX(), getY(), getZ(), ModSounds.BLOOD_RELEASE,
                            SoundCategory.PLAYERS, 0.8F, 0.78F + random.nextFloat() * 0.2F);
                }
            }
            if (getWorld() instanceof ServerWorld server) {
                server.spawnParticles(ModParticles.BLOOD_MOTE, getX(), getY(), getZ(),
                        9, 0.085, 0.075, 0.085, 0.045);
            }
            discard();
        }
    }
}