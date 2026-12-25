package dev.bloodmagic.client;

import dev.bloodmagic.registry.ModParticles;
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
        if (BloodMagicClient.isBloodGrasping()) drawGraspHands(client, player);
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

    private static void drawConvergence(MinecraftClient client, ClientPlayerEntity player) {
        Vec3d camera = client.gameRenderer.getCamera().getPos();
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

    private static void releaseBurst(MinecraftClient client, ClientPlayerEntity player) {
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