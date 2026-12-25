package dev.bloodmagic.item;

import dev.bloodmagic.registry.ModParticles;
import dev.bloodmagic.registry.ModSounds;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative sustained blood grasp. A captured villager is suspended
 * in front of its captor by a visible crimson tether and is released safely
 * when the key is released or the capture becomes invalid.
 */
public final class BloodGraspHandler {
    private static final double RANGE = 6.0;
    private static final double AIM_DOT = 0.82;
    private static final double HOLD_DISTANCE = 1.45;
    private static final Map<UUID, Capture> CAPTURES = new HashMap<>();

    private record Capture(UUID targetId, ServerWorld world) {}

    private BloodGraspHandler() {}

    public static void grasp(ServerPlayerEntity player) {
        if (player.isSpectator() || player.isCreative() || !player.isAlive()) return;
        Capture existing = CAPTURES.get(player.getUuid());
        if (existing != null) return;

        ServerWorld world = player.getServerWorld();
        Vec3d eye = player.getEyePos();
        Vec3d look = player.getRotationVec(1.0F).normalize();
        VillagerEntity target = world.getEntitiesByClass(VillagerEntity.class,
                        player.getBoundingBox().expand(RANGE),
                        villager -> villager.isAlive() && !villager.isRemoved()
                                && !isCaptured(villager.getUuid())
                                && villager.getBoundingBox().getCenter().subtract(eye).length() <= RANGE
                                && villager.getBoundingBox().getCenter().subtract(eye).normalize().dotProduct(look) > AIM_DOT)
                .stream()
                .min((a, b) -> Double.compare(a.squaredDistanceTo(player), b.squaredDistanceTo(player)))
                .orElse(null);

        if (target == null) {
            dev.bloodmagic.BloodMagic.LOGGER.warn("Blood grasp found no target: player={} pos={} yaw={} pitch={} nearbyVillagers={}",
                    player.getName().getString(), player.getPos(), player.getYaw(), player.getPitch(),
                    world.getEntitiesByClass(VillagerEntity.class, player.getBoundingBox().expand(RANGE), v -> v.isAlive())
                            .stream().map(v -> v.getUuid() + "@" + v.getPos()).toList());
            player.sendMessage(net.minecraft.text.Text.literal("Перед тобой нет цели для кровавого захвата."), true);
            return;
        }

        CAPTURES.put(player.getUuid(), new Capture(target.getUuid(), world));
        dev.bloodmagic.BloodMagic.LOGGER.info("Blood grasp engaged: player={} target={} profession={} type={}",
                player.getName().getString(), target.getUuid(),
                target.getVillagerData().getProfession(), target.getVillagerData().getType());
        target.setNoGravity(true);
        target.getNavigation().stop();
        target.setVelocity(Vec3d.ZERO);
        target.velocityModified = true;
        world.playSound(null, target.getX(), target.getY(), target.getZ(),
                ModSounds.BLOOD_RELEASE, SoundCategory.PLAYERS, 0.9F, 0.52F);
        player.sendMessage(net.minecraft.text.Text.literal("Кровавые путы сомкнулись. Отпусти H, чтобы освободить жителя."), true);
        holdTarget(player, target, world, true);
    }

    public static void release(ServerPlayerEntity player) {
        Capture capture = CAPTURES.remove(player.getUuid());
        if (capture == null) return;
        VillagerEntity target = findTarget(capture);
        if (target != null) {
            target.setNoGravity(false);
            target.setVelocity(Vec3d.ZERO);
            target.velocityModified = true;
            capture.world().playSound(null, target.getX(), target.getY(), target.getZ(),
                    ModSounds.BLOOD_RELEASE, SoundCategory.PLAYERS, 0.65F, 0.82F);
        }
        player.sendMessage(net.minecraft.text.Text.literal("Кровавый захват отпущен."), true);
    }

    /** Called once per server tick to keep every captured target suspended. */
    public static void tick(MinecraftServer server) {
        Iterator<Map.Entry<UUID, Capture>> iterator = CAPTURES.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Capture> entry = iterator.next();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            Capture capture = entry.getValue();
            VillagerEntity target = findTarget(capture);
            if (player == null || !player.isAlive() || player.isRemoved()
                    || player.isSpectator() || player.isCreative()
                    || player.getServerWorld() != capture.world()
                    || target == null || !target.isAlive()) {
                if (target != null) {
                    target.setNoGravity(false);
                    target.setVelocity(Vec3d.ZERO);
                    target.velocityModified = true;
                }
                iterator.remove();
                continue;
            }
            holdTarget(player, target, capture.world(), false);
        }
    }

    /** Release any target owned by a player who disconnects. */
    public static void onDisconnect(ServerPlayerEntity player) {
        release(player);
    }

    private static void holdTarget(ServerPlayerEntity player, VillagerEntity target,
                                   ServerWorld world, boolean burst) {
        Vec3d look = player.getRotationVec(1.0F).normalize();
        Vec3d anchor = player.getEyePos().add(look.multiply(HOLD_DISTANCE))
                .add(0.0, -0.38, 0.0);
        target.getNavigation().stop();
        target.setNoGravity(true);
        target.setVelocity(Vec3d.ZERO);
        target.setPosition(anchor.x, anchor.y, anchor.z);
        target.setYaw(player.getYaw());
        target.setBodyYaw(player.getYaw());
        target.setHeadYaw(player.getYaw());
        target.velocityModified = true;

        // Blood visibly travels through the vascular tether from the hand toward the captive.
        Vec3d hand = player.getEyePos().add(look.multiply(0.42)).add(0.0, -0.28, 0.0);
        Vec3d vesselEnd = anchor.add(0.0, 0.45, 0.0);
        Vec3d flow = vesselEnd.subtract(hand).normalize();
        int droplets = burst ? 4 : 2;
        for (int i = 0; i < droplets; i++) {
            double t = burst ? i / (double) droplets : ((target.age * 0.075 + i * 0.31) % 1.0);
            Vec3d point = hand.lerp(vesselEnd, t);
            double pulse = Math.sin((target.age + i * 4.0) * 0.22) * 0.018;
            point = point.add(0.0, pulse, 0.0);
            world.spawnParticles(ModParticles.BLOOD_MOTE,
                    point.x, point.y, point.z, 1,
                    flow.x * 0.12, flow.y * 0.12, flow.z * 0.12, 0.012);
        }
        if (burst) {
            for (int i = 0; i < 4; i++) {
                double angle = i * Math.PI * 2.0 / 4.0;
                world.spawnParticles(ModParticles.BLOOD_MOTE,
                        target.getX() + Math.cos(angle) * 0.30,
                        target.getY() + 0.9,
                        target.getZ() + Math.sin(angle) * 0.30,
                        1, 0.008, 0.018, 0.008, 0.004);
            }
        } else if (target.age % 8 == 0) {
            world.spawnParticles(ModParticles.BLOOD_MOTE,
                    target.getX(), target.getY() + 0.95, target.getZ(),
                    1, 0.04, 0.07, 0.04, 0.004);
        }
    }

    private static boolean isCaptured(UUID targetId) {
        return CAPTURES.values().stream().anyMatch(capture -> capture.targetId().equals(targetId));
    }

    private static VillagerEntity findTarget(Capture capture) {
        if (capture.world().getEntity(capture.targetId()) instanceof VillagerEntity villager) return villager;
        return null;
    }
}
