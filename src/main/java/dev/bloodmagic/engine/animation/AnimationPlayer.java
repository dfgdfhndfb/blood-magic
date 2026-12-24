package dev.bloodmagic.engine.animation;

import java.util.*;

/** Runtime playback state for one animation clip. */
public final class AnimationPlayer {
    public interface Target {
        void apply(String channel, double value);
        void onEvent(String eventName);
    }
    private final AnimationClip clip;
    private final Target target;
    private final Set<Integer> firedEvents = new HashSet<Integer>();
    private double time, speed = 1.0;
    private boolean playing = true, looping, finished;

    public AnimationPlayer(AnimationClip clip, Target target, boolean looping) {
        if (clip == null || target == null) throw new IllegalArgumentException("Clip and target are required");
        this.clip = clip; this.target = target; this.looping = looping;
        applyChannels();
        dispatchEvents(-1.0, 0.0);
    }
    public void tick(double deltaTicks) {
        if (!playing || finished || deltaTicks <= 0) return;
        double previous = time;
        double next = time + deltaTicks * speed;
        if (looping && next >= clip.getDuration()) {
            dispatchEvents(previous, clip.getDuration());
            next %= clip.getDuration();
            firedEvents.clear();
            dispatchEvents(-1.0, next);
        } else {
            if (!looping) next = Math.min(next, clip.getDuration());
            dispatchEvents(previous, next);
        }
        time = next;
        applyChannels();
        if (!looping && time >= clip.getDuration()) {
            playing = false;
            finished = true;
        }
    }
    private void dispatchEvents(double fromExclusive, double toInclusive) {
        List<AnimationClip.Event> events = clip.getEvents();
        for (int i = 0; i < events.size(); i++) {
            AnimationClip.Event event = events.get(i);
            if (!firedEvents.contains(i) && event.time > fromExclusive && event.time <= toInclusive) {
                target.onEvent(event.name);
                firedEvents.add(i);
            }
        }
    }
    private void applyChannels() {
        for (Map.Entry<String, List<AnimationClip.Keyframe>> entry : clip.getChannels().entrySet()) {
            if (!entry.getValue().isEmpty()) target.apply(entry.getKey(), sample(entry.getValue(), time));
        }
    }
    private double sample(List<AnimationClip.Keyframe> frames, double at) {
        if (at <= frames.get(0).time) return frames.get(0).value;
        for (int i = 1; i < frames.size(); i++) {
            AnimationClip.Keyframe left = frames.get(i - 1), right = frames.get(i);
            if (at <= right.time) {
                double span = right.time - left.time;
                if (span <= 0) return right.value;
                double p = Math.max(0, Math.min(1, (at - left.time) / span));
                double eased = left.easing.apply(p);
                return left.value + (right.value - left.value) * eased;
            }
        }
        return frames.get(frames.size() - 1).value;
    }
    public void play() {
        if (finished) {
            time = 0.0;
            firedEvents.clear();
            applyChannels();
            dispatchEvents(-1.0, 0.0);
        }
        finished = false;
        playing = true;
    }
    public void pause() { playing = false; }
    public void stop() {
        playing = false; finished = true; time = 0.0;
        firedEvents.clear(); applyChannels();
    }
    public void setSpeed(double speed) {
        if (speed < 0) throw new IllegalArgumentException("Speed cannot be negative");
        this.speed = speed;
    }
    public void setLooping(boolean looping) { this.looping = looping; }
    public boolean isPlaying() { return playing && !finished; }
    public boolean isFinished() { return finished; }
    public double getTime() { return time; }
    public AnimationClip getClip() { return clip; }
}
