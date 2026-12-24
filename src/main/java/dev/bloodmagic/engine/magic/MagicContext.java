package dev.bloodmagic.engine.magic;

import dev.bloodmagic.engine.resource.ResourcePool;
import java.util.UUID;

/** Input data supplied to a magic operation by the game integration layer. */
public final class MagicContext {
    private final UUID casterId;
    private final ResourcePool resources;
    private final Object worldHandle;
    private final Object targetHandle;

    public MagicContext(UUID casterId, ResourcePool resources, Object worldHandle, Object targetHandle) {
        if (casterId == null || resources == null) throw new IllegalArgumentException("Caster and resource pool are required");
        this.casterId = casterId; this.resources = resources;
        this.worldHandle = worldHandle; this.targetHandle = targetHandle;
    }
    public UUID getCasterId() { return casterId; }
    public ResourcePool getResources() { return resources; }
    /** Opaque handle; interpreted only by the integration adapter. */
    public Object getWorldHandle() { return worldHandle; }
    /** Opaque handle; interpreted only by the integration adapter. */
    public Object getTargetHandle() { return targetHandle; }
}
