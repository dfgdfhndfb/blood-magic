package dev.bloodmagic.item;

import dev.bloodmagic.entity.BloodGlobEntity;
import dev.bloodmagic.registry.ModEntities;
import dev.bloodmagic.registry.ModSounds;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.UseAction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.particle.ParticleTypes;

public final class BloodConvergenceItem extends Item {
    private static final int MAX_CHARGE_TICKS = 36;

    public BloodConvergenceItem(Settings settings) {
        super(settings.maxCount(1));
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        user.setCurrentHand(hand);
        if (!world.isClient) {
            world.playSound(null, user.getX(), user.getY(), user.getZ(),
                    ModSounds.BLOOD_CHARGE, SoundCategory.PLAYERS, 0.9F, 0.82F);
        }
        return TypedActionResult.consume(stack);
    }

    @Override
    public UseAction getUseAction(ItemStack stack) {
        return UseAction.BOW;
    }

    @Override
    public int getMaxUseTime(ItemStack stack, LivingEntity user) {
        return MAX_CHARGE_TICKS;
    }

    @Override
    public void usageTick(World world, LivingEntity user, ItemStack stack, int remainingUseTicks) {
        if (!(user instanceof PlayerEntity player) || world.isClient) return;
        ServerWorld serverWorld = (ServerWorld) world;

        // Two independent spirals frame the forearms while the bow-style casting pose holds.
        double yaw = Math.toRadians(player.getYaw());
        double sideX = Math.cos(yaw);
        double sideZ = Math.sin(yaw);
        double phase = (MAX_CHARGE_TICKS - remainingUseTicks) * 0.48;
        for (int side : new int[]{-1, 1}) {
            double wristX = player.getX() + sideX * side * 0.38;
            double wristY = player.getY() + 0.92;
            double wristZ = player.getZ() + sideZ * side * 0.38;
            for (int i = 0; i < 3; i++) {
                double angle = phase + i * (Math.PI * 2.0 / 3.0) * side;
                double radius = 0.10 + i * 0.035;
                serverWorld.spawnParticles(ParticleTypes.CRIMSON_SPORE,
                        wristX + Math.cos(angle) * radius, wristY + Math.sin(angle) * radius,
                        wristZ + Math.sin(angle * 0.8) * radius,
                        1, 0.012, 0.025, 0.012, 0.0);
            }
            serverWorld.spawnParticles(ParticleTypes.DAMAGE_INDICATOR,
                    wristX, wristY, wristZ, 1, 0.025, 0.035, 0.025, 0.0);
        }
        if (remainingUseTicks % 9 == 0) {
            world.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.BLOOD_ALTAR_HUM, SoundCategory.PLAYERS, 0.22F, 1.25F);
        }
    }

    @Override
    public void onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
        if (!(user instanceof PlayerEntity player) || world.isClient) return;
        ServerWorld serverWorld = (ServerWorld) world;
        int charged = Math.max(0, MAX_CHARGE_TICKS - remainingUseTicks);
        int globCount = Math.min(11, 3 + charged / 4);
        Vec3d look = player.getRotationVec(1.0F).normalize();
        Vec3d origin = player.getEyePos().add(look.multiply(0.55));

        for (int i = 0; i < globCount; i++) {
            BloodGlobEntity glob = new BloodGlobEntity(ModEntities.BLOOD_GLOB, world);
            glob.setOwner(player);
            glob.refreshPositionAndAngles(origin.x, origin.y, origin.z, player.getYaw(), player.getPitch());

            // A dense fan: most globules stay near the crosshair, with a few spreading wide.
            double spread = charged >= 20 ? 0.105 : 0.16;
            double dx = look.x + (player.getRandom().nextDouble() - 0.5) * spread;
            double dy = look.y + (player.getRandom().nextDouble() - 0.5) * spread;
            double dz = look.z + (player.getRandom().nextDouble() - 0.5) * spread;
            Vec3d direction = new Vec3d(dx, dy, dz).normalize();
            glob.setVelocity(direction.multiply(0.82 + player.getRandom().nextDouble() * 0.12));
            world.spawnEntity(glob);
        }

        world.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.ABILITY_CAST, SoundCategory.PLAYERS, 1.0F, 0.68F);
        serverWorld.spawnParticles(ParticleTypes.CRIMSON_SPORE,
                origin.x, origin.y, origin.z, 34, 0.22, 0.18, 0.22, 0.08);
        serverWorld.spawnParticles(ParticleTypes.DAMAGE_INDICATOR,
                origin.x, origin.y, origin.z, 12, 0.18, 0.15, 0.18, 0.04);
        player.getItemCooldownManager().set(this, 24);
    }
}
