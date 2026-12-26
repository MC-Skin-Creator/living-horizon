#version 330
#extension GL_ARB_separate_shader_objects : require

// Living Horizon: one octahedral impostor (render/impostor/OctahedralImpostors), Minecraft 26.3.
// Blends the frames the vertex shader picked, each read where the line of sight meets it (PARALLAX:
// moved to where its depth puts the surface), lights their normal maps as the game lights a model
// (NORMALS), then adds the light where the figure stands and the fog, as the game's entity shader does.
// LIVE: into the figure's tile of the live texture instead (render/impostor/LiveTiles), which a
// shader pack draws as a classic picture: no fog nor light where it stands, the pack adds its own,
// and nothing cut out, the coverage kept in the alpha on the pages' ramp, where the pack cuts it.
// CLASSIC: a classic picture coming in or going out, drawn as the game's entity shader draws it, less
// the pixels octaDissolved leaves out.

#include <minecraft:light.glsl>
#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <livinghorizon:octahedral_impostor.glsl>

// The page, and beside it what says where each of its trimmed frames went (TrimmedFrames), whatever
// the variant. Plain, the page holds the colours and Sampler1 is the frames' table, a row per tile row
// of the page: the palette's 256 colours, empty here, then a texel per frame. With normal maps
// (NORMALS), Sampler1 is the normal map, laid out as the colours, the depth in blue and the
// rectangles in the alpha of the sheet's first texels, since no table fits beside it. Packed (PACKED),
// the page holds a colour's place, the normal, the alpha and the depth, and Sampler1 is the table,
// the sheet's palette filled.
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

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
layout(location = 10) flat in vec3 packLight;
layout(location = 11) flat in int shown;

layout(location = 0) out vec4 fragColor;

// GLOW: the page's glow layer is drawn over the figure, whose eyes are often less than a pixel:
// a pixel only part of which glows is as bright as that part, as the model's eyes are on average.
const float GLOW_CUTOUT = 0.1;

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
    // Trimmed (TrimmedFrames): the frame's rectangle, read texel by texel at the plane's level.
    ivec2 pageSize = textureSize(Sampler0, 0);
    float lod = octaLod(dx, dy, pageSize);
    int row = octaTableRow(sheetV, gridTall.y), level = clamp(int(floor(lod)), 0, OCTA_LEVELS - 1);
    int top = int(sheetV.x * float(pageSize.y) + 0.5);
    ivec2 at;
#if defined(NORMALS) && !defined(PACKED)
    ivec4 rect = octaNormalMapRect(Sampler1, frame, top, at);
#else
    ivec4 rect = octaTableRect(Sampler1, frame, row, at);
#endif
    if (rect.z == 0) return;
#if defined(NORMALS) && defined(PARALLAX)
    // Read where the surface is, not where the frame's plane is: one step, from the depth there,
    // filtered as the page's sampler filtered it before the frames were trimmed.
#ifdef PACKED
    float depth = octaTrimmedDepth(Sampler0, OCTA_PACKED_DEPTH, octaFramePoint(uv), lod, rect, at, top);
#else
    float depth = octaTrimmedDepth(Sampler1, OCTA_NORMAL_MAP_DEPTH, octaFramePoint(uv), lod, rect, at, top);
#endif
    float out_ = (1.0 - 2.0 * depth) * size * 0.5;
    vec3 v = normalize(worldPos);
    float along = dot(v, basis[2]);
    if (abs(along) > 1e-3) uv += out_ / along * vec2(dot(v, basis[0]), -dot(v, basis[1])) / size;
#endif
    if (any(lessThan(uv, vec2(0.0))) || any(greaterThan(uv, vec2(1.0)))) return;
    ivec2 texel;
    if (!octaTrimmedTexel(octaFramePoint(uv), level, rect, at, top, texel)) return;
    vec4 c = texelFetch(Sampler0, texel, level);
#ifdef PACKED
    ivec4 bytes = octaBytes(c);
    c = vec4(texelFetch(Sampler1, ivec2(bytes.r, row), 0).rgb, octaPackedAlpha(bytes));
#endif
    float share = weight * c.a;
    covered += weight * octaCoverage(c.a);
    colour += vec4(c.rgb * share, share);
#ifdef NORMALS
#ifdef PACKED
    vec3 n = octaPackedNormal(bytes);
#else
    vec2 xy = texelFetch(Sampler1, texel, level).rg * 2.0 - 1.0;
    vec3 n = vec3(xy, sqrt(max(0.0, 1.0 - dot(xy, xy))));
#endif
    normal += vec4(basis * n * share, share);
#endif
}

void main() {
#ifdef CLASSIC
    vec4 color = texture(Sampler0, worldPos.xy);
    if (color.a < OCTA_CUTOUT || octaDissolved(shown, gl_FragCoord.xy)) {
        discard;
    }
#ifdef GLOW
    color = vec4(color.rgb * color.a, 1.0) * ColorModulator;
#else
    color = minecraft_mix_light(Light0_Direction, Light1_Direction, middleSize.xyz, color) * ColorModulator;
    color *= lightMapColor;
#endif
#else
    vec4 colour = vec4(0.0), normal = vec4(0.0);
    float covered = 0.0;
    sampleFrame(frames.x, weights.x, colour, normal, covered);
    sampleFrame(frames.y, weights.y, colour, normal, covered);
    sampleFrame(frames.z, weights.z, colour, normal, covered);
    float total = weights.x + weights.y + weights.z;
    if (octaDissolved(shown, gl_FragCoord.xy)) {
#ifdef LIVE
        fragColor = vec4(0.0);
        return;
#else
        discard;
#endif
    }
#ifdef GLOW
    // What glows on the figure: at full light, dimmer where only part of a pixel does.
    float lit = colour.a / total;
    if (lit < GLOW_CUTOUT) {
        discard;
    }
    vec4 color = vec4(colour.rgb / colour.a * lit, 1.0) * ColorModulator;
#else
#ifdef LIVE
    // Every texel written, the empty ones clear: the pack cuts where the coverage is under half.
    if (colour.a <= 0.0 || total <= 0.0) {
        fragColor = vec4(0.0);
        return;
    }
#else
    if (covered < 0.5 * total || colour.a <= 0.0) {
        discard;
    }
#endif
    vec4 color = vec4(colour.rgb / colour.a, 1.0);
#ifdef NORMALS
    vec3 n = length(normal.xyz) < 1e-4 ? vec3(0.0, 1.0, 0.0) : normalize(normal.xyz);
    // Baked lit evenly: shaded here as a model is, from its own normals.
#ifdef LIVE
    // Under a shader pack: as the pack lights each side of the model, not as the game would, since the
    // pack lights the tile again. The game's light added to the pack's made the pictures too bright.
    if (dot(packLight, packLight) > 0.25) {
        color.rgb *= octaPackShade(n, normalize(packLight), middleSize.xyz);
    } else {
        color = minecraft_mix_light(Light0_Direction, Light1_Direction, n, color);
    }
#else
    color = minecraft_mix_light(Light0_Direction, Light1_Direction, n, color);
#endif
#endif
    // Without normal maps the frames carry the game's shading already.
#ifdef LIVE
    fragColor = vec4(color.rgb, octaCutoutAlpha(covered / total));
    return;
#endif
    color *= ColorModulator;
    color *= lightMapColor;
#endif
#endif
    fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
