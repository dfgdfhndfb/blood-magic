package dev.bloodmagic.engine.texture;

import net.minecraft.util.Identifier;

/** Material definition: albedo atlas, optional emissive atlas, tint and opacity. */
public record BloodTextureMaterial(String id, Identifier albedo, Identifier emissive,
                                   int tint, int emissiveTint, float alpha) {
    public BloodTextureMaterial {
        if (id == null || id.isBlank() || albedo == null) throw new IllegalArgumentException("Material id and albedo are required");
        if (alpha < 0 || alpha > 1) throw new IllegalArgumentException("Material alpha must be in [0,1]");
    }
}
