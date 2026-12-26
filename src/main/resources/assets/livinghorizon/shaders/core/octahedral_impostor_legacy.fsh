#version 150

// Living Horizon: one octahedral impostor (render/impostor/OctahedralImpostors), Minecraft 1.20.1 to
// 1.21.5. The same as octahedral_impostor.fsh, with the game's plain uniforms of those versions; see
// octahedral_impostor_legacy.vsh for VARIANT and CAMERA_RELATIVE. LIVE (Variant 32): into the figure's
// tile of the live texture instead (render/impostor/LiveTiles), which a shader pack draws as a classic
// picture: no fog nor light where it stands, the pack adds its own, and nothing cut out, the coverage
// kept in the alpha on the pages' ramp, where the pack cuts it. CLASSIC (Variant 64): a classic picture
// coming in or going out, drawn as the game's entity shader draws it, less the pixels octaDissolved leaves out.

#ifdef VARIANT
const int Variant = VARIANT;
#else
uniform int Variant;
#endif

#moj_import <light.glsl>
#moj_import <fog.glsl>
#moj_import <livinghorizon:octahedral_impostor.glsl>

// The page, and beside it what says where each of its trimmed frames went (TrimmedFrames), whatever
// the variant. Plain, the page holds the colours and Sampler1 is the frames' table, a row per tile row
// of the page: the palette's 256 colours, empty here, then a texel per frame. With normal maps
// (Variant 4), Sampler1 is the normal map, laid out as the colours, the depth in blue and the
// rectangles in the alpha of the sheet's first texels, since no table fits beside it. Packed (Variant
// 8), the page holds a colour's place, the normal, the alpha and the depth, and Sampler1 is the table,
// the sheet's palette filled.
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform vec3 Light0_Direction;
uniform vec3 Light1_Direction;
#ifndef CAMERA_RELATIVE
uniform mat3 IViewRotMat;
#endif

in float vertexDistance;
in vec4 lightMapColor;
in vec3 worldPos;
flat in vec4 middleSize;
flat in ivec3 frames;
flat in vec3 weights;
flat in vec2 sheetV;
flat in ivec2 gridTall;
flat in float yaw;
flat in int shown;

out vec4 fragColor;

// The page's glow layer (Variant & 16) is drawn over the figure, whose eyes are often less than a pixel:
// a pixel only part of which glows is as bright as that part, as the model's eyes are on average.
const float GLOW_CUTOUT = 0.1;

// One frame's colour, and its normal in the world, both weighted by how opaque it is.
void sampleFrame(int frame, float weight, inout vec4 colour, inout vec4 normal, inout float covered) {
    if (weight <= 0.0) return;
    // Not "packed": a word GLSL keeps for itself, which a strict driver refuses.
    bool normals = (Variant & 4) != 0, packedSheet = (Variant & 8) != 0;
    mat3 basis = octaFrameBasis(frame, gridTall.x, yaw);
    float size = middleSize.w;
    vec2 uv = octaFrameUv(worldPos, middleSize.xyz, basis, size);
    // The level from the frame's plane, whose point moves smoothly from pixel to pixel; the surface's
    // jumps at every step of the depth. Worked out before any pixel leaves, while all are here.
    vec2 plane = octaAtlas(frame, uv, sheetV, gridTall.y);
    vec2 dx = dFdx(plane), dy = dFdy(plane);
    // Trimmed (TrimmedFrames): the frame's rectangle, read texel by texel at the plane's level.
    ivec2 pageSize = textureSize(Sampler0, 0), at;
    float lod = octaLod(dx, dy, pageSize);
    int row = octaTableRow(sheetV, gridTall.y), level = clamp(int(floor(lod)), 0, OCTA_LEVELS - 1);
    int top = int(sheetV.x * float(pageSize.y) + 0.5);
    ivec4 rect;
    if (normals && !packedSheet) rect = octaNormalMapRect(Sampler1, frame, top, at);
    else rect = octaTableRect(Sampler1, frame, row, at);
    if (rect.z == 0) return;
    if (normals && (Variant & 2) != 0) {
        // Read where the surface is, not where the frame's plane is: one step, from the depth there,
        // filtered as the page's sampler filtered it before the frames were trimmed.
        float depth = packedSheet ? octaTrimmedDepth(Sampler0, OCTA_PACKED_DEPTH, octaFramePoint(uv), lod, rect, at, top)
                : octaTrimmedDepth(Sampler1, OCTA_NORMAL_MAP_DEPTH, octaFramePoint(uv), lod, rect, at, top);
        float out_ = (1.0 - 2.0 * depth) * size * 0.5;
        vec3 v = normalize(worldPos);
        float along = dot(v, basis[2]);
        if (abs(along) > 1e-3) uv += out_ / along * vec2(dot(v, basis[0]), -dot(v, basis[1])) / size;
    }
    if (any(lessThan(uv, vec2(0.0))) || any(greaterThan(uv, vec2(1.0)))) return;
    ivec2 texel;
    if (!octaTrimmedTexel(octaFramePoint(uv), level, rect, at, top, texel)) return;
    vec4 c = texelFetch(Sampler0, texel, level);
    ivec4 bytes = octaBytes(c);
    if (packedSheet) c = vec4(texelFetch(Sampler1, ivec2(bytes.r, row), 0).rgb, octaPackedAlpha(bytes));
    float share = weight * c.a;
    covered += weight * octaCoverage(c.a);
    colour += vec4(c.rgb * share, share);
    if (normals) {
        vec3 n;
        if (packedSheet) {
            n = octaPackedNormal(bytes);
        } else {
            vec2 xy = texelFetch(Sampler1, texel, level).rg * 2.0 - 1.0;
            n = vec3(xy, sqrt(max(0.0, 1.0 - dot(xy, xy))));
        }
        normal += vec4(basis * n * share, share);
    }
}

void main() {
    if ((Variant & 64) != 0) {
        vec4 picture = texture(Sampler0, worldPos.xy);
        if (picture.a < OCTA_CUTOUT || octaDissolved(shown, gl_FragCoord.xy)) {
            discard;
        }
        if ((Variant & 16) != 0) {
            picture = vec4(picture.rgb * picture.a, 1.0) * ColorModulator;
        } else {
            picture = minecraft_mix_light(Light0_Direction, Light1_Direction, middleSize.xyz, picture) * ColorModulator;
            picture *= lightMapColor;
        }
        fragColor = linear_fog(picture, vertexDistance, FogStart, FogEnd, FogColor);
        return;
    }
    vec4 colour = vec4(0.0), normal = vec4(0.0);
    float covered = 0.0;
    sampleFrame(frames.x, weights.x, colour, normal, covered);
    sampleFrame(frames.y, weights.y, colour, normal, covered);
    sampleFrame(frames.z, weights.z, colour, normal, covered);
    float total = weights.x + weights.y + weights.z;
    bool live = (Variant & 32) != 0;
    if (octaDissolved(shown, gl_FragCoord.xy)) {
        if (live) {
            fragColor = vec4(0.0);
            return;
        }
        discard;
    }
    if ((Variant & 16) != 0) {
        // What glows on the figure: at full light, dimmer where only part of a pixel does.
        float lit = colour.a / total;
        if (lit < GLOW_CUTOUT) {
            discard;
        }
        vec4 glow = vec4(colour.rgb / colour.a * lit, 1.0) * ColorModulator;
        fragColor = linear_fog(glow, vertexDistance, FogStart, FogEnd, FogColor);
        return;
    }
    if (live) {
        // Every texel written, the empty ones clear: the pack cuts where the coverage is under half.
        if (colour.a <= 0.0 || total <= 0.0) {
            fragColor = vec4(0.0);
            return;
        }
    } else if (covered < 0.5 * total || colour.a <= 0.0) {
        discard;
    }
    vec4 color = vec4(colour.rgb / colour.a, 1.0);
    if ((Variant & 4) != 0) {
        vec3 n = length(normal.xyz) < 1e-4 ? vec3(0.0, 1.0, 0.0) : normalize(normal.xyz);
#ifndef CAMERA_RELATIVE
        // The lights of these versions are turned with the camera, as their models' normals are; a live
        // tile's are along the world's axes, as its vertices.
        if (!live) n = transpose(IViewRotMat) * n;
#endif
        // Baked lit evenly: shaded here as a model is, from its own normals.
        color = minecraft_mix_light(Light0_Direction, Light1_Direction, n, color);
    }
    // Without normal maps the frames carry the game's shading already.
    if (live) {
        fragColor = vec4(color.rgb, octaCutoutAlpha(covered / total));
        return;
    }
    color *= ColorModulator;
    color *= lightMapColor;
    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}
