package dev.bloodmagic.client.model;

import dev.bloodmagic.engine.model.ModelGeometry;

import java.util.List;

/** Low, half-melted blood ooze with a broad puddle skirt and uneven gelatinous lobes. */
public final class BloodThrallGeometry {
    private BloodThrallGeometry() {}

    public static ModelGeometry create() {
        return new ModelGeometry("blood_thrall", 128, 128, List.of(
                new ModelGeometry.Bone("body", "root", 0, 24, 0, 0, 0, 0, List.of(
                        new ModelGeometry.Cube(-7.5F, -7.0F, -6.5F, 15, 6.0F, 13, 0, 0, 0.75F),
                        new ModelGeometry.Cube(-8.0F, -3.0F, -7.5F, 16, 3.0F, 15, 0, 32, 0.55F),
                        new ModelGeometry.Cube(-5.5F, -9.0F, -3.5F, 11, 6.5F, 9, 64, 0, 0.75F),
                        new ModelGeometry.Cube(-4.0F, -7.0F, 3.0F, 8, 4.5F, 5, 64, 32, 0.55F),
                        new ModelGeometry.Cube(-7.0F, -4.5F, -5.0F, 3.5F, 2.5F, 4, 0, 64, 0.45F),
                        new ModelGeometry.Cube(3.5F, -4.0F, 1.5F, 4.0F, 2.2F, 4.5F, 32, 64, 0.4F))),
                new ModelGeometry.Bone("core", "body", 0, -5.0F, -1.2F, 0, 0, 0, List.of(
                        new ModelGeometry.Cube(-2.3F, -2.0F, -2.0F, 4.6F, 4.0F, 3.4F, 96, 0, 0.2F),
                        new ModelGeometry.Cube(-1.4F, -3.0F, -1.2F, 2.8F, 2.2F, 2.4F, 96, 32, 0.1F))),
                new ModelGeometry.Bone("lobe_left", "body", -4.2F, -3.0F, 0.8F, 0, 0, -0.08F, List.of(
                        new ModelGeometry.Cube(-2.4F, -3.0F, -3.0F, 4.8F, 4.0F, 6.0F, 32, 64, 0.75F),
                        new ModelGeometry.Cube(-3.0F, -1.5F, -1.5F, 2.8F, 2.4F, 3.2F, 64, 64, 0.45F))),
                new ModelGeometry.Bone("lobe_right", "body", 4.0F, -2.5F, -0.2F, 0, 0, 0.1F, List.of(
                        new ModelGeometry.Cube(-2.2F, -3.4F, -3.0F, 4.4F, 4.4F, 6.2F, 32, 64, 0.8F),
                        new ModelGeometry.Cube(0.2F, -2.0F, -0.8F, 2.4F, 2.6F, 3.0F, 64, 64, 0.45F))),
                new ModelGeometry.Bone("feeler_left", "body", -6.0F, -2.0F, -1.0F, 0, 0, -0.08F, List.of(
                        new ModelGeometry.Cube(-4.8F, -1.0F, -1.1F, 5.3F, 2.2F, 2.2F, 64, 64, 0.35F),
                        new ModelGeometry.Cube(-5.2F, -0.3F, -0.8F, 2.0F, 2.0F, 1.6F, 96, 64, 0.25F))),
                new ModelGeometry.Bone("feeler_right", "body", 6.0F, -2.0F, -1.2F, 0, 0, 0.08F, List.of(
                        new ModelGeometry.Cube(-0.5F, -1.0F, -1.1F, 5.3F, 2.2F, 2.2F, 64, 64, 0.35F),
                        new ModelGeometry.Cube(3.2F, -0.3F, -0.8F, 2.0F, 2.0F, 1.6F, 96, 64, 0.25F))),
                new ModelGeometry.Bone("rear_drip", "body", 0.0F, -1.7F, 6.0F, 0.0F, 0.0F, 0.0F, List.of(
                        new ModelGeometry.Cube(-2.0F, -1.8F, -1.0F, 4.0F, 2.4F, 3.0F, 96, 64, 0.3F)))
        ));
    }
}
