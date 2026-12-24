package dev.bloodmagic.engine.animation;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class AnimationEngineTest {
    @Test
    void timelineSamplesChannelsAndDispatchesTimedEvents() {
        List<String> events = new ArrayList<String>();
        final double[] value = {0.0};
        AnimationClip clip = new AnimationClip.Builder("ritual.cast", 10)
                .keyframe("arm.rotation", 0, 0, Easing.LINEAR)
                .keyframe("arm.rotation", 10, 10, Easing.LINEAR)
                .event(5, "blood_pulse")
                .build();
        AnimationEngine engine = new AnimationEngine();
        engine.play(clip, new AnimationPlayer.Target() {
            public void apply(String channel, double sampled) { value[0] = sampled; }
            public void onEvent(String eventName) { events.add(eventName); }
        }, false);

        engine.tick(5);
        assertEquals(5.0, value[0], 0.0001);
        assertEquals(Collections.singletonList("blood_pulse"), events);
        engine.tick(5);
        assertEquals(0, engine.getActiveCount());
    }

    @Test
    void activePlayerLimitIsEnforced() {
        AnimationEngine engine = new AnimationEngine();
        engine.setMaxActivePlayers(0);
        AnimationClip clip = new AnimationClip.Builder("empty", 1).build();
        AnimationPlayer.Target target = new AnimationPlayer.Target() {
            public void apply(String channel, double value) { }
            public void onEvent(String eventName) { }
        };
        assertNull(engine.play(clip, target, false));
        assertEquals(0, engine.getActiveCount());
    }
}
