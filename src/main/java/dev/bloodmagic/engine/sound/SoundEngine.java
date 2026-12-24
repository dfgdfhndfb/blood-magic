package dev.bloodmagic.engine.sound;

import java.util.*;

/** Routes logical sound cues to a platform-specific audio backend. */
public final class SoundEngine {
    public interface Backend { void play(String soundId, Object source, float volume, float pitch); }
    private final Backend backend;
    private final Set<String> registered = new HashSet<String>();
    public SoundEngine(Backend backend) {
        if (backend == null) throw new IllegalArgumentException("Sound backend is required");
        this.backend = backend;
    }
    public void register(String soundId) {
        if (soundId == null || soundId.trim().isEmpty()) throw new IllegalArgumentException("Sound id is required");
        registered.add(soundId);
    }
    public boolean play(String soundId, Object source, float volume, float pitch) {
        if (!registered.contains(soundId)) return false;
        backend.play(soundId, source, Math.max(0, volume), Math.max(0.01f, pitch));
        return true;
    }
}
