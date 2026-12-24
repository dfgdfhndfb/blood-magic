package dev.bloodmagic.item;

import net.minecraft.entity.player.PlayerEntity;

/** Persistent player-owned choice for bare-handed blood abilities. */
public final class BloodAbilityState {
    public static final int MODE_GLOBS = 0;
    public static final int MODE_WAVE = 1;
    private static final String MODE_WAVE_TAG = "bloodmagic:ability_blood_wave";

    private BloodAbilityState() {}

    public static int getMode(PlayerEntity player) {
        return player.getCommandTags().contains(MODE_WAVE_TAG) ? MODE_WAVE : MODE_GLOBS;
    }

    public static void setMode(PlayerEntity player, int mode) {
        player.removeCommandTag(MODE_WAVE_TAG);
        if (mode == MODE_WAVE) player.addCommandTag(MODE_WAVE_TAG);
    }
}
