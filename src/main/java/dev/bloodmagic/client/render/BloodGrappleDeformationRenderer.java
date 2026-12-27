package dev.bloodmagic.client.render;

import dev.bloodmagic.client.BloodMagicClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.entity.LivingEntity;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Scoped, client-only pressure deformation of the actual vanilla model parts.
 * Every transform is restored after that part renders, so shared renderer
 * models cannot leak a squeezed pose into another entity or frame.
 */
public final class BloodGrappleDeformationRenderer {
    private record Pose(ModelPart part, float pivotX, float pivotY, float pivotZ,
                        float pitch, float yaw, float roll,
                        float scaleX, float scaleY, float scaleZ) {}

    private static final ThreadLocal<Deque<Boolean>> ENTITY_SCOPE =
            ThreadLocal.withInitial(ArrayDeque::new);
    private static final ThreadLocal<Deque<Pose>> POSES =
            ThreadLocal.withInitial(ArrayDeque::new);

    private BloodGrappleDeformationRenderer() {}

    public static void begin(LivingEntity entity) {
        int trackedId = BloodMagicClient.getGrappleTargetEntityId();
        boolean active = trackedId >= 0 && entity.getId() == trackedId
                && BloodMagicClient.getGrappleTension() > 0.015F;
        ENTITY_SCOPE.get().push(active);
    }

    public static void end() {
        Deque<Boolean> scopes = ENTITY_SCOPE.get();
        if (!scopes.isEmpty()) scopes.pop();
        if (scopes.isEmpty()) ENTITY_SCOPE.remove();
    }

    public static boolean isActive() {
        Deque<Boolean> scopes = ENTITY_SCOPE.get();
        return !scopes.isEmpty() && scopes.peek();
    }

    /** Called at ModelPart.render HEAD; transforms the live bone before cuboids are emitted. */
    public static void apply(ModelPart part) {
        if (!isActive()) return;

        float tension = clamp(BloodMagicClient.getGrappleTension(), 0.0F, 1.0F);
        if (tension <= 0.015F) return;

        POSES.get().push(new Pose(part,
                part.pivotX, part.pivotY, part.pivotZ,
                part.pitch, part.yaw, part.roll,
                part.xScale, part.yScale, part.zScale));

        float time = MinecraftTimeHolder.phase();
        float pulse = 0.5F + 0.5F * (float)Math.sin(time * 0.11F + part.pivotY * 0.19F
                + part.pivotX * 0.31F);
        float pressure = tension * (0.72F + pulse * 0.28F);
        float vertical = part.pivotY;

        // Vanilla humanoid coordinates: torso/head/arms live near the upper
        // body; legs pivot lower. Pressure is strongest around the abdomen.
        float torsoZone = 1.0F - clamp(Math.abs(vertical - 5.0F) / 11.0F, 0.0F, 1.0F);
        float limbZone = clamp(Math.abs(part.pivotX) / 5.5F, 0.0F, 1.0F);
        float squeeze = pressure * (0.035F + torsoZone * 0.19F);
        float asymmetry = (float)Math.sin(part.pivotX * 0.7F + vertical * 0.23F + time * 0.08F);

        // The body narrows laterally, bulges slightly front-to-back and
        // compresses vertically. Arms are dragged toward the harness;
        // legs react more subtly to the downward pull.
        part.xScale *= 1.0F - squeeze + limbZone * pressure * 0.025F;
        part.zScale *= 1.0F + squeeze * 0.62F;
        part.yScale *= 1.0F - pressure * (0.018F + torsoZone * 0.075F);

        if (limbZone > 0.35F) {
            part.pivotX += -Math.signum(part.pivotX) * pressure * 0.42F;
            part.roll += Math.signum(part.pivotX) * pressure * (0.035F + pulse * 0.025F);
        } else {
            part.pivotX += asymmetry * pressure * 0.12F;
            part.pivotY += pressure * torsoZone * (0.10F + pulse * 0.08F);
            part.pitch += pressure * (0.025F + pulse * 0.018F);
        }
        part.yaw += asymmetry * pressure * 0.018F;
    }

    /** Called at ModelPart.render RETURN; restores the shared model's exact prior pose. */
    public static void restore(ModelPart part) {
        Deque<Pose> poses = POSES.get();
        if (poses.isEmpty()) return;
        Pose pose = poses.peek();
        if (pose.part() != part) return;
        poses.pop();
        part.pivotX = pose.pivotX();
        part.pivotY = pose.pivotY();
        part.pivotZ = pose.pivotZ();
        part.pitch = pose.pitch();
        part.yaw = pose.yaw();
        part.roll = pose.roll();
        part.xScale = pose.scaleX();
        part.yScale = pose.scaleY();
        part.zScale = pose.scaleZ();
        if (poses.isEmpty()) POSES.remove();
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    /**
     * A tiny animation phase source avoids coupling this renderer to a world
     * instance; the sinusoid remains deterministic within each render frame.
     */
    private static final class MinecraftTimeHolder {
        private static float phase() {
            net.minecraft.client.MinecraftClient client = net.minecraft.client.MinecraftClient.getInstance();
            return client.world == null ? 0.0F : client.world.getTime() * 0.1F;
        }
    }
}
