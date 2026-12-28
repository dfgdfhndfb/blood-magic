package dev.bloodmagic.client.mesh;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import dev.bloodmagic.client.model.BloodMinionGeometry;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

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
    private record Skin(Mesh mesh, int[][] joints, float[][] weights, float[][] colors,
                        float[] wetness, boolean[] glowVertices) {}
    private record RigData(List<Bone> bones, Skin skin, Skin lod) {}
    private static final Map<String, RigData> CACHE = new ConcurrentHashMap<>();
    private final List<Node> roots;
    private final Skin skin;
    private final Skin lod;
    private final Matrix4f[] inverseBind, transforms;
    private final Matrix3f[] normalTransforms;
    private final float[][] deformed;
    private final float[] specular;
    private final Vector3f scratch = new Vector3f();

    private record Node(int index, ModelPart part, Mesh mesh, List<Node> children) {}

    public static PolygonRig bind(String id, ModelPart skeleton) {
        return new PolygonRig(CACHE.computeIfAbsent(id, PolygonRig::load), skeleton);
    }

    private PolygonRig(RigData data, ModelPart skeleton) {
        List<Bone> bones = data.bones;
        skin = data.skin;
        lod = data.lod;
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
            Node node = new Node(i, parts.get(bone.id), bone.mesh,
                    List.copyOf(children.getOrDefault(bone.id, List.of())));
            children.computeIfAbsent(bone.parent, key -> new ArrayList<>()).add(node);
        }
        roots = List.copyOf(children.getOrDefault("root", List.of()));
        inverseBind = new Matrix4f[bones.size()];
        transforms = new Matrix4f[bones.size()];
        normalTransforms = new Matrix3f[bones.size()];
        for (int i=0; i<bones.size(); i++) {
            transforms[i] = new Matrix4f();
            normalTransforms[i] = new Matrix3f();
        }
        if (skin != null) {
            collectTransforms(new MatrixStack(), roots);
            for (int i=0; i<bones.size(); i++) inverseBind[i] = new Matrix4f(transforms[i]).invert();
            deformed = new float[skin.mesh.vertices.length][6];
            specular = new float[skin.mesh.vertices.length];
        } else { deformed = null; specular = null; }
    }

    private static RigData load(String id) {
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
            Skin skin = object.has("__skin") ? readSkin(object.getAsJsonObject("__skin"), bones.size()) : null;
            Skin lod = object.has("__lod") ? readSkin(object.getAsJsonObject("__lod"), bones.size()) : null;
            return new RigData(List.copyOf(bones), skin, lod);
        } catch (Exception e) {
            throw new IllegalStateException("Invalid polygon rig " + id, e);
        }
    }

    private static Skin readSkin(com.google.gson.JsonObject data, int boneCount) {
                JsonArray vs = data.getAsJsonArray("vertices"), js = data.getAsJsonArray("joints"),
                        ws = data.getAsJsonArray("weights");
                if (js.size() != vs.size() || ws.size() != vs.size()) throw new IllegalArgumentException("Invalid skin");
                float[][] vertices = new float[vs.size()][8], weights = new float[vs.size()][4];
                float[][] colors = new float[vs.size()][3];
                float[] wetness = new float[vs.size()];
                int[][] joints = new int[vs.size()][4];
                for (int i=0; i<vs.size(); i++) {
                    for (int j=0; j<8; j++) vertices[i][j] = vs.get(i).getAsJsonArray().get(j).getAsFloat();
                    for (int j=0; j<3; j++) colors[i][j] = data.has("colors")
                            ? data.getAsJsonArray("colors").get(i).getAsJsonArray().get(j).getAsFloat() : 1;
                    wetness[i] = data.has("wetness") ? data.getAsJsonArray("wetness").get(i).getAsFloat() : 0;
                    for (int j=0; j<4; j++) {
                        joints[i][j] = js.get(i).getAsJsonArray().get(j).getAsInt();
                        weights[i][j] = ws.get(i).getAsJsonArray().get(j).getAsFloat();
                        if (joints[i][j] < 0 || joints[i][j] >= boneCount) throw new IllegalArgumentException("Invalid joint");
                    }
                }
                Mesh mesh = new Mesh(vertices, readFaces(data.getAsJsonArray("quads"), vertices.length),
                        readFaces(data.getAsJsonArray("glow"), vertices.length));
                boolean[] glowVertices = new boolean[vertices.length];
                for (int[] face : mesh.glow) for (int index : face) glowVertices[index] = true;
                return new Skin(mesh, joints, weights, colors, wetness, glowVertices);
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
        if (skin != null) {
            renderSkin(matrices, out, light, overlay, color, false);
            return;
        }
        for (Node node : roots) renderNode(node, matrices, out, light, overlay, color, false);
    }

    public void renderGlow(MatrixStack matrices, VertexConsumer out, int light, int overlay, int color) {
        if (skin != null) {
            renderSkin(matrices, out, light, overlay, color, true);
            return;
        }
        for (Node node : roots) renderNode(node, matrices, out, light, overlay, color, true);
    }

    private void collectTransforms(MatrixStack stack, List<Node> nodes) {
        for (Node node : nodes) {
            stack.push();
            node.part.rotate(stack);
            transforms[node.index].set(stack.peek().getPositionMatrix());
            collectTransforms(stack, node.children);
            stack.pop();
        }
    }

    /** Linear blend skinning in model space. Joint transforms are shared by vertices. */
    private void renderSkin(MatrixStack matrices, VertexConsumer out, int light, int overlay, int color, boolean glow) {
        var position = matrices.peek().getPositionMatrix();
        float distanceSquared = position.m30()*position.m30() + position.m31()*position.m31() + position.m32()*position.m32();
        Skin active = lod != null && distanceSquared > 196 ? lod : skin;
        Mesh mesh = active.mesh;
        if (glow && mesh.glow.length == 0) return;
        collectTransforms(new MatrixStack(), roots);
        for (int i=0; i<transforms.length; i++) {
            transforms[i].mul(inverseBind[i]);
            normalTransforms[i].set(transforms[i]).invert().transpose();
        }
        for (int i=0; i<mesh.vertices.length; i++) {
            if (glow && !active.glowVertices[i]) continue;
            float[] v = mesh.vertices[i], dst = deformed[i];
            for (int k=0; k<6; k++) dst[k] = 0;
            for (int j=0; j<4; j++) {
                float w = active.weights[i][j];
                int joint = active.joints[i][j];
                if (w == 0) continue;
                scratch.set(v[0]/16, v[1]/16, v[2]/16).mulPosition(transforms[joint]);
                dst[0] += w*scratch.x; dst[1] += w*scratch.y; dst[2] += w*scratch.z;
                scratch.set(v[3], v[4], v[5]).mul(normalTransforms[joint]);
                dst[3] += w*scratch.x; dst[4] += w*scratch.y; dst[5] += w*scratch.z;
            }
            scratch.set(dst[3], dst[4], dst[5]).normalize();
            dst[3] = scratch.x; dst[4] = scratch.y; dst[5] = scratch.z;
        }
        var entry = matrices.peek();
        if (!glow) {
            // View-dependent wet highlights in the same camera-relative space
            // as the submitted vertices. No custom shader is required.
            for (int i=0; i<mesh.vertices.length; i++) {
                float[] v = deformed[i];
                scratch.set(v[0], v[1], v[2]).mulPosition(entry.getPositionMatrix()).negate().normalize();
                float hx = scratch.x - .30F, hy = scratch.y + .75F, hz = scratch.z + .50F;
                float inv = 1.0F / Math.max(.0001F, (float)Math.sqrt(hx*hx+hy*hy+hz*hz));
                scratch.set(v[3], v[4], v[5]).mul(entry.getNormalMatrix()).normalize();
                float ndh = Math.max(0, (scratch.x*hx + scratch.y*hy + scratch.z*hz)*inv);
                specular[i] = active.wetness[i] * .42F * (float)Math.pow(ndh, 28);
            }
        }
        for (int[] face : glow ? mesh.glow : mesh.faces) {
            for (int index : face) {
                float[] v = deformed[index], uv = mesh.vertices[index];
                float[] tint = active.colors[index];
                float spec = glow ? 0 : specular[index];
                out.vertex(entry, v[0], v[1], v[2])
                        .color((int)(((color >> 16) & 255)*(tint[0]*(1-spec)+spec)),
                                (int)(((color >> 8) & 255)*(tint[1]*(1-spec)+spec*.86F)),
                                (int)((color & 255)*(tint[2]*(1-spec)+spec*.8F)), (color >>> 24) & 255).texture(uv[6], uv[7])
                        .overlay(overlay).light(light).normal(entry, v[3], v[4], v[5]);
            }
        }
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
