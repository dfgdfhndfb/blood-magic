package dev.bloodmagic.client.render;

import dev.bloodmagic.client.BloodMagicClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * Replaces the victim's real model cuboids with separate pieces of blood-flesh.
 * Each fragment keeps the source cuboid's dimensions, orientation and position;
 * it is not converted into an ellipsoid or an arbitrary blob.
 */
public final class BloodAssimilationRenderer {
    private static final ThreadLocal<LivingEntity> ACTIVE_ENTITY = new ThreadLocal<>();
    private static final ThreadLocal<Deque<RenderScope>> RENDER_SCOPES =
            ThreadLocal.withInitial(ArrayDeque::new);

    private static final Identifier BLOOD_FLESH_TEXTURE =
            Identifier.of("bloodmagic", "textures/entity/blood_flesh.png");
    private static final int MAX_FLESH_PIECES = 384;
    private static final int FACE_SUBDIVISIONS = 2;
    private static final List<PendingFleshPiece> PENDING_PIECES = new ArrayList<>();
    private static final Set<ModelPart> RENDERED_ROOTS =
            Collections.newSetFromMap(new IdentityHashMap<>());

    private static double time;
    private static Vec3d cameraPosition = Vec3d.ZERO;
    private static Vec3d playerChest = Vec3d.ZERO;
    private static Vec3d playerChestWorld = Vec3d.ZERO;
    private static Vec3d playerRight = new Vec3d(1.0, 0.0, 0.0);
    private static Vec3d playerForward = new Vec3d(0.0, 0.0, 1.0);

    private BloodAssimilationRenderer() {}

    public static void begin(LivingEntity entity, float partialTick,
                             VertexConsumerProvider vertexConsumers, int light) {
        Deque<RenderScope> scopes = RENDER_SCOPES.get();
        scopes.push(new RenderScope(entity, ACTIVE_ENTITY.get()));

        MinecraftClient client = MinecraftClient.getInstance();
        boolean capture = BloodMagicClient.isBloodGraspTarget(entity)
                && client.player != null && client.world != null && vertexConsumers != null;
        if (!capture) {
            ACTIVE_ENTITY.remove();
            return;
        }

        ACTIVE_ENTITY.set(entity);
        PENDING_PIECES.clear();
        RENDERED_ROOTS.clear();
        time = client.world.getTime() + partialTick;

        cameraPosition = client.gameRenderer.getCamera().getPos();
        Vec3d look = client.player.getRotationVec(partialTick).normalize();
        Vec3d horizontal = new Vec3d(look.x, 0.0, look.z);
        if (horizontal.lengthSquared() < 1.0E-4) horizontal = new Vec3d(0.0, 0.0, 1.0);
        playerForward = horizontal.normalize();
        playerRight = new Vec3d(-playerForward.z, 0.0, playerForward.x).normalize();
        playerChestWorld = client.player.getPos()
                .add(look.multiply(0.42))
                .add(0.0, client.player.getHeight() * 0.67, 0.0);
        playerChest = playerChestWorld.subtract(cameraPosition);
    }

    public static boolean isActive() {
        return ACTIVE_ENTITY.get() != null;
    }

    public static void end(LivingEntity entity) {
        Deque<RenderScope> scopes = RENDER_SCOPES.get();
        if (scopes.isEmpty()) {
            ACTIVE_ENTITY.remove();
            RENDER_SCOPES.remove();
            return;
        }

        RenderScope scope = scopes.pop();
        if (scope.entity() != entity) {
            scopes.clear();
            ACTIVE_ENTITY.remove();
            RENDER_SCOPES.remove();
            RENDERED_ROOTS.clear();
            PENDING_PIECES.clear();
            return;
        }

        if (scope.previousEntity() == null) ACTIVE_ENTITY.remove();
        else ACTIVE_ENTITY.set(scope.previousEntity());

        if (entity == scope.previousEntity() || scopes.isEmpty()) RENDERED_ROOTS.clear();
        if (scopes.isEmpty()) RENDER_SCOPES.remove();
    }

    private record RenderScope(LivingEntity entity, LivingEntity previousEntity) {}

    /** Replaces a complete ModelPart hierarchy once, preserving its live bone transforms. */
    public static void renderModelPart(ModelPart root, MatrixStack matrices,
                                       VertexConsumer sourceVertices, int light, int overlay) {
        if (ACTIVE_ENTITY.get() == null || !root.visible || root.hidden
                || !RENDERED_ROOTS.add(root)) return;

        final int[] pieceIndex = {0};
        root.forEachCuboid(matrices, (pose, path, cuboidIndex, cuboid) -> {
            int seed = pieceIndex[0]++;
            renderCuboidPiece(pose, cuboid, path, cuboidIndex,
                    sourceVertices, light, overlay, seed);
        });
    }

    private static void renderCuboidPiece(MatrixStack.Entry poseEntry, ModelPart.Cuboid cuboid,
                                          String path, int cuboidIndex,
                                          VertexConsumer sourceVertices, int light,
                                          int overlay, int seed) {
        double width = cuboid.maxX - cuboid.minX;
        double height = cuboid.maxY - cuboid.minY;
        double depth = cuboid.maxZ - cuboid.minZ;
        if (width < 0.001 || height < 0.001 || depth < 0.001) return;

        Matrix4f pose = poseEntry.getPositionMatrix();
        float cx = (cuboid.minX + cuboid.maxX) * 0.5F;
        float cy = (cuboid.minY + cuboid.maxY) * 0.5F;
        float cz = (cuboid.minZ + cuboid.maxZ) * 0.5F;

        // Transform the cuboid center and its three half-edge endpoints through
        // the exact matrix used by Minecraft to render this model cuboid.
        Vec3d sourceCenter = transformPoint(pose, cx / 16.0F, cy / 16.0F, cz / 16.0F);
        Vec3d xEndpoint = transformPoint(pose, (cx + width * 0.5F) / 16.0F, cy / 16.0F, cz / 16.0F);
        Vec3d yEndpoint = transformPoint(pose, cx / 16.0F, (cy + height * 0.5F) / 16.0F, cz / 16.0F);
        Vec3d zEndpoint = transformPoint(pose, cx / 16.0F, cy / 16.0F, (cz + depth * 0.5F) / 16.0F);

        Vec3d xVector = xEndpoint.subtract(sourceCenter);
        Vec3d yVector = yEndpoint.subtract(sourceCenter);
        Vec3d zVector = zEndpoint.subtract(sourceCenter);
        double halfX = xVector.length();
        double halfY = yVector.length();
        double halfZ = zVector.length();
        if (!Double.isFinite(halfX) || !Double.isFinite(halfY) || !Double.isFinite(halfZ)
                || halfX < 1.0E-5 || halfY < 1.0E-5 || halfZ < 1.0E-5) return;

        Vec3d side = xVector.normalize();
        Vec3d up = yVector.subtract(side.multiply(yVector.dotProduct(side)));
        if (up.lengthSquared() < 1.0E-8) return;
        up = up.normalize();
        Vec3d depthAxis = side.crossProduct(up).normalize();
        if (depthAxis.dotProduct(zVector) < 0.0) depthAxis = depthAxis.multiply(-1.0);

        double normalized = Math.max(0.0, Math.min(1.0,
                (BloodMagicClient.getBloodGraspProgress() - 0.52) / 0.48));
        double phase = Math.floorMod(path.hashCode() * 31 + cuboidIndex * 97 + seed * 53, 10007)
                / 10007.0 * Math.PI * 2.0;
        LivingEntity target = ACTIVE_ENTITY.get();
        double relativeHeight = target == null ? 0.5 : Math.max(0.0, Math.min(1.0,
                (sourceCenter.y + cameraPosition.y - target.getY()) / Math.max(0.1, target.getHeight())));
        double delay = 0.025 + 0.13 * (1.0 - relativeHeight) + 0.10 * (0.5 + 0.5 * Math.sin(phase * 2.7));
        double pieceProgress = Math.max(0.0, Math.min(1.0,
                (normalized - delay) / (1.0 - delay)));

        if (pieceProgress <= 0.015) {
            cuboid.renderCuboid(poseEntry, sourceVertices, light, overlay, 0xFFFFFFFF);
            return;
        }

        // First detach the actual cuboid from its anatomical position, then draw
        // it along a shallow spiral into the player's chest. Only the final
        // approach compresses the fragment; its original proportions are kept.
        double detach = smoothStep(0.0, 0.24, pieceProgress);
        double fly = smoothStep(0.16, 0.98, pieceProgress);
        double pieceOffset = Math.floorMod(seed * 37 + 11, 1000) / 1000.0;
        double orbit = time * (0.10 + pieceOffset * 0.075) + phase;
        Vec3d radial = playerRight.multiply(Math.cos(orbit))
                .add(playerForward.multiply(Math.sin(orbit)));
        Vec3d tornCenter = sourceCenter
                .add(radial.multiply(detach * 0.20))
                .add(0.0, Math.sin(time * 0.55 + phase) * 0.055 * detach, 0.0);
        double arc = Math.sin(Math.PI * fly);
        Vec3d spiral = playerRight.multiply(Math.cos(orbit + fly * 7.0) * 0.22 * arc)
                .add(playerForward.multiply(Math.sin(orbit + fly * 7.0) * 0.17 * arc));
        double wander = detach * (1.0 - fly);
        Vec3d independentDrift = playerRight.multiply(
                        Math.sin(time * (0.12 + pieceOffset * 0.05) + phase) * 0.19 * wander)
                .add(0.0, Math.cos(time * (0.09 + pieceOffset * 0.04) + phase * 1.37)
                        * 0.14 * wander, 0.0)
                .add(playerForward.multiply(
                        Math.sin(time * (0.15 + pieceOffset * 0.03) + phase * 0.73)
                                * 0.12 * wander));
        Vec3d destination = tornCenter.lerp(playerChest, fly).add(spiral).add(independentDrift);

        double shrink = 1.0 - smoothStep(0.30, 1.0, fly) * 0.94;
        queuePiece(new PendingFleshPiece(
                destination.add(cameraPosition), side, up, depthAxis,
                halfX, halfY, halfZ,
                spinRate(seed, 17), spinRate(seed, 43), spinRate(seed, 89),
                phase, seed, fly, shrink));
    }

    private static Vec3d transformPoint(Matrix4f matrix, double x, double y, double z) {
        Vector3f point = new Vector3f((float) x, (float) y, (float) z);
        matrix.transformPosition(point);
        return new Vec3d(point.x, point.y, point.z);
    }

    private static double spinRate(int seed, int salt) {
        double variation = Math.floorMod(seed * 73 + salt * 37, 997) / 997.0;
        double direction = Math.floorMod(seed + salt, 2) == 0 ? 1.0 : -1.0;
        return direction * (0.028 + variation * 0.075);
    }

    private static void queuePiece(PendingFleshPiece piece) {
        if (PENDING_PIECES.size() < MAX_FLESH_PIECES) PENDING_PIECES.add(piece);
    }

    private record PendingFleshPiece(Vec3d centerWorld, Vec3d side, Vec3d up, Vec3d depth,
                                     double halfX, double halfY, double halfZ,
                                     double spinX, double spinY, double spinZ,
                                     double phase, int seed, double fly, double shrink) {}

    /** Renders every detached source cuboid as a subtly organic blood-red cuboid. */
    public static void renderPending(WorldRenderContext context) {
        if (PENDING_PIECES.isEmpty()) return;
        VertexConsumerProvider consumers = context.consumers();
        if (MinecraftClient.getInstance().world == null || consumers == null) {
            PENDING_PIECES.clear();
            return;
        }

        Vec3d camera = context.camera().getPos();
        Matrix4f matrix = context.matrixStack().peek().getPositionMatrix();
        VertexConsumer out = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(BLOOD_FLESH_TEXTURE));
        for (PendingFleshPiece piece : PENDING_PIECES) {
            Vec3d side = piece.side().normalize();
            Vec3d up = piece.up().normalize();
            Vec3d depth = piece.depth().normalize();

            // Three independently seeded local-axis rotations make each true
            // source cuboid tumble freely instead of merely yawing in one plane.
            double tumble = smoothStep(0.0, 0.75, piece.fly());
            double angleX = (time * piece.spinX() + piece.phase()) * tumble;
            double angleY = (time * piece.spinY() + piece.phase() * 1.37) * tumble;
            double angleZ = (time * piece.spinZ() + piece.phase() * 0.73) * tumble;
            up = rotateAroundAxis(up, side, angleX);
            depth = rotateAroundAxis(depth, side, angleX);
            side = rotateAroundAxis(side, up, angleY);
            depth = rotateAroundAxis(depth, up, angleY);
            side = rotateAroundAxis(side, depth, angleZ);
            up = rotateAroundAxis(up, depth, angleZ);
            side = side.normalize();
            up = up.subtract(side.multiply(up.dotProduct(side))).normalize();
            depth = side.crossProduct(up).normalize();

            drawFleshCuboid(out, matrix, piece.centerWorld().subtract(camera),
                    side, up, depth,
                    piece.halfX() * piece.shrink(),
                    piece.halfY() * piece.shrink(),
                    piece.halfZ() * piece.shrink(),
                    piece.phase(), piece.seed());
        }
        PENDING_PIECES.clear();
    }

    private static Vec3d rotateAroundAxis(Vec3d vector, Vec3d axis, double angle) {
        Vec3d unitAxis = axis.normalize();
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return vector.multiply(cos)
                .add(unitAxis.crossProduct(vector).multiply(sin))
                .add(unitAxis.multiply(unitAxis.dotProduct(vector) * (1.0 - cos)));
    }

    private static void drawFleshCuboid(VertexConsumer out, Matrix4f matrix, Vec3d center,
                                        Vec3d side, Vec3d up, Vec3d depth,
                                        double halfX, double halfY, double halfZ,
                                        double phase, int seed) {
        if (halfX < 0.0005 || halfY < 0.0005 || halfZ < 0.0005) return;

        drawFace(out, matrix, center, side, halfX, up, halfY, depth, halfZ,
                1.0, 0, phase, seed);
        drawFace(out, matrix, center, side, halfX, up, halfY, depth, halfZ,
                -1.0, 0, phase, seed);
        drawFace(out, matrix, center, up, halfY, depth, halfZ, side, halfX,
                1.0, 1, phase, seed);
        drawFace(out, matrix, center, up, halfY, depth, halfZ, side, halfX,
                -1.0, 1, phase, seed);
        drawFace(out, matrix, center, depth, halfZ, side, halfX, up, halfY,
                1.0, 2, phase, seed);
        drawFace(out, matrix, center, depth, halfZ, side, halfX, up, halfY,
                -1.0, 2, phase, seed);
    }

    /**
     * A face is subdivided only to give the blood surface a faint living bulge.
     * Its perimeter remains exactly on the original cuboid edges.
     */
    private static void drawFace(VertexConsumer out, Matrix4f matrix, Vec3d center,
                                 Vec3d normal, double halfNormal,
                                 Vec3d axisU, double halfU, Vec3d axisV, double halfV,
                                 double normalSign, int face, double phase, int seed) {
        int segments = FACE_SUBDIVISIONS;
        for (int row = 0; row < segments; row++) {
            double v0 = -1.0 + 2.0 * row / segments;
            double v1 = -1.0 + 2.0 * (row + 1) / segments;
            for (int col = 0; col < segments; col++) {
                double u0 = -1.0 + 2.0 * col / segments;
                double u1 = -1.0 + 2.0 * (col + 1) / segments;
                Vec3d a = facePoint(center, normal, halfNormal, axisU, halfU, axisV, halfV,
                        normalSign, u0, v0, phase, face);
                Vec3d b = facePoint(center, normal, halfNormal, axisU, halfU, axisV, halfV,
                        normalSign, u1, v0, phase, face);
                Vec3d c = facePoint(center, normal, halfNormal, axisU, halfU, axisV, halfV,
                        normalSign, u1, v1, phase, face);
                Vec3d d = facePoint(center, normal, halfNormal, axisU, halfU, axisV, halfV,
                        normalSign, u0, v1, phase, face);

                int variation = Math.floorMod(seed * 17 + face * 13 + row * 7 + col * 5, 25);
                int faceTint = Math.max(192, Math.min(255,
                        (face == 0 ? 250 : face == 1 ? 214 : 232) + variation / 3));
                Vec3d faceNormal = normal.multiply(normalSign).normalize();
                texturedQuad(out, matrix, a, b, c, d,
                        (float) ((u0 + 1.0) * 0.5), (float) ((v0 + 1.0) * 0.5),
                        (float) ((u1 + 1.0) * 0.5), (float) ((v1 + 1.0) * 0.5),
                        faceNormal, faceTint);
            }
        }
    }

    private static Vec3d facePoint(Vec3d center,
                                   Vec3d normal, double halfNormal,
                                   Vec3d axisU, double halfU,
                                   Vec3d axisV, double halfV,
                                   double normalSign, double u, double v,
                                   double phase, int face) {
        double bulge = Math.sin((u + 1.0) * Math.PI * 0.5)
                * Math.sin((v + 1.0) * Math.PI * 0.5)
                * (0.5 + 0.5 * Math.sin(phase * 0.7 + face * 1.9))
                * Math.min(halfNormal, Math.min(halfU, halfV)) * 0.055;
        return center
                .add(normal.multiply(normalSign * (halfNormal + bulge)))
                .add(axisU.multiply(u * halfU))
                .add(axisV.multiply(v * halfV));
    }

    private static void texturedQuad(VertexConsumer out, Matrix4f matrix,
                                     Vec3d a, Vec3d b, Vec3d c, Vec3d d,
                                     float u0, float v0, float u1, float v1,
                                     Vec3d normal, int tint) {
        texturedVertex(out, matrix, a, u0, v0, normal, tint);
        texturedVertex(out, matrix, b, u1, v0, normal, tint);
        texturedVertex(out, matrix, c, u1, v1, normal, tint);
        texturedVertex(out, matrix, d, u0, v1, normal, tint);
    }

    private static void texturedVertex(VertexConsumer out, Matrix4f matrix, Vec3d point,
                                       float u, float v, Vec3d normal, int tint) {
        out.vertex(matrix, (float) point.x, (float) point.y, (float) point.z)
                .color(tint, tint, tint, 255)
                .texture(u, v)
                .overlay(OverlayTexture.DEFAULT_UV)
                .light(0x00F000F0)
                .normal((float) normal.x, (float) normal.y, (float) normal.z);
    }

    private static double smoothStep(double edge0, double edge1, double value) {
        double t = Math.max(0.0, Math.min(1.0, (value - edge0) / (edge1 - edge0)));
        return t * t * (3.0 - 2.0 * t);
    }
}
