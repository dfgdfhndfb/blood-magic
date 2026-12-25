package dev.bloodmagic.client.render;

import dev.bloodmagic.client.BloodMagicClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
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
import java.util.ArrayList;
import java.util.List;

/**
 * Captures the actual cuboids of the active mob model and replaces each one
 * with an independent, animated piece of red flesh. The transforms come from
 * ModelPart.forEachCuboid, so arms, legs, head, body and modded model pieces
 * retain their original positions instead of being guessed from entity size.
 */
public final class BloodAssimilationRenderer {
    private static LivingEntity activeEntity;
    private static double time;
    private static Vec3d cameraPosition = Vec3d.ZERO;
    private static Vec3d playerChest = Vec3d.ZERO;
    private static Vec3d playerChestWorld = Vec3d.ZERO;
    private static final List<PendingFleshPiece> PENDING_PIECES = new ArrayList<>();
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
        PENDING_PIECES.clear();
        RENDERED_ROOTS.clear();
        time = client.world.getTime() + partialTick;

        Vec3d camera = client.gameRenderer.getCamera().getPos();
        cameraPosition = camera;
        Vec3d look = client.player.getRotationVec(partialTick).normalize();
        Vec3d horizontal = new Vec3d(look.x, 0.0, look.z);
        if (horizontal.lengthSquared() < 0.0001) horizontal = new Vec3d(0.0, 0.0, 1.0);
        playerForward = horizontal.normalize();
        playerRight = new Vec3d(-playerForward.z, 0.0, playerForward.x).normalize();
        playerChestWorld = client.player.getPos()
                .add(look.multiply(0.42))
                .add(0.0, client.player.getHeight() * 0.67, 0.0);
        playerChest = playerChestWorld.subtract(camera);
    }

    public static boolean isActive() {
        return activeEntity != null;
    }

    public static void end(LivingEntity entity) {
        if (activeEntity != entity) return;
        activeEntity = null;
        RENDERED_ROOTS.clear();
    }

    /**
     * Replaces one model root and all of its descendants. Separate sibling
     * roots are accepted too, which covers models that render limbs directly.
     */
    public static void renderModelPart(ModelPart root, MatrixStack matrices,
                                       VertexConsumer sourceVertices, int light, int overlay) {
        if (activeEntity == null || !root.visible || root.hidden || !RENDERED_ROOTS.add(root)) return;
        // The original cuboid is emitted into the entity texture buffer. Organic
        // flesh is queued and drawn later with a dedicated position/color layer.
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

        // Queue fleshy surfaces for the world pass. They must not share the
        // mob's textured/cutout vertex buffer or sample its skin UV atlas.
        if (normalized > 0.015) {
            Vector3f axisX = new Vector3f(1, 0, 0);
            Vector3f axisY = new Vector3f(0, 1, 0);
            Vector3f axisZ = new Vector3f(0, 0, 1);
            sourcePose.transformDirection(axisX);
            sourcePose.transformDirection(axisY);
            sourcePose.transformDirection(axisZ);
            double scaleX = axisX.length();
            double scaleY = axisY.length();
            double scaleZ = axisZ.length();
            if (scaleX > 1.0E-5 && scaleY > 1.0E-5 && scaleZ > 1.0E-5) {
                axisX.normalize();
                axisY.normalize();
                axisZ.normalize();
                Vec3d side = new Vec3d(axisX.x, axisX.y, axisX.z);
                Vec3d up = new Vec3d(axisY.x, axisY.y, axisY.z);
                Vec3d depthAxis = new Vec3d(axisZ.x, axisZ.y, axisZ.z);
                double goo = smoothStep(0.02, 0.76, normalized);
                PENDING_PIECES.add(new PendingFleshPiece(
                        destination.add(cameraPosition), side, up, depthAxis,
                        Math.max(0.035, width * scaleX * (0.34 + goo * 0.10)),
                        Math.max(0.035, height * scaleY * (0.34 + goo * 0.10)),
                        Math.max(0.035, depth * scaleZ * (0.34 + goo * 0.10)),
                        time + phase, seed, fly));
            }
        }
    }

    /** Draw queued flesh pieces after entity rendering with an untextured color layer. */
    public static void renderPending(WorldRenderContext context) {
        if (PENDING_PIECES.isEmpty()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        VertexConsumerProvider consumers = context.consumers();
        if (client.world == null || consumers == null) {
            PENDING_PIECES.clear();
            return;
        }
        Vec3d camera = context.camera().getPos();
        Matrix4f matrix = context.matrixStack().peek().getPositionMatrix();
        VertexConsumer out = consumers.getBuffer(RenderLayer.getDebugQuads());
        for (PendingFleshPiece piece : PENDING_PIECES) {
            Vec3d center = piece.centerWorld().subtract(camera);
            drawMeatChunk(out, matrix, center, piece.side(), piece.up(), piece.depth(),
                    piece.rx(), piece.ry(), piece.rz(), piece.phase(), piece.seed());
            if (piece.fly() > 0.10 && piece.fly() < 0.98) {
                Vec3d chest = playerChestWorld.subtract(camera);
                drawVessel(out, matrix, center, center.lerp(chest, 0.72),
                        Math.max(0.009, Math.min(piece.rx(), piece.rz()) * 0.075),
                        piece.phase(), piece.seed());
            }
        }
        PENDING_PIECES.clear();
    }

    private record PendingFleshPiece(Vec3d centerWorld, Vec3d side, Vec3d up, Vec3d depth,
                                     double rx, double ry, double rz,
                                     double phase, int seed, double fly) {}

    /** Irregular wet tissue around each actual head/torso/limb cuboid. */
    private static void drawMeatChunk(VertexConsumer out, Matrix4f matrix, Vec3d center,
                                      Vec3d side, Vec3d up, Vec3d depth,
                                      double rx, double ry, double rz, double phase, int seed) {
        double pulse = 1.0 + 0.075 * Math.sin(phase * 0.7);
        drawEllipsoid(out, matrix, center, side, up, depth,
                rx * pulse, ry * pulse, rz * pulse, 118 + seed % 30, 3, 22, 255, phase);
        for (int lobe = 0; lobe < 3; lobe++) {
            double angle = lobe * Math.PI * 2.0 / 3.0 + phase * 0.31;
            Vec3d offset = side.multiply(Math.cos(angle) * rx * 0.48)
                    .add(depth.multiply(Math.sin(angle) * rz * 0.48))
                    .add(up.multiply(Math.sin(angle * 1.7) * ry * 0.12));
            drawEllipsoid(out, matrix, center.add(offset), side, up, depth,
                    rx * 0.43, ry * 0.45, rz * 0.43,
                    158 + seed % 25, 7, 29, 250, phase + lobe);
        }
        for (int vein = 0; vein < 2; vein++) {
            double angle = vein * Math.PI + phase * 0.42;
            Vec3d from = center.add(side.multiply(Math.cos(angle) * rx * 0.28))
                    .add(depth.multiply(Math.sin(angle) * rz * 0.28))
                    .add(up.multiply(-ry * 0.16));
            Vec3d to = center.add(side.multiply(Math.cos(angle + 0.9) * rx * 0.68))
                    .add(depth.multiply(Math.sin(angle + 0.9) * rz * 0.68))
                    .add(up.multiply(ry * 0.21));
            drawVessel(out, matrix, from, to, Math.max(0.006, Math.min(rx, rz) * 0.06),
                    phase + vein, seed);
        }
    }

    private static void drawEllipsoid(VertexConsumer out, Matrix4f matrix, Vec3d center,
                                      Vec3d side, Vec3d up, Vec3d depth,
                                      double rx, double ry, double rz,
                                      int red, int green, int blue, int alpha, double phase) {
        final int latitude = 8;
        final int longitude = 12;
        Vec3d[][] rings = new Vec3d[latitude + 1][longitude];
        for (int lat = 0; lat <= latitude; lat++) {
            double phi = -Math.PI / 2.0 + Math.PI * lat / latitude;
            double wobble = 1.0 + 0.055 * Math.sin(phase * 0.4 + lat * 1.7);
            for (int lon = 0; lon < longitude; lon++) {
                double theta = Math.PI * 2.0 * lon / longitude;
                double x = Math.cos(phi) * Math.cos(theta) * rx * wobble;
                double y = Math.sin(phi) * ry * wobble;
                double z = Math.cos(phi) * Math.sin(theta) * rz * wobble;
                rings[lat][lon] = center.add(side.multiply(x)).add(up.multiply(y)).add(depth.multiply(z));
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
                                   double radius, double phase, int seed) {
        Vec3d axis = end.subtract(start);
        if (axis.lengthSquared() < 1.0E-6) return;
        Vec3d forward = axis.normalize();
        Vec3d side = forward.crossProduct(new Vec3d(0, 1, 0));
        if (side.lengthSquared() < 1.0E-5) side = forward.crossProduct(new Vec3d(1, 0, 0));
        side = side.normalize();
        Vec3d up = forward.crossProduct(side).normalize();
        Vec3d previous = null;
        for (int i = 0; i <= 10; i++) {
            double t = i / 10.0;
            double wave = Math.sin(t * 7.0 + phase * 0.2) * radius * 1.8;
            Vec3d point = start.lerp(end, t).add(side.multiply(wave)).add(up.multiply(wave * 0.7));
            if (previous != null) {
                drawTubeSegment(out, matrix, previous, point, radius,
                        205, 9 + seed % 8, 32 + seed % 10, 250);
            }
            previous = point;
        }
    }

    private static void drawTubeSegment(VertexConsumer out, Matrix4f matrix, Vec3d a, Vec3d b,
                                        double radius, int red, int green, int blue, int alpha) {
        Vec3d axis = b.subtract(a);
        if (axis.lengthSquared() < 1.0E-6) return;
        Vec3d forward = axis.normalize();
        Vec3d side = forward.crossProduct(new Vec3d(0, 1, 0));
        if (side.lengthSquared() < 1.0E-5) side = forward.crossProduct(new Vec3d(1, 0, 0));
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
        out.vertex(matrix, (float)a.x, (float)a.y, (float)a.z).color(red, green, blue, alpha);
        out.vertex(matrix, (float)b.x, (float)b.y, (float)b.z).color(red, green, blue, alpha);
        out.vertex(matrix, (float)c.x, (float)c.y, (float)c.z).color(red, green, blue, alpha);
        out.vertex(matrix, (float)d.x, (float)d.y, (float)d.z).color(red, green, blue, alpha);
        out.vertex(matrix, (float)d.x, (float)d.y, (float)d.z).color(red, green, blue, alpha);
        out.vertex(matrix, (float)c.x, (float)c.y, (float)c.z).color(red, green, blue, alpha);
        out.vertex(matrix, (float)b.x, (float)b.y, (float)b.z).color(red, green, blue, alpha);
        out.vertex(matrix, (float)a.x, (float)a.y, (float)a.z).color(red, green, blue, alpha);
    }

    private static double smoothStep(double edge0, double edge1, double value) {
        double t = Math.max(0.0, Math.min(1.0, (value - edge0) / (edge1 - edge0)));
        return t * t * (3.0 - 2.0 * t);
    }
}
