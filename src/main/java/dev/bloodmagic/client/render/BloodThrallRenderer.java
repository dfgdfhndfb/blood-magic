package dev.bloodmagic.client.render;

import dev.bloodmagic.client.model.BloodThrallModel;
import dev.bloodmagic.engine.core.BloodMagicRuntime;
import dev.bloodmagic.engine.model.BloodModelDefinition;
import dev.bloodmagic.engine.texture.BloodTextureMaterial;
import dev.bloodmagic.entity.BloodThrallEntity;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.util.Identifier;

/** Wet, low silhouette with a restrained emissive blood-heart pass. */
public final class BloodThrallRenderer extends MobEntityRenderer<BloodThrallEntity, BloodThrallModel> {
    private final BloodTextureMaterial material;

    public BloodThrallRenderer(EntityRendererFactory.Context context) {
        this(context,
                BloodMagicRuntime.getInstance().getModels().getModel("blood_thrall"),
                BloodMagicRuntime.getInstance().getTextures().require("blood_thrall"));
    }

    private BloodThrallRenderer(EntityRendererFactory.Context context,
                                BloodModelDefinition definition, BloodTextureMaterial material) {
        super(context, new BloodThrallModel(context.getPart(BloodThrallModelLayer.LAYER)), 0.50F);
        if (definition == null) throw new IllegalStateException("Blood biomass model was not registered");
        this.material = material;
        this.addFeature(new BloodThrallGlowFeature(this, material));
    }

    @Override public Identifier getTexture(BloodThrallEntity entity) {
        return Identifier.of("bloodmagic", "textures/entity/blood_thrall_organic.png");
    }
}
