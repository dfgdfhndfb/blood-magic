package dev.bloodmagic.engine.texture;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Central material and texture-atlas registry used by all custom model renderers. */
public final class BloodTextureEngine {
    private final Map<String, BloodTextureMaterial> materials = new LinkedHashMap<>();

    public void register(BloodTextureMaterial material) {
        if (material == null) throw new IllegalArgumentException("Material is required");
        if (materials.putIfAbsent(material.id(), material) != null)
            throw new IllegalArgumentException("Duplicate material: " + material.id());
    }

    public BloodTextureMaterial get(String id) { return materials.get(id); }
    public BloodTextureMaterial require(String id) {
        BloodTextureMaterial material = get(id);
        if (material == null) throw new IllegalArgumentException("Unknown blood material: " + id);
        return material;
    }
    public Collection<String> getMaterialIds() { return Collections.unmodifiableSet(materials.keySet()); }
}
