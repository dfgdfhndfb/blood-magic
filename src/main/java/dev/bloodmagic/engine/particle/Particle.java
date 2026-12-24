package dev.bloodmagic.engine.particle;

import dev.bloodmagic.engine.math.Vec3;

/** Mutable simulation state; rendering belongs to a game-version adapter. */
public final class Particle {
    private Vec3 position, velocity;
    private final Vec3 acceleration;
    private final int lifetime, startColor, endColor;
    private final double drag, startSize, endSize;
    private double ageTicks;

    public Particle(Vec3 position, Vec3 velocity, Vec3 acceleration, int lifetime,
                    double drag, double startSize, double endSize, int startColor, int endColor) {
        if (position == null || velocity == null || acceleration == null)
            throw new IllegalArgumentException("Particle vectors cannot be null");
        if (lifetime <= 0) throw new IllegalArgumentException("Particle lifetime must be positive");
        this.position = position; this.velocity = velocity; this.acceleration = acceleration;
        this.lifetime = lifetime; this.drag = Vec3.clamp(drag, 0, 1);
        this.startSize = Math.max(0, startSize); this.endSize = Math.max(0, endSize);
        this.startColor = startColor; this.endColor = endColor;
    }
    void tick(double deltaTicks) {
        velocity = velocity.add(acceleration.multiply(deltaTicks));
        velocity = velocity.multiply(Math.pow(1.0 - drag, deltaTicks));
        position = position.add(velocity.multiply(deltaTicks));
        ageTicks += deltaTicks;
    }
    public boolean isAlive() { return ageTicks < lifetime; }
    public double getProgress() { return Vec3.clamp(ageTicks / lifetime, 0, 1); }
    public Vec3 getPosition() { return position; }
    public Vec3 getVelocity() { return velocity; }
    public int getAge() { return (int) Math.floor(ageTicks); }
    public double getAgeTicks() { return ageTicks; }
    public int getLifetime() { return lifetime; }
    public double getSize() { return startSize + (endSize - startSize) * getProgress(); }
    public double getAlpha() { return 1.0 - getProgress(); }
    public int getColor() {
        double t = getProgress();
        int a = channel(startColor >>> 24 & 255, endColor >>> 24 & 255, t);
        int r = channel(startColor >>> 16 & 255, endColor >>> 16 & 255, t);
        int g = channel(startColor >>> 8 & 255, endColor >>> 8 & 255, t);
        int b = channel(startColor & 255, endColor & 255, t);
        return a << 24 | r << 16 | g << 8 | b;
    }
    private int channel(int from, int to, double t) { return (int) Math.round(from + (to - from) * t); }
}
