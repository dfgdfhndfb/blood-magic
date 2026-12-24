package dev.bloodmagic.entity;

import dev.bloodmagic.registry.ModSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.DustParticleEffect;
import org.joml.Vector3f;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.UUID;

/** Fast, pulsing blood projectile. Server owns collision and damage; clients render its trail. */
public final class BloodGlobEntity extends Entity {
    private static final DustParticleEffect BLOOD_DARK = new DustParticleEffect(new Vector3f(0.28F, 0.003F, 0.016F), 1.35F);
    private static final DustParticleEffect BLOOD_RED = new DustParticleEffect(new Vector3f(0.92F, 0.012F, 0.045F), 0.9F);
    private static final DustParticleEffect BLOOD_CORE = new DustParticleEffect(new Vector3f(1.0F, 0.14F, 0.21F), 0.5F);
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
            // Rotating three-colour shell: dark blood body, scarlet orbit and hot core.
            double pulse = 0.085 + (Math.sin(age * 0.62) + 1.0) * 0.055;
            for (int i = 0; i < 12; i++) {
                double angle = age * 0.48 + i * (Math.PI * 2.0 / 12.0);
                double wobble = Math.sin(angle * 1.7) * pulse * 0.55;
                getWorld().addParticle(i % 4 == 0 ? BLOOD_CORE : BLOOD_RED,
                        getX() + Math.cos(angle) * pulse, getY() + wobble,
                        getZ() + Math.sin(angle) * pulse,
                        -velocity.x * 0.025, 0.004, -velocity.z * 0.025);
            }
            getWorld().addParticle(BLOOD_DARK, getX(), getY(), getZ(), 0.0, 0.0, 0.0);
            if (age % 2 == 0) getWorld().addParticle(BLOOD_RED, getX(), getY(), getZ(),
                    -velocity.x * 0.045, -velocity.y * 0.02, -velocity.z * 0.045);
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
