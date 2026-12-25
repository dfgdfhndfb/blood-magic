package dev.bloodmagic.client.model;

import dev.bloodmagic.engine.model.ModelGeometry;

import java.util.List;

/** Broad, half-melted blood mass with a puddle skirt and three soft, uneven lobes. */
public final class BloodThrallGeometry {
    private BloodThrallGeometry() {}

    public static ModelGeometry create() {
        return new ModelGeometry("blood_thrall", 128, 128, List.of(
                new ModelGeometry.Bone("body", "root", 0, 24, 0, 0, 0, 0, List.of(
                        new ModelGeometry.Cube(-6.5F, -2.2F, -5.5F, 13.0F, 2.2F, 11.0F, 0, 0, 0.35F),
                        new ModelGeometry.Cube(-7.6F, -1.5F, -3.0F, 5.0F, 1.5F, 6.5F, 0, 32, 0.28F),
                        new ModelGeometry.Cube(2.6F, -1.6F, -4.0F, 4.9F, 1.6F, 7.0F, 32, 32, 0.28F),
                        new ModelGeometry.Cube(-3.8F, -1.4F, 3.2F, 7.6F, 1.4F, 4.2F, 64, 0, 0.22F),
                        new ModelGeometry.Cube(-5.2F, -5.0F, -4.4F, 10.4F, 4.0F, 8.8F, 0, 64, 0.75F),
                        new ModelGeometry.Cube(-3.8F, -6.7F, -3.5F, 7.6F, 3.8F, 7.0F, 64, 32, 0.75F),
                        new ModelGeometry.Cube(-2.8F, -5.2F, -6.0F, 5.6F, 2.4F, 3.0F, 96, 64, 0.25F))),
                new ModelGeometry.Bone("core", "body", 0.0F, -5.4F, -0.5F, 0, 0, 0, List.of(
                        new ModelGeometry.Cube(-1.8F, -1.6F, -1.7F, 3.6F, 2.4F, 3.5F, 96, 0, 0.45F),
                        new ModelGeometry.Cube(-1.1F, -2.5F, -1.0F, 2.2F, 1.7F, 2.0F, 96, 32, 0.25F))),
                new ModelGeometry.Bone("lobe_left", "body", -3.5F, -3.3F, 0.2F, 0, 0, -0.04F, List.of(
                        new ModelGeometry.Cube(-2.6F, -2.3F, -2.7F, 5.2F, 3.5F, 5.4F, 32, 64, 0.75F),
                        new ModelGeometry.Cube(-2.1F, -3.0F, -1.8F, 4.2F, 2.0F, 3.7F, 0, 96, 0.42F))),
                new ModelGeometry.Bone("lobe_right", "body", 3.3F, -3.0F, -0.3F, 0, 0, 0.05F, List.of(
                        new ModelGeometry.Cube(-2.4F, -2.9F, -2.8F, 4.8F, 3.7F, 5.6F, 32, 64, 0.72F),
                        new ModelGeometry.Cube(-1.6F, -1.7F, -3.4F, 3.2F, 1.9F, 3.8F, 64, 64, 0.35F))),
                new ModelGeometry.Bone("feeler_left", "body", -5.2F, -1.8F, -1.0F, 0, 0, -0.03F, List.of(
                        new ModelGeometry.Cube(-3.0F, -0.9F, -1.4F, 3.6F, 1.3F, 2.8F, 0, 96, 0.40F))),
                new ModelGeometry.Bone("feeler_right", "body", 5.0F, -1.7F, -0.2F, 0, 0, 0.03F, List.of(
                        new ModelGeometry.Cube(-0.5F, -0.9F, -1.5F, 3.7F, 1.3F, 3.0F, 0, 96, 0.40F))),
                new ModelGeometry.Bone("rear_drip", "body", 0.0F, -1.3F, 5.0F, 0.0F, 0.0F, 0.0F, List.of(
                        new ModelGeometry.Cube(-1.8F, -1.2F, -0.8F, 3.6F, 1.6F, 3.2F, 96, 64, 0.42F)))
        ));
    }
}
