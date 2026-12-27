package dev.bloodmagic.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.bloodmagic.BloodMagic;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Renders the same cuboids and atlas as the editable Blockbench project.
 * Each joint inherits its parent's transform, including the vessels attached to it.
 */
public final class BloodTendrilModelRenderer {
    private static final Identifier TEXTURE = Identifier.of(BloodMagic.MOD_ID, "textures/entity/blood_tendril.png");
    private static final String MESH = "/assets/bloodmagic/models/entity/blood_tendril_mesh.json";
    private record Face(float[][] points, Vector3f normal, float[] uv) {}
    private record Joint(Vector3f pivot, List<Face> faces) {}
    private static final List<Joint> JOINTS = load();

    private BloodTendrilModelRenderer() {}

    private static List<Joint> load() {
        try (var stream = BloodTendrilModelRenderer.class.getResourceAsStream(MESH)) {
            if (stream == null) throw new IllegalStateException("Missing tendril mesh");
            var root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray pivots = root.getAsJsonArray("pivots");
            JsonArray faces = root.getAsJsonArray("faces");
            List<Joint> joints = new ArrayList<>();
            for (int i = 0; i < pivots.size(); i++) {
                float[] p = vector(pivots.get(i).getAsJsonArray());
                List<Face> jointFaces = new ArrayList<>();
                for (var entry : faces.get(i).getAsJsonArray()) {
                    JsonObject face = entry.getAsJsonObject();
                    float[][] points = new float[4][];
                    for (int j = 0; j < 4; j++) points[j] = vector(face.getAsJsonArray("p").get(j).getAsJsonArray());
                    float[] n = vector(face.getAsJsonArray("n"));
                    JsonArray uv = face.getAsJsonArray("uv");
                    jointFaces.add(new Face(points, new Vector3f(n[0], n[1], n[2]),
                            new float[]{uv.get(0).getAsFloat()/128, uv.get(1).getAsFloat()/128,
                                    uv.get(2).getAsFloat()/128, uv.get(3).getAsFloat()/128}));
                }
                joints.add(new Joint(new Vector3f(p[0], p[1], p[2]), List.copyOf(jointFaces)));
            }
            return List.copyOf(joints);
        } catch (Exception e) {
            BloodMagic.LOGGER.error("Unable to load Blood Tendril mesh", e);
            return List.of();
        }
    }

    private static float[] vector(JsonArray a) {
        return new float[]{a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat()};
    }

    /** Anchor and tip are camera-relative, matching the world render matrix. */
    public static boolean render(Matrix4f world, VertexConsumerProvider consumers, Vec3d anchor,
                                 Vec3d tip, Vec3d up, double time, double phase, int light) {
        Vec3d direction = tip.subtract(anchor);
        double length = direction.length();
        if (JOINTS.isEmpty() || length < 0.01) return false;
        Vec3d x = direction.multiply(1.0 / length);
        Vec3d z = x.crossProduct(up);
        if (z.lengthSquared() < 0.0001) z = x.crossProduct(new Vec3d(0, 0, 1));
        if (z.lengthSquared() < 0.0001) z = x.crossProduct(new Vec3d(1, 0, 0));
        z = z.normalize();
        Vec3d y = z.crossProduct(x).normalize();
        Matrix4f basis = new Matrix4f()
                .m00((float)x.x).m01((float)x.y).m02((float)x.z)
                .m10((float)y.x).m11((float)y.y).m12((float)y.z)
                .m20((float)z.x).m21((float)z.y).m22((float)z.z);
        float radial = 0.060F;
        Matrix4f transform = new Matrix4f(world).translate((float)anchor.x, (float)anchor.y, (float)anchor.z)
                .mul(basis).scale((float)(length / 23.88), radial, radial).translate(7, 0, 0);
        VertexConsumer out = consumers.getBuffer(RenderLayer.getEntityCutoutNoCull(TEXTURE));
        for (int i = 0; i < JOINTS.size(); i++) {
            Joint joint = JOINTS.get(i);
            if (i >= 2) {
                float t = (i - 2) / 12.0F;
                float wave = (float)Math.sin(time * 0.17 - t * 5.8 + phase);
                float twist = (float)Math.cos(time * 0.13 - t * 4.0 + phase);
                float pulse = 1.0F + 0.018F * (float)Math.sin(time * 0.29 - t * 10.0 + phase);
                Vector3f p = joint.pivot;
                transform.translate(p.x, p.y, p.z)
                        .rotateZ(wave * 0.035F).rotateY(twist * 0.025F)
                        .rotateX(wave * 0.018F).scale(1, pulse, pulse).translate(-p.x, -p.y, -p.z);
            }
            Matrix3f normals = new Matrix3f(transform).invert().transpose();
            for (Face face : joint.faces) {
                Vector3f n = normals.transform(new Vector3f(face.normal)).normalize();
                float[] uv = face.uv;
                float[][] tex = {{uv[0], uv[3]}, {uv[2], uv[3]}, {uv[2], uv[1]}, {uv[0], uv[1]}};
                for (int j = 0; j < 4; j++) {
                    float[] p = face.points[j];
                    out.vertex(transform, p[0], p[1], p[2]).color(255, 255, 255, 255)
                            .texture(tex[j][0], tex[j][1]).overlay(OverlayTexture.DEFAULT_UV)
                            .light(light).normal(n.x, n.y, n.z);
                }
            }
        }
        return true;
    }
}
