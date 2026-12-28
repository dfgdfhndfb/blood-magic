package dev.bloodmagic.client.mesh;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import dev.bloodmagic.client.model.BloodMinionGeometry;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Indexed, textured polygon meshes attached to an animated Minecraft skeleton.
 * Vertex layout is position (model units), normal, normalized UV. Faces have
 * three or four indices. Triangles are submitted as degenerate quads because
 * the entity render layers use Minecraft's quad primitive.
 */
public final class PolygonRig {
    private record Mesh(float[][] vertices, int[][] faces, int[][] glow) {}
    private record Bone(String id, String parent, Mesh mesh) {}
    private static final Map<String, List<Bone>> CACHE = new ConcurrentHashMap<>();
    private final List<Node> roots;

    private record Node(ModelPart part, Mesh mesh, List<Node> children) {}

    public static PolygonRig bind(String id, ModelPart skeleton) {
        return new PolygonRig(CACHE.computeIfAbsent(id, PolygonRig::load), skeleton);
    }

    private PolygonRig(List<Bone> bones, ModelPart skeleton) {
        Map<String, List<Node>> children = new LinkedHashMap<>();
        // Bind transforms in parent order, then assemble the tree backwards.
        Map<String, ModelPart> parts = new LinkedHashMap<>();
        parts.put("root", skeleton);
        for (Bone bone : bones) {
            ModelPart parent = parts.get(bone.parent);
            if (parent == null) throw new IllegalArgumentException("Unknown parent " + bone.parent);
            parts.put(bone.id, parent.getChild(bone.id));
        }
        for (int i = bones.size()-1; i >= 0; i--) {
            Bone bone = bones.get(i);
            Node node = new Node(parts.get(bone.id), bone.mesh,
                    List.copyOf(children.getOrDefault(bone.id, List.of())));
            children.computeIfAbsent(bone.parent, key -> new ArrayList<>()).add(node);
        }
        roots = List.copyOf(children.getOrDefault("root", List.of()));
    }

    private static List<Bone> load(String id) {
        String path = "/assets/bloodmagic/meshes/" + id + ".json";
        try (var stream = PolygonRig.class.getResourceAsStream(path)) {
            if (stream == null) throw new IllegalStateException("Missing " + path);
            var object = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            List<Bone> bones = new ArrayList<>();
            for (var bone : BloodMinionGeometry.load(id).bones()) {
                Mesh mesh = null;
                if (object.has(bone.id())) {
                    var data = object.getAsJsonObject(bone.id());
                    JsonArray vs = data.getAsJsonArray("vertices"), fs = data.getAsJsonArray("quads");
                    float[][] vertices = new float[vs.size()][8];
                    for (int i=0; i<vs.size(); i++) {
                        var v = vs.get(i).getAsJsonArray();
                        if (v.size() != 8) throw new IllegalArgumentException("Invalid vertex");
                        for (int j=0; j<8; j++) vertices[i][j] = v.get(j).getAsFloat();
                    }
                    mesh = new Mesh(vertices, readFaces(fs, vertices.length),
                            data.has("glow") ? readFaces(data.getAsJsonArray("glow"), vertices.length) : new int[0][4]);
                }
                bones.add(new Bone(bone.id(), bone.parent(), mesh));
            }
            return List.copyOf(bones);
        } catch (Exception e) {
            throw new IllegalStateException("Invalid polygon rig " + id, e);
        }
    }

    private static int[][] readFaces(JsonArray fs, int vertexCount) {
        int[][] faces = new int[fs.size()][4];
        for (int i=0; i<fs.size(); i++) {
                        var f = fs.get(i).getAsJsonArray();
                        if (f.size() != 3 && f.size() != 4) throw new IllegalArgumentException("Invalid face");
                        for (int j=0; j<4; j++) {
                            int index = f.get(Math.min(j, f.size()-1)).getAsInt();
                            if (index < 0 || index >= vertexCount) throw new IllegalArgumentException("Invalid index");
                            faces[i][j] = index;
                        }
        }
        return faces;
    }

    public void render(MatrixStack matrices, VertexConsumer out, int light, int overlay, int color) {
        for (Node node : roots) renderNode(node, matrices, out, light, overlay, color, false);
    }

    public void renderGlow(MatrixStack matrices, VertexConsumer out, int light, int overlay, int color) {
        for (Node node : roots) renderNode(node, matrices, out, light, overlay, color, true);
    }

    private static void renderNode(Node node, MatrixStack matrices, VertexConsumer out,
                                   int light, int overlay, int color, boolean glow) {
        if (!node.part.visible) return;
        matrices.push();
        try {
            node.part.rotate(matrices);
            var entry = matrices.peek();
            if (!node.part.hidden && node.mesh != null) {
                for (int[] face : glow ? node.mesh.glow : node.mesh.faces) {
                    for (int index : face) {
                        float[] v = node.mesh.vertices[index];
                        out.vertex(entry, v[0]/16, v[1]/16, v[2]/16)
                                .color(color).texture(v[6], v[7]).overlay(overlay).light(light)
                                .normal(entry, v[3], v[4], v[5]);
                    }
                }
            }
            for (Node child : node.children) renderNode(child, matrices, out, light, overlay, color, glow);
        } finally {
            matrices.pop();
        }
    }
}
