package dev.bloodmagic.engine.model;

/** Connects a skeletal geometry to a material and rendering profile. */
public record BloodModelDefinition(String id, String geometryId, String materialId,
                                   float shadowRadius, float scale) {
    public BloodModelDefinition {
        if (id == null || id.isBlank() || geometryId == null || geometryId.isBlank()
                || materialId == null || materialId.isBlank()) {
            throw new IllegalArgumentException("Model, geometry and material ids are required");
        }
        if (shadowRadius < 0 || scale <= 0) throw new IllegalArgumentException("Invalid model render profile");
    }
}
