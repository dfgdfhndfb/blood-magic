#version 150
#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform mat4 ModelViewMat;
uniform vec4 ColorModulator;
uniform vec3 Light0_Direction;
uniform vec3 Light1_Direction;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

in vec3 viewPosition;
in vec3 viewNormal;
in vec3 worldNormal;
in vec4 tint;
in vec4 lightmap;
in vec4 overlay;
in vec2 uv;
in float fogDistance;
out vec4 fragColor;

const float PI = 3.14159265;

mat3 tangentFrame(vec3 n, vec3 p, vec2 tex) {
    vec3 dp1 = dFdx(p), dp2 = dFdy(p);
    vec2 du1 = dFdx(tex), du2 = dFdy(tex);
    vec3 t = dp1 * du2.y - dp2 * du1.y;
    vec3 b = dp2 * du1.x - dp1 * du2.x;
    float inv = inversesqrt(max(max(dot(t,t), dot(b,b)), 1e-10));
    return mat3(t * inv, b * inv, n);
}

vec3 fresnel(float cosTheta, vec3 f0) {
    return f0 + (1.0 - f0) * pow(1.0 - clamp(cosTheta, 0.0, 1.0), 5.0);
}

vec3 directLight(vec3 n, vec3 v, vec3 l, vec3 albedo, float rough, vec3 f0) {
    vec3 h = normalize(v + l);
    float nv = max(dot(n,v), 0.001), nl = max(dot(n,l), 0.0);
    float nh = max(dot(n,h), 0.0), vh = max(dot(v,h), 0.0);
    float a = rough * rough, a2 = a * a;
    float d = a2 / max(PI * pow(nh*nh*(a2-1.0)+1.0, 2.0), 0.0001);
    float k = pow(rough+1.0, 2.0) / 8.0;
    float g = nv/(nv*(1.0-k)+k) * nl/(nl*(1.0-k)+k);
    vec3 f = fresnel(vh, f0);
    vec3 spec = d * g * f / max(4.0*nv*nl, 0.001);
    return ((1.0-f)*albedo/PI + spec) * nl;
}

// Analytic sky and ground radiance. It responds to the reflection direction
// and roughness; it does not contain a capture of nearby world geometry.
vec3 environment(vec3 r, float rough) {
    float sky = smoothstep(-0.18-rough*0.3, 0.22+rough*0.3, r.y);
    vec3 ground = mix(vec3(.045,.028,.025), vec3(.13,.10,.08), max(0.0,1.0+r.y));
    vec3 upper = mix(vec3(.42,.53,.64), vec3(.12,.24,.42), max(r.y,0.0));
    float cloud = sin(r.x*17.0+r.z*9.0)*sin(r.z*13.0-r.x*7.0);
    upper += .045*cloud*(1.0-rough);
    return mix(ground, upper, sky);
}

void main() {
    vec4 base = texture(Sampler0, uv*.5);
    if (base.a < .1) discard;
    vec3 mapN = texture(Sampler0, uv*.5+vec2(.5,0)).xyz*2.0-1.0;
    vec3 orm = texture(Sampler0, uv*.5+vec2(0,.5)).rgb;
    float wet = clamp(tint.a, 0.0, 1.0);
    mapN.xy *= mix(.35, 1.0, wet);
    vec3 n = normalize(tangentFrame(normalize(viewNormal), viewPosition, uv) * normalize(mapN));
    vec3 v = normalize(-viewPosition);
    float rough = clamp(mix(.72, orm.g, wet), .12, .9);
    vec3 albedo = base.rgb * tint.rgb * ColorModulator.rgb;
    vec3 f0 = mix(vec3(.04), albedo, orm.b);
    vec3 l0 = normalize(mat3(ModelViewMat)*Light0_Direction);
    vec3 l1 = normalize(mat3(ModelViewMat)*Light1_Direction);
    vec3 direct = directLight(n,v,l0,albedo,rough,f0)*1.8
                + directLight(n,v,l1,albedo,rough,f0)*1.1;
    vec3 reflection = reflect(-v,n);
    vec3 worldR = normalize(transpose(mat3(ModelViewMat))*reflection);
    vec3 env = environment(worldR,rough) * fresnel(max(dot(n,v),0.0),f0) * (1.0-rough*.65);
    vec3 color = (direct + albedo*.18 + env) * orm.r * lightmap.rgb;
    color = mix(overlay.rgb, color, overlay.a);
    fragColor = linear_fog(vec4(color, base.a*ColorModulator.a), fogDistance, FogStart, FogEnd, FogColor);
}
