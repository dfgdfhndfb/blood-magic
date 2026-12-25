package dev.bloodmagic.client.render;

import dev.bloodmagic.client.BloodMagicClient;
import dev.bloodmagic.entity.BloodDoubleEntity;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Volumetric blood-vessel tendrils for the Blood Double extraction.
 * Every strand is a real camera-facing world-space tube mesh, not a line
 * or a chain of particles. The hand-side knot is the visible source of
 * the vascular mass; the far end drills into the double's relic point.
 */
public final class BloodVascularTetherRenderer {
    private static final int TUBE_SIDES = 7;
    private BloodVascularTetherRenderer() {}

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(BloodVascularTetherRenderer::render);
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
        BloodDoubleEntity target = client.world.getEntitiesByClass(BloodDoubleEntity.class,
                        client.player.getBoundingBox().expand(8.0),
                        entity -> entity.isAlive()
                                && entity.getBoundingBox().getCenter().subtract(eye).length() < 8.0
                                && entity.getBoundingBox().getCenter().subtract(eye).normalize().dotProduct(look) > 0.58)
                .stream()
                .min((a, b) -> Double.compare(a.squaredDistanceTo(client.player), b.squaredDistanceTo(client.player)))
                .orElse(null);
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
        Vec3d relic = target.getPos().add(0, target.getHeight() * 0.57, 0);
        Vec3d cameraRelativeSource = source.subtract(camera);
        Vec3d cameraRelativeRelic = relic.subtract(camera);

        VertexConsumerProvider consumers = context.consumers();
        if (consumers == null) return;
        VertexConsumer quads = consumers.getBuffer(RenderLayer.getDebugQuads());
        Matrix4f matrix = context.matrixStack().peek().getPositionMatrix();
        double time = client.world.getTime() + tickDelta;
        double pulse = 0.82 + 0.18 * Math.sin(time * 0.34);

        // A dense, irregular blood mass replaces the visual silhouette of the hand.
        drawBlob(quads, matrix, cameraRelativeSource, right, up, look, 0.075 * pulse, time);

        Vec3d axis = cameraRelativeRelic.subtract(cameraRelativeSource);
        double distance = axis.length();
        if (distance < 0.08) return;
        Vec3d direction = axis.normalize();
        Vec3d side = direction.crossProduct(new Vec3d(0, 1, 0));
        if (side.lengthSquared() < 0.001) side = direction.crossProduct(new Vec3d(1, 0, 0));
        side = side.normalize();
        Vec3d binormal = direction.crossProduct(side).normalize();

        // A thick, tapering strike-tendril forms the main silhouette.
        drawMainTendril(quads, matrix, cameraRelativeSource, cameraRelativeRelic, side, binormal, time);

        // A separate living, plated blood tentacle grows out of the player's arm.
        // It is deliberately independent from the vascular tether below.
        TentaclePath tentaclePath = drawLivingTentacle(quads, matrix, cameraRelativeSource,
                cameraRelativeRelic, side, binormal, time);

        // Original arteries and veins now use the exact animated centerline
        // of the thick appendage. They cannot remain straight when it bends.
        for (int strand = 0; strand < 5; strand++) {
            drawTentacleCoil(quads, matrix, tentaclePath.centers(), tentaclePath.radii(),
                    tentaclePath.side(), tentaclePath.up(), time,
                    strand * (Math.PI * 2.0 / 5.0), 2.1 + (strand % 2) * 0.45,
                    strand % 2 == 0 ? 0.009 : 0.006,
                    strand % 2 == 0 ? 194 : 112, strand % 2 == 0 ? 15 : 5,
                    strand % 2 == 0 ? 34 : 19, 250);
        }
        // Branching capillaries sprout directly from the curved main body.
        for (int branch = 0; branch < 14; branch++) {
            double t = 0.12 + (branch / 14.0) * 0.76;
            double scaled = t * (tentaclePath.centers().length - 1);
            int index = Math.min(tentaclePath.centers().length - 2, (int)scaled);
            double local = scaled - index;
            Vec3d rootCenter = tentaclePath.centers()[index].lerp(
                    tentaclePath.centers()[index + 1], local);
            double bodyRadius = tentaclePath.radii()[index] * (1.0 - local)
                    + tentaclePath.radii()[index + 1] * local;
            double angle = branch * 2.399963;
            Vec3d radial = tentaclePath.side().multiply(Math.cos(angle))
                    .add(tentaclePath.up().multiply(Math.sin(angle)));
            Vec3d root = rootCenter.add(radial.multiply(bodyRadius * 0.82));
            Vec3d fork = root.add(radial.multiply(0.055 + (branch % 3) * 0.012))
                    .add(tentaclePath.up().multiply(Math.sin(angle * 1.7) * 0.025));
            Vec3d tip = fork.add(radial.multiply(0.035)).subtract(
                    cameraRelativeRelic.subtract(cameraRelativeSource).normalize().multiply(0.035));
            drawVessel(quads, matrix, root, fork, tentaclePath.side(), tentaclePath.up(),
                    0.0048, time, angle, 155, 8, 25, 235, 7);
            drawVessel(quads, matrix, fork, tip, tentaclePath.side(), tentaclePath.up(),
                    0.0032, time, angle + 1.1, 105, 4, 17, 220, 5);
        }

        // The extraction point is not a dangling string endpoint: vessels
        // wrap around a compact, contracting vascular rosette on the chest.
        for (int ring = 0; ring < 3; ring++) {
            double radius = 0.065 - ring * 0.014 + Math.sin(time * 0.32 + ring) * 0.008;
            Vec3d previous = null;
            for (int i = 0; i <= 28; i++) {
                double a = i * Math.PI * 2.0 / 28.0 + time * (0.035 + ring * 0.012);
                Vec3d point = cameraRelativeRelic
                        .add(side.multiply(Math.cos(a) * radius))
                        .add(binormal.multiply(Math.sin(a) * radius));
                if (previous != null) drawTubeSegment(quads, matrix, previous, point, 0.006,
                        205, 12 + ring * 5, 26, 235);
                previous = point;
            }
        }
        drawBlob(quads, matrix, cameraRelativeRelic, side, binormal, direction,
                0.028 * (0.85 + 0.15 * Math.sin(time * 0.48)), time + 4.0);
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
        VertexConsumer quads = consumers.getBuffer(RenderLayer.getDebugQuads());
        Matrix4f matrix = context.matrixStack().peek().getPositionMatrix();
        double time = client.world.getTime() + tickDelta;
        double lash = BloodMagicClient.getTentacleLashTicks() / 9.0;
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
                anchor = eye.add(look.multiply(0.48)).add(right.multiply(handSide * 0.31))
                        .add(viewUp.multiply(-0.33));
                localSide = right;
                localUp = viewUp;
                double wave = Math.sin(time * 0.135 + hand * Math.PI) * 0.24;
                double lashCurl = Math.sin(time * 0.28 + hand * 2.0) * 0.12;
                tip = anchor.add(look.multiply(2.85 + lash * 0.95))
                        .add(right.multiply(handSide * (0.46 + wave)))
                        .add(viewUp.multiply(-0.02 + Math.cos(time * 0.11 + hand) * 0.18
                                + lash * 0.42 + lashCurl));
            } else {
                // In third person the roots remain attached to the player's shoulder/forearm line.
                anchor = client.player.getPos().add(bodyForward.multiply(0.20))
                        .add(bodyRight.multiply(handSide * 0.31)).add(0, 1.02, 0);
                localSide = bodyRight;
                localUp = worldUp;
                double wave = Math.sin(time * 0.135 + hand * Math.PI) * 0.26;
                double lashCurl = Math.sin(time * 0.28 + hand * 2.0) * 0.13;
                tip = anchor.add(look.multiply(3.0 + lash * 1.0))
                        .add(bodyRight.multiply(handSide * (0.58 + wave)))
                        .add(0, -0.12 + Math.cos(time * 0.11 + hand) * 0.24
                                + lash * 0.45 + lashCurl, 0);
            }

            Vec3d relativeAnchor = anchor.subtract(camera);
            Vec3d relativeTip = tip.subtract(camera);
            double phase = hand == 0 ? 0.85 : 3.15;
            TentaclePath path = drawLivingTentacle(quads, matrix, relativeAnchor, relativeTip,
                    localSide, localUp, time + hand * 4.0, phase);
            drawBlob(quads, matrix, relativeAnchor, localSide, localUp, look,
                    0.092 + lash * 0.018, time + hand);

            // Thick artery, two thinner veins and branching capillaries wrap each arm.
            for (int strand = 0; strand < 3; strand++) {
                drawTentacleCoil(quads, matrix, path.centers(), path.radii(), path.side(), path.up(),
                        time + hand * 3.0, phase + strand * 2.094,
                        2.4 + strand * 0.42, strand == 0 ? 0.010 : 0.006,
                        strand == 0 ? 205 : 118, strand == 0 ? 9 : 5,
                        strand == 0 ? 29 : 18, 245);
            }
            for (int branch = 0; branch < 7; branch++) {
                double t = 0.18 + branch * 0.10;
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
                        0.0042, time, angle, 156, 7, 24, 232, 6);
            }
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

    private static TentaclePath drawLivingTentacle(VertexConsumer out, Matrix4f matrix,
                                           Vec3d start, Vec3d end, Vec3d side, Vec3d up,
                                           double time, double phase) {
        Vec3d forward = end.subtract(start).normalize();
        Vec3d lateral = forward.crossProduct(up);
        if (lateral.lengthSquared() < 0.001) lateral = side;
        lateral = lateral.normalize();
        Vec3d vertical = forward.crossProduct(lateral).normalize();

        // The reference has a broad, tapered, sharply faceted Minecraft-style
        // appendage, not a smooth hose. Keep its silhouette angular and chunky.
        final int steps = 17;
        final int sides = 6;
        Vec3d[][] rings = new Vec3d[steps + 1][sides];
        Vec3d[] centers = new Vec3d[steps + 1];
        double[] radii = new double[steps + 1];
        for (int i = 0; i <= steps; i++) {
            double t = (double)i / steps;
            double envelope = Math.sin(Math.PI * t);
            double bend = Math.sin(t * 5.8 - time * 0.075 + phase) * 0.30 * envelope
                    + Math.sin(t * 9.0 + time * 0.045 + phase * 1.7) * 0.12 * envelope;
            double lift = Math.cos(t * 4.4 + time * 0.06 + phase) * 0.18 * envelope
                    + Math.sin(t * 12.0 - time * 0.07 + phase * 1.3) * 0.07 * envelope;
            Vec3d center = start.lerp(end, t)
                    .add(lateral.multiply(bend + 0.10 * (1.0 - t)))
                    .add(vertical.multiply(lift - 0.025));
            centers[i] = center;
            double radius = (0.125 * Math.pow(1.0 - t, 0.78) + 0.012)
                    * (1.0 + 0.045 * Math.sin(time * 0.22 - t * 11.0));
            radii[i] = radius;
            for (int j = 0; j < sides; j++) {
                double angle = j * Math.PI * 2.0 / sides + 0.10 * Math.sin(t * 7.0);
                // Slightly irregular hexagonal cross-section creates large planar facets.
                double facet = 1.0 + 0.10 * Math.cos(j * Math.PI + t * 8.0);
                rings[i][j] = center.add(lateral.multiply(Math.cos(angle) * radius * facet))
                        .add(vertical.multiply(Math.sin(angle) * radius * facet));
            }
        }

        // Large, readable color planes: deep wine red, dried-blood red and
        // cool iron gray. Broad alternating panels mimic the reference texture.
        for (int i = 0; i < steps; i++) {
            double t = (double)i / steps;
            for (int j = 0; j < sides; j++) {
                int n = (j + 1) % sides;
                double wave = 0.5 + 0.5 * Math.sin(time * 0.17 - t * 10.0 + j * 1.25);
                int r, g, bl;
                int panel = (j + (int)(t * 5.0)) % 6;
                if (panel == 0 || panel == 3) {
                    r = (int)(12 + wave * 17); g = (int)(12 + wave * 14); bl = (int)(17 + wave * 18);
                } else if (panel == 1 || panel == 4) {
                    r = (int)(72 + wave * 58); g = (int)(3 + wave * 12); bl = (int)(18 + wave * 24);
                } else {
                    r = (int)(35 + wave * 38); g = (int)(2 + wave * 8); bl = (int)(11 + wave * 17);
                }
                quad(out, matrix, rings[i][j], rings[i][n], rings[i + 1][n], rings[i + 1][j],
                        r, g, bl, 255);
            }
        }

        // Raised, broad armor plates sit on top of the faceted body.
        for (int segment = 1; segment < 9; segment++) {
            int index = Math.min(steps - 1, segment * 2);
            double t = (double)index / steps;
            for (int j = 0; j < sides; j++) {
                int n = (j + 1) % sides;
                Vec3d outward = lateral.multiply(Math.cos(j * Math.PI / 3.0))
                        .add(vertical.multiply(Math.sin(j * Math.PI / 3.0)));
                Vec3d lift = outward.multiply(0.009 * (1.0 - t * 0.35));
                quad(out, matrix, rings[index][j].add(lift), rings[index][n].add(lift),
                        rings[index + 1][n].add(lift), rings[index + 1][j].add(lift),
                        83, 5, 20, 255);
            }
            // Short, blocky side ridges rather than needle-like spikes.
            if (segment < 8) {
                for (int flank : new int[]{-1, 1}) {
                    Vec3d radial = lateral.multiply(flank * 0.82).add(vertical.multiply(0.28));
                    Vec3d root = centers[index].add(radial.multiply(radii[index] * 0.72));
                    Vec3d tip = root.add(radial.multiply(0.045 * (1.0 - t * 0.45)))
                            .subtract(forward.multiply(0.035));
                    Vec3d wideA = root.add(vertical.multiply(0.018));
                    Vec3d wideB = root.subtract(vertical.multiply(0.018));
                    quad(out, matrix, wideA, tip, wideB, root.subtract(forward.multiply(0.018)),
                            48, 3, 14, 255);
                }
            }
        }

        // Small metallic glints travel across the plates, like the shifting
        // highlights in the reference, without turning the whole limb glossy.
        for (int i = 0; i < 6; i++) {
            double t = (time * 0.035 + i / 6.0) % 1.0;
            int index = Math.min(steps, (int)(t * steps));
            Vec3d glint = centers[index].add(lateral.multiply(radii[index] * 0.78))
                    .add(vertical.multiply(radii[index] * 0.24));
            drawBlob(out, matrix, glint, lateral, vertical, forward,
                    0.008, time + i);
        }
        return new TentaclePath(centers, radii, lateral, vertical);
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
