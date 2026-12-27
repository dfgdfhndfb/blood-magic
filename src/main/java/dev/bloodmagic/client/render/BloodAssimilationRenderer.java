package dev.bloodmagic.client.render;

import dev.bloodmagic.client.BloodMagicClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.util.math.MatrixStack;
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

    private static final int MAX_FLESH_PIECES = 512;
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
        double delay = 0.035 + 0.19 * (0.5 + 0.5 * Math.sin(phase * 2.7));
        double pieceProgress = Math.max(0.0, Math.min(1.0,
                (normalized - delay) / (1.0 - delay)));

        if (pieceProgress <= 0.015) {
            cuboid.renderCuboid(poseEntry, sourceVertices, light, overlay, 0xFFFFFFFF);
            return;
        }

        // First detach the actual cuboid from its anatomical position, then draw
        // it along a shallow spiral into the player's chest. Only the final
        // approach compresses the fragment; its original proportions are kept.
        double detach = smoothStep(0.0, 0.28, pieceProgress);
        double fly = smoothStep(0.22, 0.98, pieceProgress);
        double orbit = time * 0.27 + phase;
        Vec3d radial = playerRight.multiply(Math.cos(orbit))
                .add(playerForward.multiply(Math.sin(orbit)));
        Vec3d tornCenter = sourceCenter
                .add(radial.multiply(0.035 + detach * 0.18))
                .add(0.0, Math.sin(time * 0.55 + phase) * 0.035 * detach, 0.0);
        Vec3d spiral = playerRight.multiply(Math.cos(orbit + fly * 4.0) * 0.075 * (1.0 - fly))
                .add(playerForward.multiply(Math.sin(orbit + fly * 4.0) * 0.075 * (1.0 - fly)));
        Vec3d destination = tornCenter.lerp(playerChest, fly).add(spiral);

        double shrink = 1.0 - fly * 0.90;
        double rotation = fly * (0.8 + (phase % 0.8));
        queuePiece(new PendingFleshPiece(
                destination.add(cameraPosition), side, up, depthAxis,
                halfX, halfY, halfZ, rotation, phase, seed, fly, shrink));
    }

    private static Vec3d transformPoint(Matrix4f matrix, double x, double y, double z) {
        Vector3f point = new Vector3f((float) x, (float) y, (float) z);
        matrix.transformPosition(point);
        return new Vec3d(point.x, point.y, point.z);
    }

    private static void queuePiece(PendingFleshPiece piece) {
        if (PENDING_PIECES.size() < MAX_FLESH_PIECES) PENDING_PIECES.add(piece);
    }

    private record PendingFleshPiece(Vec3d centerWorld, Vec3d side, Vec3d up, Vec3d depth,
                                     double halfX, double halfY, double halfZ,
                                     double rotation, double phase, int seed,
                                     double fly, double shrink) {}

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
        VertexConsumer out = consumers.getBuffer(RenderLayer.getDebugQuads());
        for (PendingFleshPiece piece : PENDING_PIECES) {
            double cos = Math.cos(piece.rotation());
            double sin = Math.sin(piece.rotation());
            Vec3d side = piece.side().multiply(cos).add(piece.depth().multiply(sin)).normalize();
            Vec3d depth = piece.depth().multiply(cos).subtract(piece.side().multiply(sin)).normalize();
            drawFleshCuboid(out, matrix, piece.centerWorld().subtract(camera),
                    side, piece.up(), depth,
                    piece.halfX() * piece.shrink(),
                    piece.halfY() * piece.shrink(),
                    piece.halfZ() * piece.shrink(),
                    piece.phase(), piece.seed());
        }
        PENDING_PIECES.clear();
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
                int red = (face == 1 ? 132 : 101) + variation;
                int green = 3 + variation / 9;
                int blue = 18 + variation / 4;
                quad(out, matrix, a, b, c, d, red, green, blue, 255);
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

    private static void quad(VertexConsumer out, Matrix4f matrix, Vec3d a, Vec3d b,
                             Vec3d c, Vec3d d, int red, int green, int blue, int alpha) {
        out.vertex(matrix, (float) a.x, (float) a.y, (float) a.z).color(red, green, blue, alpha);
        out.vertex(matrix, (float) b.x, (float) b.y, (float) b.z).color(red, green, blue, alpha);
        out.vertex(matrix, (float) c.x, (float) c.y, (float) c.z).color(red, green, blue, alpha);
        out.vertex(matrix, (float) d.x, (float) d.y, (float) d.z).color(red, green, blue, alpha);
        out.vertex(matrix, (float) d.x, (float) d.y, (float) d.z).color(red, green, blue, alpha);
        out.vertex(matrix, (float) c.x, (float) c.y, (float) c.z).color(red, green, blue, alpha);
        out.vertex(matrix, (float) b.x, (float) b.y, (float) b.z).color(red, green, blue, alpha);
        out.vertex(matrix, (float) a.x, (float) a.y, (float) a.z).color(red, green, blue, alpha);
    }

    private static double smoothStep(double edge0, double edge1, double value) {
        double t = Math.max(0.0, Math.min(1.0, (value - edge0) / (edge1 - edge0)));
        return t * t * (3.0 - 2.0 * t);
    }
}
