package dev.bloodmagic.item;

import dev.bloodmagic.entity.BloodGlobEntity;
import dev.bloodmagic.registry.ModEntities;
import dev.bloodmagic.registry.ModSounds;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.UseAction;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.server.world.ServerWorld;
import org.joml.Vector3f;

public final class BloodConvergenceItem extends Item {
    public static final int MODE_GLOBS = 0;
    public static final int MODE_WAVE = 1;
    private static final String MODE_KEY = "BloodAbilityMode";
    private static final int MAX_CHARGE_TICKS = 36;
    private static final DustParticleEffect BLOOD_DARK = new DustParticleEffect(new Vector3f(0.28F, 0.003F, 0.016F), 1.55F);
    private static final DustParticleEffect BLOOD_RED = new DustParticleEffect(new Vector3f(0.95F, 0.012F, 0.055F), 1.05F);
    private static final DustParticleEffect BLOOD_CORE = new DustParticleEffect(new Vector3f(1.0F, 0.16F, 0.24F), 0.65F);

    public BloodConvergenceItem(Settings settings) { super(settings.maxCount(1)); }

    public static int getMode(ItemStack stack) {
        NbtComponent data = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (data == null) return MODE_GLOBS;
        return data.copyNbt().getInt(MODE_KEY) == MODE_WAVE ? MODE_WAVE : MODE_GLOBS;
    }

    public static void setMode(ItemStack stack, int mode) {
        var nbt = stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt();
        nbt.putInt(MODE_KEY, mode == MODE_WAVE ? MODE_WAVE : MODE_GLOBS);
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack stack = user.getStackInHand(hand);
        user.setCurrentHand(hand);
        if (!world.isClient) world.playSound(null, user.getX(), user.getY(), user.getZ(),
                ModSounds.BLOOD_CHARGE, SoundCategory.PLAYERS, 0.9F, 0.82F);
        return TypedActionResult.consume(stack);
    }

    @Override public UseAction getUseAction(ItemStack stack) { return UseAction.BOW; }
    @Override public int getMaxUseTime(ItemStack stack, LivingEntity user) { return MAX_CHARGE_TICKS; }

    @Override
    public void usageTick(World world, LivingEntity user, ItemStack stack, int remainingUseTicks) {
        if (!world.isClient && remainingUseTicks % 9 == 0)
            world.playSound(null, user.getX(), user.getY(), user.getZ(),
                    ModSounds.BLOOD_ALTAR_HUM, SoundCategory.PLAYERS, 0.22F, 1.25F);
    }

    @Override
    public void onStoppedUsing(ItemStack stack, World world, LivingEntity user, int remainingUseTicks) {
        if (!(user instanceof PlayerEntity player) || world.isClient) return;
        int charged = Math.max(0, MAX_CHARGE_TICKS - remainingUseTicks);
        float charge = Math.min(1.0F, charged / (float) MAX_CHARGE_TICKS);
        if (getMode(stack) == MODE_WAVE) castWave(player, world, charge);
        else castGlobBarrage(player, world, charged);
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.ABILITY_CAST, SoundCategory.PLAYERS, 1.0F, getMode(stack) == MODE_WAVE ? 0.68F : 0.92F);
        player.getItemCooldownManager().set(this, 24);
    }

    private void castGlobBarrage(PlayerEntity player, World world, int charged) {
        ServerWorld server = (ServerWorld) world;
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
        server.spawnParticles(BLOOD_CORE, origin.x, origin.y, origin.z, 34, 0.22, 0.18, 0.22, 0.08);
        server.spawnParticles(BLOOD_RED, origin.x, origin.y, origin.z, 24, 0.18, 0.15, 0.18, 0.04);
    }

    private void castWave(PlayerEntity player, World world, float charge) {
        ServerWorld server = (ServerWorld) world;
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
                server.spawnParticles(strand % 4 == 0 ? BLOOD_CORE : BLOOD_RED,
                        point.x, point.y, point.z, 2, 0.025, 0.025, 0.025, 0.008);
            }
            server.spawnParticles(BLOOD_DARK, center.x, center.y, center.z, 3, 0.10, 0.10, 0.10, 0.012);
        }
        Box area = new Box(origin, end).expand(halfWidth + 0.6);
        for (Entity entity : world.getOtherEntities(player, area, e -> e instanceof LivingEntity && e.isAlive())) {
            LivingEntity target = (LivingEntity) entity;
            Vec3d toTarget = target.getBoundingBox().getCenter().subtract(origin);
            double distance = toTarget.length();
            if (distance > reach || distance < 0.01 || toTarget.normalize().dotProduct(look) < 0.88 - charge * 0.12) continue;
            target.damage(world.getDamageSources().magic(), 3.0F + charge * 5.0F);
            target.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(
                    net.minecraft.entity.effect.StatusEffects.SLOWNESS, 80 + (int)(charge * 80), 1, false, true, true));
            target.addStatusEffect(new net.minecraft.entity.effect.StatusEffectInstance(
                    net.minecraft.entity.effect.StatusEffects.WEAKNESS, 50, 0, false, true, true));
        }
        server.spawnParticles(BLOOD_CORE, origin.x, origin.y, origin.z, 28, 0.20, 0.16, 0.20, 0.045);
    }
}