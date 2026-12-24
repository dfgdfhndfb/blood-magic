package dev.bloodmagic.engine.config;

/** Small mutable configuration object with conservative defaults. */
public final class EngineConfig {
    private int maxParticles = 2048;
    private int maxActiveAnimations = 256;
    private boolean particlesEnabled = true;
    private boolean visualEffectsEnabled = true;

    public int getMaxParticles() { return maxParticles; }
    public void setMaxParticles(int value) {
        if (value < 0) throw new IllegalArgumentException("Particle limit cannot be negative");
        maxParticles = value;
    }
    public int getMaxActiveAnimations() { return maxActiveAnimations; }
    public void setMaxActiveAnimations(int value) {
        if (value < 0) throw new IllegalArgumentException("Animation limit cannot be negative");
        maxActiveAnimations = value;
    }
    public boolean areParticlesEnabled() { return particlesEnabled; }
    public void setParticlesEnabled(boolean value) { particlesEnabled = value; }
    public boolean areVisualEffectsEnabled() { return visualEffectsEnabled; }
    public void setVisualEffectsEnabled(boolean value) { visualEffectsEnabled = value; }
}
