package dev.bloodmagic.engine.model;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Registry and validation layer for reusable skeletal meshes and model render profiles. */
public final class BloodModelEngine {
    private final Map<String, ModelGeometry> geometries = new LinkedHashMap<>();
    private final Map<String, BloodModelDefinition> models = new LinkedHashMap<>();

    public void registerGeometry(ModelGeometry geometry) {
        if (geometry == null) throw new IllegalArgumentException("Geometry is required");
        if (geometries.putIfAbsent(geometry.id(), geometry) != null)
            throw new IllegalArgumentException("Duplicate geometry: " + geometry.id());
        for (ModelGeometry.Bone bone : geometry.bones()) {
            if (!"root".equals(bone.parent()) && geometry.bones().stream().noneMatch(parent -> parent.id().equals(bone.parent()))) {
                geometries.remove(geometry.id());
                throw new IllegalArgumentException("Missing parent bone " + bone.parent() + " for " + bone.id());
            }
        }
    }

    public void registerModel(BloodModelDefinition model) {
        if (model == null) throw new IllegalArgumentException("Model definition is required");
        if (!geometries.containsKey(model.geometryId()))
            throw new IllegalArgumentException("Unknown geometry: " + model.geometryId());
        if (models.putIfAbsent(model.id(), model) != null)
            throw new IllegalArgumentException("Duplicate model: " + model.id());
    }

    public ModelGeometry getGeometry(String id) { return geometries.get(id); }
    public BloodModelDefinition getModel(String id) { return models.get(id); }
    public Collection<String> getModelIds() { return Collections.unmodifiableSet(models.keySet()); }
    public Collection<String> getGeometryIds() { return Collections.unmodifiableSet(geometries.keySet()); }
}
