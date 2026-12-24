package dev.bloodmagic.client.render;

import dev.bloodmagic.client.model.BloodThrallModel;
import dev.bloodmagic.engine.core.BloodMagicRuntime;
import dev.bloodmagic.engine.model.BloodModelDefinition;
import dev.bloodmagic.engine.texture.BloodTextureMaterial;
import dev.bloodmagic.entity.BloodThrallEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/** Multi-pass renderer: textured body pass plus emissive blood fissures/eyes pass. */
public final class BloodThrallRenderer extends MobEntityRenderer<BloodThrallEntity, BloodThrallModel> {
    private final BloodModelDefinition definition;
    private final BloodTextureMaterial material;

    public BloodThrallRenderer(EntityRendererFactory.Context context) {
        this(context,
                BloodMagicRuntime.getInstance().getModels().getModel("blood_thrall"),
                BloodMagicRuntime.getInstance().getTextures().require("blood_thrall"));
    }

    private BloodThrallRenderer(EntityRendererFactory.Context context,
                                BloodModelDefinition definition, BloodTextureMaterial material) {
        super(context, new BloodThrallModel(context.getPart(BloodThrallModelLayer.LAYER)),
                definition == null ? 0.55F : definition.shadowRadius());
        if (definition == null) throw new IllegalStateException("Blood Thrall model was not registered");
        this.definition = definition;
        this.material = material;
    }

    @Override public Identifier getTexture(BloodThrallEntity entity) { return material.albedo(); }

    @Override
    public void render(BloodThrallEntity entity, float yaw, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertices, int light) {
        super.render(entity, yaw, tickDelta, matrices, vertices, light);
        if (material.emissive() != null) {
            model.renderEmissive(matrices, vertices.getBuffer(RenderLayer.getEyes(material.emissive())),
                    0xF000F0, OverlayTexture.DEFAULT_UV,
                    ((material.emissiveTint() >> 16) & 255) / 255.0F,
                    ((material.emissiveTint() >> 8) & 255) / 255.0F,
                    (material.emissiveTint() & 255) / 255.0F, material.alpha());
        }
    }
}
