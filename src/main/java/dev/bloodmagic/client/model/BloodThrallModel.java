package dev.bloodmagic.client.model;

import dev.bloodmagic.client.mesh.PolygonRig;
import dev.bloodmagic.entity.BloodThrallEntity;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.SinglePartEntityModel;
import net.minecraft.client.util.math.MatrixStack;

/** A low crawling siege organism with a beating dorsal core and hooked forelimbs. */
public final class BloodThrallModel extends SinglePartEntityModel<BloodThrallEntity> {
    private final ModelPart root, body;
    private final ModelPart[] parts, ribs = new ModelPart[3], arms = new ModelPart[2],
            claws = new ModelPart[2], flanks = new ModelPart[2], feelers = new ModelPart[2], tips = new ModelPart[2];
    private final ModelPart heart, prow, maw, tail;
    private final ModelPart[] legs = new ModelPart[6];
    private final PolygonRig mesh;

    public BloodThrallModel(ModelPart root) {
        super(dev.bloodmagic.client.render.BloodPbrRenderLayer::get);
        this.root = root;
        this.mesh = PolygonRig.bind("blood_thrall", root);
        this.body = root.getChild("body");
        parts = root.traverse().toArray(ModelPart[]::new);
        heart = body.getChild("heart");
        prow = body.getChild("prow");
        maw = prow.getChild("maw");
        tail = body.getChild("tail");
        for (int i = 0; i < ribs.length; i++) ribs[i] = body.getChild("rib_" + i);
        for (int i = 0; i < 2; i++) {
            String side = i == 0 ? "left" : "right";
            for (int j = 0; j < 3; j++) legs[i*3+j] = body.getChild("tendon_" + side + "_" + j);
            arms[i] = body.getChild("arm_" + side);
            claws[i] = arms[i].getChild("claw_" + side);
            flanks[i] = body.getChild("flank_" + side);
            feelers[i] = prow.getChild("feeler_" + side);
            tips[i] = feelers[i].getChild("tip_" + side);
        }
    }

    @Override public ModelPart getPart() { return root; }

    @Override public void render(MatrixStack matrices, VertexConsumer vertices, int light, int overlay, int color) {
        mesh.render(matrices, vertices, light, overlay, color);
    }

    public void renderEmissive(MatrixStack matrices, VertexConsumer vertices, int light, int overlay, int color) {
        mesh.renderGlow(matrices, vertices, light, overlay, color);
    }

    public static TexturedModelData getTexturedModelData() {
        return BloodModelBaker.bakeSkeleton(BloodThrallGeometry.create());
    }

    @Override
    public void setAngles(BloodThrallEntity entity, float limbAngle, float limbDistance,
                          float age, float headYaw, float headPitch) {
        for (ModelPart part : parts) part.resetTransform();
        float move = Math.min(1, limbDistance);
        float breath = (float)Math.sin(age * 0.17F);
        float gait = (float)Math.sin(limbAngle * 0.85F) * move;
        float partial = Math.max(0, Math.min(1, age - entity.age));
        float swing = entity.getHandSwingProgress(partial);
        float windup = swing < 0.4F ? (float)Math.sin(swing / 0.4F * Math.PI * 0.5) : 1 - swing;
        float strike = (float)Math.sin(Math.PI * Math.min(1, Math.max(0, (swing - 0.35F) / 0.65F)));
        float hurt = Math.max(0, entity.hurtTime - partial) / 10.0F;
        float death = entity.deathTime > 0 ? Math.min(1, (entity.deathTime + partial) / 20.0F) : 0;
        body.pivotY += breath * 0.18F + death * 0.5F;
        body.yaw = gait * 0.10F;
        body.pitch = move * 0.055F - hurt * 0.12F + death * 0.13F;
        body.roll = gait * 0.05F;
        body.xScale = 1 + breath * 0.025F + death * 0.06F;
        body.yScale = 1 + breath * 0.045F - death * 0.25F;
        heart.yScale = 1 + 0.12F * (float)Math.sin(age * 0.34F);
        prow.pitch += -windup * 0.10F + strike * 0.23F + breath * 0.025F;
        maw.pitch += strike * 0.30F;
        for (int i = 0; i < 3; i++)
            ribs[i].roll += (float)Math.sin(age * 0.17F - i * 0.6F) * 0.035F;
        for (int i = 0; i < 2; i++) {
            float sign = i == 0 ? 1 : -1;
            ModelPart arm = arms[i];
            arm.pitch += sign * gait * 0.30F - windup * 0.25F + strike * 0.55F;
            arm.roll += sign * (0.05F + strike * 0.20F);
            claws[i].pitch += -strike * 0.36F;
            flanks[i].roll = sign * gait * 0.07F;
            feelers[i].yaw += sign * (float)Math.sin(age * 0.21F + sign) * 0.13F;
            tips[i].pitch = (float)Math.sin(age * 0.27F + sign) * 0.12F;
        }
        tail.yaw += gait * 0.18F + breath * 0.04F;
        for (int i = 0; i < legs.length; i++) {
            float side = i < 3 ? 1 : -1;
            float phase = limbAngle * 0.85F + (i % 3) * 2.1F + (side < 0 ? 3.14F : 0);
            legs[i].yaw = side * (float)Math.sin(phase) * move * 0.24F;
            legs[i].roll = side * ((float)Math.cos(phase) * move * 0.13F + breath * 0.012F);
        }
    }
}
