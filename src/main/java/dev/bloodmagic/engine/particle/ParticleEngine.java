package dev.bloodmagic.engine.particle;

import java.util.*;

/** Version-independent particle simulation and particle-count budget. */
public final class ParticleEngine {
    private final List<Particle> particles = new ArrayList<Particle>();
    private int maxParticles;
    private boolean enabled = true;

    public ParticleEngine(int maxParticles) { setMaxParticles(maxParticles); }
    public void emit(Particle particle) {
        if (!enabled || particle == null || maxParticles == 0 || particles.size() >= maxParticles) return;
        particles.add(particle);
    }
    public void tick(double deltaTicks) {
        if (!enabled || deltaTicks <= 0) return;
        Iterator<Particle> iterator = particles.iterator();
        while (iterator.hasNext()) {
            Particle particle = iterator.next();
            particle.tick(deltaTicks);
            if (!particle.isAlive()) iterator.remove();
        }
    }
    public void clear() { particles.clear(); }
    public void setMaxParticles(int maxParticles) {
        if (maxParticles < 0) throw new IllegalArgumentException("Particle limit cannot be negative");
        this.maxParticles = maxParticles;
        while (particles.size() > maxParticles) particles.remove(particles.size() - 1);
    }
    public int getMaxParticles() { return maxParticles; }
    public int getParticleCount() { return particles.size(); }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public boolean isEnabled() { return enabled; }
    /** Read-only list view for render adapters. */
    public List<Particle> getParticles() { return Collections.unmodifiableList(particles); }
}
