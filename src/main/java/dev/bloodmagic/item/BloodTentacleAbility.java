package dev.bloodmagic.item;

import dev.bloodmagic.network.BloodTentacleStatePayload;
import dev.bloodmagic.network.BloodGrappleVisualPayload;
import dev.bloodmagic.network.CombatImpactPayload;
import dev.bloodmagic.entity.BloodThrallEntity;
import dev.bloodmagic.registry.ModParticles;
import dev.bloodmagic.registry.ModSounds;
import dev.bloodmagic.engine.core.BloodMagicRuntime;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/** Server-authoritative three-stage flesh-tentacle combo: two side lashes and a grapple slam. */
public final class BloodTentacleAbility {
    private static final String ACTIVE_TAG = "bloodmagic:tentacle_form_active";
    private static final int COMBO_TICKS = 20;
    private static final Map<UUID, Long> LAST_LASH = new HashMap<>();
    private static final Map<UUID, LashCombo> ACTIVE_COMBOS = new HashMap<>();

    private BloodTentacleAbility() {}

    public static boolean isActive(PlayerEntity player) {
        return player.getCommandTags().contains(ACTIVE_TAG);
    }

    public static void sync(ServerPlayerEntity player) {
        ServerPlayNetworking.send(player, new BloodTentacleStatePayload(isActive(player)));
    }

    /** Enables the form only for the automated integrated-world test. */
    public static void activateForTest(ServerPlayerEntity player) {
        if (!isActive(player)) {
            player.addCommandTag(ACTIVE_TAG);
            sync(player);
        }
    }

    public static void toggle(ServerPlayerEntity player) {
        boolean active;
        if (isActive(player)) {
            player.removeCommandTag(ACTIVE_TAG);
            cancelCombo(player.getServer(), player.getUuid());
            sendGrappleVisual(player, null, 0.0F);
            active = false;
        } else {
            player.addCommandTag(ACTIVE_TAG);
            active = true;
        }
        ServerPlayNetworking.send(player, new BloodTentacleStatePayload(active));
        ServerWorld world = player.getServerWorld();
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
                active ? ModSounds.BLOOD_RELEASE : ModSounds.BLOOD_CHARGE,
                SoundCategory.PLAYERS, 0.85F, active ? 0.48F : 0.78F);
        world.spawnParticles(ModParticles.BLOOD_MOTE,
                player.getX(), player.getY() + 0.85, player.getZ(),
                active ? 42 : 18, 0.38, 0.52, 0.38, 0.055);
        player.sendMessage(Text.literal(active
                ? "Кровь подчинилась: руки стали живыми щупальцами. V — комбо: два хлёста и захват с ударом об землю."
                : "Щупальца втянулись обратно под кожу."), true);
    }

    /** Starts a single 18-tick combo; its damage and grapple are resolved on the server. */
    public static void lash(ServerPlayerEntity player, int chargedTicks) {
        if (!isActive(player) || player.isSpectator() || !player.isAlive()
                || ACTIVE_COMBOS.containsKey(player.getUuid())) return;
        ServerWorld world = player.getServerWorld();
        long now = world.getTime();
        long last = LAST_LASH.getOrDefault(player.getUuid(), Long.MIN_VALUE / 2);
        if (now - last < COMBO_TICKS) return;
        LAST_LASH.put(player.getUuid(), now);

        boolean voidStep = BloodMutationManager.hasMemory(player, "enderman");
        LivingEntity target = findPrimaryTarget(player, world, voidStep ? 6.6 : 5.2);
        ACTIVE_COMBOS.put(player.getUuid(), new LashCombo(
                player.getServerWorld(), target == null ? null : target.getUuid(),
                Math.max(0, Math.min(36, chargedTicks))));
        dev.bloodmagic.BloodMagic.LOGGER.info(
                "Blood tentacle combo started: player={} primaryTarget={}",
                player.getName().getString(), target == null ? "none" : target.getUuid());
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.BLOOD_RELEASE, SoundCategory.PLAYERS, 0.75F, 0.66F);
    }

    /** Called once per server tick from BloodMagic. */
    public static void tick(MinecraftServer server) {
        Iterator<Map.Entry<UUID, LashCombo>> iterator = ACTIVE_COMBOS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, LashCombo> entry = iterator.next();
            ServerPlayerEntity player = server.getPlayerManager().getPlayer(entry.getKey());
            LashCombo combo = entry.getValue();
            if (player == null || !player.isAlive() || player.isRemoved()
                    || !isActive(player) || player.getServerWorld() != combo.world) {
                releaseHeldTarget(combo, true);
                iterator.remove();
                continue;
            }

            combo.age++;
            if (combo.age == 3) sideSweep(player, combo, -1.0);
            if (combo.age == 7) sideSweep(player, combo, 1.0);
            if (combo.age == 10) latchPrimaryTarget(player, combo);
            if (combo.age >= 11 && combo.age <= 15) pullTarget(player, combo);
            if (combo.age == 16) slamTarget(player, combo);
            if (combo.age >= COMBO_TICKS) {
                sendGrappleVisual(player, null, 0.0F);
                releaseHeldTarget(combo, !combo.slammed);
                iterator.remove();
            }
        }
    }

    private static LivingEntity findPrimaryTarget(ServerPlayerEntity player, ServerWorld world, double reach) {
        Vec3d look = player.getRotationVec(1.0F).normalize();
        Vec3d origin = player.getEyePos().add(look.multiply(0.25));
        // The test and real combat may aim above the horizon. A shallow vertical
        // search box discarded targets that were correctly inside the forward cone.
        Box area = player.getBoundingBox().expand(reach, reach, reach);
        return world.getOtherEntities(player, area,
                        entity -> entity instanceof MobEntity mob && mob.isAlive() && !(mob instanceof BloodThrallEntity))
                .stream()
                .map(entity -> (LivingEntity) entity)
                .filter(target -> {
                    Vec3d delta = target.getBoundingBox().getCenter().subtract(origin);
                    double distance = delta.length();
                    return distance <= reach && distance > 0.2
                            && delta.normalize().dotProduct(look) >= 0.58;
                })
                .min(Comparator.comparingDouble(target ->
                        target.getBoundingBox().getCenter().squaredDistanceTo(origin)))
                .orElse(null);
    }

    /** A broad left/right sweep that gives the combo two distinct impacts. */
    private static void sideSweep(ServerPlayerEntity player, LashCombo combo, double sideSign) {
        ServerWorld world = combo.world;
        Vec3d look = player.getRotationVec(1.0F).normalize();
        Vec3d up = new Vec3d(0.0, 1.0, 0.0);
        Vec3d right = look.crossProduct(up);
        if (right.lengthSquared() < 0.001) right = new Vec3d(1.0, 0.0, 0.0);
        right = right.normalize();
        Vec3d origin = player.getEyePos().add(look.multiply(0.35));
        double reach = 5.2 + Math.min(18, combo.chargeTicks) * 0.045;
        double width = 1.12;
        Box area = player.getBoundingBox().stretch(look.multiply(reach)).expand(1.35, 1.2, 1.35);
        int hits = 0;

        for (Entity entity : world.getOtherEntities(player, area,
                candidate -> candidate instanceof LivingEntity living && living.isAlive()
                        && candidate instanceof MobEntity && !(candidate instanceof PlayerEntity)
                        && !(candidate instanceof BloodThrallEntity))) {
            LivingEntity target = (LivingEntity) entity;
            Vec3d delta = target.getBoundingBox().getCenter().subtract(origin);
            double along = delta.dotProduct(look);
            double lateral = delta.dotProduct(right);
            if (along < 0.45 || along > reach || Math.abs(lateral) > width + target.getWidth() * 0.65
                    || Math.abs(delta.y) > 1.8 + target.getHeight() * 0.35) continue;
            if (sideSign < 0.0 && lateral > 0.72 + target.getWidth() * 0.25) continue;
            if (sideSign > 0.0 && lateral < -0.72 - target.getWidth() * 0.25) continue;

            float damage = 3.2F + Math.min(18, combo.chargeTicks) * 0.075F;
            if (target.getUuid().equals(combo.primaryTarget)) {
                // Keep the victim alive for the finisher, even if both first hits connect.
                target.setHealth(Math.max(1.0F, target.getHealth() - damage));
            } else {
                target.damage(world.getDamageSources().playerAttack(player), damage);
            }
            BloodMagicRuntime.getInstance().getCombat().impact(target.getUuid(), 2, 0.18F, 3, false);
            ServerPlayNetworking.send(player, new CombatImpactPayload(0.18F, 3, false));
            target.addVelocity(look.x * 0.18 + right.x * sideSign * 0.34,
                    0.12, look.z * 0.18 + right.z * sideSign * 0.34);
            target.velocityModified = true;
            if (BloodMutationManager.hasMemory(player, "spider")
                    || BloodMutationManager.hasMemory(player, "cave_spider")) {
                target.addStatusEffect(new StatusEffectInstance(StatusEffects.POISON, 45, 0, false, true, true));
            }
            if (BloodMutationManager.hasMemory(player, "zombie")
                    || BloodMutationManager.hasMemory(player, "husk")
                    || BloodMutationManager.hasMemory(player, "drowned")) player.heal(0.5F);
            world.spawnParticles(ModParticles.BLOOD_MOTE,
                    target.getX(), target.getBodyY(0.52), target.getZ(),
                    7, 0.10, 0.12, 0.10, 0.025);
            hits++;
        }

        world.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.BLOOD_RELEASE, SoundCategory.PLAYERS, 0.9F,
                sideSign < 0.0 ? 0.78F : 0.92F);
        if (hits > 0) {
            world.spawnParticles(ModParticles.BLOOD_VAPOR,
                    origin.x + right.x * sideSign * 0.45, origin.y, origin.z + right.z * sideSign * 0.45,
                    4, 0.12, 0.12, 0.12, 0.018);
        }
    }

    private static void latchPrimaryTarget(ServerPlayerEntity player, LashCombo combo) {
        if (combo.primaryTarget == null) return;
        Entity entity = combo.world.getEntity(combo.primaryTarget);
        if (!(entity instanceof MobEntity target) || !target.isAlive()
                || target.squaredDistanceTo(player) > 7.0 * 7.0) return;

        combo.heldTarget = target.getUuid();
        combo.originalPosition = target.getPos();
        combo.originalNoGravity = target.hasNoGravity();
        combo.originalAiDisabled = target.isAiDisabled();
        combo.originalYaw = target.getYaw();
        combo.originalPitch = target.getPitch();
        target.setNoGravity(true);
        target.setAiDisabled(true);
        target.getNavigation().stop();
        target.setVelocity(Vec3d.ZERO);
        target.velocityModified = true;
        combo.latched = true;
        sendGrappleVisual(player, target, 0.12F);

        Vec3d center = target.getBoundingBox().getCenter();
        combo.world.spawnParticles(ModParticles.BLOOD_MOTE,
                center.x, center.y, center.z, 12, 0.18, 0.20, 0.18, 0.035);
        combo.world.playSound(null, center.x, center.y, center.z,
                ModSounds.BLOOD_RELEASE, SoundCategory.PLAYERS, 1.0F, 0.48F);
    }

    /**
     * ReChimerify-style tongue pull: advance in short collision-resolved steps.
     * The victim is drawn toward the player's reach point; Entity.move(SELF, ...)
     * resolves every step against the block collision shape instead of teleporting
     * the mob through walls or snapping it to a hand position.
     */
    private static void pullTarget(ServerPlayerEntity player, LashCombo combo) {
        MobEntity target = getHeldTarget(combo);
        if (target == null) return;

        Vec3d look = player.getRotationVec(1.0F).normalize();
        Vec3d pullPoint = player.getEyePos().add(look.multiply(1.05)).add(0.0, -0.42, 0.0);
        Vec3d delta = pullPoint.subtract(target.getBoundingBox().getCenter());
        double distance = delta.length();
        if (distance <= 0.78) {
            target.setVelocity(Vec3d.ZERO);
            target.velocityModified = true;
            return;
        }

        // Large, healthy creatures have more inertia: the tether must work harder
        // to drag them, while small mobs accelerate quickly. This is deliberately
        // bounded so bosses/large mobs cannot stall the combo indefinitely.
        double bulk = Math.max(0.0, target.getWidth() * target.getHeight() - 0.55);
        double vitality = Math.max(0.0, target.getMaxHealth() - 20.0) / 100.0;
        double resistance = Math.max(1.0, Math.min(2.15, 1.0 + bulk * 0.34 + vitality));
        double massLoad = (resistance - 1.0) / 1.15;
        double stepLength = Math.min(0.46 / resistance, distance - 0.78);

        Vec3d pullDirection = delta.normalize();
        // A living victim twists against the pull instead of sliding like a rigid
        // prop. The lateral struggle fades as the target reaches the hand.
        Vec3d horizontal = new Vec3d(pullDirection.x, 0.0, pullDirection.z);
        if (horizontal.lengthSquared() > 1.0e-5) {
            horizontal = horizontal.normalize();
            Vec3d struggle = new Vec3d(-horizontal.z, 0.0, horizontal.x)
                    .multiply(Math.sin(combo.age * 2.35) * 0.035 * resistance);
            pullDirection = pullDirection.add(struggle).normalize();
        }

        Vec3d requestedStep = pullDirection.multiply(stepLength);
        Vec3d before = target.getPos();
        target.move(MovementType.SELF, requestedStep);
        Vec3d moved = target.getPos().subtract(before);
        double progress = moved.length();
        target.setVelocity(Vec3d.ZERO);
        target.velocityModified = true;

        // Collision is part of the grapple: when a wall catches the victim, the
        // tendon loads up and gives a short sideways/upward tug on the next tick.
        // Every correction still goes through Entity.move(SELF), so no wall clipping.
        if (progress < stepLength * 0.28) {
            combo.blockedTicks++;
            combo.pullTension = Math.min(1.0, combo.pullTension + 0.24);
            if (combo.blockedTicks <= 3 && horizontal.lengthSquared() > 1.0e-5) {
                double side = (combo.age % 2 == 0) ? 1.0 : -1.0;
                Vec3d bypass = new Vec3d(-horizontal.z * side, 0.075, horizontal.x * side)
                        .multiply(0.10 + combo.pullTension * 0.055);
                target.move(MovementType.SELF, bypass);
            }
        } else {
            combo.blockedTicks = Math.max(0, combo.blockedTicks - 1);
            combo.pullTension = Math.max(0.0, combo.pullTension - 0.22);
        }

        combo.visualTension = (float) Math.max(0.0, Math.min(1.0,
                0.16 + massLoad * 0.48 + combo.pullTension * 0.52));
        sendGrappleVisual(player, target, combo.visualTension);
        Vec3d center = target.getBoundingBox().getCenter();
        int motes = combo.pullTension > 0.45 ? 4 : 2;
        combo.world.spawnParticles(ModParticles.BLOOD_MOTE,
                center.x, center.y, center.z, motes, 0.045, 0.06, 0.045,
                0.008 + combo.pullTension * 0.012);
    }

    private static void slamTarget(ServerPlayerEntity player, LashCombo combo) {
        MobEntity target = getHeldTarget(combo);
        if (target == null || combo.originalPosition == null) return;

        // Slam at the victim's collision-resolved pulled position, not its old origin.
        Vec3d impact = target.getPos();
        int groundY = combo.world.getTopY(Heightmap.Type.MOTION_BLOCKING,
                target.getBlockX(), target.getBlockZ());
        target.setPosition(impact.x, groundY, impact.z);
        target.setNoGravity(combo.originalNoGravity);
        target.setAiDisabled(combo.originalAiDisabled);
        target.setVelocity(Vec3d.ZERO);
        target.velocityModified = true;

        float damage = 7.5F + Math.min(24, combo.chargeTicks) * 0.16F;
        target.damage(combo.world.getDamageSources().playerAttack(player), damage);
        BloodMagicRuntime.getInstance().getCombat().impact(target.getUuid(), 4, 0.55F, 6, true);
        ServerPlayNetworking.send(player, new CombatImpactPayload(0.55F, 6, true));
        if (target.isAlive()) {
            target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 14, 5, false, true, true));
            target.setVelocity(0.0, 0.18, 0.0);
            target.velocityModified = true;
        }
        dev.bloodmagic.BloodMagic.LOGGER.info(
                "Blood tentacle grapple slam: player={} target={} targetAlive={} damage={}",
                player.getName().getString(), target.getUuid(), target.isAlive(), damage);
        combo.slammed = true;
        combo.latched = false;
        sendGrappleVisual(player, null, 0.0F);

        combo.world.spawnParticles(ModParticles.BLOOD_MOTE,
                impact.x, groundY + 0.12, impact.z, 22, 0.35, 0.10, 0.35, 0.065);
        combo.world.spawnParticles(ModParticles.BLOOD_VAPOR,
                impact.x, groundY + 0.08, impact.z, 8, 0.22, 0.08, 0.22, 0.025);
        combo.world.playSound(null, impact.x, groundY, impact.z,
                ModSounds.BLOOD_RELEASE, SoundCategory.PLAYERS, 1.25F, 0.42F);
    }

    private static MobEntity getHeldTarget(LashCombo combo) {
        Entity entity = combo.heldTarget == null ? null : combo.world.getEntity(combo.heldTarget);
        return entity instanceof MobEntity mob && mob.isAlive() ? mob : null;
    }

    private static void releaseHeldTarget(LashCombo combo, boolean returnToOrigin) {
        if (!combo.latched) return;
        MobEntity target = getHeldTarget(combo);
        if (target != null) {
            target.setNoGravity(combo.originalNoGravity);
            target.setAiDisabled(combo.originalAiDisabled);
            if (returnToOrigin && combo.originalPosition != null) {
                target.refreshPositionAndAngles(combo.originalPosition.x, combo.originalPosition.y,
                        combo.originalPosition.z, combo.originalYaw, combo.originalPitch);
            }
            target.setVelocity(Vec3d.ZERO);
            target.velocityModified = true;
        }
        combo.latched = false;
    }

    private static void sendGrappleVisual(ServerPlayerEntity player, MobEntity target, float tension) {
        ServerPlayNetworking.send(player, new BloodGrappleVisualPayload(
                target == null ? -1 : target.getId(), Math.max(0.0F, Math.min(1.0F, tension))));
    }

    private static void cancelCombo(MinecraftServer server, UUID playerId) {
        LashCombo combo = ACTIVE_COMBOS.remove(playerId);
        if (combo != null) releaseHeldTarget(combo, true);
    }

    private static final class LashCombo {
        private final ServerWorld world;
        private final UUID primaryTarget;
        private final int chargeTicks;
        private int age;
        private UUID heldTarget;
        private Vec3d originalPosition;
        private float originalYaw;
        private float originalPitch;
        private boolean originalNoGravity;
        private boolean originalAiDisabled;
        private boolean latched;
        private boolean slammed;
        private int blockedTicks;
        private double pullTension;
        private float visualTension;

        private LashCombo(ServerWorld world, UUID primaryTarget, int chargeTicks) {
            this.world = world;
            this.primaryTarget = primaryTarget;
            this.chargeTicks = chargeTicks;
        }
    }
}
