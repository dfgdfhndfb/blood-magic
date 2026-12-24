package dev.bloodmagic.registry;

import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

/**
 * Audible vanilla sound mappings for the first Blood Magic prototype.
 * Custom sound events without bundled OGG files are intentionally avoided:
 * those produced empty-sound warnings on clients.
 */
public final class ModSounds {
    public static final SoundEvent BLOOD_CHARGE = SoundEvents.BLOCK_RESPAWN_ANCHOR_CHARGE;
    public static final SoundEvent BLOOD_RELEASE = SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK;
    public static final SoundEvent RITUAL_START = SoundEvents.BLOCK_BEACON_ACTIVATE;
    public static final SoundEvent RITUAL_LOOP = SoundEvents.BLOCK_RESPAWN_ANCHOR_AMBIENT;
    public static final SoundEvent RITUAL_COMPLETE = SoundEvents.BLOCK_BEACON_POWER_SELECT;
    public static final SoundEvent SACRIFICE = SoundEvents.ENTITY_WARDEN_HEARTBEAT;
    public static final SoundEvent ABILITY_CAST = SoundEvents.ENTITY_EVOKER_CAST_SPELL;
    public static final SoundEvent BLOOD_ALTAR_HUM = SoundEvents.BLOCK_BEACON_AMBIENT;

    private ModSounds() {}

    public static void initialize() {
        // Vanilla sound events are already registered by Minecraft.
    }
}
