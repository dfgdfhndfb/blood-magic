package dev.bloodmagic.entity;

import dev.bloodmagic.registry.ModSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.UUID;

/** Fast, pulsing blood projectile. Server owns collision and damage; clients render its trail. */
public final class BloodGlobEntity extends Entity {
    private UUID ownerUuid;
    private int age;

    public BloodGlobEntity(EntityType<? extends BloodGlobEntity> type, World world) {
        super(type, world);
    }

    public void setOwner(LivingEntity owner) {
        this.ownerUuid = owner == null ? null : owner.getUuid();
    }

    @Override
    protected void initDataTracker(net.minecraft.entity.data.DataTracker.Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();
        age++;
        Vec3d velocity = getVelocity();
        setPosition(getX() + velocity.x, getY() + velocity.y, getZ() + velocity.z);

        if (getWorld().isClient) {
            double pulse = 0.10 + (Math.sin(age * 0.55) + 1.0) * 0.045;
            for (int i = 0; i < 5; i++) {
                double angle = age * 0.42 + i * (Math.PI * 2.0 / 5.0);
                getWorld().addParticle(ParticleTypes.CRIMSON_SPORE,
                        getX() + Math.cos(angle) * pulse,
                        getY() + Math.sin(angle * 1.7) * pulse,
                        getZ() + Math.sin(angle) * pulse,
                        0.0, 0.005, 0.0);
            }
            if (age % 3 == 0) {
                getWorld().addParticle(ParticleTypes.DAMAGE_INDICATOR,
                        getX(), getY(), getZ(), 0.0, 0.025, 0.0);
            }
        } else {
            Box hitBox = getBoundingBox().expand(0.16);
            for (Entity candidate : getWorld().getOtherEntities(this, hitBox,
                    entity -> entity instanceof LivingEntity && entity.isAlive()
                            && (ownerUuid == null || !ownerUuid.equals(entity.getUuid())))) {
                LivingEntity target = (LivingEntity) candidate;
                DamageSource source = getDamageSources().magic();
                target.damage(source, 2.5F);
                target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 80, 1, false, true, true));
                target.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 40, 0, false, true, true));
                getWorld().playSound(null, getX(), getY(), getZ(),
                        ModSounds.BLOOD_RELEASE, SoundCategory.PLAYERS, 0.65F, 0.72F + random.nextFloat() * 0.18F);
                discard();
                return;
            }

            if (!getWorld().getBlockCollisions(this, getBoundingBox()).iterator().hasNext()) {
                setVelocity(velocity.multiply(0.985).add(0.0, -0.0015, 0.0));
            } else {
                discard();
            }
            if (age > 50) discard();
        }
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        if (nbt.containsUuid("Owner")) ownerUuid = nbt.getUuid("Owner");
        age = nbt.getInt("Age");
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
        if (ownerUuid != null) nbt.putUuid("Owner", ownerUuid);
        nbt.putInt("Age", age);
    }
}
