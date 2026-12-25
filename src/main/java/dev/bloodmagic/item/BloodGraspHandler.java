package dev.bloodmagic.item;

import dev.bloodmagic.entity.BloodDoubleEntity;
import dev.bloodmagic.registry.ModItems;
import dev.bloodmagic.registry.ModParticles;
import dev.bloodmagic.registry.ModSounds;
import net.minecraft.entity.ItemEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** Sustained, server-authoritative grasp used to extract the mature relic from a Blood Double. */
public final class BloodGraspHandler {
    private static final double RANGE = 6.0;
    private static final double AIM_DOT = 0.82;
    private static final double HOLD_DISTANCE = 1.45;
    private static final int EXTRACTION_TICKS = 40;
    private static final Map<UUID, Capture> CAPTURES = new HashMap<>();

    private record Capture(UUID targetId, ServerWorld world, int progress) {}
    private BloodGraspHandler() {}

    public static void grasp(ServerPlayerEntity player) {
        if (player.isSpectator() || player.isCreative() || !player.isAlive()
                || CAPTURES.containsKey(player.getUuid())) return;
        ServerWorld world = player.getServerWorld();
        Vec3d eye = player.getEyePos();
        Vec3d look = player.getRotationVec(1.0F).normalize();
        BloodDoubleEntity target = world.getEntitiesByClass(BloodDoubleEntity.class,
                        player.getBoundingBox().expand(RANGE),
                        entity -> entity.isAlive() && !entity.isRemoved()
                                && !isCaptured(entity.getUuid())
                                && entity.getBoundingBox().getCenter().subtract(eye).length() <= RANGE
                                && entity.getBoundingBox().getCenter().subtract(eye).normalize().dotProduct(look) > AIM_DOT)
                .stream().min((a, b) -> Double.compare(a.squaredDistanceTo(player), b.squaredDistanceTo(player)))
                .orElse(null);
        if (target == null) {
            var nearby = world.getEntitiesByClass(BloodDoubleEntity.class, player.getBoundingBox().expand(12.0), e -> e.isAlive())
                    .stream().map(e -> e.getUuid() + "@" + e.getPos() + "/distance=" + e.distanceTo(player)).toList();
            dev.bloodmagic.BloodMagic.LOGGER.warn("Blood grasp found no valid target for {}. Nearby Blood Doubles: {} eye={} look={}",
                    player.getName().getString(), nearby, eye, look);
            player.sendMessage(Text.literal("Кровавый захват действует только на Кровавого двойника."), true);
            return;
        }
        if (!target.hasMatureRelic()) {
            player.sendMessage(Text.literal("Внутри двойника ещё не созрел артефакт."), true);
            return;
        }
        CAPTURES.put(player.getUuid(), new Capture(target.getUuid(), world, 0));
        target.setNoGravity(true);
        target.setAiDisabled(true);
        target.getNavigation().stop();
        target.setVelocity(Vec3d.ZERO);
        target.velocityModified = true;
        world.playSound(null, target.getX(), target.getY(), target.getZ(),
                ModSounds.BLOOD_RELEASE, SoundCategory.PLAYERS, 0.9F, 0.52F);
        player.sendMessage(Text.literal("Кровавые руки сомкнулись. Удерживай H, чтобы извлечь артефакт."), true);
        holdTarget(player, target, world, true);
    }

    public static void release(ServerPlayerEntity player) {
        Capture capture = CAPTURES.remove(player.getUuid());
        if (capture == null) return;
        BloodDoubleEntity target = findTarget(capture);
        if (target != null) releaseTarget(target);
        player.sendMessage(Text.literal("Захват прерван."), true);
    }

    public static void tick(MinecraftServer server) {
        Iterator<Map.Entry<UUID, Capture>> iterator = CAPTURES.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Capture> entry = iterator.next();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            Capture capture = entry.getValue();
            BloodDoubleEntity target = findTarget(capture);
            if (player == null || !player.isAlive() || player.isRemoved()
                    || player.isSpectator() || player.isCreative()
                    || player.getServerWorld() != capture.world() || target == null || !target.isAlive()) {
                if (target != null) releaseTarget(target);
                iterator.remove();
                continue;
            }
            holdTarget(player, target, capture.world(), false);
            int progress = capture.progress() + 1;
            if (progress >= EXTRACTION_TICKS) {
                if (target.extractRelic()) {
                    net.minecraft.item.ItemStack relic = new net.minecraft.item.ItemStack(ModItems.BLOOD_RELIC);
                    if (!player.getInventory().insertStack(relic)) {
                        ItemEntity dropped = new ItemEntity(capture.world(), player.getX(), player.getY() + 0.7,
                                player.getZ(), relic);
                        dropped.setPickupDelay(0);
                        capture.world().spawnEntity(dropped);
                    }
                    boolean relicInInventory = player.getInventory().contains(new net.minecraft.item.ItemStack(ModItems.BLOOD_RELIC));
                    dev.bloodmagic.BloodMagic.LOGGER.info("Blood relic extracted: player={} double={} remainingAlive={} relicInInventory={}",
                            player.getName().getString(), target.getUuid(), target.isAlive(), relicInInventory);
                    capture.world().playSound(null, target.getX(), target.getY(), target.getZ(),
                            ModSounds.BLOOD_RELEASE, SoundCategory.PLAYERS, 1.0F, 0.72F);
                    player.sendMessage(Text.literal("Артефакт извлечён. Двойник пережил извлечение."), true);
                }
                releaseTarget(target);
                iterator.remove();
            } else {
                entry.setValue(new Capture(capture.targetId(), capture.world(), progress));
                if (progress % 10 == 0) {
                    player.sendMessage(Text.literal("Извлечение артефакта: " + (progress * 100 / EXTRACTION_TICKS) + "%"), true);
                }
            }
        }
    }

    public static void onDisconnect(ServerPlayerEntity player) { release(player); }

    private static void holdTarget(ServerPlayerEntity player, BloodDoubleEntity target, ServerWorld world, boolean burst) {
        Vec3d look = player.getRotationVec(1.0F).normalize();
        Vec3d anchor = player.getEyePos().add(look.multiply(HOLD_DISTANCE)).add(0.0, -1.0, 0.0);
        target.getNavigation().stop();
        target.setNoGravity(true);
        target.setVelocity(Vec3d.ZERO);
        target.setPosition(anchor.x, anchor.y, anchor.z);
        target.setYaw(player.getYaw());
        target.setBodyYaw(player.getYaw());
        target.setHeadYaw(player.getYaw());
        target.velocityModified = true;

        Vec3d hand = player.getEyePos().add(look.multiply(0.42)).add(0.0, -0.28, 0.0);
        Vec3d end = anchor.add(0.0, 0.45, 0.0);
        Vec3d flow = end.subtract(hand).normalize();
        int droplets = burst ? 7 : 3;
        for (int i = 0; i < droplets; i++) {
            double t = burst ? i / (double) droplets : ((target.age * 0.075 + i * 0.31) % 1.0);
            Vec3d point = hand.lerp(end, t).add(0.0, Math.sin((target.age + i * 4.0) * 0.22) * 0.025, 0.0);
            world.spawnParticles(ModParticles.BLOOD_MOTE, point.x, point.y, point.z, 1,
                    flow.x * 0.12, flow.y * 0.12, flow.z * 0.12, 0.012);
        }
        if (target.age % 5 == 0) {
            world.spawnParticles(ModParticles.BLOOD_MOTE, target.getX(), target.getY() + 1.05,
                    target.getZ(), 2, 0.10, 0.12, 0.10, 0.006);
        }
    }

    private static void releaseTarget(BloodDoubleEntity target) {
        target.setNoGravity(false);
        target.setAiDisabled(false);
        target.setVelocity(Vec3d.ZERO);
        target.velocityModified = true;
    }
    private static boolean isCaptured(UUID id) {
        return CAPTURES.values().stream().anyMatch(capture -> capture.targetId().equals(id));
    }
    private static BloodDoubleEntity findTarget(Capture capture) {
        if (capture.world().getEntity(capture.targetId()) instanceof BloodDoubleEntity entity) return entity;
        return null;
    }
}
