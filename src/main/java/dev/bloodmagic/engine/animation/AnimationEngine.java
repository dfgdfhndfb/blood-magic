package dev.bloodmagic.engine.animation;

import java.util.*;

/** Updates active animation players and enforces an optional active-player budget. */
public final class AnimationEngine {
    private final List<AnimationPlayer> players = new ArrayList<AnimationPlayer>();
    private int maxActivePlayers = 256;

    public AnimationPlayer play(AnimationClip clip, AnimationPlayer.Target target, boolean looping) {
        if (players.size() >= maxActivePlayers) return null;
        AnimationPlayer player = new AnimationPlayer(clip, target, looping);
        players.add(player);
        return player;
    }
    public void tick(double deltaTicks) {
        Iterator<AnimationPlayer> iterator = players.iterator();
        while (iterator.hasNext()) {
            AnimationPlayer player = iterator.next();
            player.tick(deltaTicks);
            if (player.isFinished()) iterator.remove();
        }
    }
    public void stopAll() {
        for (AnimationPlayer player : players) player.stop();
        players.clear();
    }
    public void setMaxActivePlayers(int limit) {
        if (limit < 0) throw new IllegalArgumentException("Animation limit cannot be negative");
        maxActivePlayers = limit;
        while (players.size() > limit) players.remove(players.size() - 1).stop();
    }
    public int getMaxActivePlayers() { return maxActivePlayers; }
    public int getActiveCount() { return players.size(); }
}
