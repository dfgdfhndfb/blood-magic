package dev.bloodmagic.engine.ability;

import dev.bloodmagic.engine.resource.ResourcePool;
import java.util.UUID;

public final class AbilityContext {
    private final UUID ownerId;
    private final ResourcePool resources;
    private final Object worldHandle, targetHandle;
    public AbilityContext(UUID ownerId, ResourcePool resources, Object worldHandle, Object targetHandle) {
        if (ownerId == null || resources == null) throw new IllegalArgumentException("Owner and resources are required");
        this.ownerId = ownerId; this.resources = resources;
        this.worldHandle = worldHandle; this.targetHandle = targetHandle;
    }
    public UUID getOwnerId() { return ownerId; }
    public ResourcePool getResources() { return resources; }
    public Object getWorldHandle() { return worldHandle; }
    public Object getTargetHandle() { return targetHandle; }
}
