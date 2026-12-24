package dev.bloodmagic.engine.particle;

import dev.bloodmagic.engine.math.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ParticleEngineTest {
    @Test
    void particleInterpolatesSizeAndExpires() {
        ParticleEngine engine = new ParticleEngine(8);
        Particle particle = new Particle(
                Vec3.ZERO, new Vec3(1, 0, 0), Vec3.ZERO,
                10, 0, 1, 3, 0xFFFF0000, 0xFF0000FF
        );
        engine.emit(particle);
        engine.tick(5);
        assertEquals(2.0, particle.getSize(), 0.0001);
        assertEquals(0.5, particle.getAlpha(), 0.0001);
        assertEquals(5.0, particle.getPosition().x, 0.0001);
        engine.tick(5);
        assertEquals(0, engine.getParticleCount());
    }

    @Test
    void particleBudgetRejectsOverflow() {
        ParticleEngine engine = new ParticleEngine(1);
        Particle first = new Particle(Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, 20, 0, 1, 1, -1, -1);
        Particle second = new Particle(Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, 20, 0, 1, 1, -1, -1);
        engine.emit(first);
        engine.emit(second);
        assertEquals(1, engine.getParticleCount());
    }
}
