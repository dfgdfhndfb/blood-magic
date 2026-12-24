package dev.bloodmagic.engine.math;

/** Immutable three-dimensional vector used by the engine core. */
public final class Vec3 {
    public static final Vec3 ZERO = new Vec3(0.0, 0.0, 0.0);
    public final double x, y, z;

    public Vec3(double x, double y, double z) {
        this.x = x; this.y = y; this.z = z;
    }
    public Vec3 add(Vec3 other) { return new Vec3(x + other.x, y + other.y, z + other.z); }
    public Vec3 multiply(double scalar) { return new Vec3(x * scalar, y * scalar, z * scalar); }
    public Vec3 lerp(Vec3 target, double alpha) {
        double t = clamp(alpha, 0.0, 1.0);
        return new Vec3(x + (target.x - x) * t, y + (target.y - y) * t, z + (target.z - z) * t);
    }
    public double lengthSquared() { return x * x + y * y + z * z; }
    public static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
