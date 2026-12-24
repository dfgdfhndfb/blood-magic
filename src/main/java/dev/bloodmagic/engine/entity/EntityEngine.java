package dev.bloodmagic.engine.entity;

import java.util.*;

public final class EntityEngine {
    private final Map<String, EntityBehavior> behaviors = new LinkedHashMap<String, EntityBehavior>();
    public void register(EntityBehavior behavior) {
        if (behavior == null || behavior.getId() == null || behavior.getId().trim().isEmpty())
            throw new IllegalArgumentException("A valid entity behavior is required");
        if (behaviors.containsKey(behavior.getId())) throw new IllegalArgumentException("Duplicate behavior: " + behavior.getId());
        behaviors.put(behavior.getId(), behavior);
    }
    public EntityBehavior get(String id) { return behaviors.get(id); }
    public Collection<String> getBehaviorIds() {
        return Collections.unmodifiableCollection(behaviors.keySet());
    }
}
