#version 330
#extension GL_ARB_separate_shader_objects : require

// Living Horizon: one octahedral impostor (render/impostor/OctahedralImpostors), Minecraft 26.3.
// Blends the frames the vertex shader picked, each read where the line of sight meets it (PARALLAX:
// moved to where its depth puts the surface), lights their normal maps as the game lights a model
// (NORMALS), then adds the light where the figure stands and the fog, as the game's entity shader does.

#include <minecraft:light.glsl>
#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <livinghorizon:octahedral_impostor.glsl>

// The page's colours, and its normal map with the depth in blue: the same layout.
uniform sampler2D Sampler0;
#ifdef NORMALS
uniform sampler2D Sampler1;
#endif

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 lightMapColor;
layout(location = 3) in vec3 worldPos;
layout(location = 4) flat in vec4 middleSize;
layout(location = 5) flat in ivec3 frames;
layout(location = 6) flat in vec3 weights;
layout(location = 7) flat in vec2 sheetV;
layout(location = 8) flat in ivec2 gridTall;
layout(location = 9) flat in float yaw;

layout(location = 0) out vec4 fragColor;

// The alpha the pages store for half coverage, where the game's cut-out shader cuts a picture
// (ImpostorPixels.CUT, 26 of 255): their alpha is a steep ramp through it.
const float CUTOUT = 0.1;
// GLOW: the page's glow layer is drawn over the figure, whose eyes are often less than a pixel.
const float GLOW_CUTOUT = 0.2;

// How much of a pixel a frame covers, from the alpha it stores: half at the cut, none at 0, all at 1.
// The frames' coverages are blended, and the figure kept where they cover half: one frame alone is
// cut where the game cuts a classic picture, and a frame weighing little shows no fringe round the
// others. Cut at 0.5 on the alpha itself, every edge lost part of a pixel at each mip level, and a
// mob seen front on far away shrank to a sliver.
float coverage(float alpha) {
    return alpha < CUTOUT ? 0.5 * alpha / CUTOUT : 0.5 + 0.5 * (alpha - CUTOUT) / (1.0 - CUTOUT);
}

// One frame's colour, and its normal in the world, both weighted by how opaque it is.
void sampleFrame(int frame, float weight, inout vec4 colour, inout vec4 normal, inout float covered) {
    if (weight <= 0.0) return;
    mat3 basis = octaFrameBasis(frame, gridTall.x, yaw);
    float size = middleSize.w;
    vec2 uv = octaFrameUv(worldPos, middleSize.xyz, basis, size);
    // The level from the frame's plane, whose point moves smoothly from pixel to pixel; the surface's
    // jumps at every step of the depth. Worked out before any pixel leaves, while all are here.
    vec2 plane = octaAtlas(frame, uv, sheetV, gridTall.y);
    vec2 dx = dFdx(plane), dy = dFdy(plane);
#if defined(NORMALS) && defined(PARALLAX)
    // Read where the surface is, not where the frame's plane is: one step, from the depth there.
    float depth = texture(Sampler1, octaAtlas(frame, uv, sheetV, gridTall.y)).b;
    float out_ = (1.0 - 2.0 * depth) * size * 0.5;
    vec3 v = normalize(worldPos);
    float along = dot(v, basis[2]);
    if (abs(along) > 1e-3) uv += out_ / along * vec2(dot(v, basis[0]), -dot(v, basis[1])) / size;
#endif
    if (any(lessThan(uv, vec2(0.0))) || any(greaterThan(uv, vec2(1.0)))) return;
    ivec3 texel = octaTexel(octaAtlas(frame, uv, sheetV, gridTall.y), textureSize(Sampler0, 0), dx, dy);
    vec4 c = texelFetch(Sampler0, texel.xy, texel.z);
    float share = weight * c.a;
    covered += weight * coverage(c.a);
    colour += vec4(c.rgb * share, share);
#ifdef NORMALS
    vec2 xy = texelFetch(Sampler1, texel.xy, texel.z).rg * 2.0 - 1.0;
    vec3 n = vec3(xy, sqrt(max(0.0, 1.0 - dot(xy, xy))));
    normal += vec4(basis * n * share, share);
#endif
}

void main() {
    vec4 colour = vec4(0.0), normal = vec4(0.0);
    float covered = 0.0;
    sampleFrame(frames.x, weights.x, colour, normal, covered);
    sampleFrame(frames.y, weights.y, colour, normal, covered);
    sampleFrame(frames.z, weights.z, colour, normal, covered);
    float total = weights.x + weights.y + weights.z;
#ifdef GLOW
    // What glows on the figure: at full light, dimmer where only part of a pixel does.
    float lit = colour.a / total;
    if (lit < GLOW_CUTOUT) {
        discard;
    }
    vec4 color = vec4(colour.rgb / colour.a * min(1.0, 2.0 * lit), 1.0) * ColorModulator;
#else
    if (covered < 0.5 * total || colour.a <= 0.0) {
        discard;
    }
    vec4 color = vec4(colour.rgb / colour.a, 1.0);
#ifdef NORMALS
    vec3 n = length(normal.xyz) < 1e-4 ? vec3(0.0, 1.0, 0.0) : normalize(normal.xyz);
    // Baked lit evenly: shaded here as a model is, from its own normals.
    color = minecraft_mix_light(Light0_Direction, Light1_Direction, n, color);
#endif
    // Without normal maps the frames carry the game's shading already.
    color *= ColorModulator;
    color *= lightMapColor;
#endif
    fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
