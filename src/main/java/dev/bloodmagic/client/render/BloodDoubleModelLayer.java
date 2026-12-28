package dev.bloodmagic.client.render;

import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.util.Identifier;

public final class BloodDoubleModelLayer {
    public static final EntityModelLayer LAYER =
            new EntityModelLayer(Identifier.of("bloodmagic", "blood_double"), "main");
    private BloodDoubleModelLayer() {}
}
