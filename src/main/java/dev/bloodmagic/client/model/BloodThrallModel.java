package dev.bloodmagic.client.model;

import dev.bloodmagic.entity.BloodThrallEntity;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.TexturedModelData;

/** Soft, breathing puddle creature with an inward-pulsing clot and rippling side lobes. */
public final class BloodThrallModel extends SinglePartEntityModel<BloodThrallEntity> {
    private final ModelPart root;
    private final ModelPart body, core, lobeLeft, lobeRight, feelerLeft, feelerRight, rearDrip;

    public BloodThrallModel(ModelPart root) {
        super(RenderLayer::getEntityTranslucent);
        this.root = root;
        this.body = root.getChild("body");
        this.core = body.getChild("core");
        this.lobeLeft = body.getChild("lobe_left");
        this.lobeRight = body.getChild("lobe_right");
        this.feelerLeft = body.getChild("feeler_left");
        this.feelerRight = body.getChild("feeler_right");
        this.rearDrip = body.getChild("rear_drip");
    }

    @Override public ModelPart getPart() { return root; }

    public void renderEmissive(MatrixStack matrices, VertexConsumer vertices, int light, int overlay,
                               int color) {
        root.render(matrices, vertices, light, overlay, color);
    }

    public static TexturedModelData getTexturedModelData() {
        return BloodModelBaker.bake(BloodThrallGeometry.create());
    }

    @Override
    public void setAngles(BloodThrallEntity entity, float limbAngle, float limbDistance,
                          float animationProgress, float headYaw, float headPitch) {
        float movement = Math.min(1.0F, limbDistance);
        float pulse = (float)Math.sin(animationProgress * 0.17F);
        float ripple = (float)Math.sin(animationProgress * 0.29F + 0.8F);
        float slowWave = (float)Math.sin(animationProgress * 0.105F + 1.4F);

        body.pivotY = 24.0F + slowWave * 0.20F;
        body.yaw = pulse * 0.045F + (float)Math.sin(limbAngle * 0.22F) * movement * 0.055F;
        body.roll = ripple * 0.035F;
        body.pitch = 0.025F + movement * 0.035F + pulse * 0.018F;
        body.xScale = 1.0F + pulse * 0.025F + movement * 0.035F;
        body.yScale = 0.98F - Math.max(0.0F, pulse) * 0.09F - movement * 0.035F;
        body.zScale = 1.0F + ripple * 0.025F;

        core.yaw = -pulse * 0.18F;
        core.pitch = 0.08F + ripple * 0.13F;
        core.roll = pulse * 0.09F;
        core.yScale = 0.90F + 0.12F * (0.5F + 0.5F * pulse);

        lobeLeft.pitch = -0.06F + ripple * 0.15F - movement * 0.04F;
        lobeLeft.roll = -0.10F + pulse * 0.10F;
        lobeLeft.yScale = 0.94F + ripple * 0.07F;
        lobeRight.pitch = 0.05F - ripple * 0.14F + movement * 0.04F;
        lobeRight.roll = 0.09F - pulse * 0.09F;
        lobeRight.yScale = 0.94F - ripple * 0.06F;

        feelerLeft.yaw = -0.05F + (float)Math.sin(animationProgress * 0.21F) * 0.13F;
        feelerLeft.roll = -0.08F + (float)Math.cos(animationProgress * 0.24F) * 0.12F;
        feelerLeft.yScale = 0.92F + (float)Math.sin(animationProgress * 0.23F) * 0.08F;
        feelerRight.yaw = 0.05F - (float)Math.sin(animationProgress * 0.21F + 1.1F) * 0.13F;
        feelerRight.roll = 0.08F + (float)Math.cos(animationProgress * 0.24F + 1.0F) * 0.12F;
        feelerRight.yScale = 0.92F - (float)Math.sin(animationProgress * 0.23F + 0.8F) * 0.08F;
        rearDrip.pitch = 0.05F + (float)Math.sin(animationProgress * 0.15F + 2.0F) * 0.08F;
    }
}
