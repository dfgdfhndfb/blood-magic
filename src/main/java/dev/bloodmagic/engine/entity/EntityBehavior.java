package dev.bloodmagic.engine.entity;

/** Behavior hook for an entity controlled by the eventual game adapter. */
public interface EntityBehavior {
    String getId();
    void onSpawn(Object entityHandle);
    void tick(Object entityHandle);
    void onRemoved(Object entityHandle);
}
