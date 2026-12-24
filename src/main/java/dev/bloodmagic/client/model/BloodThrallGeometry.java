package dev.bloodmagic.client.model;

import dev.bloodmagic.engine.model.ModelGeometry;

import java.util.List;

/** Detailed segmented mesh for the first summoned creature: a towering blood-forged thrall. */
public final class BloodThrallGeometry {
    private BloodThrallGeometry() {}

    public static ModelGeometry create() {
        return new ModelGeometry("blood_thrall", 128, 128, List.of(
                new ModelGeometry.Bone("torso", "root", 0, 10, 0, 0, 0, 0, List.of(
                        new ModelGeometry.Cube(-4.5F, -9, -2.8F, 9, 12, 5.6F, 0, 0, 0.25F),
                        new ModelGeometry.Cube(-3.5F, -8, -3.5F, 7, 10, 1.2F, 0, 20, 0.08F))),
                new ModelGeometry.Bone("chest_core", "torso", 0, -5, -3.0F, 0, 0, 0, List.of(
                        new ModelGeometry.Cube(-2.0F, -2.2F, -0.8F, 4, 4, 1.5F, 28, 0, 0.12F))),
                new ModelGeometry.Bone("rib_left", "torso", 0, -5, -2.9F, 0, 0, -0.12F, List.of(
                        new ModelGeometry.Cube(-4.2F, -2, -0.7F, 2.8F, 1, 1.0F, 28, 12, 0.06F),
                        new ModelGeometry.Cube(-3.6F, 0, -0.7F, 2.4F, 1, 1.0F, 28, 12, 0.06F),
                        new ModelGeometry.Cube(-2.8F, 2, -0.7F, 1.8F, 1, 1.0F, 28, 12, 0.06F))),
                new ModelGeometry.Bone("rib_right", "torso", 0, -5, -2.9F, 0, 0, 0.12F, List.of(
                        new ModelGeometry.Cube(1.4F, -2, -0.7F, 2.8F, 1, 1.0F, 28, 12, 0.06F),
                        new ModelGeometry.Cube(1.2F, 0, -0.7F, 2.4F, 1, 1.0F, 28, 12, 0.06F),
                        new ModelGeometry.Cube(1.0F, 2, -0.7F, 1.8F, 1, 1.0F, 28, 12, 0.06F))),
                new ModelGeometry.Bone("head", "torso", 0, -9, 0, 0, 0, 0, List.of(
                        new ModelGeometry.Cube(-3.5F, -7, -3.2F, 7, 7, 6.4F, 0, 38, 0.12F),
                        new ModelGeometry.Cube(-2.7F, -1.3F, -4.0F, 5.4F, 2, 1.6F, 28, 26, 0.08F))),
                new ModelGeometry.Bone("jaw", "head", 0, -1, -3.2F, 0.08F, 0, 0, List.of(
                        new ModelGeometry.Cube(-2.3F, -0.1F, -0.5F, 4.6F, 1.7F, 1.4F, 52, 0, 0.08F))),
                new ModelGeometry.Bone("horn_left", "head", -2.4F, -5.8F, 0, 0, 0, -0.42F, List.of(
                        new ModelGeometry.Cube(-1.1F, -4.8F, -0.8F, 2, 5, 2, 52, 8, 0.0F))),
                new ModelGeometry.Bone("horn_right", "head", 2.4F, -5.8F, 0, 0, 0, 0.42F, List.of(
                        new ModelGeometry.Cube(-0.9F, -4.8F, -0.8F, 2, 5, 2, 52, 8, 0.0F))),
                new ModelGeometry.Bone("shoulder_left", "torso", -4.3F, -7.0F, 0, 0, 0, -0.08F, List.of(
                        new ModelGeometry.Cube(-2.3F, -1.5F, -2.7F, 4.5F, 4, 5.4F, 72, 0, 0.2F),
                        new ModelGeometry.Cube(-2.8F, -2.0F, -1.4F, 3, 2, 2.8F, 72, 16, 0.0F))),
                new ModelGeometry.Bone("arm_left", "shoulder_left", -1.7F, 1.2F, 0, 0, 0, -0.05F, List.of(
                        new ModelGeometry.Cube(-1.5F, 0, -2.0F, 3, 7, 4, 0, 56, 0.14F),
                        new ModelGeometry.Cube(-1.2F, 5.5F, -1.6F, 2.4F, 3, 3.2F, 16, 56, 0.08F))),
                new ModelGeometry.Bone("claw_left", "arm_left", 0, 8.2F, 0, 0, 0, 0, List.of(
                        new ModelGeometry.Cube(-1.8F, 0, -1.7F, 3.6F, 2.5F, 3.4F, 32, 56, 0.0F),
                        new ModelGeometry.Cube(-1.4F, 1.8F, -1.4F, 0.9F, 2.4F, 1, 46, 56, 0.0F),
                        new ModelGeometry.Cube(0.5F, 1.8F, -1.4F, 0.9F, 2.4F, 1, 46, 56, 0.0F))),
                new ModelGeometry.Bone("shoulder_right", "torso", 4.3F, -7.0F, 0, 0, 0, 0.08F, List.of(
                        new ModelGeometry.Cube(-2.2F, -1.5F, -2.7F, 4.5F, 4, 5.4F, 72, 0, 0.2F),
                        new ModelGeometry.Cube(-0.2F, -2.0F, -1.4F, 3, 2, 2.8F, 72, 16, 0.0F))),
                new ModelGeometry.Bone("arm_right", "shoulder_right", 1.7F, 1.2F, 0, 0, 0, 0.05F, List.of(
                        new ModelGeometry.Cube(-1.5F, 0, -2.0F, 3, 7, 4, 0, 56, 0.14F),
                        new ModelGeometry.Cube(-1.2F, 5.5F, -1.6F, 2.4F, 3, 3.2F, 16, 56, 0.08F))),
                new ModelGeometry.Bone("claw_right", "arm_right", 0, 8.2F, 0, 0, 0, 0, List.of(
                        new ModelGeometry.Cube(-1.8F, 0, -1.7F, 3.6F, 2.5F, 3.4F, 32, 56, 0.0F),
                        new ModelGeometry.Cube(-1.4F, 1.8F, -1.4F, 0.9F, 2.4F, 1, 46, 56, 0.0F),
                        new ModelGeometry.Cube(0.5F, 1.8F, -1.4F, 0.9F, 2.4F, 1, 46, 56, 0.0F))),
                new ModelGeometry.Bone("leg_left", "torso", -2.0F, 2.0F, 0, 0, 0, 0, List.of(
                        new ModelGeometry.Cube(-1.9F, 0, -2.2F, 3.8F, 7, 4.4F, 56, 56, 0.12F),
                        new ModelGeometry.Cube(-2.0F, 5.8F, -3.0F, 4.0F, 2.2F, 5.5F, 72, 24, 0.12F))),
                new ModelGeometry.Bone("leg_right", "torso", 2.0F, 2.0F, 0, 0, 0, 0, List.of(
                        new ModelGeometry.Cube(-1.9F, 0, -2.2F, 3.8F, 7, 4.4F, 56, 56, 0.12F),
                        new ModelGeometry.Cube(-2.0F, 5.8F, -3.0F, 4.0F, 2.2F, 5.5F, 72, 24, 0.12F))),
                new ModelGeometry.Bone("back_spikes", "torso", 0, -7, 2.6F, 0, 0, 0, List.of(
                        new ModelGeometry.Cube(-3.2F, -2.0F, 0, 1.6F, 4, 3, 100, 0, 0),
                        new ModelGeometry.Cube(-0.8F, -3.0F, 0, 1.6F, 5, 3, 100, 0, 0),
                        new ModelGeometry.Cube(1.6F, -2.0F, 0, 1.6F, 4, 3, 100, 0, 0)))
        ));
    }
}
