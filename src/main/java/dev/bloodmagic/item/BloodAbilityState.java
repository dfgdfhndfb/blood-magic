package dev.bloodmagic.item;

import net.minecraft.entity.player.PlayerEntity;

/** Persistent player-owned choice for bare-handed blood abilities. */
public final class BloodAbilityState {
    public static final int MODE_GLOBS = 0;
    public static final int MODE_WAVE = 1;
    public static final int MODE_THRALL = 2;
    public static final int MODE_TENTACLES = 3;
    private static final String MODE_WAVE_TAG = "bloodmagic:ability_blood_wave";
    private static final String MODE_THRALL_TAG = "bloodmagic:ability_blood_thrall";
    private static final String MODE_TENTACLES_TAG = "bloodmagic:ability_blood_tentacles";

    private BloodAbilityState() {}

    public static int getMode(PlayerEntity player) {
        return player.getCommandTags().contains(MODE_TENTACLES_TAG) ? MODE_TENTACLES
                : player.getCommandTags().contains(MODE_THRALL_TAG) ? MODE_THRALL
                : player.getCommandTags().contains(MODE_WAVE_TAG) ? MODE_WAVE : MODE_GLOBS;
    }

    public static void setMode(PlayerEntity player, int mode) {
        player.removeCommandTag(MODE_WAVE_TAG);
        player.removeCommandTag(MODE_THRALL_TAG);
        player.removeCommandTag(MODE_TENTACLES_TAG);
        if (mode == MODE_WAVE) player.addCommandTag(MODE_WAVE_TAG);
        else if (mode == MODE_THRALL) player.addCommandTag(MODE_THRALL_TAG);
        else if (mode == MODE_TENTACLES) player.addCommandTag(MODE_TENTACLES_TAG);
    }
}
