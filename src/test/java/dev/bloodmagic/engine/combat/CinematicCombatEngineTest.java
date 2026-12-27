package dev.bloodmagic.engine.combat;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CinematicCombatEngineTest {
    @Test
    void hitstopIsLocalAndExpiresWithoutPausingGameplay() {
        CinematicCombatEngine engine = new CinematicCombatEngine();
        UUID target = UUID.randomUUID();
        UUID other = UUID.randomUUID();

        engine.impact(target, 3, 0.5F, 4, false);

        assertTrue(engine.isInHitstop(target));
        assertFalse(engine.isInHitstop(other));
        assertEquals(0.0F, engine.getAnimationTimeScale(target));
        assertEquals(1.0F, engine.getAnimationTimeScale(other));

        engine.tick();
        engine.tick();
        assertTrue(engine.isInHitstop(target));
        engine.tick();
        assertFalse(engine.isInHitstop(target));
    }

    @Test
    void overlappingImpactsKeepLongestHitstopAndStrongestShake() {
        CinematicCombatEngine engine = new CinematicCombatEngine();
        UUID target = UUID.randomUUID();

        engine.impact(target, 2, 0.25F, 2, false);
        engine.impact(target, 5, 0.8F, 5, true);

        assertEquals(1, engine.getTrackedHitstopCount());
        assertEquals(0.8F, engine.getCameraShakeIntensity(), 0.0001F);
        assertTrue(engine.getExecutionZoomProgress() >= 0.0F);
        for (int i = 0; i < 5; i++) engine.tick();
        assertFalse(engine.isInHitstop(target));
        assertEquals(0.0F, engine.getCameraShakeIntensity());
    }

    @Test
    void invalidShakeValuesAreIgnoredAndClearResetsState() {
        CinematicCombatEngine engine = new CinematicCombatEngine();
        engine.impact(UUID.randomUUID(), 1, Float.NaN, 3, true);
        assertEquals(0.0F, engine.getCameraShakeIntensity());
        engine.clear();
        assertEquals(0, engine.getTrackedHitstopCount());
        assertEquals(0.0F, engine.getExecutionZoomProgress());
    }
}
