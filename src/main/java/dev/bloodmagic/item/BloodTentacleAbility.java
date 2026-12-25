package dev.bloodmagic.item;

import dev.bloodmagic.network.BloodTentacleStatePayload;
import dev.bloodmagic.registry.ModParticles;
import dev.bloodmagic.registry.ModSounds;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Server-authoritative pair of living arms and their forward lash attack. */
public final class BloodTentacleAbility {
    private static final String ACTIVE_TAG = "bloodmagic:tentacle_form_active";
    private static final Map<UUID, Long> LAST_LASH = new ConcurrentHashMap<>();

    private BloodTentacleAbility() {}

    public static boolean isActive(net.minecraft.entity.player.PlayerEntity player) {
        return player.getCommandTags().contains(ACTIVE_TAG);
    }

    public static void sync(ServerPlayerEntity player) {
        ServerPlayNetworking.send(player, new BloodTentacleStatePayload(isActive(player)));
    }

    public static void toggle(ServerPlayerEntity player) {
        boolean active;
        if (isActive(player)) {
            player.removeCommandTag(ACTIVE_TAG);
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
                ? "Кровь подчинилась: обе руки превратились в живые щупальца. V — хлёсткий удар."
                : "Щупальца втянулись обратно под кожу."), true);
    }

    public static void lash(ServerPlayerEntity player, int chargedTicks) {
        if (!isActive(player) || player.isSpectator()) return;
        ServerWorld world = player.getServerWorld();
        long now = world.getTime();
        long last = LAST_LASH.getOrDefault(player.getUuid(), Long.MIN_VALUE / 2);
        if (now - last < 9) return;
        LAST_LASH.put(player.getUuid(), now);

        boolean voidStep = BloodMutationManager.hasMemory(player, "enderman");
        boolean boneAim = BloodMutationManager.hasMemory(player, "skeleton")
                || BloodMutationManager.hasMemory(player, "stray")
                || BloodMutationManager.hasMemory(player, "bogged");
        boolean venom = BloodMutationManager.hasMemory(player, "spider")
                || BloodMutationManager.hasMemory(player, "cave_spider");
        boolean leech = BloodMutationManager.hasMemory(player, "zombie")
                || BloodMutationManager.hasMemory(player, "husk")
                || BloodMutationManager.hasMemory(player, "drowned");
        boolean blast = BloodMutationManager.hasMemory(player, "creeper");
        boolean boar = BloodMutationManager.hasMemory(player, "pig");
        boolean titan = BloodMutationManager.hasMemory(player, "iron_golem");

        Vec3d look = player.getRotationVec(1.0F).normalize();
        Vec3d origin = player.getEyePos().add(look.multiply(0.35));
        double reach = voidStep ? 6.6 : 5.2;
        double width = 0.82 + Math.min(24, chargedTicks) * 0.012;
        Vec3d end = origin.add(look.multiply(reach));
        Box area = new Box(origin, end).expand(width + 0.65, 1.0, width + 0.65);

        var targets = world.getOtherEntities(player, area,
                        entity -> entity instanceof LivingEntity living && living.isAlive())
                .stream()
                .map(entity -> (LivingEntity) entity)
                .filter(target -> {
                    Vec3d delta = target.getBoundingBox().getCenter().subtract(origin);
                    double along = delta.dotProduct(look);
                    if (along < 0.45 || along > reach) return false;
                    return delta.subtract(look.multiply(along)).length()
                            <= width + target.getWidth() * 0.45;
                })
                .sorted(Comparator.comparingDouble(target ->
                        target.getBoundingBox().getCenter().subtract(origin).lengthSquared()))
                .limit(boneAim ? 3 : 2)
                .toList();

        if (targets.isEmpty()) {
            world.spawnParticles(ModParticles.BLOOD_MOTE, end.x, end.y, end.z,
                    12, 0.18, 0.18, 0.18, 0.04);
            world.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.BLOOD_RELEASE, SoundCategory.PLAYERS, 0.55F, 0.92F);
            return;
        }

        float damage = 6.0F + Math.min(24, chargedTicks) * 0.18F
                + (boar ? 2.0F : 0.0F) + (titan ? 2.5F : 0.0F);
        LivingEntity primary = targets.getFirst();
        for (int i = 0; i < targets.size(); i++) {
            LivingEntity target = targets.get(i);
            float localDamage = damage * (i == 0 ? 1.0F : boneAim ? 0.72F : 0.55F);
            if (target.damage(world.getDamageSources().playerAttack(player), localDamage)) {
                target.addVelocity(look.x * 0.42, 0.16 + look.y * 0.28, look.z * 0.42);
                target.velocityModified = true;
                if (venom) target.addStatusEffect(
                        new StatusEffectInstance(StatusEffects.POISON, 20 * 4, 0, false, true, true));
                if (leech) player.heal(1.5F);
                world.spawnParticles(ModParticles.BLOOD_MOTE,
                        target.getX(), target.getBodyY(0.55), target.getZ(),
                        16, 0.22, 0.26, 0.22, 0.075);
                if (blast && i == 0) {
                    for (var nearby : world.getOtherEntities(player, target.getBoundingBox().expand(1.65),
                            e -> e instanceof LivingEntity living && living.isAlive() && e != target)) {
                        LivingEntity splash = (LivingEntity) nearby;
                        splash.damage(world.getDamageSources().playerAttack(player), 2.5F);
                    }
                    world.spawnParticles(ModParticles.BLOOD_MOTE,
                            target.getX(), target.getY() + 0.45, target.getZ(),
                            24, 0.55, 0.32, 0.55, 0.09);
                }
            }
        }
        world.playSound(null, primary.getX(), primary.getY(), primary.getZ(),
                ModSounds.BLOOD_RELEASE, SoundCategory.PLAYERS, 0.9F, 0.72F);
    }
}
