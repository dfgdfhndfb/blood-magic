package dev.bloodmagic.client.render;

import dev.bloodmagic.BloodMagic;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.util.Identifier;

public final class BloodThrallModelLayer {
    public static final EntityModelLayer LAYER =
            new EntityModelLayer(Identifier.of(BloodMagic.MOD_ID, "blood_thrall"), "main");
    private BloodThrallModelLayer() {}
}
