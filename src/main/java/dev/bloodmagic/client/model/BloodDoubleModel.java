package dev.bloodmagic.client.model;

import dev.bloodmagic.client.mesh.PolygonRig;
import dev.bloodmagic.entity.BloodDoubleEntity;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.client.util.math.MatrixStack;

/** A disguised relic bearer. The robe and folded hands retain the villager outline. */
public final class BloodDoubleModel extends SinglePartEntityModel<BloodDoubleEntity> {
    private final ModelPart root, body, head, left, right, leftLeg, rightLeg, mantle;
    private final ModelPart[] parts;
    private final PolygonRig mesh;

    public BloodDoubleModel(ModelPart root) {
        super(dev.bloodmagic.client.render.BloodPbrRenderLayer::get);
        this.root = root;
        this.mesh = PolygonRig.bind("blood_double", root);
        parts = root.traverse().toArray(ModelPart[]::new);
        body = root.getChild("body");
        head = body.getChild("head");
        left = body.getChild("arm_left");
        right = body.getChild("arm_right");
        leftLeg = root.getChild("leg_left");
        rightLeg = root.getChild("leg_right");
        mantle = body.getChild("mantle");
    }

    @Override public ModelPart getPart() { return root; }
    @Override public void render(MatrixStack matrices, VertexConsumer vertices, int light, int overlay, int color) {
        mesh.render(matrices, vertices, light, overlay, color);
    }
    public void renderEmissive(MatrixStack matrices, VertexConsumer vertices, int light, int overlay) {
        mesh.renderGlow(matrices, vertices, light, overlay, 0xFFFFFFFF);
    }
    public static TexturedModelData getTexturedModelData() {
        return BloodModelBaker.bakeSkeleton(BloodMinionGeometry.load("blood_double"));
    }

    @Override
    public void setAngles(BloodDoubleEntity entity, float limbAngle, float limbDistance,
                          float age, float headYaw, float headPitch) {
        for (ModelPart part : parts) part.resetTransform();
        float move = Math.min(1, limbDistance);
        float step = (float)Math.cos(limbAngle * 0.66F) * move;
        float breath = (float)Math.sin(age * 0.12F);
        float partial = Math.max(0, Math.min(1, age - entity.age));
        float hurt = Math.max(0, entity.hurtTime - partial) / 10.0F;
        float death = entity.deathTime > 0 ? Math.min(1, (entity.deathTime + partial) / 20.0F) : 0;
        body.pitch = move * 0.035F - hurt * 0.12F + death * 0.10F;
        body.roll = step * 0.035F;
        body.yScale = 1 + breath * 0.012F - death * 0.06F;
        head.yaw = (float)Math.toRadians(headYaw);
        head.pitch = (float)Math.toRadians(headPitch) + hurt * 0.10F;
        left.pitch = step * 0.025F + breath * 0.01F;
        right.pitch = -step * 0.025F + breath * 0.01F;
        left.roll = breath * 0.008F;
        right.roll = -breath * 0.008F;
        leftLeg.pitch = step * 0.65F;
        rightLeg.pitch = -step * 0.65F;
        mantle.pitch = -move * 0.04F + breath * 0.015F;
    }
}
