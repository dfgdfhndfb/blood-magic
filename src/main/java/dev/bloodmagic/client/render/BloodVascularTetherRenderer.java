package dev.bloodmagic.client.render;

import dev.bloodmagic.client.BloodMagicClient;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import dev.bloodmagic.entity.BloodDoubleEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Draws the grasp tether as a living vascular structure rather than a chain
 * of billboard particles. The central vessel carries the visible blood flow;
 * smaller branching vessels form an irregular vein/artery network.
 */
public final class BloodVascularTetherRenderer {
    private BloodVascularTetherRenderer() {}

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(BloodVascularTetherRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (!BloodMagicClient.isBloodGrasping() || client.player == null || client.world == null) return;

        Vec3d eye = client.player.getCameraPosVec(context.tickCounter().getTickDelta(true));
        Vec3d look = client.player.getRotationVec(context.tickCounter().getTickDelta(true)).normalize();
        BloodDoubleEntity target = client.world.getEntitiesByClass(BloodDoubleEntity.class,
                        client.player.getBoundingBox().expand(6.0),
                        villager -> villager.isAlive()
                                && villager.getBoundingBox().getCenter().subtract(eye).length() < 5.8
                                && villager.getBoundingBox().getCenter().subtract(eye).normalize().dotProduct(look) > 0.72)
                .stream()
                .min((a, b) -> Double.compare(a.squaredDistanceTo(client.player), b.squaredDistanceTo(client.player)))
                .orElse(null);
        if (target == null) return;

        Vec3d start = eye.add(look.multiply(0.42)).add(0.0, -0.28, 0.0);
        Vec3d end = target.getPos().add(0.0, target.getHeight() * 0.62, 0.0);
        Vec3d camera = context.camera().getPos();
        Vec3d axis = end.subtract(start);
        double length = axis.length();
        if (length < 0.05) return;
        Vec3d direction = axis.normalize();
        Vec3d side = direction.crossProduct(new Vec3d(0.0, 1.0, 0.0));
        if (side.lengthSquared() < 0.001) side = direction.crossProduct(new Vec3d(1.0, 0.0, 0.0));
        side = side.normalize();
        Vec3d up = direction.crossProduct(side).normalize();

        VertexConsumerProvider consumers = context.consumers();
        if (consumers == null) return;
        VertexConsumer lines = consumers.getBuffer(RenderLayer.getLines());
        Matrix4f matrix = context.matrixStack().peek().getPositionMatrix();
        double time = client.world.getTime() + context.tickCounter().getTickDelta(true);

        // Thick-looking paired arteries, gently pulsing and winding around one another.
        for (int vessel = 0; vessel < 3; vessel++) {
            double phase = vessel * Math.PI * 2.0 / 3.0;
            Vec3d previous = null;
            int steps = Math.max(16, (int) (length * 22));
            for (int i = 0; i <= steps; i++) {
                double t = (double) i / steps;
                double wave = Math.sin(t * 13.0 + time * 0.11 + phase) * 0.035;
                double radius = 0.025 + 0.009 * Math.sin(time * 0.16 + t * 9.0 + phase);
                Vec3d point = start.add(axis.multiply(t))
                        .add(side.multiply(Math.cos(t * 18.0 + phase) * radius + wave))
                        .add(up.multiply(Math.sin(t * 18.0 + phase) * radius));
                if (previous != null) {
                    int red = vessel == 1 ? 255 : 190;
                    int green = vessel == 1 ? 48 : 12;
                    int blue = vessel == 2 ? 65 : 28;
                    vertex(lines, matrix, previous.subtract(camera), red, green, blue, 235, direction);
                    vertex(lines, matrix, point.subtract(camera), red, green, blue, 235, direction);
                }
                previous = point;
            }
        }

        // Irregular capillary branches weave between the main vessels.
        for (int branch = 0; branch < 8; branch++) {
            double t = 0.12 + branch * 0.105;
            double sideSign = branch % 2 == 0 ? 1.0 : -1.0;
            Vec3d root = start.add(axis.multiply(t));
            Vec3d tip = root.add(side.multiply(sideSign * (0.12 + (branch % 3) * 0.035)))
                    .add(up.multiply(Math.sin(time * 0.12 + branch) * 0.06 + 0.07));
            Vec3d mid = root.lerp(tip, 0.55).add(direction.multiply(0.035));
            vertex(lines, matrix, root.subtract(camera), 150, 8, 25, 210, direction);
            vertex(lines, matrix, mid.subtract(camera), 225, 24, 38, 225, direction);
            vertex(lines, matrix, mid.subtract(camera), 225, 24, 38, 225, direction);
            vertex(lines, matrix, tip.subtract(camera), 150, 8, 25, 210, direction);
        }
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, Vec3d point,
                               int red, int green, int blue, int alpha, Vec3d normal) {
        consumer.vertex(matrix, (float) point.x, (float) point.y, (float) point.z)
                .color(red, green, blue, alpha)
                .normal((float) normal.x, (float) normal.y, (float) normal.z);
    }
}
