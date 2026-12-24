package dev.bloodmagic.engine.model;

import java.util.List;
import java.util.Objects;

/** Renderer-independent skeletal mesh description. Coordinates use Minecraft model units. */
public record ModelGeometry(String id, int textureWidth, int textureHeight, List<Bone> bones) {
    public ModelGeometry {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Geometry id is required");
        if (textureWidth <= 0 || textureHeight <= 0) throw new IllegalArgumentException("Texture dimensions must be positive");
        bones = List.copyOf(Objects.requireNonNull(bones, "bones"));
        if (bones.isEmpty()) throw new IllegalArgumentException("A geometry needs at least one bone");
    }

    public record Bone(String id, String parent, float pivotX, float pivotY, float pivotZ,
                       float rotationX, float rotationY, float rotationZ, List<Cube> cubes) {
        public Bone {
            if (id == null || id.isBlank() || "root".equals(id)) throw new IllegalArgumentException("Invalid bone id");
            parent = parent == null ? "root" : parent;
            cubes = List.copyOf(cubes == null ? List.of() : cubes);
        }
    }

    public record Cube(float x, float y, float z, float width, float height, float depth,
                       int u, int v, float dilation) {
        public Cube {
            if (width <= 0 || height <= 0 || depth <= 0) throw new IllegalArgumentException("Cube dimensions must be positive");
        }
    }
}
