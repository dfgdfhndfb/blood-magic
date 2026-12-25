package dev.bloodmagic.item;

import dev.bloodmagic.entity.BloodDoubleEntity;
import dev.bloodmagic.registry.ModItems;
import dev.bloodmagic.registry.ModParticles;
import dev.bloodmagic.registry.ModSounds;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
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

/** Hold H to siphon a living mob's essence, or extract a mature relic from a Blood Double. */
public final class BloodGraspHandler {
    private static final double RANGE = 8.0;
    private static final double AIM_DOT = 0.72;
    private static final double HOLD_DISTANCE = 1.45;
    private static final int ESSENCE_TICKS = 60;
    private static final int RELIC_TICKS = 40;
    private static final Map<UUID, Capture> CAPTURES = new HashMap<>();
    private enum CaptureKind { ESSENCE, RELIC }
    private record Capture(UUID targetId, ServerWorld world, int progress, CaptureKind kind,
                           boolean originalNoGravity, boolean originalAiDisabled,
                           Vec3d originalPosition, float originalYaw, float originalPitch) {}
    private BloodGraspHandler() {}

    public static void grasp(ServerPlayerEntity player) {
        if (player.isSpectator() || player.isCreative() || !player.isAlive()
                || CAPTURES.containsKey(player.getUuid())) return;
        ServerWorld world = player.getServerWorld();
        var target = BloodTargeting.findTarget(world, player, RANGE, AIM_DOT,
                entity -> !isCaptured(entity.getUuid()));
        if (target == null) {
            player.sendMessage(Text.literal("Прицелься в живое существо и удерживай H для извлечения эссенции."), true);
            return;
        }
        if (!(target instanceof MobEntity mob)) return;
        CaptureKind kind = CaptureKind.ESSENCE;
        if (target instanceof BloodDoubleEntity bloodDouble) {
            if (!bloodDouble.hasMatureRelic()) {
                player.sendMessage(Text.literal("Внутри кровавого двойника ещё не созрел артефакт."), true);
                return;
            }
            kind = CaptureKind.RELIC;
        }
        Capture capture = new Capture(target.getUuid(), world, 0, kind,
                target.hasNoGravity(), mob.isAiDisabled(), target.getPos(),
                target.getYaw(), target.getPitch());
        CAPTURES.put(player.getUuid(), capture);
        target.setNoGravity(true);
        mob.setAiDisabled(true);
        mob.getNavigation().stop();
        target.setVelocity(Vec3d.ZERO);
        target.velocityModified = true;
        world.playSound(null, target.getX(), target.getY(), target.getZ(),
                ModSounds.BLOOD_RELEASE, SoundCategory.PLAYERS, 0.9F,
                kind == CaptureKind.RELIC ? 0.52F : 0.72F);
        player.sendMessage(Text.literal(kind == CaptureKind.RELIC
                ? "Кровавые руки сомкнулись на двойнике. Удерживай H, чтобы извлечь артефакт."
                : "Кровь вцепилась в цель. Удерживай H, чтобы вытянуть её эссенцию."), true);
        holdTarget(player, mob, world, true);
    }

    public static void release(ServerPlayerEntity player) {
        Capture capture = CAPTURES.remove(player.getUuid());
        if (capture == null) return;
        MobEntity target = findTarget(capture);
        if (target != null) releaseTarget(target, capture, true);
        player.sendMessage(Text.literal("Извлечение прервано."), true);
    }

    public static void tick(MinecraftServer server) {
        Iterator<Map.Entry<UUID, Capture>> iterator = CAPTURES.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Capture> entry = iterator.next();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            Capture capture = entry.getValue();
            MobEntity target = findTarget(capture);
            if (player == null || !player.isAlive() || player.isRemoved()
                    || player.isSpectator() || player.isCreative()
                    || player.getServerWorld() != capture.world() || target == null || !target.isAlive()) {
                if (target != null) releaseTarget(target, capture, true);
                iterator.remove();
                continue;
            }
            holdTarget(player, target, capture.world(), false);
            int progress = capture.progress() + 1;
            int duration = capture.kind() == CaptureKind.RELIC ? RELIC_TICKS : ESSENCE_TICKS;
            if (progress >= duration) {
                if (capture.kind() == CaptureKind.RELIC && target instanceof BloodDoubleEntity bloodDouble) {
                    extractRelic(player, bloodDouble, capture.world());
                } else if (capture.kind() == CaptureKind.ESSENCE) {
                    extractEssence(player, target, capture.world());
                }
                releaseTarget(target, capture, false);
                iterator.remove();
                if (capture.kind() == CaptureKind.RELIC) prepareTestEssenceTarget(player, capture.world());
            } else {
                entry.setValue(new Capture(capture.targetId(), capture.world(), progress, capture.kind(),
                        capture.originalNoGravity(), capture.originalAiDisabled(), capture.originalPosition(),
                        capture.originalYaw(), capture.originalPitch()));
                if (progress % 10 == 0) {
                    String label = capture.kind() == CaptureKind.RELIC
                            ? "Извлечение артефакта" : "Извлечение эссенции";
                    player.sendMessage(Text.literal(label + ": " + (progress * 100 / duration) + "%"), true);
                }
            }
        }
    }

    public static void onDisconnect(ServerPlayerEntity player) { release(player); }

    private static void extractRelic(ServerPlayerEntity player, BloodDoubleEntity target, ServerWorld world) {
        if (!target.extractRelic()) return;
        ItemStack relic = new ItemStack(ModItems.BLOOD_RELIC);
        if (!player.getInventory().insertStack(relic)) {
            ItemEntity dropped = new ItemEntity(world, player.getX(), player.getY() + 0.7, player.getZ(), relic);
            dropped.setPickupDelay(0);
            world.spawnEntity(dropped);
        }
        boolean relicInInventory = player.getInventory().contains(new ItemStack(ModItems.BLOOD_RELIC));
        dev.bloodmagic.BloodMagic.LOGGER.info(
                "Blood relic extracted: player={} double={} remainingAlive={} relicInInventory={}",
                player.getName().getString(), target.getUuid(), target.isAlive(), relicInInventory);
        world.playSound(null, target.getX(), target.getY(), target.getZ(),
                ModSounds.BLOOD_RELEASE, SoundCategory.PLAYERS, 1.0F, 0.72F);
        player.sendMessage(Text.literal("Артефакт извлечён. Кровавый двойник пережил извлечение."), true);
    }

    private static void extractEssence(ServerPlayerEntity player, MobEntity target, ServerWorld world) {
        String name = BloodMutationManager.extractEssence(player, target);
        if (name == null) {
            player.sendMessage(Text.literal("Эссенцию этого существа невозможно извлечь."), true);
            return;
        }
        target.setHealth(Math.max(1.0F, target.getHealth() * 0.62F));
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 20 * 8, 1, false, true, true));
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 20 * 8, 0, false, true, true));
        world.spawnParticles(ModParticles.BLOOD_MOTE,
                target.getX(), target.getBodyY(0.58), target.getZ(), 12, 0.16, 0.20, 0.16, 0.028);
        world.spawnParticles(ModParticles.BLOOD_VAPOR,
                target.getX(), target.getBodyY(0.58), target.getZ(), 3, 0.07, 0.10, 0.07, 0.006);
        player.sendMessage(Text.literal("Эссенция извлечена: " + name
                + ". Существо осталось живо, но ослабло."), true);
    }

    private static void holdTarget(ServerPlayerEntity player, MobEntity target, ServerWorld world, boolean burst) {
        Vec3d look = player.getRotationVec(1.0F).normalize();
        Vec3d anchor = player.getEyePos().add(look.multiply(HOLD_DISTANCE)).add(0.0, -1.0, 0.0);
        target.getNavigation().stop();
        target.setNoGravity(true);
        target.setAiDisabled(true);
        target.setVelocity(Vec3d.ZERO);
        target.setPosition(anchor.x, anchor.y, anchor.z);
        target.setYaw(player.getYaw());
        target.setBodyYaw(player.getYaw());
        target.setHeadYaw(player.getYaw());
        target.velocityModified = true;
        Vec3d hand = player.getEyePos().add(look.multiply(0.42)).add(0.0, -0.28, 0.0);
        Vec3d end = anchor.add(0.0, Math.min(0.8, target.getHeight() * 0.42), 0.0);
        Vec3d flow = end.subtract(hand).normalize();
        int droplets = burst ? 5 : 2;
        for (int i = 0; i < droplets; i++) {
            double t = burst ? i / (double) droplets : ((target.age * 0.075 + i * 0.47) % 1.0);
            Vec3d point = hand.lerp(end, t)
                    .add(0.0, Math.sin((target.age + i * 4.0) * 0.22) * 0.025, 0.0);
            world.spawnParticles(ModParticles.BLOOD_MOTE, point.x, point.y, point.z, 1,
                    flow.x * 0.09, flow.y * 0.09, flow.z * 0.09, 0.008);
        }
        if (target.age % 5 == 0) {
            world.spawnParticles(ModParticles.BLOOD_MOTE, target.getX(),
                    target.getY() + target.getHeight() * 0.58, target.getZ(),
                    1, 0.04, 0.05, 0.04, 0.004);
        }
    }

    private static void releaseTarget(MobEntity target, Capture capture, boolean returnToOrigin) {
        target.setNoGravity(capture.originalNoGravity());
        target.setAiDisabled(capture.originalAiDisabled());
        if (returnToOrigin) {
            target.refreshPositionAndAngles(capture.originalPosition().x, capture.originalPosition().y,
                    capture.originalPosition().z, capture.originalYaw(), capture.originalPitch());
        }
        target.setVelocity(Vec3d.ZERO);
        target.velocityModified = true;
    }

    private static boolean isCaptured(UUID id) {
        return CAPTURES.values().stream().anyMatch(capture -> capture.targetId().equals(id));
    }

    private static MobEntity findTarget(Capture capture) {
        Entity entity = capture.world().getEntity(capture.targetId());
        return entity instanceof MobEntity mob ? mob : null;
    }

    /** Test-only second phase: after relic extraction, present an Iron Golem for the generic siphon check. */
    private static void prepareTestEssenceTarget(ServerPlayerEntity player, ServerWorld world) {
        if (!Boolean.getBoolean("bloodmagic.testMode")) return;
        Vec3d look = player.getRotationVec(1.0F).normalize();
        Vec3d right = look.crossProduct(new Vec3d(0, 1, 0));
        if (right.lengthSquared() < 0.001) right = new Vec3d(1, 0, 0);
        right = right.normalize();
        for (BloodDoubleEntity bloodDouble : world.getEntitiesByClass(BloodDoubleEntity.class,
                player.getBoundingBox().expand(24.0), entity -> entity.isAlive())) {
            bloodDouble.refreshPositionAndAngles(player.getX() + right.x * 4.2 + look.x * 1.5,
                    player.getY(), player.getZ() + right.z * 4.2 + look.z * 1.5, player.getYaw(), 0.0F);
        }
        var golem = net.minecraft.entity.EntityType.IRON_GOLEM.create(world);
        if (golem == null) throw new IllegalStateException("Could not create iron golem essence test target");
        Vec3d position = player.getPos().add(look.multiply(2.6));
        golem.refreshPositionAndAngles(position.x, position.y, position.z, player.getYaw(), 0.0F);
        golem.setAiDisabled(true);
        world.spawnEntity(golem);
        dev.bloodmagic.BloodMagic.LOGGER.info(
                "Headless test scenario spawned iron golem essence target for {}.",
                player.getName().getString());
    }
}
