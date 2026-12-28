#version 150
#moj_import <fog.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;

out vec3 viewPosition;
out vec3 viewNormal;
out vec3 worldNormal;
out vec4 tint;
out vec4 lightmap;
out vec4 overlay;
out vec2 uv;
out float fogDistance;

void main() {
    vec4 view = ModelViewMat * vec4(Position, 1.0);
    gl_Position = ProjMat * view;
    viewPosition = view.xyz;
    viewNormal = normalize(mat3(ModelViewMat) * Normal);
    worldNormal = Normal;
    tint = Color;
    lightmap = texelFetch(Sampler2, UV2 / 16, 0);
    overlay = texelFetch(Sampler1, UV1, 0);
    uv = UV0;
    fogDistance = fog_distance(Position, FogShape);
}
