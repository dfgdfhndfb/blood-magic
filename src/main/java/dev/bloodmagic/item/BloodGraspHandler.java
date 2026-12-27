package dev.bloodmagic.item;

import dev.bloodmagic.entity.BloodDoubleEntity;
import dev.bloodmagic.entity.BloodThrallEntity;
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
        if (player.isSpectator() || !player.isAlive()
                || CAPTURES.containsKey(player.getUuid())) return;
        ServerWorld world = player.getServerWorld();
        var target = BloodTargeting.findTarget(world, player, RANGE, AIM_DOT,
                entity -> !isCaptured(entity.getUuid())
                        && !(entity instanceof BloodThrallEntity)
                        && !entity.getCommandTags().contains("bloodmagic:tentacle_combo_test_target"));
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
        if (kind == CaptureKind.RELIC) {
            holdTarget(player, mob, world, true);
        } else {
            holdEssenceTarget(player, mob, world, capture.originalPosition(), 0, ESSENCE_TICKS);
        }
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
                    || player.isSpectator()
                    || player.getServerWorld() != capture.world() || target == null || !target.isAlive()) {
                if (target != null) releaseTarget(target, capture, true);
                iterator.remove();
                continue;
            }
            int progress = capture.progress() + 1;
            int duration = capture.kind() == CaptureKind.RELIC ? RELIC_TICKS : ESSENCE_TICKS;
            if (capture.kind() == CaptureKind.RELIC) {
                holdTarget(player, target, capture.world(), false);
            } else {
                holdEssenceTarget(player, target, capture.world(), capture.originalPosition(), progress, duration);
                if (progress == 8 || progress == 24 || progress == 40) {
                    biteEssence(player, target, capture.world(), progress == 8 ? 1 : progress == 24 ? 2 : 3);
                }
            }

            if (progress >= duration) {
                if (capture.kind() == CaptureKind.RELIC && target instanceof BloodDoubleEntity bloodDouble) {
                    extractRelic(player, bloodDouble, capture.world());
                    releaseTarget(target, capture, false);
                } else if (capture.kind() == CaptureKind.ESSENCE) {
                    if (absorbBody(player, target, capture.world())) {
                        releaseTarget(target, capture, false);
                        target.discard();
                        String kind = net.minecraft.registry.Registries.ENTITY_TYPE.getId(target.getType()).getPath();
                        dev.bloodmagic.BloodMagic.LOGGER.info(
                                "Blood body assimilated: player={} entity=minecraft:{} removed={} memory={}",
                                player.getName().getString(), kind, target.isRemoved(),
                                BloodMutationManager.hasMemory(player, kind));
                        prepareTestTentacleTarget(player, capture.world());
                    } else {
                        releaseTarget(target, capture, true);
                    }
                }
                iterator.remove();
                if (capture.kind() == CaptureKind.RELIC) prepareTestEssenceTarget(player, capture.world());
            } else {
                entry.setValue(new Capture(capture.targetId(), capture.world(), progress, capture.kind(),
                        capture.originalNoGravity(), capture.originalAiDisabled(), capture.originalPosition(),
                        capture.originalYaw(), capture.originalPitch()));
                if (progress % 10 == 0) {
                    String label;
                    if (capture.kind() == CaptureKind.RELIC) {
                        label = "Извлечение артефакта";
                    } else if (progress < 24) {
                        label = "Биомасса вгрызается";
                    } else if (progress < 42) {
                        label = "Заражение распространяется";
                    } else {
                        label = "Тело втягивается в тебя";
                    }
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

    /** The final phase consumes the complete body instead of leaving a weakened animal behind. */
    private static boolean absorbBody(ServerPlayerEntity player, MobEntity target, ServerWorld world) {
        String name = BloodMutationManager.extractEssence(player, target);
        if (name == null) {
            player.sendMessage(Text.literal("Биомассу этого существа невозможно поглотить."), true);
            return false;
        }
        Vec3d center = target.getPos().add(0.0, target.getHeight() * 0.52, 0.0);
        world.spawnParticles(ModParticles.BLOOD_MOTE,
                center.x, center.y, center.z, 30, 0.30, 0.42, 0.30, 0.075);
        world.spawnParticles(ModParticles.BLOOD_VAPOR,
                player.getX(), player.getBodyY(0.58), player.getZ(),
                14, 0.22, 0.35, 0.22, 0.028);
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.BLOOD_RELEASE, SoundCategory.PLAYERS, 1.20F, 0.44F);
        player.sendMessage(Text.literal("Тело полностью поглощено: " + name
                + ". Его биомасса и эссенция стали частью тебя."), true);
        return true;
    }

    /** Holds the victim in place while the parasite bites, then draws its body into the player. */
    private static void holdEssenceTarget(ServerPlayerEntity player, MobEntity target, ServerWorld world,
                                          Vec3d originalPosition, int progress, int duration) {
        target.getNavigation().stop();
        target.setNoGravity(true);
        target.setVelocity(Vec3d.ZERO);
        target.velocityModified = true;

        double phase = Math.max(0.0, Math.min(1.0, progress / (double) duration));
        double pull = Math.max(0.0, Math.min(1.0, (phase - 0.56) / 0.44));
        pull = pull * pull * (3.0 - 2.0 * pull);
        Vec3d look = player.getRotationVec(1.0F).normalize();
        // Keep the dissolving victim in front of the camera instead of pulling its
        // full model into the player's near plane; the detached flesh still converges
        // on the chest anchor in BloodAssimilationRenderer.
        Vec3d destination = player.getPos().add(look.multiply(1.55)).add(0.0, 0.55, 0.0);
        Vec3d position = originalPosition.lerp(destination, pull);
        double twitch = Math.sin((world.getTime() + target.age * 0.37) * 0.78)
                * 0.045 * (1.0 - pull);
        target.refreshPositionAndAngles(position.x, position.y + twitch, position.z,
                player.getYaw(), 0.0F);
        target.setBodyYaw(player.getYaw());
        target.setHeadYaw(player.getYaw());
        target.velocityModified = true;

        // A few motes crawl around the infected body on every beat; the renderer draws the attached cords.
        if (progress % 3 == 0) {
            double angle = progress * 0.74;
            double radius = target.getWidth() * (0.28 + pull * 0.08);
            double x = target.getX() + Math.cos(angle) * radius;
            double z = target.getZ() + Math.sin(angle) * radius;
            world.spawnParticles(ModParticles.BLOOD_MOTE,
                    x, target.getBodyY(0.46), z, 2, 0.045, 0.09, 0.045, 0.008);
        }
    }

    /** Three deliberate bites punctuate the infection stage before full assimilation. */
    private static void biteEssence(ServerPlayerEntity player, MobEntity target, ServerWorld world, int bite) {
        float damage = bite == 1 ? 2.0F : bite == 2 ? 3.0F : 4.0F;
        target.setHealth(Math.max(1.0F, target.getHealth() - damage));
        Vec3d bitePoint = target.getPos().add(0.0, target.getHeight() * (0.48 + bite * 0.10), 0.0);
        world.spawnParticles(ModParticles.BLOOD_MOTE,
                bitePoint.x, bitePoint.y, bitePoint.z,
                16 + bite * 3, 0.14, 0.18, 0.14, 0.045);
        world.spawnParticles(ModParticles.BLOOD_VAPOR,
                bitePoint.x, bitePoint.y, bitePoint.z, 5, 0.09, 0.12, 0.09, 0.012);
        world.playSound(null, bitePoint.x, bitePoint.y, bitePoint.z,
                ModSounds.BLOOD_RELEASE, SoundCategory.PLAYERS, 0.95F, 0.38F + bite * 0.08F);
        player.sendMessage(Text.literal(switch (bite) {
            case 1 -> "Биомасса впилась в добычу...";
            case 2 -> "Паразитические отростки проникают глубже...";
            default -> "Плоть цели начинает распадаться на кровавые волокна...";
        }), true);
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

    /** Test-only third phase: activate the tentacles and spawn a target for the real V-key combo. */
    private static void prepareTestTentacleTarget(ServerPlayerEntity player, ServerWorld world) {
        if (!Boolean.getBoolean("bloodmagic.testMode")) return;
        var zombie = net.minecraft.entity.EntityType.COW.create(world);
        if (zombie == null) throw new IllegalStateException("Could not create tentacle combo test target");
        // Use a passive test target: the two player-owned blood biomasses spawned
        // for the render check otherwise attack hostile zombies before V can latch.
        // Keep it excluded from H so this phase isolates the tentacle combo.
        zombie.addCommandTag("bloodmagic:tentacle_combo_test_target");
        Vec3d look = player.getRotationVec(1.0F).normalize();
        // Place the zombie's center on the exact eye-to-look ray. Using player feet
        // as the ray origin offsets the target vertically and can put it outside
        // the combo's forward cone when the player is looking slightly upward.
        Vec3d targetCenter = player.getEyePos().add(look.multiply(3.2));
        Vec3d position = targetCenter.add(0.0, -zombie.getHeight() * 0.5, 0.0);
        zombie.refreshPositionAndAngles(position.x, position.y, position.z, player.getYaw(), 0.0F);
        zombie.setAiDisabled(true);
        if (!world.spawnEntity(zombie)) throw new IllegalStateException("Could not spawn tentacle combo test target");
        BloodTentacleAbility.activateForTest(player);
        dev.bloodmagic.BloodMagic.LOGGER.info(
                "Headless test scenario spawned passive tentacle combo target {}.", zombie.getUuid());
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
