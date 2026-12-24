package dev.bloodmagic.registry;

import dev.bloodmagic.BloodMagic;
import net.minecraft.block.Block;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Central registry for Blood Magic audio cues.
 *
 * The initial sound definitions deliberately reuse vanilla audio assets so every
 * registered event is audible immediately. The sounds.json indirection makes
 * replacing those references with original OGG assets a resource-only change.
 */
public final class ModSounds {
    public static final SoundEvent BLOOD_CHARGE = register("blood_charge");
    public static final SoundEvent BLOOD_RELEASE = register("blood_release");
    public static final SoundEvent RITUAL_START = register("ritual_start");
    public static final SoundEvent RITUAL_LOOP = register("ritual_loop");
    public static final SoundEvent RITUAL_COMPLETE = register("ritual_complete");
    public static final SoundEvent SACRIFICE = register("sacrifice");
    public static final SoundEvent ABILITY_CAST = register("ability_cast");
    public static final SoundEvent BLOOD_ALTAR_HUM = register("blood_altar_hum");

    private ModSounds() {}

    private static SoundEvent register(String path) {
        Identifier id = Identifier.of(BloodMagic.MOD_ID, path);
        return Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id));
    }

    public static void initialize() {
        BloodMagic.LOGGER.info("Registered Blood Magic sound events.");
    }

    /** Plays a registered cue at a block position on the logical server. */
    public static void playAt(World world, BlockPos pos, SoundEvent sound,
                              SoundCategory category, float volume, float pitch) {
        if (world == null || world.isClient || pos == null || sound == null) return;
        world.playSound(null, pos, sound, category,
                Math.max(0.0F, volume), Math.max(0.01F, pitch));
    }

    /** Plays a cue at the center of a block. */
    public static void playAtBlock(World world, BlockPos pos, SoundEvent sound,
                                   SoundCategory category, float volume, float pitch) {
        playAt(world, pos, sound, category, volume, pitch);
    }
}
