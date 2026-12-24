package dev.bloodmagic.engine.animation;

import java.util.*;

/** Updates active animation players. Call tick once per simulation step. */
public final class AnimationEngine {
    private final List<AnimationPlayer> players = new ArrayList<AnimationPlayer>();
    public AnimationPlayer play(AnimationClip clip, AnimationPlayer.Target target, boolean looping) {
        AnimationPlayer player = new AnimationPlayer(clip, target, looping);
        players.add(player); return player;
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
    public int getActiveCount() { return players.size(); }
}
