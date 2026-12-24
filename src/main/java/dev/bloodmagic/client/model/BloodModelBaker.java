package dev.bloodmagic.client.model;

import dev.bloodmagic.engine.model.ModelGeometry;
import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelPartData;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;

import java.util.LinkedHashMap;
import java.util.Map;

/** Converts renderer-independent skeletal geometry into Minecraft's baked ModelPart tree. */
public final class BloodModelBaker {
    private BloodModelBaker() {}

    public static TexturedModelData bake(ModelGeometry geometry) {
        ModelData modelData = new ModelData();
        ModelPartData root = modelData.getRoot();
        Map<String, ModelPartData> bones = new LinkedHashMap<>();
        bones.put("root", root);

        for (ModelGeometry.Bone bone : geometry.bones()) {
            ModelPartData parent = bones.get(bone.parent());
            if (parent == null) throw new IllegalArgumentException("Parent must precede child bone: " + bone.id());
            ModelPartBuilder builder = ModelPartBuilder.create();
            for (ModelGeometry.Cube cube : bone.cubes()) {
                builder.uv(cube.u(), cube.v()).cuboid(cube.x(), cube.y(), cube.z(),
                        cube.width(), cube.height(), cube.depth(), new net.minecraft.client.model.Dilation(cube.dilation()));
            }
            ModelPartData part = parent.addChild(bone.id(), builder,
                    ModelTransform.of(bone.pivotX(), bone.pivotY(), bone.pivotZ(),
                            bone.rotationX(), bone.rotationY(), bone.rotationZ()));
            bones.put(bone.id(), part);
        }
        return TexturedModelData.of(modelData, geometry.textureWidth(), geometry.textureHeight());
    }
}
