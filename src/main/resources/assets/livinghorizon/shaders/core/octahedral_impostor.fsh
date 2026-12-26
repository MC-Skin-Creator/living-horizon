#version 330

// Living Horizon: one octahedral impostor (render/impostor/OctahedralImpostors), Minecraft 1.21.6 to 26.2.
// Blends the frames the vertex shader picked, each read where the line of sight meets it (PARALLAX:
// moved to where its depth puts the surface), lights their normal maps as the game lights a model
// (NORMALS), then adds the light where the figure stands and the fog, as the game's entity shader does.
// LIVE: into the figure's tile of the live texture instead (render/impostor/LiveTiles), which a
// shader pack draws as a classic picture: no fog nor light where it stands, the pack adds its own,
// and nothing cut out, the coverage kept in the alpha on the pages' ramp, where the pack cuts it.

#moj_import <minecraft:light.glsl>
#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <livinghorizon:octahedral_impostor.glsl>

// The page, and beside it what says where each of its trimmed frames went (TrimmedFrames), whatever
// the variant. Plain, the page holds the colours and Sampler1 is the frames' table, a row per tile row
// of the page: the palette's 256 colours, empty here, then a texel per frame. With normal maps
// (NORMALS), Sampler1 is the normal map, laid out as the colours, the depth in blue and the
// rectangles in the alpha of the sheet's first texels, since no table fits beside it. Packed (PACKED),
// the page holds a colour's place, the normal, the alpha and the depth, and Sampler1 is the table,
// the sheet's palette filled.
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

in float sphericalVertexDistance;
in float cylindricalVertexDistance;
in vec4 lightMapColor;
in vec3 worldPos;
flat in vec4 middleSize;
flat in ivec3 frames;
flat in vec3 weights;
flat in vec2 sheetV;
flat in ivec2 gridTall;
flat in float yaw;
flat in vec3 packLight;
flat in int going;

out vec4 fragColor;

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

// A number of its own, 0 to 1, for each cell.
float cellNoise(vec2 cell) {
    uvec2 c = uvec2(ivec2(cell) + 4096);
    uint h = c.x * 374761393u + c.y * 668265263u;
    h = (h ^ (h >> 13)) * 1274126177u;
    return float((h ^ (h >> 16)) & 1023u) / 1023.0;
}

// Whether a figure on its way out has lost this pixel. glow: how close the pixel is to going (EMBERS).
bool octaVanished(out float glow, out float opacity) {
    glow = 0.0;
    opacity = 1.0;
    if (going == 255) return false;
    int effect = going >> 5;
    float gone = float(going & 31) / 31.0;
    // Where the pixel is on the quad, in pixels of a model (16 a block): square to the line of sight.
    vec3 forward = normalize(middleSize.xyz);
    vec3 side = normalize(vec3(-forward.z, 0.0, forward.x)), up = cross(side, forward);
    vec3 off = worldPos - middleSize.xyz;
    vec2 at = vec2(dot(off, side), dot(off, up)) * 16.0;
    // Never smaller than a pixel of the screen, or the squares turn into noise far away.
    float cell = max(1.0, max(length(dFdx(at)), length(dFdy(at))));
    vec2 square = floor(at / cell);
    float noise = cellNoise(square);
    if (effect == 1) {
        opacity = 1.0 - gone;
        return false;
    }
    if (effect == 2) {
        int x = int(gl_FragCoord.x) & 3, y = int(gl_FragCoord.y) & 3;
        int m = x ^ y;
        int bayer = ((m & 1) << 3) | ((y & 1) << 2) | (m & 2) | ((y & 2) >> 1);
        return (float(bayer) + 0.5) / 16.0 < gone;
    }
    float order = noise;
    if (effect == 4) {
        // From the feet up, the figure being about the middle two thirds of its frame.
        float height = clamp((square.y * cell / (middleSize.w * 16.0) + 0.38) / 0.76, 0.0, 1.0);
        order = height * 0.7 + noise * 0.3;
    }
    if (effect == 5) glow = 1.0 - smoothstep(0.0, 0.25, order - gone);
    return order < gone;
}

void main() {
    float glow, opacity;
    bool vanished = octaVanished(glow, opacity);
    vec4 colour = vec4(0.0), normal = vec4(0.0);
    float covered = 0.0;
    sampleFrame(frames.x, weights.x, colour, normal, covered);
    sampleFrame(frames.y, weights.y, colour, normal, covered);
    sampleFrame(frames.z, weights.z, colour, normal, covered);
    float total = weights.x + weights.y + weights.z;
    // Only now: a pixel leaving earlier spoils the level its neighbours are read at.
    if (vanished) {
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
    if (going != 255) {
        color.rgb = mix(color.rgb, vec3(0.85, 0.55, 1.0), glow * 0.85);
        color.a *= opacity;
    }
    fragColor = apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
