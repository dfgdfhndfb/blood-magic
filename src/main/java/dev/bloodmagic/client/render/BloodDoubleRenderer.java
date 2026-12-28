package dev.bloodmagic.client.render;

import dev.bloodmagic.client.model.BloodDoubleModel;
import dev.bloodmagic.entity.BloodDoubleEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

/** The relic bearer looks ordinary until its hidden core is disturbed. */
public final class BloodDoubleRenderer extends MobEntityRenderer<BloodDoubleEntity, BloodDoubleModel> {
    public static final Identifier TEXTURE = Identifier.of("bloodmagic", "textures/entity/blood_double_organic.png");
    private static final Identifier GLOW = Identifier.of("bloodmagic", "textures/entity/blood_double_organic_glow.png");

    public BloodDoubleRenderer(EntityRendererFactory.Context context) {
        super(context, new BloodDoubleModel(context.getPart(BloodDoubleModelLayer.LAYER)), 0.5F);
        addFeature(new Glow(this));
    }

    @Override public Identifier getTexture(BloodDoubleEntity entity) { return TEXTURE; }

    private static final class Glow extends FeatureRenderer<BloodDoubleEntity, BloodDoubleModel> {
        private Glow(FeatureRendererContext<BloodDoubleEntity, BloodDoubleModel> context) { super(context); }
        @Override public void render(MatrixStack matrices, VertexConsumerProvider vertices, int light,
                BloodDoubleEntity entity, float limbAngle, float limbDistance, float tickDelta,
                float age, float headYaw, float headPitch) {
            if (entity.hurtTime > 0 || entity.getHealth() < entity.getMaxHealth() * 0.5F) {
                getContextModel().renderEmissive(matrices, vertices.getBuffer(RenderLayer.getEyes(GLOW)),
                        0xF000F0, OverlayTexture.DEFAULT_UV);
            }
        }
    }
}
