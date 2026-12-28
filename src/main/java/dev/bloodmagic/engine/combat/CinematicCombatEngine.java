package dev.bloodmagic.engine.combat;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Tick-driven combat feedback coordinator.
 *
 * <p>This engine deliberately never changes Minecraft's global/server tick rate.
 * It exposes per-entity animation hitstop and decaying camera feedback for client
 * adapters to consume on their own render thread.</p>
 */
public final class CinematicCombatEngine {
    private final Map<UUID, Integer> entityHitstop = new HashMap<>();
    private float cameraShake;
    private int cameraShakeTicks;
    private int cameraShakeDuration;
    private int executionZoomTicks;
    private int executionZoomDuration;

    /** Requests a local animation freeze and an impact camera impulse. Safe on the owning game thread. */
    public void impact(UUID targetId, int hitstopTicks, float shakeIntensity, int shakeTicks,
                       boolean executionZoom) {
        if (targetId != null && hitstopTicks > 0) {
            entityHitstop.merge(targetId, hitstopTicks, Math::max);
        }
        if (shakeTicks > 0 && Float.isFinite(shakeIntensity)) {
            cameraShake = Math.max(cameraShake, clamp(shakeIntensity, 0.0F, 2.0F));
            cameraShakeTicks = Math.max(cameraShakeTicks, shakeTicks);
            cameraShakeDuration = Math.max(cameraShakeDuration, shakeTicks);
        }
        if (executionZoom) {
            executionZoomTicks = Math.max(executionZoomTicks, 4);
            executionZoomDuration = Math.max(executionZoomDuration, 4);
        }
    }

    /** Advance feedback by logical ticks; no executor, timer thread, or global time mutation. */
    public void tick() {
        Iterator<Map.Entry<UUID, Integer>> iterator = entityHitstop.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Integer> entry = iterator.next();
            int remaining = entry.getValue() - 1;
            if (remaining <= 0) iterator.remove();
            else entry.setValue(remaining);
        }
        if (cameraShakeTicks > 0) cameraShakeTicks--;
        if (cameraShakeTicks == 0) cameraShake = 0.0F;
        if (executionZoomTicks > 0) executionZoomTicks--;
    }

    public boolean isInHitstop(UUID entityId) {
        return entityId != null && entityHitstop.containsKey(entityId);
    }

    /** Animation adapters should use this scale; gameplay physics is never paused. */
    public float getAnimationTimeScale(UUID entityId) {
        return isInHitstop(entityId) ? 0.0F : 1.0F;
    }

    /** Current impulse amplitude, linearly decaying over its configured duration. */
    public float getCameraShakeIntensity() {
        if (cameraShakeTicks <= 0 || cameraShakeDuration <= 0) return 0.0F;
        return cameraShake * cameraShakeTicks / (float) cameraShakeDuration;
    }

    /** 0..1 pulse for a short execution zoom; the camera adapter owns the actual FOV. */
    public float getExecutionZoomProgress() {
        if (executionZoomTicks <= 0 || executionZoomDuration <= 0) return 0.0F;
        return 1.0F - executionZoomTicks / (float) executionZoomDuration;
    }

    public int getTrackedHitstopCount() { return entityHitstop.size(); }

    public void clear() {
        entityHitstop.clear();
        cameraShake = 0.0F;
        cameraShakeTicks = 0;
        cameraShakeDuration = 0;
        executionZoomTicks = 0;
        executionZoomDuration = 0;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }
}
