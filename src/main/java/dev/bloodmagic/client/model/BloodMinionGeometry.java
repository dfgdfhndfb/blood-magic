package dev.bloodmagic.client.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import dev.bloodmagic.engine.model.ModelGeometry;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Loads the same rig that the Blockbench generator exports. Coordinates are in model units. */
public final class BloodMinionGeometry {
    private BloodMinionGeometry() {}

    public static ModelGeometry load(String id) {
        String path = "/assets/bloodmagic/models/entity/" + id + "_rig.json";
        try (var stream = BloodMinionGeometry.class.getResourceAsStream(path)) {
            if (stream == null) throw new IllegalStateException("Missing " + path);
            JsonArray data = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonArray();
            List<ModelGeometry.Bone> bones = new ArrayList<>();
            for (var entry : data) {
                var bone = entry.getAsJsonObject();
                JsonArray p = bone.getAsJsonArray("pivot");
                JsonArray r = bone.getAsJsonArray("rotation");
                List<ModelGeometry.Cube> cubes = new ArrayList<>();
                for (var item : bone.getAsJsonArray("cubes")) {
                    var cube = item.getAsJsonObject();
                    JsonArray pos = cube.getAsJsonArray("pos"), size = cube.getAsJsonArray("size"), uv = cube.getAsJsonArray("uv");
                    cubes.add(new ModelGeometry.Cube(pos.get(0).getAsFloat(), pos.get(1).getAsFloat(),
                            pos.get(2).getAsFloat(), size.get(0).getAsFloat(), size.get(1).getAsFloat(),
                            size.get(2).getAsFloat(), uv.get(0).getAsInt(), uv.get(1).getAsInt(), 0));
                }
                bones.add(new ModelGeometry.Bone(bone.get("id").getAsString(), bone.get("parent").getAsString(),
                        p.get(0).getAsFloat(), p.get(1).getAsFloat(), p.get(2).getAsFloat(),
                        r.get(0).getAsFloat(), r.get(1).getAsFloat(), r.get(2).getAsFloat(), cubes));
            }
            return new ModelGeometry(id, 256, 256, bones);
        } catch (Exception e) {
            throw new IllegalStateException("Invalid minion rig " + id, e);
        }
    }
}
