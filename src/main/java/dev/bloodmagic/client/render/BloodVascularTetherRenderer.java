package dev.bloodmagic.client.render;

import dev.bloodmagic.client.BloodMagicClient;
import dev.bloodmagic.item.BloodTargeting;
import dev.bloodmagic.item.BloodTentacleTiming;
import net.minecraft.entity.LivingEntity;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.RaycastContext;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.joml.Matrix4f;

/**
 * Volumetric blood-vessel tendrils for the Blood Double extraction.
 * Every strand is a real camera-facing world-space tube mesh, not a line
 * or a chain of particles. The hand-side knot is the visible source of
 * the vascular mass; the far end drills into the double's relic point.
 */
public final class BloodVascularTetherRenderer {
    private static final int TUBE_SIDES = 7;
    private static final Map<String, TipMotion> TIP_MOTION = new HashMap<>();
    private static final Map<Long, JointMotion> JOINT_MOTION = new HashMap<>();

    private static final class JointMotion {
        private final Vec3d[] positions;
        private final Vec3d[] velocities;
        private double lastTime;
        private JointMotion(int count, double time) {
            positions = new Vec3d[count];
            velocities = new Vec3d[count];
            java.util.Arrays.fill(velocities, Vec3d.ZERO);
            lastTime = time;
        }
    }

    /** Critically damped tip follower: the root stays pinned while the end carries weight and lag. */
    private static Vec3d smoothTip(UUID playerId, int hand, Vec3d desired, double time) {
        String key = playerId + ":" + hand;
        TipMotion state = TIP_MOTION.get(key);
        if (state == null) {
            TIP_MOTION.put(key, new TipMotion(desired, Vec3d.ZERO, time));
            return desired;
        }
        double dt = Math.max(0.0, Math.min(0.05, (time - state.lastTime) * 0.05));
        state.lastTime = time;
        if (dt > 0.0) {
            double omega = 15.0;
            Vec3d acceleration = desired.subtract(state.position).multiply(omega * omega)
                    .subtract(state.velocity.multiply(2.0 * omega));
            state.velocity = state.velocity.add(acceleration.multiply(dt));
            state.position = state.position.add(state.velocity.multiply(dt));
        }
        if (TIP_MOTION.size() > 128) TIP_MOTION.keySet().removeIf(k -> !k.startsWith(playerId.toString()));
        return state.position;
    }

    private static final class TipMotion {
        private Vec3d position;
        private Vec3d velocity;
        private double lastTime;
        private TipMotion(Vec3d position, Vec3d velocity, double lastTime) {
            this.position = position; this.velocity = velocity; this.lastTime = lastTime;
        }
    }
    private BloodVascularTetherRenderer() {}

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(BloodVascularTetherRenderer::render);
        WorldRenderEvents.AFTER_ENTITIES.register(BloodAssimilationRenderer::renderPending);
    }

    private static void render(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return;
        if (BloodMagicClient.isTentacleFormActive()) {
            renderAbilityTentacles(context, client);
            return;
        }
        if (!BloodMagicClient.isBloodGrasping()) return;

        float tickDelta = context.tickCounter().getTickDelta(true);
        Vec3d camera = context.camera().getPos();
        Vec3d eye = client.player.getCameraPosVec(tickDelta);
        Vec3d look = client.player.getRotationVec(tickDelta).normalize();
        LivingEntity target;
        java.util.UUID targetId = BloodMagicClient.getBloodGraspTargetId();
        if (targetId != null) {
            target = client.world.getEntitiesByClass(LivingEntity.class,
                    client.player.getBoundingBox().expand(12.0),
                    entity -> targetId.equals(entity.getUuid())).stream().findFirst().orElse(null);
        } else {
            target = BloodTargeting.findTarget(client.world, client.player, 8.0, 0.72);
        }
        if (target == null) return;

        Vec3d right = look.crossProduct(new Vec3d(0, 1, 0));
        if (right.lengthSquared() < 0.001) right = new Vec3d(1, 0, 0);
        right = right.normalize();
        Vec3d up = right.crossProduct(look).normalize();

        // The palm is engulfed by a living clot. In first person it sits over
        // the visible hand; in third person it is attached to the near forearm.
        boolean firstPerson = client.options.getPerspective().isFirstPerson();
        Vec3d source = firstPerson
                ? eye.add(look.multiply(0.53)).add(right.multiply(0.27)).add(0, -0.34, 0)
                : client.player.getPos().add(look.multiply(0.34)).add(right.multiply(0.30)).add(0, 1.05, 0);
        Vec3d targetPoint = target.getPos().add(0.0, target.getHeight() * 0.58, 0.0);
        Vec3d cameraRelativeSource = source.subtract(camera);
        Vec3d cameraRelativeTarget = targetPoint.subtract(camera);
        VertexConsumerProvider consumers = context.consumers();
        if (consumers == null) return;
        VertexConsumer quads = consumers.getBuffer(RenderLayer.getDebugQuads());
        Matrix4f matrix = context.matrixStack().peek().getPositionMatrix();
        double time = client.world.getTime() + tickDelta;
        float progress = BloodMagicClient.getBloodGraspProgress();
        Vec3d cameraRelativeBase = target.getPos().subtract(camera);
        drawEssenceTether(quads, matrix, cameraRelativeSource, cameraRelativeTarget,
                cameraRelativeBase, target.getWidth(), target.getHeight(),
                right, up, look, time, progress);
    }


    /**
     * Three thick fused flesh-tentacles bite into the victim from the player's
     * palm. They use the exact same braided meat mesh as the transformed arms.
     */
    private static void drawEssenceTether(VertexConsumer out, Matrix4f matrix,
                                          Vec3d start, Vec3d end, Vec3d targetBase,
                                          double targetWidth, double targetHeight,
                                          Vec3d viewSide, Vec3d viewUp, Vec3d look,
                                          double time, double progress) {
        Vec3d axis = end.subtract(start);
        if (axis.lengthSquared() < 0.025) axis = look.multiply(0.25);
        Vec3d forward = axis.normalize();
        Vec3d side = forward.crossProduct(new Vec3d(0, 1, 0));
        if (side.lengthSquared() < 0.001) side = viewSide;
        side = side.normalize();
        Vec3d up = forward.crossProduct(side).normalize();
        Vec3d bodyUp = new Vec3d(0, 1, 0);
        Vec3d bodySide = viewSide.subtract(bodyUp.multiply(viewSide.dotProduct(bodyUp)));
        if (bodySide.lengthSquared() < 0.001) bodySide = new Vec3d(1, 0, 0);
        bodySide = bodySide.normalize();
        Vec3d bodyDepth = bodySide.crossProduct(bodyUp).normalize();

        double pulse = 0.5 + 0.5 * Math.sin(time * 0.55 + progress * Math.PI * 8.0);
        double bodyRadius = Math.max(0.28, targetWidth * 0.56) + 0.06 * pulse;
        double bodyHeight = Math.max(0.75, targetHeight);
        double biteSpread = 1.0 + progress * 0.22;

        // Each cord is a broad central muscle bundle with five braided cords,
        // swelling into a knotted mouth where it bites into the target.
        for (int strand = 0; strand < 3; strand++) {
            double angle = strand * Math.PI * 2.0 / 3.0 + time * 0.035;
            double heightFactor = 0.28 + strand * 0.23;
            Vec3d bitePoint = targetBase
                    .add(bodySide.multiply(Math.cos(angle) * bodyRadius * 0.92))
                    .add(bodyDepth.multiply(Math.sin(angle) * bodyRadius * 0.92))
                    .add(bodyUp.multiply(bodyHeight * heightFactor));
            Vec3d spreadStart = start
                    .add(viewSide.multiply(Math.cos(angle) * 0.065))
                    .add(viewUp.multiply(Math.sin(angle) * 0.055));
            TentaclePath path = drawLivingTentacle(out, matrix, spreadStart, bitePoint,
                    viewSide, viewUp, time + strand * 1.4, angle + 0.8, 1.70);
            drawBlob(out, matrix, bitePoint, bodySide, bodyUp, bodyDepth,
                    0.11 + pulse * 0.025, time + strand * 2.0);
            drawTentacleCoil(out, matrix, path.centers(), path.radii(), path.side(), path.up(),
                    time + strand * 2.0, angle, 1.45, 0.010,
                    190, 8, 30, 248);
        }

        // A coarse, muscular cage locks around the whole body while infection spreads.
        for (int strand = 0; strand < 3; strand++) {
            Vec3d previous = null;
            double phase = strand * Math.PI * 2.0 / 3.0 + time * 0.04;
            for (int i = 0; i <= 42; i++) {
                double t = i / 42.0;
                double angle = phase + t * Math.PI * 3.15;
                double localRadius = bodyRadius * biteSpread
                        * (0.92 + 0.08 * Math.sin(t * Math.PI * 4.0 + time * 0.12));
                Vec3d point = targetBase
                        .add(bodySide.multiply(Math.cos(angle) * localRadius))
                        .add(bodyDepth.multiply(Math.sin(angle) * localRadius))
                        .add(bodyUp.multiply(bodyHeight * (0.08 + t * 0.84)));
                if (previous != null) {
                    drawTubeSegment(out, matrix, previous, point,
                            0.034 + pulse * 0.009,
                            strand == 1 ? 174 : 132, 6, 30, 250);
                }
                previous = point;
            }
        }

        Vec3d heart = targetBase.add(bodyUp.multiply(bodyHeight * 0.54));
        drawBlob(out, matrix, heart, bodySide, bodyUp, bodyDepth,
                0.12 + pulse * 0.035, time + 4.0);
        drawBlob(out, matrix, start, viewSide, viewUp, look,
                0.09 + progress * 0.06, time);
    }

    /**
     * Replaces the hidden vanilla mob with red flesh chunks. Head, chest,
     * shoulders and legs separate from the silhouette, deform into wet meat,
     * then stream one by one into the player's chest.
     */
    private static void drawAssimilatingBody(VertexConsumer out, Matrix4f matrix,
                                             Vec3d targetBase, Vec3d playerChest,
                                             double targetWidth, double targetHeight,
                                             Vec3d viewSide, Vec3d viewUp, Vec3d look,
                                             double time, double progress) {
        Vec3d bodyUp = new Vec3d(0, 1, 0);
        Vec3d bodySide = viewSide.subtract(bodyUp.multiply(viewSide.dotProduct(bodyUp)));
        if (bodySide.lengthSquared() < 0.001) bodySide = new Vec3d(1, 0, 0);
        bodySide = bodySide.normalize();
        Vec3d bodyDepth = bodySide.crossProduct(bodyUp).normalize();

        double width = Math.max(0.30, targetWidth);
        double height = Math.max(0.70, targetHeight);
        double separate = smoothStep(0.48, 0.70, progress);
        double fly = smoothStep(0.62, 0.99, progress);
        double pulse = 0.5 + 0.5 * Math.sin(time * 0.48);
        double[] heights = {0.88, 0.66, 0.44, 0.62, 0.62, 0.18, 0.18};
        double[] sides = {0.00, 0.00, 0.00, -0.50, 0.50, -0.22, 0.22};
        double[] depths = {0.00, 0.00, 0.00, 0.02, -0.02, 0.00, 0.00};
        double[] rx = {
                width * 0.24, width * 0.37, width * 0.34,
                width * 0.15, width * 0.15, width * 0.18, width * 0.18
        };
        double[] ry = {
                height * 0.105, height * 0.17, height * 0.13,
                height * 0.22, height * 0.22, height * 0.17, height * 0.17
        };
        double[] rz = {
                width * 0.22, width * 0.30, width * 0.29,
                width * 0.14, width * 0.14, width * 0.17, width * 0.17
        };

        for (int part = 0; part < heights.length; part++) {
            double angle = part * 2.399963 + time * 0.13;
            Vec3d original = targetBase
                    .add(bodySide.multiply(sides[part] * width))
                    .add(bodyDepth.multiply(depths[part] * width))
                    .add(bodyUp.multiply(heights[part] * height));
            Vec3d torn = original
                    .add(bodySide.multiply(Math.cos(angle) * (0.12 + separate * 0.30)))
                    .add(bodyDepth.multiply(Math.sin(angle) * (0.12 + separate * 0.22)))
                    .add(bodyUp.multiply(Math.sin(angle * 1.7) * separate * 0.14));
            Vec3d spiral = bodySide.multiply(Math.cos(angle + fly * 8.0) * (0.30 * (1.0 - fly)))
                    .add(bodyDepth.multiply(Math.sin(angle + fly * 8.0) * (0.24 * (1.0 - fly))))
                    .add(bodyUp.multiply(Math.sin(time * 0.18 + part) * 0.08 * (1.0 - fly)));
            Vec3d center = torn.lerp(playerChest, fly).add(spiral);

            double shrink = 1.0 - fly * 0.78;
            double wobble = 1.0 + 0.09 * Math.sin(time * 0.40 + part * 1.4) + pulse * 0.035;
            double partRx = Math.max(0.018, rx[part] * shrink * wobble);
            double partRy = Math.max(0.018, ry[part] * shrink * wobble);
            double partRz = Math.max(0.018, rz[part] * shrink * wobble);
            drawMeatChunk(out, matrix, center, bodySide, bodyUp, bodyDepth,
                    partRx, partRy, partRz, time + part * 1.31, part);

            // The liquefied edge stretches into its own thick vascular strand.
            if (fly > 0.08 && part != 1 && part != 2) {
                Vec3d strandEnd = playerChest.add(bodySide.multiply(
                        Math.cos(angle + fly * 8.0) * 0.12 * (1.0 - fly)));
                drawLivingTentacle(out, matrix, center, strandEnd, bodySide, bodyUp,
                        time + part * 0.73, angle);
            }
        }

        // Fine red droplets trail behind the larger pieces, like wet connective tissue.
        if (progress > 0.56) {
            for (int strand = 0; strand < 4; strand++) {
                double angle = time * 0.20 + strand * Math.PI * 0.5;
                Vec3d from = targetBase.add(bodyUp.multiply(height * (0.25 + strand * 0.15)));
                Vec3d to = from.lerp(playerChest, fly);
                Vec3d offset = bodySide.multiply(Math.cos(angle) * 0.09 * (1.0 - fly))
                        .add(bodyDepth.multiply(Math.sin(angle) * 0.09 * (1.0 - fly)));
                drawVessel(out, matrix, from.add(offset), to.add(offset), bodySide, bodyUp,
                        0.010, time, angle, 182, 8, 29, 240, 8);
            }
        }
    }

    /** Irregular wet muscle fragments with fused lobes and raised scarlet vessels. */
    private static void drawMeatChunk(VertexConsumer out, Matrix4f matrix, Vec3d center,
                                      Vec3d side, Vec3d up, Vec3d depth,
                                      double rx, double ry, double rz, double time, int seed) {
        drawEllipsoid(out, matrix, center, side, up, depth, rx, ry, rz,
                112 + seed * 4, 4, 22 + seed * 2, 255, time);
        for (int lobe = 0; lobe < 3; lobe++) {
            double angle = lobe * Math.PI * 2.0 / 3.0 + seed * 0.74 + time * 0.03;
            Vec3d offset = side.multiply(Math.cos(angle) * rx * 0.52)
                    .add(depth.multiply(Math.sin(angle) * rz * 0.52))
                    .add(up.multiply(Math.sin(angle * 1.7) * ry * 0.18));
            drawEllipsoid(out, matrix, center.add(offset), side, up, depth,
                    rx * 0.48, ry * 0.46, rz * 0.48,
                    145 + seed * 3, 7, 27 + seed * 2, 252, time + lobe);
        }
        for (int vein = 0; vein < 3; vein++) {
            double angle = vein * Math.PI * 2.0 / 3.0 + seed * 0.8 + time * 0.045;
            Vec3d veinStart = center
                    .add(side.multiply(Math.cos(angle) * rx * 0.35))
                    .add(depth.multiply(Math.sin(angle) * rz * 0.35))
                    .add(up.multiply(-ry * 0.24));
            Vec3d veinEnd = center
                    .add(side.multiply(Math.cos(angle + 0.8) * rx * 0.72))
                    .add(depth.multiply(Math.sin(angle + 0.8) * rz * 0.72))
                    .add(up.multiply(ry * 0.32));
            drawVessel(out, matrix, veinStart, veinEnd, side, up,
                    Math.max(0.004, Math.min(rx, rz) * 0.06), time, angle,
                    195, 13, 36, 248, 6);
        }
    }

    /** Both transformed arms are rebuilt against the live camera every frame. */
    private static void renderAbilityTentacles(WorldRenderContext context, MinecraftClient client) {
        float tickDelta = context.tickCounter().getTickDelta(true);
        Vec3d camera = context.camera().getPos();
        Vec3d eye = client.player.getCameraPosVec(tickDelta);
        Vec3d look = client.player.getRotationVec(tickDelta).normalize();
        Vec3d worldUp = new Vec3d(0, 1, 0);
        Vec3d right = look.crossProduct(worldUp);
        if (right.lengthSquared() < 0.001) right = new Vec3d(1, 0, 0);
        right = right.normalize();
        Vec3d viewUp = right.crossProduct(look).normalize();

        VertexConsumerProvider consumers = context.consumers();
        if (consumers == null) return;
        Matrix4f matrix = context.matrixStack().peek().getPositionMatrix();
        double time = client.world.getTime() + tickDelta;
        double attackProgress = BloodMagicClient.getTentacleLashProgress();
        Vec3d cameraLag = BloodTendrilModelRenderer.cameraLag(look, time);
        boolean attacking = BloodMagicClient.isTentacleLashing();
        double lash = attacking ? Math.sin(Math.PI * Math.max(0.0, Math.min(1.0, attackProgress))) : 0.0;
        boolean firstPerson = client.options.getPerspective().isFirstPerson();

        double bodyYaw = Math.toRadians(client.player.getYaw());
        Vec3d bodyForward = new Vec3d(-Math.sin(bodyYaw), 0, Math.cos(bodyYaw)).normalize();
        Vec3d bodyRight = bodyForward.crossProduct(worldUp).normalize();

        for (int hand = 0; hand < 2; hand++) {
            double handSide = hand == 0 ? -1.0 : 1.0;
            Vec3d anchor;
            Vec3d tip;
            Vec3d localSide;
            Vec3d localUp;
            if (firstPerson) {
                // The roots are placed just beyond each first-person wrist and follow view yaw/pitch.
                anchor = eye.add(look.multiply(0.34)).add(right.multiply(handSide * 0.34))
                        .add(viewUp.multiply(-0.56));
                localSide = right;
                localUp = viewUp;
                double wave = Math.sin(time * 0.135 + hand * Math.PI) * 0.24;
                double lashCurl = Math.sin(time * 0.28 + hand * 2.0) * 0.12;
                tip = anchor.add(look.multiply(2.35 + lash * 0.75))
                        .add(right.multiply(handSide * (0.35 + wave * 0.82)))
                        .add(viewUp.multiply(-0.08 + Math.cos(time * 0.11 + hand) * 0.15
                                + lash * 0.32 + lashCurl));
            } else {
                // In third person the roots remain attached to the player's shoulder/forearm line.
                anchor = client.player.getPos().add(bodyForward.multiply(0.10))
                        .add(bodyRight.multiply(handSide * 0.31)).add(0, 1.22, 0);
                localSide = bodyRight;
                localUp = worldUp;
                double wave = Math.sin(time * 0.135 + hand * Math.PI) * 0.26;
                double lashCurl = Math.sin(time * 0.28 + hand * 2.0) * 0.13;
                tip = anchor.add(look.multiply(2.55 + lash * 0.82))
                        .add(bodyRight.multiply(handSide * (0.45 + wave * 0.82)))
                        .add(0, -0.10 + Math.cos(time * 0.11 + hand) * 0.19
                                + lash * 0.34 + lashCurl, 0);
            }

            if (attacking) {
                double duration = BloodTentacleTiming.DURATION;
                double firstSweep = attackPulse(attackProgress, 0.0, (BloodTentacleTiming.LEFT_SWEEP + 3) / duration);
                double secondSweep = attackPulse(attackProgress, (BloodTentacleTiming.LEFT_SWEEP + 3) / duration,
                        (BloodTentacleTiming.RIGHT_SWEEP + 3) / duration);
                double activeSweep = hand == 0 ? firstSweep : secondSweep;
                double wrap = smoothStep((BloodTentacleTiming.RIGHT_SWEEP + 3) / duration,
                        BloodTentacleTiming.PULL_END / duration, attackProgress);
                double slam = smoothStep(BloodTentacleTiming.PULL_END / duration,
                        BloodTentacleTiming.SLAM / duration, attackProgress);
                double cross = (hand == 0 ? 1.0 : -1.0) * activeSweep * 0.95;
                tip = tip.add(localSide.multiply(cross - handSide * wrap * 0.62));
                tip = tip.add(localUp.multiply(activeSweep * 0.28 - wrap * 0.42 - slam * 0.82));
            }

            // A short collision probe prevents the tip from being driven through solid blocks.
            var obstruction = client.world.raycast(new RaycastContext(anchor, tip,
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, client.player));
            if (obstruction.getType() != net.minecraft.util.hit.HitResult.Type.MISS) {
                Vec3d normal = Vec3d.of(obstruction.getSide().getVector());
                tip = obstruction.getPos().add(normal.multiply(0.16))
                        .add(localSide.multiply(handSide * 0.20));
            }
            tip = smoothTip(client.player.getUuid(), hand, tip, time);
            Vec3d relativeAnchor = anchor.subtract(camera);
            Vec3d relativeTip = tip.subtract(camera);
            double phase = hand == 0 ? 0.85 : 3.15;
            int light = net.minecraft.client.render.WorldRenderer.getLightmapCoordinates(
                    client.world, client.player.getBlockPos());
            if (BloodTendrilModelRenderer.render(matrix, consumers, relativeAnchor, relativeTip,
                    localUp, cameraLag, time + hand * 4.0, phase, light)) {
                continue;
            }
            // Keep the previous volumetric renderer as a fallback if the mesh cannot be loaded.
            VertexConsumer quads = consumers.getBuffer(RenderLayer.getDebugQuads());
            TentaclePath path = drawLivingTentacle(quads, matrix, relativeAnchor, relativeTip,
                    localSide, localUp, time + hand * 4.0, phase);
            // A swollen fleshy shoulder/wrist mass hides the seam where the tendril
            // grows out of the player's arm. The tip ends in a smaller meat knot.
            drawBlob(quads, matrix, relativeAnchor, localSide, localUp, look,
                    0.19 + lash * 0.025, time + hand);
            drawBlob(quads, matrix, relativeTip, localSide, localUp, look,
                    0.085 + lash * 0.018, time + hand + 1.0);

            // Thick artery, two thinner veins and branching capillaries wrap each arm.
            for (int strand = 0; strand < 3; strand++) {
                drawTentacleCoil(quads, matrix, path.centers(), path.radii(), path.side(), path.up(),
                        time + hand * 3.0, phase + strand * 2.094,
                        1.65 + strand * 0.32, strand == 0 ? 0.012 : 0.007,
                        strand == 0 ? 205 : 118, strand == 0 ? 9 : 5,
                        strand == 0 ? 29 : 18, 245);
            }
            for (int branch = 0; branch < 5; branch++) {
                double t = 0.18 + branch * 0.145;
                double scaled = t * (path.centers().length - 1);
                int index = Math.min(path.centers().length - 2, (int)scaled);
                double local = scaled - index;
                Vec3d center = path.centers()[index].lerp(path.centers()[index + 1], local);
                double radius = path.radii()[index] * (1.0 - local) + path.radii()[index + 1] * local;
                double angle = branch * 2.399963 + phase;
                Vec3d radial = path.side().multiply(Math.cos(angle)).add(path.up().multiply(Math.sin(angle)));
                Vec3d root = center.add(radial.multiply(radius * 0.84));
                Vec3d fork = root.add(radial.multiply(0.048 + (branch % 2) * 0.018))
                        .add(path.up().multiply(0.018 * Math.sin(angle)));
                drawVessel(quads, matrix, root, fork, path.side(), path.up(),
                        0.0065, time, angle, 185, 12, 34, 238, 7);
            }
        }

        int trackedTargetId = BloodMagicClient.getGrappleTargetEntityId();
        if ((attacking && attackProgress > BloodTentacleTiming.LATCH / (double)BloodTentacleTiming.DURATION)
                || trackedTargetId >= 0) {
            LivingEntity grappleTarget = null;
            if (trackedTargetId >= 0 && client.world.getEntityById(trackedTargetId) instanceof LivingEntity tracked) {
                grappleTarget = tracked;
            }
            if (grappleTarget == null && attacking) {
                grappleTarget = BloodTargeting.findTarget(client.world, client.player, 6.2, 0.58);
            }
            if (grappleTarget != null) {
                // Rendering the textured tendrils switches layers and can flush
                // the previous buffer. Request a fresh consumer after that switch.
                VertexConsumer quads = consumers.getBuffer(RenderLayer.getDebugQuads());
                drawGrappleWrap(quads, matrix, grappleTarget,
                        grappleTarget.getPos().subtract(camera),
                        grappleTarget.getWidth(), grappleTarget.getHeight(), time,
                        trackedTargetId >= 0 ? 1.0 : attackProgress);
            }
        }
    }

    private static double attackPulse(double progress, double start, double end) {
        if (progress <= start || progress >= end) return 0.0;
        double t = (progress - start) / (end - start);
        return Math.sin(Math.PI * t);
    }

    private static double smoothStep(double start, double end, double value) {
        double t = Math.max(0.0, Math.min(1.0, (value - start) / (end - start)));
        return t * t * (3.0 - 2.0 * t);
    }

    /** Anatomical tendon harness: several independent loops conform to the victim's body
     * and tighten progressively, with diagonal cross-links that keep the cage from reading
     * as a loose helix floating around the hitbox. */
    private static void drawGrappleWrap(VertexConsumer out, Matrix4f matrix, LivingEntity target,
                                        Vec3d base, double width, double height,
                                        double time, double progress) {
        Vec3d up = new Vec3d(0.0, 1.0, 0.0);
        double bodyYaw = Math.toRadians(target.getYaw());
        Vec3d side = new Vec3d(Math.cos(bodyYaw), 0.0, Math.sin(bodyYaw)).normalize();
        Vec3d depth = side.crossProduct(up).normalize();
        double halfWidth = Math.max(0.22, width * 0.43);
        double halfDepth = Math.max(0.20, width * 0.34);
        double bodyHeight = Math.max(0.72, height);

        // The visible harness reacts to the victim's own motion. A struggling
        // target makes the bands bite in harder, while the pulse travels between
        // the bands like a contraction wave through loaded muscle.
        Vec3d motion = target.getVelocity();
        boolean serverTracked = BloodMagicClient.getGrappleTargetEntityId() == target.getId();
        double struggle = serverTracked
                ? BloodMagicClient.getGrappleTension()
                : Math.min(1.0, motion.length() * 3.8 + (target.hurtTime > 0 ? 0.16 : 0.0));
        double cinch = 1.0 - smoothStep(0.70, 1.0, progress) * 0.24
                - struggle * 0.055;
        double pulse = 0.5 + 0.5 * Math.sin(time * (0.62 + struggle * 0.8));
        double squeeze = 0.025 + struggle * 0.075 + pulse * 0.018;
        double torsion = struggle * (0.018 + 0.018 * Math.sin(time * 2.1));
        int rings = 4;
        int samples = 56;

        // Four separate tendon bands sit at anatomical levels: hips, abdomen,
        // lower chest and shoulders. Each ring hugs an elliptical body profile.
        for (int band = 0; band < rings; band++) {
            double level = 0.13 + band * 0.235;
            double wavePhase = time * 0.72 - band * 1.25;
            double localTighten = cinch * (1.0 - 0.045 * Math.sin(time * 0.35 + band));
            Vec3d previous = null;
            for (int i = 0; i <= samples; i++) {
                double angle = i * Math.PI * 2.0 / samples + band * 0.42 + time * 0.025
                        + torsion * Math.sin(level * Math.PI * 2.0 + time * 1.35);
                double pressureZone = Math.pow(Math.max(0.0,
                        Math.cos(angle * 2.0 + time * 0.12 + band * 0.7)), 8.0);
                double contraction = squeeze * (0.45 + 0.55 * Math.sin(wavePhase + angle * 1.4));
                double organic = 1.0 + 0.055 * Math.sin(angle * 3.0 + time * 0.16 + band)
                        - contraction - pressureZone * squeeze * 0.65;
                double verticalRipple = Math.sin(angle * 2.0 + band) * 0.025
                        + Math.sin(angle * 3.0 - time * 0.24) * struggle * 0.018;
                Vec3d point = base
                        .add(side.multiply(Math.cos(angle) * halfWidth * localTighten * organic))
                        .add(depth.multiply(Math.sin(angle) * halfDepth * localTighten * organic))
                        .add(up.multiply(bodyHeight * level + verticalRipple));
                if (previous != null) {
                    drawTubeSegment(out, matrix, previous, point,
                            0.030 + pulse * 0.009 + struggle * 0.008,
                            132 + band * 13 + (int)(struggle * 22.0),
                            5, 24 + band * 4, 252);
                }
                // Small raised muscle knots sit directly beneath each loaded band,
                // selling the sensation that the tendon is compressing soft tissue.
                if (i % 8 == 0 && pressureZone > 0.72) {
                    Vec3d knot = point.add(up.multiply(0.012));
                    drawEllipsoid(out, matrix, knot, side, up, depth,
                            0.043 + struggle * 0.018, 0.030 + pulse * 0.012,
                            0.038 + struggle * 0.012, 154, 7, 27, 245, time + angle);
                }
                previous = point;
            }
        }

        // Soft tissue is displaced around each loaded band. These overlapping
        // muscle lobes and narrow pressure grooves make the harness look as if
        // it is biting into the body rather than hovering around the hitbox.
        drawBodyCompression(out, matrix, base, side, up, depth, halfWidth, halfDepth,
                bodyHeight, squeeze, struggle, pulse, time);

        // Two diagonal cross tendons transfer tension between the bands and
        // visibly converge over the sternum instead of floating independently.
        for (int cable = 0; cable < 2; cable++) {
            Vec3d previous = null;
            for (int i = 0; i <= 56; i++) {
                double t = i / 56.0;
                double angle = t * Math.PI * 2.0 + cable * Math.PI;
                double level = 0.12 + t * 0.76;
                double tightening = cinch * (0.96 - 0.12 * Math.sin(Math.PI * t))
                        - squeeze * 0.45 * Math.sin(time * 0.8 - t * 5.0);
                double crossTorsion = struggle * 0.035 * Math.sin(time * 1.7 + t * 8.0);
                Vec3d point = base
                        .add(side.multiply(Math.cos(angle + crossTorsion) * halfWidth * tightening))
                        .add(depth.multiply(Math.sin(angle + crossTorsion) * halfDepth * tightening))
                        .add(up.multiply(bodyHeight * level
                                + struggle * 0.018 * Math.sin(t * Math.PI * 4.0 + time)));
                if (previous != null) {
                    drawTubeSegment(out, matrix, previous, point,
                            0.023 + pulse * 0.007 + struggle * 0.006,
                            172 + (int)(struggle * 25.0), 7, 31, 250);
                }
                previous = point;
            }
        }

        // The central knot pulses at the point where the harness takes the load.
        Vec3d sternum = base.add(up.multiply(bodyHeight * 0.53))
                .add(depth.multiply(-halfDepth * 0.78));
        drawBlob(out, matrix, sternum, side, up, depth,
                0.105 + pulse * 0.025 + struggle * 0.022, time + 2.0);

        // Short radial feeder tendons visibly pull the victim's silhouette inward
        // at four contact points instead of leaving the central knot floating.
        for (int tether = 0; tether < 4; tether++) {
            double angle = tether * Math.PI * 0.5 + time * 0.035;
            Vec3d radial = side.multiply(Math.cos(angle)).add(depth.multiply(Math.sin(angle)));
            Vec3d start = base.add(radial.multiply(Math.max(0.10, halfWidth * 0.58)))
                    .add(up.multiply(bodyHeight * (0.28 + (tether % 2) * 0.34)));
            Vec3d end = start.subtract(radial.multiply(0.055 + squeeze * 0.45));
            drawTubeSegment(out, matrix, start, end,
                    0.018 + struggle * 0.006, 190, 10, 30, 245);
        }
    }


    private static void drawBodyCompression(VertexConsumer out, Matrix4f matrix, Vec3d base,
                                             Vec3d side, Vec3d up, Vec3d depth,
                                             double halfWidth, double halfDepth, double bodyHeight,
                                             double squeeze, double struggle, double pulse, double time) {
        // Four pressure belts push soft tissue into asymmetric folds. The offset
        // travels around the torso as the victim twists against the restraints.
        for (int belt = 0; belt < 4; belt++) {
            double level = 0.15 + belt * 0.225;
            for (int quadrant = 0; quadrant < 4; quadrant++) {
                double angle = quadrant * Math.PI * 0.5 + belt * 0.31
                        + struggle * 0.11 * Math.sin(time * 1.9 + belt);
                Vec3d radial = side.multiply(Math.cos(angle)).add(depth.multiply(Math.sin(angle))).normalize();
                Vec3d tangent = up.crossProduct(radial).normalize();
                double width = halfWidth * Math.abs(Math.cos(angle))
                        + halfDepth * Math.abs(Math.sin(angle));
                double bite = squeeze * (0.65 + 0.35 * Math.sin(time * 1.7 + belt + quadrant));
                Vec3d contact = base.add(up.multiply(bodyHeight * level))
                        .add(radial.multiply(width * (0.91 - bite * 0.62)));
                Vec3d displaced = contact.add(radial.multiply(0.025 + struggle * 0.035))
                        .add(tangent.multiply(struggle * 0.025 * Math.sin(time * 2.0 + quadrant)));
                drawEllipsoid(out, matrix, displaced, tangent, up, radial,
                        0.105 + struggle * 0.045, 0.075 + pulse * 0.018,
                        0.050 + struggle * 0.025,
                        126 + (int)(struggle * 24.0), 5, 23, 226, time + belt * 2.0 + quadrant);
                // A darker, thin crease immediately under the band sells local
                // compression without replacing or hiding the creature model.
                Vec3d creaseA = contact.subtract(tangent.multiply(0.065))
                        .subtract(radial.multiply(0.006));
                Vec3d creaseB = contact.add(tangent.multiply(0.065))
                        .subtract(radial.multiply(0.006));
                drawTubeSegment(out, matrix, creaseA, creaseB,
                        0.008 + struggle * 0.004, 69, 3, 16, 210);
            }
        }

        // A pair of offset abdominal masses twists in opposite directions under
        // load, creating a visible wringing motion through the center of the body.
        for (int sideSign : new int[]{-1, 1}) {
            double phase = time * 1.65 + sideSign * Math.PI;
            Vec3d center = base.add(side.multiply(sideSign * (0.075 + struggle * 0.035)))
                    .add(up.multiply(bodyHeight * 0.39 + struggle * 0.025 * Math.sin(phase)))
                    .add(depth.multiply(-halfDepth * 0.72));
            drawEllipsoid(out, matrix, center, side, up, depth,
                    0.105 + struggle * 0.035, 0.16 + pulse * 0.025,
                    0.045 + struggle * 0.018,
                    142, 7, 27, 218, phase);
        }
    }

    /**
     * Chunky segmented appendage inspired by the reference: a tapered,
     * bending creature-limb with overlapping armor scales and small barbs.
     * Its red/graphite/silver palette continuously shifts along the surface.
     */
    private static TentaclePath drawLivingTentacle(VertexConsumer out, Matrix4f matrix,
                                           Vec3d start, Vec3d end, Vec3d side, Vec3d up,
                                           double time) {
        return drawLivingTentacle(out, matrix, start, end, side, up, time, 0.0);
    }

    /**
     * A heavy, wet, fused bundle of living meat. The central flesh tube carries
     * five thick muscle cords which braid around it, overlap, and merge back
     * into the same limb at the shoulder and tip.
     */
    private static TentaclePath drawLivingTentacle(VertexConsumer out, Matrix4f matrix,
                                           Vec3d start, Vec3d end, Vec3d side, Vec3d up,
                                           double time, double phase) {
        return drawLivingTentacle(out, matrix, start, end, side, up, time, phase, 1.0);
    }

    private static TentaclePath drawLivingTentacle(VertexConsumer out, Matrix4f matrix,
                                           Vec3d start, Vec3d end, Vec3d side, Vec3d up,
                                           double time, double phase, double thicknessScale) {
        Vec3d axis = end.subtract(start);
        if (axis.lengthSquared() < 0.0001) {
            Vec3d fallback = up.lengthSquared() > 0.0001 ? up.normalize() : new Vec3d(0, 1, 0);
            axis = fallback.multiply(0.08);
        }
        Vec3d forward = axis.normalize();
        Vec3d lateral = forward.crossProduct(up);
        if (lateral.lengthSquared() < 0.001) lateral = side;
        lateral = lateral.normalize();
        Vec3d vertical = forward.crossProduct(lateral).normalize();

        final int steps = 38;
        final int sides = 14;
        Vec3d[][] rings = new Vec3d[steps + 1][sides];
        Vec3d[] centers = new Vec3d[steps + 1];
        double[] radii = new double[steps + 1];

        Vec3d[] articulated = buildArticulatedCenters(start, end, lateral, vertical, steps, time, phase);
        // Resolve every link against block collision, not just the terminal point.
        // The joints slide along the hit face and the chain is re-constrained afterwards.
        var client = net.minecraft.client.MinecraftClient.getInstance();
        if (client.world != null && client.player != null) {
            for (int pass = 0; pass < 2; pass++) {
                for (int i = 0; i < steps; i++) {
                    Vec3d a = articulated[i];
                    Vec3d b = articulated[i + 1];
                    var hit = client.world.raycast(new RaycastContext(a, b,
                            RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE,
                            client.player));
                    if (hit.getType() != net.minecraft.util.hit.HitResult.Type.MISS) {
                        Vec3d normal = Vec3d.of(hit.getSide().getVector());
                        Vec3d slide = b.subtract(a);
                        slide = slide.subtract(normal.multiply(slide.dotProduct(normal)));
                        Vec3d pushed = hit.getPos().add(normal.multiply(0.085)).add(slide.multiply(0.15));
                        if (i + 1 < steps) articulated[i + 1] = pushed;
                        else articulated[i] = hit.getPos().add(normal.multiply(0.085));
                    }
                }
                // Keep adjacent joints linked while retaining the pinned shoulder and tip.
                for (int i = 1; i < steps; i++) {
                    Vec3d before = articulated[i].subtract(articulated[i - 1]);
                    Vec3d after = articulated[i + 1].subtract(articulated[i]);
                    if (before.lengthSquared() > 1.0e-7 && after.lengthSquared() > 1.0e-7) {
                        Vec3d midpoint = articulated[i - 1].add(articulated[i + 1]).multiply(0.5);
                        articulated[i] = articulated[i].lerp(midpoint, 0.12);
                    }
                }
            }
            articulated[0] = start;
            articulated[steps] = end;
        }
        for (int i = 0; i <= steps; i++) {
            double t = (double)i / steps;
            Vec3d center = articulated[i];
            centers[i] = center;

            double shoulderBulge = 0.075 * Math.exp(-Math.pow((t - 0.13) / 0.18, 2.0));
            double pulse = 1.0 + 0.085 * Math.sin(time * 0.30 - t * 13.0 + phase);
            double radius = (0.145 * Math.pow(1.0 - t, 0.66) + 0.070 + shoulderBulge)
                    * pulse * thicknessScale;
            radii[i] = radius;

            // Each articulated joint contributes a slight muscle bulge, while
            // the existing outer silhouette and overall limb thickness stay intact.
            double jointBulge = 1.0 + 0.035 * Math.pow(Math.max(0.0, Math.sin(t * Math.PI * 18.0)), 6.0);
            for (int j = 0; j < sides; j++) {
                double angle = j * Math.PI * 2.0 / sides;
                double muscleRipple = jointBulge
                        + 0.075 * Math.sin(angle * 3.0 + t * 15.0 + time * 0.11 + phase)
                        + 0.035 * Math.cos(angle * 5.0 - t * 22.0);
                rings[i][j] = center.add(lateral.multiply(Math.cos(angle) * radius * muscleRipple))
                        .add(vertical.multiply(Math.sin(angle) * radius * muscleRipple));
            }
        }

        // Deep burgundy core with living marbling and wet crimson highlights.
        for (int i = 0; i < steps; i++) {
            double t = (double)i / steps;
            for (int j = 0; j < sides; j++) {
                int next = (j + 1) % sides;
                double marble = 0.5 + 0.5 * Math.sin(j * 2.15 + t * 24.0 - time * 0.12 + phase);
                double wet = Math.max(0.0, Math.sin(j * 1.55 - t * 17.0 + time * 0.10 + phase));
                int red = 72 + (int)(marble * 54.0) + (int)(wet * 34.0);
                int green = 3 + (int)(marble * 7.0) + (int)(wet * 7.0);
                int blue = 13 + (int)(marble * 17.0) + (int)(wet * 14.0);
                quad(out, matrix, rings[i][j], rings[i][next], rings[i + 1][next], rings[i + 1][j],
                        Math.min(190, red), green, blue, 255);
            }
        }

        // Five thick muscle cords wind around the trunk. Because they overlap the
        // core and converge at both ends, the silhouette reads as fused minced flesh,
        // not separate cables strapped to an arm.
        for (int fiber = 0; fiber < 5; fiber++) {
            drawMeatFiber(out, matrix, centers, radii, lateral, vertical,
                    time + fiber * 1.7, phase + fiber * (Math.PI * 2.0 / 5.0), thicknessScale);
        }

        // Irregular fatty knots break the clean tube silhouette and make the mass lumpy.
        for (int knot = 0; knot < 4; knot++) {
            double t = 0.12 + knot * 0.22;
            int index = Math.min(steps - 1, (int)(t * steps));
            Vec3d center = centers[index];
            double radius = radii[index] * (0.35 + 0.06 * Math.sin(time * 0.25 + knot));
            double angle = phase + knot * 2.37;
            Vec3d radial = lateral.multiply(Math.cos(angle)).add(vertical.multiply(Math.sin(angle)));
            drawEllipsoid(out, matrix, center.add(radial.multiply(radii[index] * 0.62)),
                    lateral, vertical, forward,
                    radius * 0.86, radius * 0.72, radius * 0.78,
                    128 + knot * 7, 7, 26 + knot * 3, 252, time + knot);
        }
        return new TentaclePath(centers, radii, lateral, vertical);
    }

    /**
     * A short articulated chain with a pinned shoulder and tip. The joints are
     * solved as linked segments, then corrected in alternating directions so
     * bends travel down the limb with a soft, delayed follow-through instead
     * of deforming one continuous sine-wave tube.
     */
    private static Vec3d[] buildArticulatedCenters(Vec3d start, Vec3d end,
                                                   Vec3d side, Vec3d up,
                                                   int segments, double time, double phase) {
        Vec3d axis = end.subtract(start);
        double distance = Math.max(0.001, axis.length());
        Vec3d forward = axis.normalize();
        Vec3d[] joints = new Vec3d[segments + 1];
        joints[0] = start;
        joints[segments] = end;

        // A traveling contraction wave moves from the shoulder toward the tip.
        // Its amplitude fades at both anchors so the attachment never swims.
        double linkLength = distance / segments * 1.105;
        for (int i = 1; i < segments; i++) {
            double t = (double)i / segments;
            double envelope = Math.pow(Math.sin(Math.PI * t), 0.82);
            double wave = time * 0.105 - t * 10.5 + phase;
            double secondary = time * 0.061 - t * 6.2 + phase * 1.7;
            double contraction = Math.pow(Math.max(0.0, Math.sin(wave)), 3.0);
            Vec3d bend = side.multiply((Math.sin(wave) * 0.205
                            + Math.sin(secondary + 0.8) * 0.075
                            + contraction * 0.075) * envelope)
                    .add(up.multiply((Math.cos(wave * 0.78) * 0.135
                            + Math.sin(secondary * 0.72 + phase) * 0.065
                            - contraction * 0.035) * envelope));
            Vec3d direction = forward.add(bend).normalize();
            joints[i] = start.lerp(end, t).add(bend.multiply(distance * 0.72));
        }

        // Per-joint damped spring: inertia propagates through the chain instead
        // of making every point follow the same sine wave in the same frame.
        long key = Math.round(phase * 100000.0);
        JointMotion motion = JOINT_MOTION.get(key);
        if (motion == null || motion.positions.length != joints.length) {
            motion = new JointMotion(joints.length, time);
            System.arraycopy(joints, 0, motion.positions, 0, joints.length);
            JOINT_MOTION.put(key, motion);
        } else {
            double dt = Math.max(0.0, Math.min(0.05, (time - motion.lastTime) * 0.05));
            motion.lastTime = time;
            if (dt > 0.0) {
                double stiffness = 92.0;
                double damping = 17.5;
                for (int i = 1; i < segments; i++) {
                    Vec3d error = joints[i].subtract(motion.positions[i]);
                    Vec3d acceleration = error.multiply(stiffness)
                            .subtract(motion.velocities[i].multiply(damping));
                    motion.velocities[i] = motion.velocities[i].add(acceleration.multiply(dt));
                    motion.positions[i] = motion.positions[i].add(motion.velocities[i].multiply(dt));
                }
            }
            joints = motion.positions.clone();
            joints[0] = start;
            joints[segments] = end;
        }
        if (JOINT_MOTION.size() > 96) {
            var iterator = JOINT_MOTION.entrySet().iterator();
            while (JOINT_MOTION.size() > 72 && iterator.hasNext()) {
                iterator.next();
                iterator.remove();
            }
        }

        // FABRIK-style backward/forward constraint passes preserve segment
        // lengths while allowing the spring-driven wave to travel down the limb.
        for (int pass = 0; pass < 6; pass++) {
            joints[segments] = end;
            for (int i = segments - 1; i >= 0; i--) {
                Vec3d direction = joints[i].subtract(joints[i + 1]);
                if (direction.lengthSquared() < 1.0e-8) direction = forward.multiply(-1.0);
                joints[i] = joints[i + 1].add(direction.normalize().multiply(linkLength));
            }
            joints[0] = start;
            for (int i = 0; i < segments; i++) {
                Vec3d direction = joints[i + 1].subtract(joints[i]);
                if (direction.lengthSquared() < 1.0e-8) direction = forward;
                joints[i + 1] = joints[i].add(direction.normalize().multiply(linkLength));
            }
        }

        // Keep the two anchors exact and blend residual reach error across the chain.
        Vec3d correction = end.subtract(joints[segments]);
        for (int i = 1; i < segments; i++) {
            double t = (double)i / segments;
            joints[i] = joints[i].add(correction.multiply(t * t));
            motion.positions[i] = joints[i];
        }
        joints[0] = start;
        joints[segments] = end;
        return joints;
    }

    /** One thick strand of muscle, braided into the central fleshy trunk. */
    private static void drawMeatFiber(VertexConsumer out, Matrix4f matrix,
                                      Vec3d[] centers, double[] bodyRadii,
                                      Vec3d side, Vec3d up, double time, double phase,
                                      double thicknessScale) {
        Vec3d[][] rings = new Vec3d[centers.length][8];
        Vec3d previousCenter = null;
        for (int i = 0; i < centers.length; i++) {
            double t = (double)i / (centers.length - 1);
            double envelope = Math.pow(Math.sin(Math.PI * t), 0.72);
            double angle = phase + t * Math.PI * 3.35 + Math.sin(t * 8.0 + time * 0.06) * 0.28;
            Vec3d radial = side.multiply(Math.cos(angle)).add(up.multiply(Math.sin(angle)));
            Vec3d center = centers[i].add(radial.multiply(bodyRadii[i] * 0.72 * envelope));
            double radius = (0.041 + 0.015 * Math.sin(phase * 2.0 + t * 13.0))
                    * (0.40 + 0.60 * envelope)
                    * (1.0 + 0.09 * Math.sin(time * 0.33 - t * 18.0 + phase))
                    * thicknessScale;
            for (int j = 0; j < 8; j++) {
                double a = j * Math.PI * 2.0 / 8.0;
                double ripple = 1.0 + 0.09 * Math.sin(a * 3.0 + t * 23.0 + phase);
                rings[i][j] = center.add(side.multiply(Math.cos(a) * radius * ripple))
                        .add(up.multiply(Math.sin(a) * radius * ripple));
            }
            if (i > 0) {
                for (int j = 0; j < 8; j++) {
                    int next = (j + 1) % 8;
                    double wet = Math.max(0.0, Math.sin(j * 1.7 + t * 20.0 + time * 0.12 + phase));
                    quad(out, matrix, rings[i - 1][j], rings[i - 1][next],
                            rings[i][next], rings[i][j],
                            104 + (int)(wet * 72.0), 5 + (int)(wet * 9.0),
                            20 + (int)(wet * 24.0), 255);
                }
            }
            previousCenter = center;
        }
    }

    private record TentaclePath(Vec3d[] centers, double[] radii, Vec3d side, Vec3d up) {}

    private static void drawTentacleCoil(VertexConsumer out, Matrix4f matrix,
                                         Vec3d[] centers, double[] radii,
                                         Vec3d side, Vec3d up, double time,
                                         double phase, double turns, double tubeRadius,
                                         int red, int green, int blue, int alpha) {
        Vec3d previous = null;
        final int samples = 100;
        for (int i = 0; i <= samples; i++) {
            double t = (double)i / samples;
            double scaled = t * (centers.length - 1);
            int index = Math.min(centers.length - 2, (int)scaled);
            double local = scaled - index;
            Vec3d center = centers[index].lerp(centers[index + 1], local);
            double radius = radii[index] * (1.0 - local) + radii[index + 1] * local;
            double angle = phase + t * Math.PI * 2.0 * turns + time * 0.035 * Math.signum(turns);
            Vec3d radial = side.multiply(Math.cos(angle)).add(up.multiply(Math.sin(angle)));
            Vec3d point = center.add(radial.multiply(radius * 0.91));
            if (previous != null) {
                double pulse = 0.5 + 0.5 * Math.sin(time * 0.22 - t * 18.0 + phase);
                drawTubeSegment(out, matrix, previous, point, tubeRadius * (0.88 + pulse * 0.22),
                        Math.min(255, (int)(red + pulse * 24)),
                        Math.min(255, (int)(green + pulse * 8)),
                        Math.min(255, (int)(blue + pulse * 10)), alpha);
            }
            previous = point;
        }
    }

    private static void drawMainTendril(VertexConsumer out, Matrix4f matrix,
                                          Vec3d start, Vec3d end, Vec3d side, Vec3d up, double time) {
        Vec3d forward = end.subtract(start).normalize();
        Vec3d lateral = forward.crossProduct(up);
        if (lateral.lengthSquared() < 0.001) lateral = side;
        lateral = lateral.normalize();
        Vec3d vertical = forward.crossProduct(lateral).normalize();
        Vec3d[] previous = null;
        final int sides = 10;
        final int steps = 34;
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double taper = 0.032 * Math.pow(1.0 - t, 0.72) + 0.004;
            double pulse = 1.0 + 0.10 * Math.sin(time * 0.42 - t * 7.0);
            Vec3d center = start.lerp(end, t)
                    .add(lateral.multiply(Math.sin(t * 5.2 + time * 0.035) * 0.060 * Math.sin(Math.PI * t)))
                    .add(vertical.multiply(Math.sin(t * 8.0 - time * 0.045) * 0.030 * Math.sin(Math.PI * t)));
            Vec3d[] ring = new Vec3d[sides];
            for (int j = 0; j < sides; j++) {
                double a = j * Math.PI * 2.0 / sides;
                double ridges = 1.0 + 0.10 * Math.cos(a * 5.0 + t * 24.0 + time * 0.10);
                double radius = taper * pulse * ridges;
                ring[j] = center.add(lateral.multiply(Math.cos(a) * radius))
                        .add(vertical.multiply(Math.sin(a) * radius));
            }
            if (previous != null) {
                for (int j = 0; j < sides; j++) {
                    int next = (j + 1) % sides;
                    int shade = (int)(12 * (0.5 + 0.5 * Math.sin(j * 2.0 + t * 18.0)));
                    quad(out, matrix, previous[j], previous[next], ring[next], ring[j],
                            105 + shade, 3, 18 + shade, 252);
                }
            }
            previous = ring;
        }
        for (int branch = 0; branch < 7; branch++) {
            double t = 0.12 + branch * 0.105;
            Vec3d center = start.lerp(end, t)
                    .add(lateral.multiply(Math.sin(t * 5.2 + time * 0.035) * 0.060 * Math.sin(Math.PI * t)))
                    .add(vertical.multiply(Math.sin(t * 8.0 - time * 0.045) * 0.030 * Math.sin(Math.PI * t)));
            double radius = 0.032 * Math.pow(1.0 - t, 0.72) + 0.004;
            Vec3d branchStart = center.add(lateral.multiply(radius * Math.cos(branch * 2.4)))
                    .add(vertical.multiply(radius * Math.sin(branch * 2.4)));
            Vec3d branchEnd = branchStart.add(lateral.multiply(Math.cos(branch * 2.4 + 0.9) * 0.055))
                    .add(vertical.multiply(Math.sin(branch * 2.4 + 0.9) * 0.055))
                    .add(forward.multiply(0.10));
            drawVessel(out, matrix, branchStart, branchEnd, lateral, vertical,
                    0.008, time, branch * 0.8, 190, 8, 26, 245, 9);
        }
    }

    private static void drawVessel(VertexConsumer out, Matrix4f matrix, Vec3d start, Vec3d end,
                                   Vec3d side, Vec3d up, double radius, double time, double phase,
                                   int red, int green, int blue, int alpha, int steps) {
        Vec3d axis = end.subtract(start);
        Vec3d forward = axis.normalize();
        Vec3d tangentSide = forward.crossProduct(up);
        if (tangentSide.lengthSquared() < 0.001) tangentSide = side;
        tangentSide = tangentSide.normalize();
        Vec3d tangentUp = forward.crossProduct(tangentSide).normalize();
        Vec3d previousCenter = null;
        Vec3d[] previousRing = null;
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double envelope = Math.sin(Math.PI * Math.pow(t, 0.72));
            double wave = Math.sin(t * 17.0 + time * 0.16 + phase);
            Vec3d center = start.lerp(end, t)
                    .add(tangentSide.multiply(Math.cos(phase) * Math.sin(Math.PI * t) * 0.065
                            + Math.sin(t * 12.0 + phase) * 0.018 * envelope))
                    .add(tangentUp.multiply(Math.sin(phase) * Math.sin(Math.PI * t) * 0.055
                            + Math.cos(t * 10.0 + phase) * 0.016 * envelope));
            double localRadius = radius * (0.68 + 0.32 * envelope) * (1.0 + 0.12 * wave)
                    * (0.92 + 0.08 * Math.sin(time * 0.38 + phase));
            Vec3d[] ring = new Vec3d[TUBE_SIDES];
            for (int j = 0; j < TUBE_SIDES; j++) {
                double a = j * Math.PI * 2.0 / TUBE_SIDES + phase * 0.12 + t * 2.5;
                ring[j] = center.add(tangentSide.multiply(Math.cos(a) * localRadius))
                        .add(tangentUp.multiply(Math.sin(a) * localRadius));
            }
            if (previousRing != null) {
                for (int j = 0; j < TUBE_SIDES; j++) {
                    int next = (j + 1) % TUBE_SIDES;
                    quad(out, matrix, previousRing[j], previousRing[next], ring[next], ring[j],
                            red, green, blue, alpha);
                }
            }
            previousRing = ring;
            previousCenter = center;
        }
    }

    private static void drawTubeSegment(VertexConsumer out, Matrix4f matrix, Vec3d a, Vec3d b,
                                        double radius, int red, int green, int blue, int alpha) {
        Vec3d axis = b.subtract(a).normalize();
        Vec3d side = axis.crossProduct(new Vec3d(0, 1, 0));
        if (side.lengthSquared() < 0.001) side = axis.crossProduct(new Vec3d(1, 0, 0));
        side = side.normalize().multiply(radius);
        Vec3d up = axis.crossProduct(side).normalize().multiply(radius);
        Vec3d p1 = a.add(side).add(up), p2 = a.subtract(side).add(up);
        Vec3d p3 = b.subtract(side).subtract(up), p4 = b.add(side).subtract(up);
        quad(out, matrix, p1, p2, p3, p4, red, green, blue, alpha);
        quad(out, matrix, a.subtract(side).subtract(up), a.add(side).subtract(up),
                b.add(side).add(up), b.subtract(side).add(up), red, green, blue, alpha);
    }

    private static void drawBlob(VertexConsumer out, Matrix4f matrix, Vec3d center,
                                 Vec3d right, Vec3d up, Vec3d forward, double radius, double time) {
        // Smooth fleshy lobes overlap into one dark, wet clot that covers the palm.
        drawEllipsoid(out, matrix, center, right, up, forward, radius, radius * 0.78, radius * 0.72,
                112, 5, 20, 250, time);
        for (int lobe = 0; lobe < 4; lobe++) {
            double a = lobe * Math.PI * 2.0 / 4.0 + time * 0.025;
            Vec3d offset = right.multiply(Math.cos(a) * radius * 0.48)
                    .add(up.multiply(Math.sin(a) * radius * 0.38))
                    .add(forward.multiply(Math.sin(a * 2.0) * radius * 0.12));
            drawEllipsoid(out, matrix, center.add(offset), right, up, forward,
                    radius * 0.48, radius * 0.40, radius * 0.42,
                    145, 7, 24, 248, time + lobe);
        }
        // Raised branching arteries on the surface give the mass an anatomical structure.
        for (int vein = 0; vein < 5; vein++) {
            double a = vein * Math.PI * 2.0 / 5.0 + time * 0.055;
            Vec3d start = center.add(right.multiply(Math.cos(a) * radius * 0.28))
                    .add(up.multiply(Math.sin(a) * radius * 0.28));
            Vec3d end = start.add(right.multiply(Math.cos(a + 0.9) * radius * 0.72))
                    .add(up.multiply(Math.sin(a + 0.9) * radius * 0.72))
                    .add(forward.multiply(radius * 0.28));
            drawVessel(out, matrix, start, end, right, up, radius * 0.055, time, a,
                    205, 18, 32, 250, 8);
        }
    }

    private static void drawEllipsoid(VertexConsumer out, Matrix4f matrix, Vec3d center,
                                      Vec3d right, Vec3d up, Vec3d forward,
                                      double rx, double ry, double rz,
                                      int red, int green, int blue, int alpha, double phase) {
        final int latitude = 9;
        final int longitude = 14;
        Vec3d[][] rings = new Vec3d[latitude + 1][longitude];
        for (int lat = 0; lat <= latitude; lat++) {
            double phi = -Math.PI / 2.0 + Math.PI * lat / latitude;
            double wobble = 1.0 + 0.035 * Math.sin(phase * 0.4 + lat * 1.7);
            for (int lon = 0; lon < longitude; lon++) {
                double theta = Math.PI * 2.0 * lon / longitude;
                double x = Math.cos(phi) * Math.cos(theta) * rx * wobble;
                double y = Math.sin(phi) * ry * wobble;
                double z = Math.cos(phi) * Math.sin(theta) * rz * wobble;
                rings[lat][lon] = center.add(right.multiply(x)).add(up.multiply(y)).add(forward.multiply(z));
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

    private static void quad(VertexConsumer out, Matrix4f matrix, Vec3d a, Vec3d b,
                             Vec3d c, Vec3d d, int red, int green, int blue, int alpha) {
        // Emit both windings so the organic tubes remain solid from every camera angle.
        vertex(out, matrix, a, red, green, blue, alpha);
        vertex(out, matrix, b, red, green, blue, alpha);
        vertex(out, matrix, c, red, green, blue, alpha);
        vertex(out, matrix, d, red, green, blue, alpha);
        vertex(out, matrix, d, red, green, blue, alpha);
        vertex(out, matrix, c, red, green, blue, alpha);
        vertex(out, matrix, b, red, green, blue, alpha);
        vertex(out, matrix, a, red, green, blue, alpha);
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, Vec3d p,
                               int red, int green, int blue, int alpha) {
        out.vertex(matrix, (float) p.x, (float) p.y, (float) p.z).color(red, green, blue, alpha);
    }
}
