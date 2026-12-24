package dev.bloodmagic.client.model;

import dev.bloodmagic.entity.BloodThrallEntity;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.TexturedModelData;

/** Animated skeletal model baked from the shared Blood Model Engine geometry registry. */
public final class BloodThrallModel extends SinglePartEntityModel<BloodThrallEntity> {
    private final ModelPart root;
    private final ModelPart torso, head, jaw, shoulderLeft, shoulderRight, armLeft, armRight;
    private final ModelPart clawLeft, clawRight, legLeft, legRight, chestCore, backSpikes;

    public BloodThrallModel(ModelPart root) {
        super(RenderLayer::getEntityCutoutNoCull);
        this.root = root;
        this.torso = root.getChild("torso");
        this.head = torso.getChild("head");
        this.jaw = head.getChild("jaw");
        this.chestCore = torso.getChild("chest_core");
        this.shoulderLeft = torso.getChild("shoulder_left");
        this.shoulderRight = torso.getChild("shoulder_right");
        this.armLeft = shoulderLeft.getChild("arm_left");
        this.armRight = shoulderRight.getChild("arm_right");
        this.clawLeft = armLeft.getChild("claw_left");
        this.clawRight = armRight.getChild("claw_right");
        this.legLeft = torso.getChild("leg_left");
        this.legRight = torso.getChild("leg_right");
        this.backSpikes = torso.getChild("back_spikes");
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
        float walk = Math.min(1.0F, limbDistance);
        float swing = limbAngle * 0.72F;
        float pulse = (float)Math.sin(animationProgress * 0.16F);
        head.yaw = headYaw * 0.017453292F;
        head.pitch = headPitch * 0.017453292F + pulse * 0.025F;
        jaw.pitch = 0.08F + Math.max(0.0F, pulse) * 0.12F;
        torso.yaw = pulse * 0.025F;
        torso.pitch = 0.025F + walk * 0.035F;
        chestCore.yaw = pulse * 0.10F;
        chestCore.pitch = pulse * 0.06F;
        shoulderLeft.roll = -0.08F - walk * 0.10F;
        shoulderRight.roll = 0.08F + walk * 0.10F;
        armLeft.pitch = (float)Math.cos(swing + Math.PI) * 0.72F * walk - 0.12F;
        armRight.pitch = (float)Math.cos(swing) * 0.72F * walk - 0.12F;
        clawLeft.pitch = -0.16F + pulse * 0.08F;
        clawRight.pitch = -0.16F - pulse * 0.08F;
        legLeft.pitch = (float)Math.cos(swing) * 0.82F * walk;
        legRight.pitch = (float)Math.cos(swing + Math.PI) * 0.82F * walk;
        backSpikes.yaw = pulse * 0.035F;
    }
}
