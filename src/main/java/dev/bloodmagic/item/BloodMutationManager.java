package dev.bloodmagic.item;

import dev.bloodmagic.entity.BloodDoubleEntity;
import dev.bloodmagic.entity.BloodThrallEntity;
import dev.bloodmagic.registry.ModParticles;
import dev.bloodmagic.registry.ModSounds;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

/** The blood remembers creature essences. Learned memories persist; temporary surges refresh. */
public final class BloodMutationManager {
    private static final String MEMORY_PREFIX = "bloodmagic:memory_";
    private static final int SURGE_TICKS = 20 * 60 * 5;
    private BloodMutationManager() {}

    /** Death reward. Can be called for player-owned biomass kills as well. */
    public static void absorb(ServerPlayerEntity player, LivingEntity victim, DamageSource source) {
        String name = extractEssence(player, victim);
        if (name != null) player.sendMessage(Text.literal("Поглощена эссенция: " + name), true);
    }

    /** Grants a mob's persistent essence without killing it. */
    public static String extractEssence(ServerPlayerEntity player, LivingEntity victim) {
        if (victim == null || victim instanceof PlayerEntity
                || victim instanceof BloodThrallEntity || victim instanceof BloodDoubleEntity) return null;
        ServerWorld world = player.getServerWorld();
        String kind = Registries.ENTITY_TYPE.getId(victim.getType()).getPath();
        String name = grantMemoryAndSurge(player, kind);
        drawAbsorption(world, victim, player);
        world.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.BLOOD_RELEASE, SoundCategory.PLAYERS, 0.70F, 0.58F);
        dev.bloodmagic.BloodMagic.LOGGER.info(
                "Blood essence extracted: player={} entity=minecraft:{} targetAlive={} memory={}",
                player.getName().getString(), kind, victim.isAlive(), hasMemory(player, kind));
        return name;
    }

    private static String grantMemoryAndSurge(ServerPlayerEntity player, String kind) {
        player.addCommandTag(MEMORY_PREFIX + kind);
        switch (kind) {
            case "pig" -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, SURGE_TICKS, 1, false, true, true));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, SURGE_TICKS, 0, false, true, true));
                return "Пружина кабана — ускорение и мощный прыжок";
            }
            case "cow", "mooshroom" -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.HEALTH_BOOST, SURGE_TICKS, 1, false, true, true));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 20 * 18, 0, false, true, true));
                return "Алое сердце — запас жизненных сил";
            }
            case "sheep" -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, SURGE_TICKS, 0, false, true, true));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, SURGE_TICKS, 0, false, true, true));
                return "Багровый войлок — защита и мягкое падение";
            }
            case "chicken" -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, SURGE_TICKS, 1, false, true, true));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, SURGE_TICKS, 0, false, true, true));
                return "Перо падальщика — высокий прыжок и парение";
            }
            case "spider", "cave_spider" -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, SURGE_TICKS, 0, false, true, true));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, SURGE_TICKS, 1, false, true, true));
                return "Нерв паука — ловкость и ядовитые удары";
            }
            case "skeleton", "stray", "bogged" -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, SURGE_TICKS, 0, false, true, true));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, SURGE_TICKS, 0, false, true, true));
                return "Костяной глаз — точность и сила";
            }
            case "zombie", "husk", "drowned" -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, SURGE_TICKS, 0, false, true, true));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, 20 * 25, 0, false, true, true));
                return "Голод мертвеца — сила и кровавое восстановление";
            }
            case "creeper" -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, SURGE_TICKS, 1, false, true, true));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 20 * 45, 0, false, true, true));
                return "Взрывное ядро — временный щит";
            }
            case "enderman" -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, SURGE_TICKS, 1, false, true, true));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, SURGE_TICKS, 0, false, true, true));
                return "Пустотный шаг — стремительность и лёгкость";
            }
            case "iron_golem" -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, SURGE_TICKS, 1, false, true, true));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, SURGE_TICKS, 0, false, true, true));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.ABSORPTION, 20 * 35, 1, false, true, true));
                return "Каменный страж — железная стойкость и сила";
            }
            case "witch" -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, SURGE_TICKS, 0, false, true, true));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, SURGE_TICKS, 0, false, true, true));
                return "Ведьмин настой — восстановление и защита от огня";
            }
            case "blaze", "magma_cube" -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, SURGE_TICKS, 0, false, true, true));
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, SURGE_TICKS, 0, false, true, true));
                return "Пылающее ядро — огненная стойкость и сила";
            }
            default -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.STRENGTH, 20 * 90, 0, false, true, true));
                return "Хищный инстинкт — краткий прилив силы";
            }
        }
    }

    public static boolean hasMemory(PlayerEntity player, String kind) {
        return player.getCommandTags().contains(MEMORY_PREFIX + kind);
    }

    private static void drawAbsorption(ServerWorld world, LivingEntity victim, ServerPlayerEntity player) {
        Vec3d start = victim.getPos().add(0.0, victim.getHeight() * 0.58, 0.0);
        Vec3d end = player.getPos().add(0.0, player.getHeight() * 0.68, 0.0);
        Vec3d axis = end.subtract(start);
        if (axis.lengthSquared() < 0.01) return;
        Vec3d direction = axis.normalize();
        Vec3d side = direction.crossProduct(new Vec3d(0, 1, 0));
        if (side.lengthSquared() < 0.001) side = new Vec3d(1, 0, 0);
        side = side.normalize();
        Vec3d up = direction.crossProduct(side).normalize();

        // Three uneven spirals peel the victim's biomass away and stream it into the player's chest.
        for (int strand = 0; strand < 3; strand++) {
            double phase = strand * Math.PI * 2.0 / 3.0 + world.getTime() * 0.18;
            for (int i = 1; i <= 18; i++) {
                double t = i / 19.0;
                double angle = phase + t * Math.PI * 6.5;
                double radius = 0.16 * (1.0 - t) + 0.025;
                Vec3d point = start.lerp(end, t)
                        .add(side.multiply(Math.cos(angle) * radius))
                        .add(up.multiply(Math.sin(angle) * radius));
                Vec3d velocity = direction.multiply(0.10 + t * 0.08)
                        .add(side.multiply(-Math.sin(angle) * 0.018))
                        .add(up.multiply(Math.cos(angle) * 0.018));
                // count=0 emits one particle with the supplied directional velocity.
                world.spawnParticles(ModParticles.BLOOD_MOTE,
                        point.x, point.y, point.z, 0,
                        velocity.x, velocity.y, velocity.z, 1.0);
            }
        }

        world.spawnParticles(ModParticles.BLOOD_MOTE,
                start.x, start.y, start.z, 24, 0.20, 0.25, 0.20, 0.055);
        world.spawnParticles(ModParticles.BLOOD_VAPOR,
                start.x, start.y, start.z, 8, 0.14, 0.18, 0.14, 0.018);
        world.spawnParticles(ModParticles.BLOOD_MOTE,
                end.x, end.y, end.z, 12, 0.10, 0.15, 0.10, 0.04);
    }
}
