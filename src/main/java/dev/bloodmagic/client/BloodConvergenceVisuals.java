package dev.bloodmagic.client;

import dev.bloodmagic.registry.ModParticles;
import dev.bloodmagic.item.BloodAbilityState;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;

/** Client-side choreography for the gathering blood: no vanilla dust or smoke particles. */
public final class BloodConvergenceVisuals {
    private static boolean wasCharging;
    private BloodConvergenceVisuals() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(BloodConvergenceVisuals::tick);
    }

    private static void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (client.world == null || player == null) { wasCharging = false; return; }
        boolean charging = BloodMagicClient.isChargingAbility();
        if (charging) drawConvergence(client, player);
        else if (wasCharging) releaseBurst(client, player);
        if (BloodMagicClient.isBloodGrasping()) drawTendrilHuggingParticles(client, player);
        wasCharging = charging;
    }

    /** Blood visibly climbs over both hands while the player holds the Blood Double. */
    private static void drawGraspHands(MinecraftClient client, ClientPlayerEntity player) {
        Vec3d camera = client.gameRenderer.getCamera().getPos();
        double yaw = Math.toRadians(player.getYaw());
        Vec3d right = new Vec3d(Math.cos(yaw), 0, Math.sin(yaw));
        Vec3d forward = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        double time = player.age * 0.24;
        for (int side : new int[]{-1, 1}) {
            Vec3d palm = camera.add(forward.multiply(0.58)).add(right.multiply(side * 0.32)).add(0, -0.34, 0);
            for (int strand = 0; strand < 6; strand++) {
                double phase = time * 1.4 + strand * Math.PI / 3.0;
                for (int segment = 0; segment < 5; segment++) {
                    double t = segment / 4.0;
                    double radius = 0.055 + t * 0.035;
                    double angle = phase + t * 2.2;
                    Vec3d point = palm.add(right.multiply(Math.cos(angle) * radius))
                            .add(0, -0.17 * t + Math.sin(angle) * 0.025, 0)
                            .add(forward.multiply(Math.sin(angle) * radius * 0.5));
                    client.world.addParticle(ModParticles.BLOOD_MOTE, point.x, point.y, point.z, 0, 0.012, 0);
                }
            }
            for (int i = 0; i < 9; i++) {
                double angle = time * 1.8 + i * Math.PI * 2.0 / 9.0;
                double radius = 0.045 + 0.012 * Math.sin(time * 2.0 + i);
                client.world.addParticle(ModParticles.BLOOD_MOTE,
                        palm.x + right.x * Math.cos(angle) * radius,
                        palm.y + Math.sin(angle) * radius,
                        palm.z + Math.sin(angle) * radius * 0.5, 0, 0.018, 0);
            }
        }
    }

    /** Blood comets orbit the vascular tendril in a tightening helix and dive into the host. */
    private static void drawTendrilHuggingParticles(MinecraftClient client, ClientPlayerEntity player) {
        Vec3d eye = player.getCameraPosVec(1.0F);
        Vec3d look = player.getRotationVec(1.0F).normalize();
        var target = client.world.getEntitiesByClass(dev.bloodmagic.entity.BloodDoubleEntity.class,
                        player.getBoundingBox().expand(8.0),
                        entity -> entity.isAlive()
                                && entity.getBoundingBox().getCenter().subtract(eye).length() < 8.0
                                && entity.getBoundingBox().getCenter().subtract(eye).normalize().dotProduct(look) > 0.58)
                .stream()
                .min((a, b) -> Double.compare(a.squaredDistanceTo(player), b.squaredDistanceTo(player)))
                .orElse(null);
        if (target == null) return;

        Vec3d right = look.crossProduct(new Vec3d(0, 1, 0));
        if (right.lengthSquared() < 0.001) right = new Vec3d(1, 0, 0);
        right = right.normalize();
        Vec3d source = eye.add(look.multiply(0.53)).add(right.multiply(0.27)).add(0, -0.34, 0);
        Vec3d destination = target.getPos().add(0, target.getHeight() * 0.57, 0);
        Vec3d axis = destination.subtract(source);
        if (axis.lengthSquared() < 0.01) return;
        Vec3d direction = axis.normalize();
        Vec3d side = direction.crossProduct(new Vec3d(0, 1, 0));
        if (side.lengthSquared() < 0.001) side = direction.crossProduct(new Vec3d(1, 0, 0));
        side = side.normalize();
        Vec3d up = direction.crossProduct(side).normalize();

        double time = player.age;
        double phase = time * 0.22;
        // Three bright comet heads travel down the tether. Their tails are laid
        // along the same helical orbit, so they read as falling stars wrapping
        // around one continuous blood vessel rather than a loose particle cloud.
        for (int comet = 0; comet < 3; comet++) {
            double t = ((time * 0.052 + comet * 0.31) % 0.90) + 0.045;
            double angle = phase * 1.7 - t * Math.PI * 8.0 + comet * 2.094;
            double radius = 0.082 + 0.018 * Math.sin(t * Math.PI);
            Vec3d radial = side.multiply(Math.cos(angle)).add(up.multiply(Math.sin(angle)));
            Vec3d tangent = side.multiply(-Math.sin(angle)).add(up.multiply(Math.cos(angle)));
            Vec3d head = source.lerp(destination, t).add(radial.multiply(radius));
            Vec3d velocity = direction.multiply(0.052)
                    .add(tangent.multiply(0.018))
                    .add(radial.multiply(0.004));
            client.world.addParticle(ModParticles.BLOOD_MOTE, head.x, head.y, head.z,
                    velocity.x, velocity.y, velocity.z);

            // Four fading sparks form a tapered crimson tail behind each head.
            for (int tail = 1; tail <= 4; tail++) {
                double tailT = Math.max(0.025, t - tail * 0.012);
                double tailAngle = angle + tail * 0.19;
                double tailRadius = radius * (1.0 - tail * 0.045);
                Vec3d tailRadial = side.multiply(Math.cos(tailAngle)).add(up.multiply(Math.sin(tailAngle)));
                Vec3d mote = source.lerp(destination, tailT).add(tailRadial.multiply(tailRadius));
                Vec3d drift = direction.multiply(0.025 - tail * 0.003)
                        .add(tangent.multiply(0.006));
                client.world.addParticle(ModParticles.BLOOD_MOTE, mote.x, mote.y, mote.z,
                        drift.x, drift.y, drift.z);
            }
        }

        // A second, dimmer helical filament traces the complete spiral and
        // visually binds the comets to the surface of the tendril.
        for (int strand = 0; strand < 2; strand++) {
            double t = ((time * 0.018 + strand * 0.47) % 0.94) + 0.03;
            double angle = phase * 1.35 - t * Math.PI * 10.0 + strand * Math.PI;
            double radius = 0.105 + 0.012 * Math.sin(t * Math.PI * 2.0);
            Vec3d point = source.lerp(destination, t)
                    .add(side.multiply(Math.cos(angle) * radius))
                    .add(up.multiply(Math.sin(angle) * radius));
            Vec3d tangent = side.multiply(-Math.sin(angle)).add(up.multiply(Math.cos(angle)));
            Vec3d velocity = direction.multiply(0.012).add(tangent.multiply(0.009));
            client.world.addParticle(ModParticles.BLOOD_MOTE, point.x, point.y, point.z,
                    velocity.x, velocity.y, velocity.z);
        }

        // At the point of attachment the spiral contracts into a small vortex.
        for (int i = 0; i < 4; i++) {
            double angle = phase * 2.4 + i * Math.PI * 0.5;
            double radius = 0.045 + 0.018 * Math.sin(time * 0.18 + i);
            Vec3d point = destination.add(side.multiply(Math.cos(angle) * radius))
                    .add(up.multiply(Math.sin(angle) * radius));
            Vec3d velocity = side.multiply(-Math.sin(angle) * 0.018)
                    .add(up.multiply(Math.cos(angle) * 0.018))
                    .subtract(direction.multiply(0.012));
            client.world.addParticle(ModParticles.BLOOD_MOTE, point.x, point.y, point.z,
                    velocity.x, velocity.y, velocity.z);
        }
    }

    private static void drawConvergence(MinecraftClient client, ClientPlayerEntity player) {
        Vec3d camera = client.gameRenderer.getCamera().getPos();
        if (BloodMagicClient.getSelectedAbility() == BloodAbilityState.MODE_THRALL) {
            drawSummonCharging(client, player);
            return;
        }
        double yaw = Math.toRadians(player.getYaw());
        Vec3d right = new Vec3d(Math.cos(yaw), 0, Math.sin(yaw));
        Vec3d forward = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        double charge = Math.max(0.0, Math.min(1.0, BloodMagicClient.getAbilityChargeTicks() / 36.0));
        double time = player.age * 0.19;
        for (int side : new int[]{-1, 1}) {
            Vec3d palm = camera.add(forward.multiply(0.56 + charge * 0.09))
                    .add(right.multiply(side * (0.31 + charge * 0.045))).add(0, -0.31, 0);
            // Three orbiting blood rings tighten and accelerate as the spell is charged.
            for (int ring = 0; ring < 3; ring++) {
                double radius = (0.13 - charge * 0.045) + ring * 0.035;
                for (int i = 0; i < 5; i++) {
                    double a = time * (1.0 + ring * 0.32) + i * Math.PI * 2.0 / 5.0 + ring * 0.6;
                    double x = palm.x + Math.cos(a) * radius;
                    double y = palm.y + Math.sin(a * 1.15) * radius * 0.72;
                    double z = palm.z + Math.sin(a) * radius * 0.35;
                    client.world.addParticle(ModParticles.BLOOD_MOTE, x, y, z,
                            -Math.sin(a) * 0.012, 0.006 + charge * 0.008, Math.cos(a) * 0.012);
                }
            }
            // Five distinct curling filaments pull toward the palm.
            for (int finger = 0; finger < 5; finger++) {
                double spread = (finger - 2) * 0.034;
                for (int segment = 0; segment < 4; segment++) {
                    double t = (segment + 1) / 4.0;
                    double curl = charge * t * t * 0.075;
                    double fx = spread * t;
                    double fy = 0.17 * t - curl;
                    double fz = -0.035 * t - charge * t * 0.025;
                    client.world.addParticle(ModParticles.BLOOD_MOTE,
                            palm.x + right.x * side * fx, palm.y + fy, palm.z + fz,
                            0, 0.003, 0);
                }
            }
            // The palms visibly fill with a growing, pulsing core.
            if (player.age % 2 == 0) {
                double coreSize = 0.025 + charge * 0.055;
                for (int i = 0; i < 3 + (int)(charge * 7); i++) {
                    double a = time * 1.7 + i * 2.399;
                    client.world.addParticle(ModParticles.BLOOD_MOTE,
                            palm.x + Math.cos(a) * coreSize,
                            palm.y + Math.sin(a) * coreSize,
                            palm.z + Math.sin(a * 0.7) * coreSize,
                            0, 0.012 + charge * 0.012, 0);
                }
            }
        }
        // Blood streams climb from both wrists toward the palms.
        for (int side : new int[]{-1, 1}) {
            for (int strand = 0; strand < 4; strand++) {
                double phase = time * 1.6 + strand * Math.PI * 0.5;
                for (int segment = 0; segment < 5; segment++) {
                    double t = segment / 4.0;
                    double spread = side * (0.29 + Math.sin(phase + t * 2.0) * 0.025);
                    Vec3d point = camera.add(forward.multiply(0.48 + t * 0.12))
                            .add(right.multiply(spread)).add(0, -0.52 + t * 0.20, 0);
                    client.world.addParticle(ModParticles.BLOOD_MOTE, point.x, point.y, point.z,
                            -right.x * side * 0.006, 0.012 + charge * 0.012, -right.z * side * 0.006);
                }
            }
        }
        // A single converging knot between both hands, brighter and tighter near full charge.
        Vec3d knot = camera.add(forward.multiply(0.78)).add(0, -0.29, 0);
        int count = 1 + (int)(charge * 5);
        for (int i = 0; i < count; i++) {
            double a = time * 2.2 + i * Math.PI * 2.0 / count;
            double radius = 0.10 - charge * 0.055;
            client.world.addParticle(ModParticles.BLOOD_MOTE,
                    knot.x + Math.cos(a) * radius, knot.y + Math.sin(a) * radius,
                    knot.z + Math.sin(a * 1.4) * radius,
                    0, 0.015, 0);
        }
    }

    /** Hands spread wide while a dense blood knot forms, then all motion pulls toward the ground. */
    private static void drawSummonCharging(MinecraftClient client, ClientPlayerEntity player) {
        Vec3d camera = client.gameRenderer.getCamera().getPos();
        Vec3d look = player.getRotationVec(1.0F).normalize();
        Vec3d right = look.crossProduct(new Vec3d(0, 1, 0));
        if (right.lengthSquared() < 0.001) right = new Vec3d(1, 0, 0);
        right = right.normalize();
        double charge = Math.max(0.0, Math.min(1.0, BloodMagicClient.getAbilityChargeTicks() / 36.0));
        double time = player.age * 0.23;
        for (int side : new int[]{-1, 1}) {
            Vec3d palm = camera.add(look.multiply(0.58 + charge * 0.12))
                    .add(right.multiply(side * (0.32 + charge * 0.22))).add(0, -0.34, 0);
            for (int strand = 0; strand < 5; strand++) {
                double phase = time * 1.1 + strand * Math.PI * 2.0 / 5.0 + side * 0.7;
                for (int segment = 0; segment < 4; segment++) {
                    double t = segment / 3.0;
                    double radius = 0.10 + charge * 0.035;
                    Vec3d point = palm.add(right.multiply(Math.cos(phase + t * 1.8) * radius * t))
                            .add(0, Math.sin(phase + t * 2.2) * 0.035, 0)
                            .add(look.multiply(Math.sin(phase + t * 1.8) * radius * 0.30));
                    client.world.addParticle(ModParticles.BLOOD_MOTE, point.x, point.y, point.z,
                            -right.x * side * 0.008, 0.008 + charge * 0.014, -right.z * side * 0.008);
                }
            }
        }

        Vec3d core = camera.add(look.multiply(0.94 + charge * 0.12)).add(0, -0.33, 0);
        double coreRadius = 0.20 - charge * 0.10;
        int motes = 5 + (int)(charge * 13.0);
        for (int i = 0; i < motes; i++) {
            double angle = time * (1.2 + charge) + i * Math.PI * 2.0 / motes;
            Vec3d point = core.add(right.multiply(Math.cos(angle) * coreRadius))
                    .add(0, Math.sin(angle * 1.3) * coreRadius * 0.60, 0)
                    .add(look.multiply(Math.sin(angle) * coreRadius * 0.42));
            Vec3d inward = core.subtract(point).normalize().multiply(0.025 + charge * 0.035);
            client.world.addParticle(ModParticles.BLOOD_MOTE, point.x, point.y, point.z,
                    inward.x, inward.y + 0.006, inward.z);
        }
        if (player.age % 2 == 0) {
            client.world.addParticle(ModParticles.BLOOD_VAPOR, core.x, core.y - 0.06, core.z,
                    0, 0.008, 0);
        }
    }

    /** Ground-level ring and low vapor plume mark the moment the biomasses push out of the floor. */
    private static void releaseSummonBurst(MinecraftClient client, ClientPlayerEntity player) {
        Vec3d floor = player.getPos().add(0.0, 0.08, 0.0);
        for (int ring = 0; ring < 2; ring++) {
            double radius = ring == 0 ? 0.60 : 1.05;
            for (int i = 0; i < 40; i++) {
                double angle = i * Math.PI * 2.0 / 40.0 + ring * 0.06;
                double x = floor.x + Math.cos(angle) * radius;
                double z = floor.z + Math.sin(angle) * radius;
                client.world.addParticle(ModParticles.BLOOD_MOTE, x, floor.y, z,
                        Math.cos(angle) * 0.035, 0.018 + ring * 0.009, Math.sin(angle) * 0.035);
            }
        }
        for (int i = 0; i < 7; i++) {
            double angle = i * Math.PI * 2.0 / 7.0;
            Vec3d point = floor.add(Math.cos(angle) * 0.38, 0.12, Math.sin(angle) * 0.38);
            client.world.addParticle(ModParticles.BLOOD_VAPOR, point.x, point.y, point.z,
                    Math.cos(angle) * 0.004, 0.016, Math.sin(angle) * 0.004);
        }
        Vec3d center = floor.add(0, 0.10, 0);
        for (int i = 0; i < 24; i++) {
            double angle = i * Math.PI * 2.0 / 24.0;
            client.world.addParticle(ModParticles.BLOOD_MOTE,
                    center.x + Math.cos(angle) * 0.20, center.y, center.z + Math.sin(angle) * 0.20,
                    Math.cos(angle) * 0.012, 0.047, Math.sin(angle) * 0.012);
        }
    }

    private static void releaseBurst(MinecraftClient client, ClientPlayerEntity player) {
        if (BloodMagicClient.getSelectedAbility() == BloodAbilityState.MODE_THRALL) {
            releaseSummonBurst(client, player);
            return;
        }
        Vec3d camera = client.gameRenderer.getCamera().getPos();
        Vec3d forward = player.getRotationVec(1.0F).normalize();
        Vec3d right = forward.crossProduct(new Vec3d(0, 1, 0)).normalize();
        if (right.lengthSquared() < 0.001) right = new Vec3d(1, 0, 0);
        Vec3d origin = camera.add(forward.multiply(0.72)).add(0, -0.24, 0);
        for (int i = 0; i < 58; i++) {
            double a = i * Math.PI * 2.0 / 58.0;
            double spread = 0.10 + (i % 5) * 0.018;
            Vec3d p = origin.add(right.multiply(Math.cos(a) * spread))
                    .add(0, Math.sin(a) * spread, 0);
            client.world.addParticle(ModParticles.BLOOD_MOTE, p.x, p.y, p.z,
                    forward.x * (0.04 + spread * 0.2) + right.x * Math.cos(a) * 0.035,
                    Math.sin(a) * 0.035,
                    forward.z * (0.04 + spread * 0.2) + right.z * Math.cos(a) * 0.035);
        }
    }
}