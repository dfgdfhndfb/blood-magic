package dev.bloodmagic.client;

import dev.bloodmagic.registry.ModItems;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/** Custom first-person blood tendrils around the casting hands. */
public final class BloodConvergenceVisuals {
    private static final DustParticleEffect DARK = new DustParticleEffect(new Vector3f(0.30F, 0.004F, 0.018F), 1.2F);
    private static final DustParticleEffect RED = new DustParticleEffect(new Vector3f(0.94F, 0.012F, 0.05F), 0.78F);
    private static final DustParticleEffect CORE = new DustParticleEffect(new Vector3f(1.0F, 0.13F, 0.2F), 0.46F);
    private static boolean wasCharging;
    private BloodConvergenceVisuals() {}
    public static void register() { ClientTickEvents.END_CLIENT_TICK.register(BloodConvergenceVisuals::tick); }
    private static void tick(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        if (client.world == null || player == null) { wasCharging = false; return; }
        boolean charging = player.isUsingItem() && player.getActiveItem().isOf(ModItems.BLOOD_CONVERGENCE);
        if (charging) drawHands(client, player); else if (wasCharging) releaseFlash(client, player);
        wasCharging = charging;
    }
    private static void drawHands(MinecraftClient client, ClientPlayerEntity player) {
        Vec3d cam = client.gameRenderer.getCamera().getPos();
        double yaw = Math.toRadians(player.getYaw());
        Vec3d right = new Vec3d(Math.cos(yaw), 0, Math.sin(yaw));
        Vec3d forward = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        double time = player.age * 0.22;
        for (int side : new int[]{-1, 1}) {
            for (int i = 0; i < 13; i++) {
                double t = i / 12.0, a = time + t * Math.PI * 3.2 + side * 0.7;
                double radius = 0.025 + t * 0.035;
                Vec3d c = cam.add(forward.multiply(0.47 + t * 0.12)).add(right.multiply(side * (0.29 + t * 0.045))).add(0, -0.40 + t * 0.18, 0);
                Vec3d p = c.add(right.multiply(Math.cos(a) * radius)).add(0, Math.sin(a) * radius, 0);
                client.world.addParticle(i % 4 == 0 ? CORE : RED, p.x, p.y, p.z, 0, 0.008, 0);
            }
            Vec3d palm = cam.add(forward.multiply(0.62)).add(right.multiply(side * 0.35)).add(0, -0.28, 0);
            for (int i = 0; i < 7; i++) {
                double a = time * 1.7 + i * Math.PI * 2 / 7.0 + side, r = 0.065 + Math.sin(time + i) * 0.012;
                client.world.addParticle(i % 3 == 0 ? CORE : DARK, palm.x + Math.cos(a) * r, palm.y + Math.sin(a) * r, palm.z + Math.sin(a * 1.2) * r, 0, 0.014, 0);
            }
            client.world.addParticle(CORE, palm.x, palm.y, palm.z, 0, 0.02, 0);

            // Five animated crimson filaments trace the fingers. They curl toward the palm as charge rises.
            double charge = Math.max(0.0, Math.min(1.0, 1.0 - player.getItemUseTimeLeft() / 36.0));
            for (int finger = 0; finger < 5; finger++) {
                double fan = (finger - 2) * 0.027;
                double length = 0.105 - charge * 0.045;
                for (int segment = 1; segment <= 4; segment++) {
                    double t = segment / 4.0;
                    double curl = charge * t * t * 0.055;
                    double fx = fan * t;
                    double fy = length * t - curl;
                    double fz = -0.018 * t - charge * t * 0.018;
                    client.world.addParticle(segment == 4 ? CORE : RED,
                            palm.x + right.x * side * fx,
                            palm.y + fy,
                            palm.z + fz,
                            0, 0.004, 0);
                }
            }
        }
        Vec3d core = cam.add(forward.multiply(0.74)).add(0, -0.27, 0);
        double pulse = 0.025 + (Math.sin(time * 2) + 1) * 0.025;
        for (int i = 0; i < 8; i++) { double a = time * 1.6 + i * Math.PI / 4; client.world.addParticle(CORE, core.x + Math.cos(a) * pulse, core.y + Math.sin(a) * pulse, core.z, 0, 0.01, 0); }
    }
    private static void releaseFlash(MinecraftClient client, ClientPlayerEntity player) {
        Vec3d cam = client.gameRenderer.getCamera().getPos();
        double yaw = Math.toRadians(player.getYaw());
        Vec3d right = new Vec3d(Math.cos(yaw), 0, Math.sin(yaw));
        Vec3d forward = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3d origin = cam.add(forward.multiply(0.7)).add(0, -0.28, 0);
        for (int side : new int[]{-1, 1}) for (int i = 0; i < 20; i++) {
            double spread = (i - 9.5) * 0.012;
            Vec3d p = origin.add(right.multiply(side * (0.16 + Math.abs(spread)))).add(0, spread * 2, 0);
            client.world.addParticle(i % 4 == 0 ? CORE : RED, p.x, p.y, p.z, right.x * side * 0.04, 0.018, right.z * side * 0.04);
        }
        for (int i = 0; i < 26; i++) { double a = i * Math.PI * 2 / 26.0; client.world.addParticle(CORE, origin.x + Math.cos(a) * 0.15, origin.y + Math.sin(a) * 0.12, origin.z, forward.x * 0.11, 0.025, forward.z * 0.11); }
    }
}
