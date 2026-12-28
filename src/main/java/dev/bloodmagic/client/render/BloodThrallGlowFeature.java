package dev.bloodmagic.client.render;

import dev.bloodmagic.client.model.BloodThrallModel;
import dev.bloodmagic.engine.texture.BloodTextureMaterial;
import dev.bloodmagic.entity.BloodThrallEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/** Emissive eye and heart pass, rendered with the same transformed matrices as the body. */
public final class BloodThrallGlowFeature extends FeatureRenderer<BloodThrallEntity, BloodThrallModel> {
    private final BloodTextureMaterial material;

    public BloodThrallGlowFeature(FeatureRendererContext<BloodThrallEntity, BloodThrallModel> context,
                                  BloodTextureMaterial material) {
        super(context);
        this.material = material;
    }

    @Override
    public void render(MatrixStack matrices, VertexConsumerProvider vertices, int light,
                       BloodThrallEntity entity, float limbAngle, float limbDistance, float tickDelta,
                       float animationProgress, float headYaw, float headPitch) {
        getContextModel().renderEmissive(matrices,
                vertices.getBuffer(RenderLayer.getEyes(Identifier.of("bloodmagic", "textures/entity/blood_thrall_organic_glow.png"))),
                0xF000F0, OverlayTexture.DEFAULT_UV, material.emissiveTint());
    }
}
