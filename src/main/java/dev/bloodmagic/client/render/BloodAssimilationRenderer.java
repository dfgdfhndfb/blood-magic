package dev.bloodmagic.client.render;

import dev.bloodmagic.client.BloodMagicClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Captures the actual cuboids of the active mob model and replaces each one
 * with an independent, animated piece of red flesh. The transforms come from
 * ModelPart.forEachCuboid, so arms, legs, head, body and modded model pieces
 * retain their original positions instead of being guessed from entity size.
 */
public final class BloodAssimilationRenderer {
    private static LivingEntity activeEntity;
    private static VertexConsumer fleshVertices;
    private static double time;
    private static int activeLight;
    private static int activeOverlay;
    private static Vec3d playerChest = Vec3d.ZERO;
    private static Vec3d playerRight = new Vec3d(1.0, 0.0, 0.0);
    private static Vec3d playerForward = new Vec3d(0.0, 0.0, 1.0);
    private static final Set<ModelPart> RENDERED_ROOTS =
            Collections.newSetFromMap(new IdentityHashMap<>());

    private BloodAssimilationRenderer() {}

    public static void begin(LivingEntity entity, float partialTick,
                             VertexConsumerProvider vertexConsumers, int light) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || vertexConsumers == null) return;

        activeEntity = entity;
        fleshVertices = null;
        RENDERED_ROOTS.clear();
        time = client.world.getTime() + partialTick;

        Vec3d camera = client.gameRenderer.getCamera().getPos();
        Vec3d look = client.player.getRotationVec(partialTick).normalize();
        Vec3d horizontal = new Vec3d(look.x, 0.0, look.z);
        if (horizontal.lengthSquared() < 0.0001) horizontal = new Vec3d(0.0, 0.0, 1.0);
        playerForward = horizontal.normalize();
        playerRight = new Vec3d(-playerForward.z, 0.0, playerForward.x).normalize();
        playerChest = client.player.getPos().subtract(camera)
                .add(look.multiply(0.42))
                .add(0.0, client.player.getHeight() * 0.67, 0.0);
    }

    public static boolean isActive() {
        return activeEntity != null;
    }

    public static void end(LivingEntity entity) {
        if (activeEntity != entity) return;
        activeEntity = null;
        fleshVertices = null;
        RENDERED_ROOTS.clear();
    }

    /**
     * Replaces one model root and all of its descendants. Separate sibling
     * roots are accepted too, which covers models that render limbs directly.
     */
    public static void renderModelPart(ModelPart root, MatrixStack matrices,
                                       VertexConsumer sourceVertices, int light, int overlay) {
        if (activeEntity == null || !root.visible || root.hidden || !RENDERED_ROOTS.add(root)) return;
        // Reuse the already-open entity buffer. Requesting a fresh RenderLayer
        // buffer from inside ModelPart.render produces an unbuilt BufferBuilder.
        fleshVertices = sourceVertices;
        activeLight = light;
        activeOverlay = overlay;

        final int[] pieceIndex = {0};
        root.forEachCuboid(matrices, (pose, path, cuboidIndex, cuboid) -> {
            int seed = pieceIndex[0]++;
            renderCuboidPiece(pose.getPositionMatrix(), cuboid, path, cuboidIndex,
                    sourceVertices, light, overlay, seed);
        });
    }

    private static void renderCuboidPiece(Matrix4f sourcePose, ModelPart.Cuboid cuboid,
                                          String path, int cuboidIndex,
                                          VertexConsumer sourceVertices, int light,
                                          int overlay, int seed) {
        double width = cuboid.maxX - cuboid.minX;
        double height = cuboid.maxY - cuboid.minY;
        double depth = cuboid.maxZ - cuboid.minZ;
        if (width < 0.001 || height < 0.001 || depth < 0.001) return;

        float cx = (cuboid.minX + cuboid.maxX) * 0.5F;
        float cy = (cuboid.minY + cuboid.maxY) * 0.5F;
        float cz = (cuboid.minZ + cuboid.maxZ) * 0.5F;

        Vector3f sourceCenterFloat = new Vector3f(cx, cy, cz);
        sourcePose.transformPosition(sourceCenterFloat);
        Vec3d sourceCenter = new Vec3d(sourceCenterFloat.x, sourceCenterFloat.y, sourceCenterFloat.z);

        double normalized = Math.max(0.0, Math.min(1.0,
                (BloodMagicClient.getBloodGraspProgress() - 0.52) / 0.48));
        double separate = smoothStep(0.0, 0.46, normalized);
        double fly = smoothStep(0.24, 0.98, normalized);
        double phase = Math.floorMod(path.hashCode() * 31 + cuboidIndex * 97 + seed * 53, 10007)
                / 10007.0 * Math.PI * 2.0;
        double spin = time * 0.31 + phase;
        Vec3d radial = playerRight.multiply(Math.cos(spin))
                .add(playerForward.multiply(Math.sin(spin)));
        Vec3d tornCenter = sourceCenter
                .add(radial.multiply(0.035 + separate * 0.30))
                .add(0.0, Math.sin(time * 0.55 + phase) * 0.045 * separate, 0.0);
        Vec3d spiral = playerRight.multiply(Math.cos(spin + fly * 8.0) * 0.19 * (1.0 - fly))
                .add(playerForward.multiply(Math.sin(spin + fly * 8.0) * 0.16 * (1.0 - fly)));
        Vec3d destination = tornCenter.lerp(playerChest, fly).add(spiral);

        double shrink = 1.0 - fly * 0.78;
        double pulse = 1.0 + Math.sin(time * 0.48 + phase) * 0.055;
        shrink *= pulse;

        Quaternionf rotation = new Quaternionf().rotationXYZ(
                (float)(time * 0.20 + phase),
                (float)(time * 0.14 + phase * 0.73),
                (float)(time * 0.17 + phase * 1.31));
        Matrix4f animatedPose = new Matrix4f()
                .translation((float)destination.x, (float)destination.y, (float)destination.z)
                .rotate(rotation)
                .scale((float)shrink)
                .translate((float)-sourceCenter.x, (float)-sourceCenter.y, (float)-sourceCenter.z)
                .mul(new Matrix4f(sourcePose));

        MatrixStack pieceMatrices = new MatrixStack();
        pieceMatrices.multiplyPositionMatrix(animatedPose);
        pieceMatrices.peek().getNormalMatrix().set(new Matrix3f(animatedPose).invert().transpose());

        // Keep the exact silhouette/UVs of the original body part, but flood it
        // with a saturated blood-red tint instead of leaving the vanilla skin.
        cuboid.renderCuboid(pieceMatrices.peek(), sourceVertices, light, overlay, 0xFFFF2638);

        // A raised organic shell removes the hard cube look as the part liquefies.
        if (fleshVertices != null) {
            double goo = smoothStep(0.02, 0.76, normalized);
            double rx = Math.max(0.16, width * (0.42 + goo * 0.10));
            double ry = Math.max(0.16, height * (0.42 + goo * 0.10));
            double rz = Math.max(0.16, depth * (0.42 + goo * 0.10));
            drawMeatChunk(fleshVertices, animatedPose,
                    new Vec3d(cx, cy, cz), rx, ry, rz, time + phase, seed);
        }

        // Fine connective strands trail behind each fragment as it is pulled in.
        if (fleshVertices != null && fly > 0.10 && fly < 0.98) {
            drawVessel(fleshVertices, animatedPose,
                    new Vec3d(cx, cy, cz),
                    new Vec3d(cx + Math.cos(phase) * width * 0.30,
                            cy + Math.sin(phase * 1.7) * height * 0.30,
                            cz + Math.sin(phase) * depth * 0.30),
                    Math.max(0.018, Math.min(width, Math.min(height, depth)) * 0.045),
                    time, phase, 205, 12, 30, 248);
        }
    }

    private static void drawMeatChunk(VertexConsumer out, Matrix4f matrix, Vec3d center,
                                      double rx, double ry, double rz, double phase, int seed) {
        double pulse = 1.0 + 0.07 * Math.sin(phase * 0.7);
        drawEllipsoid(out, matrix, center, rx * pulse, ry * pulse, rz * pulse,
                112 + seed % 32, 4, 20 + seed % 15, 255, phase);
        for (int lobe = 0; lobe < 3; lobe++) {
            double angle = lobe * Math.PI * 2.0 / 3.0 + phase * 0.31;
            Vec3d offset = new Vec3d(Math.cos(angle) * rx * 0.50,
                    Math.sin(angle * 1.7) * ry * 0.12,
                    Math.sin(angle) * rz * 0.50);
            drawEllipsoid(out, matrix, center.add(offset),
                    rx * 0.46, ry * 0.47, rz * 0.46,
                    150 + seed % 28, 7, 26 + seed % 12, 250, phase + lobe);
        }
        for (int vein = 0; vein < 2; vein++) {
            double angle = vein * Math.PI + phase * 0.42;
            Vec3d start = center.add(Math.cos(angle) * rx * 0.30,
                    -ry * 0.18, Math.sin(angle) * rz * 0.30);
            Vec3d end = center.add(Math.cos(angle + 1.0) * rx * 0.69,
                    ry * 0.24, Math.sin(angle + 1.0) * rz * 0.69);
            drawVessel(out, matrix, start, end,
                    Math.max(0.015, Math.min(rx, rz) * 0.055),
                    phase, angle, 220, 16, 38, 252);
        }
    }

    private static void drawEllipsoid(VertexConsumer out, Matrix4f matrix, Vec3d center,
                                      double rx, double ry, double rz,
                                      int red, int green, int blue, int alpha, double phase) {
        final int latitude = 7;
        final int longitude = 12;
        Vec3d[][] rings = new Vec3d[latitude + 1][longitude];
        for (int lat = 0; lat <= latitude; lat++) {
            double phi = -Math.PI / 2.0 + Math.PI * lat / latitude;
            double wobble = 1.0 + 0.045 * Math.sin(phase * 0.4 + lat * 1.7);
            for (int lon = 0; lon < longitude; lon++) {
                double theta = Math.PI * 2.0 * lon / longitude;
                double x = Math.cos(phi) * Math.cos(theta) * rx * wobble;
                double y = Math.sin(phi) * ry * wobble;
                double z = Math.cos(phi) * Math.sin(theta) * rz * wobble;
                rings[lat][lon] = center.add(x, y, z);
            }
        }
        for (int lat = 0; lat < latitude; lat++) {
            for (int lon = 0; lon < longitude; lon++) {
                int next = (lon + 1) % longitude;
                quad(out, matrix, rings[lat][lon], rings[lat][next],
                        rings[lat + 1][next], rings[lat + 1][lon],
                        red, green, blue, alpha);
            }
        }
    }

    private static void drawVessel(VertexConsumer out, Matrix4f matrix, Vec3d start, Vec3d end,
                                   double radius, double time, double phase,
                                   int red, int green, int blue, int alpha) {
        Vec3d axis = end.subtract(start);
        if (axis.lengthSquared() < 0.000001) return;
        Vec3d forward = axis.normalize();
        Vec3d side = forward.crossProduct(new Vec3d(0.0, 1.0, 0.0));
        if (side.lengthSquared() < 0.001) side = forward.crossProduct(new Vec3d(1.0, 0.0, 0.0));
        side = side.normalize();
        Vec3d up = forward.crossProduct(side).normalize();
        Vec3d previous = null;
        final int steps = 12;
        for (int i = 0; i <= steps; i++) {
            double t = (double)i / steps;
            double wave = Math.sin(t * 8.0 + time * 0.16 + phase) * 0.025;
            Vec3d point = start.lerp(end, t).add(side.multiply(wave)).add(up.multiply(wave * 0.7));
            if (previous != null) {
                drawTubeSegment(out, matrix, previous, point, radius,
                        red, green, blue, alpha);
            }
            previous = point;
        }
    }

    private static void drawTubeSegment(VertexConsumer out, Matrix4f matrix, Vec3d a, Vec3d b,
                                        double radius, int red, int green, int blue, int alpha) {
        Vec3d axis = b.subtract(a);
        if (axis.lengthSquared() < 0.000001) return;
        Vec3d forward = axis.normalize();
        Vec3d side = forward.crossProduct(new Vec3d(0.0, 1.0, 0.0));
        if (side.lengthSquared() < 0.001) side = forward.crossProduct(new Vec3d(1.0, 0.0, 0.0));
        side = side.normalize();
        Vec3d up = forward.crossProduct(side).normalize();
        Vec3d p1 = a.add(side.multiply(radius)).add(up.multiply(radius));
        Vec3d p2 = a.subtract(side.multiply(radius)).add(up.multiply(radius));
        Vec3d p3 = b.subtract(side.multiply(radius)).subtract(up.multiply(radius));
        Vec3d p4 = b.add(side.multiply(radius)).subtract(up.multiply(radius));
        quad(out, matrix, p1, p2, p3, p4, red, green, blue, alpha);
    }

    private static void quad(VertexConsumer out, Matrix4f matrix, Vec3d a, Vec3d b,
                             Vec3d c, Vec3d d, int red, int green, int blue, int alpha) {
        // Entity render layers in 1.21.1 require the complete entity vertex:
        // position, color, UV0, overlay, light and normal. Supplying only
        // position/color causes BufferBuilder to throw Missing elements in vertex.
        Vec3d normal = b.subtract(a).crossProduct(c.subtract(a));
        if (normal.lengthSquared() < 1.0E-8) normal = new Vec3d(0.0, 1.0, 0.0);
        else normal = normal.normalize();
        Matrix3f normalMatrix = new Matrix3f(matrix).invert().transpose();

        vertex(out, matrix, normalMatrix, a, red, green, blue, alpha, normal);
        vertex(out, matrix, normalMatrix, b, red, green, blue, alpha, normal);
        vertex(out, matrix, normalMatrix, c, red, green, blue, alpha, normal);
        vertex(out, matrix, normalMatrix, d, red, green, blue, alpha, normal);
        vertex(out, matrix, normalMatrix, d, red, green, blue, alpha, normal);
        vertex(out, matrix, normalMatrix, c, red, green, blue, alpha, normal);
        vertex(out, matrix, normalMatrix, b, red, green, blue, alpha, normal);
        vertex(out, matrix, normalMatrix, a, red, green, blue, alpha, normal);
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, Matrix3f normalMatrix, Vec3d p,
                               int red, int green, int blue, int alpha, Vec3d normal) {
        Vector3f transformedNormal = new Vector3f((float)normal.x, (float)normal.y, (float)normal.z);
        normalMatrix.transform(transformedNormal).normalize();
        out.vertex(matrix, (float)p.x, (float)p.y, (float)p.z)
                .color(red, green, blue, alpha)
                .texture(0.5F, 0.5F)
                .overlay(activeOverlay)
                .light(activeLight)
                .normal(transformedNormal.x, transformedNormal.y, transformedNormal.z);
    }

    private static double smoothStep(double edge0, double edge1, double value) {
        double t = Math.max(0.0, Math.min(1.0, (value - edge0) / (edge1 - edge0)));
        return t * t * (3.0 - 2.0 * t);
    }
}
