package dev.bloodmagic.client.model;

import dev.bloodmagic.engine.model.ModelGeometry;

public final class BloodThrallGeometry {
    private BloodThrallGeometry() {}
    public static ModelGeometry create() { return BloodMinionGeometry.load("blood_thrall"); }
}
