package dev.bloodmagic.engine.resource;

/** Identifier and display metadata for a resource tracked by the engine. */
public final class ResourceType {
    private final String id;
    public ResourceType(String id) {
        if (id == null || id.trim().isEmpty()) throw new IllegalArgumentException("Resource id is required");
        this.id = id;
    }
    public String getId() { return id; }
    @Override public boolean equals(Object other) {
        return other instanceof ResourceType && id.equals(((ResourceType) other).id);
    }
    @Override public int hashCode() { return id.hashCode(); }
    @Override public String toString() { return id; }
}
