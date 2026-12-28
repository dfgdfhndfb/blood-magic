package dev.bloodmagic.client.render;

import net.fabricmc.fabric.api.client.rendering.v1.CoreShaderRegistrationCallback;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderPhase;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import dev.bloodmagic.BloodMagic;

import java.util.HashMap;
import java.util.Map;

/** Core PBR shader for the organic meshes. Reloaded with Minecraft resources. */
public final class BloodPbrRenderLayer {
    private static ShaderProgram shader;
    private static final Map<Identifier, RenderLayer> LAYERS = new HashMap<>();
    private BloodPbrRenderLayer() {}

    public static void register() {
        CoreShaderRegistrationCallback.EVENT.register(context -> context.register(
                Identifier.of("bloodmagic", "blood_pbr"),
                VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,
                loaded -> shader = loaded));
    }

    public static boolean active() { return shader != null; }

    public static RenderLayer get(Identifier fallback) {
        if (!active()) return RenderLayer.getEntityCutoutNoCull(fallback);
        return LAYERS.computeIfAbsent(fallback, id -> {
            String path = id.getPath().replace("_organic.png", "_pbr.png");
            Identifier packed = Identifier.of(id.getNamespace(), path);
            BloodMagic.LOGGER.info("Blood PBR render layer initialized for {}", id);
            var phases = RenderLayer.MultiPhaseParameters.builder()
                    .program(new RenderPhase.ShaderProgram(() -> shader))
                    .texture(new RenderPhase.Texture(packed, true, false))
                    .transparency(RenderPhase.NO_TRANSPARENCY)
                    .cull(RenderPhase.DISABLE_CULLING)
                    .lightmap(RenderPhase.ENABLE_LIGHTMAP)
                    .overlay(RenderPhase.ENABLE_OVERLAY_COLOR)
                    .build(true);
            return RenderLayer.of("bloodmagic_organic_pbr", VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL,
                    VertexFormat.DrawMode.QUADS, 1536, false, false, phases);
        });
    }
}
