package dev.bloodmagic.client.model;

import dev.bloodmagic.entity.BloodThrallEntity;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.TexturedModelData;

/** Animated puddle-ooze model baked from the shared Blood Model Engine geometry registry. */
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
        float pulse = (float) Math.sin(animationProgress * 0.19F);
        float ripple = (float) Math.sin(animationProgress * 0.31F + 0.8F);
        body.yaw = pulse * 0.035F + (float)Math.sin(limbAngle * 0.25F) * movement * 0.06F;
        body.roll = ripple * 0.035F;
        body.pitch = 0.025F + movement * 0.055F + pulse * 0.018F;
        core.yaw = -pulse * 0.16F;
        core.pitch = 0.08F + ripple * 0.12F;
        core.roll = pulse * 0.07F;
        lobeLeft.pitch = -0.08F + ripple * 0.18F - movement * 0.06F;
        lobeLeft.roll = -0.12F + pulse * 0.12F;
        lobeRight.pitch = 0.07F - ripple * 0.16F + movement * 0.05F;
        lobeRight.roll = 0.11F - pulse * 0.10F;
        feelerLeft.yaw = -0.12F + (float)Math.sin(animationProgress * 0.23F) * 0.22F;
        feelerLeft.roll = -0.12F + (float)Math.cos(animationProgress * 0.28F) * 0.20F;
        feelerRight.yaw = 0.12F - (float)Math.sin(animationProgress * 0.23F + 1.4F) * 0.22F;
        feelerRight.roll = 0.12F + (float)Math.cos(animationProgress * 0.28F + 1.2F) * 0.20F;
        rearDrip.pitch = 0.08F + (float)Math.sin(animationProgress * 0.17F + 2.0F) * 0.12F;
    }
}
