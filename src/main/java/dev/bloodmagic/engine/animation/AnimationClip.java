package dev.bloodmagic.engine.animation;

import java.util.*;

/** Immutable animation timeline. Time is measured in ticks; channel values are scalar. */
public final class AnimationClip {
    public static final class Keyframe {
        public final double time, value;
        public final Easing easing;
        public Keyframe(double time, double value, Easing easing) {
            if (time < 0) throw new IllegalArgumentException("Keyframe time cannot be negative");
            this.time = time; this.value = value; this.easing = easing == null ? Easing.LINEAR : easing;
        }
    }
    public static final class Event {
        public final double time;
        public final String name;
        public Event(double time, String name) {
            if (time < 0) throw new IllegalArgumentException("Event time cannot be negative");
            if (name == null || name.trim().isEmpty()) throw new IllegalArgumentException("Event name is required");
            this.time = time; this.name = name;
        }
    }

    private final String id;
    private final double duration;
    private final Map<String, List<Keyframe>> channels;
    private final List<Event> events;

    private AnimationClip(Builder builder) {
        if (builder.duration <= 0) throw new IllegalArgumentException("Animation duration must be positive");
        id = builder.id; duration = builder.duration;
        Map<String, List<Keyframe>> copied = new LinkedHashMap<String, List<Keyframe>>();
        for (Map.Entry<String, List<Keyframe>> entry : builder.channels.entrySet()) {
            List<Keyframe> frames = new ArrayList<Keyframe>(entry.getValue());
            Collections.sort(frames, new Comparator<Keyframe>() {
                public int compare(Keyframe a, Keyframe b) { return Double.compare(a.time, b.time); }
            });
            copied.put(entry.getKey(), Collections.unmodifiableList(frames));
        }
        channels = Collections.unmodifiableMap(copied);
        List<Event> sorted = new ArrayList<Event>(builder.events);
        Collections.sort(sorted, new Comparator<Event>() {
            public int compare(Event a, Event b) { return Double.compare(a.time, b.time); }
        });
        events = Collections.unmodifiableList(sorted);
    }
    public String getId() { return id; }
    public double getDuration() { return duration; }
    public Map<String, List<Keyframe>> getChannels() { return channels; }
    public List<Event> getEvents() { return events; }

    public static final class Builder {
        private final String id;
        private final double duration;
        private final Map<String, List<Keyframe>> channels = new LinkedHashMap<String, List<Keyframe>>();
        private final List<Event> events = new ArrayList<Event>();
        public Builder(String id, double duration) {
            if (id == null || id.trim().isEmpty()) throw new IllegalArgumentException("Animation id is required");
            this.id = id; this.duration = duration;
        }
        public Builder keyframe(String channel, double time, double value, Easing easing) {
            if (channel == null || channel.trim().isEmpty()) throw new IllegalArgumentException("Channel is required");
            if (time > duration) throw new IllegalArgumentException("Keyframe exceeds clip duration");
            List<Keyframe> frames = channels.get(channel);
            if (frames == null) { frames = new ArrayList<Keyframe>(); channels.put(channel, frames); }
            frames.add(new Keyframe(time, value, easing));
            return this;
        }
        public Builder event(double time, String name) {
            if (time > duration) throw new IllegalArgumentException("Event exceeds clip duration");
            events.add(new Event(time, name)); return this;
        }
        public AnimationClip build() { return new AnimationClip(this); }
    }
}
