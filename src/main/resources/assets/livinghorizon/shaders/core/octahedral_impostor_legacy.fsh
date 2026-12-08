#version 150

// Living Horizon: one octahedral impostor (render/impostor/OctahedralImpostors), Minecraft 1.20.1 to
// 1.21.5. The same as octahedral_impostor.fsh, with the game's plain uniforms of those versions; see
// octahedral_impostor_legacy.vsh for VARIANT and CAMERA_RELATIVE.

#ifdef VARIANT
const int Variant = VARIANT;
#else
uniform int Variant;
#endif

#moj_import <light.glsl>
#moj_import <fog.glsl>
#moj_import <livinghorizon:octahedral_impostor.glsl>

// The page's colours, and its normal map with the depth in blue: the same layout. Packed (Variant 8), the
// page holds a colour's place, the normal, the alpha and the depth, and Sampler1 the palettes.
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

out vec4 fragColor;

// The page's glow layer (Variant & 16) is drawn over the figure, whose eyes are often less than a pixel.
const float GLOW_CUTOUT = 0.2;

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
    // Packed, trimmed (TrimmedFrames): the frame's rectangle, read texel by texel at the plane's level.
    ivec2 pageSize = textureSize(Sampler0, 0), at = ivec2(0);
    float lod = octaLod(dx, dy, pageSize);
    int row = octaPaletteRow(sheetV, gridTall.y), level = clamp(int(floor(lod)), 0, OCTA_LEVELS - 1);
    int top = int(sheetV.x * float(pageSize.y) + 0.5);
    ivec4 rect = ivec4(0);
    if (packedSheet) {
        rect = octaRect(texelFetch(Sampler1, ivec2(OCTA_COLOURS + frame, row), 0), at);
        if (rect.z == 0) return;
    }
    if (normals && (Variant & 2) != 0) {
        // Read where the surface is, not where the frame's plane is: one step, from the depth there.
        float depth = packedSheet ? octaTrimmedDepth(Sampler0, octaFramePoint(uv), lod, rect, at, top)
                : texture(Sampler1, octaAtlas(frame, uv, sheetV, gridTall.y)).b;
        float out_ = (1.0 - 2.0 * depth) * size * 0.5;
        vec3 v = normalize(worldPos);
        float along = dot(v, basis[2]);
        if (abs(along) > 1e-3) uv += out_ / along * vec2(dot(v, basis[0]), -dot(v, basis[1])) / size;
    }
    if (any(lessThan(uv, vec2(0.0))) || any(greaterThan(uv, vec2(1.0)))) return;
    ivec3 texel = octaTexel(octaAtlas(frame, uv, sheetV, gridTall.y), pageSize, dx, dy);
    if (packedSheet) {
        ivec2 trimmed;
        if (!octaTrimmedTexel(octaFramePoint(uv), level, rect, at, top, trimmed)) return;
        texel = ivec3(trimmed, level);
    }
    vec4 c = texelFetch(Sampler0, texel.xy, texel.z);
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
            vec2 xy = texelFetch(Sampler1, texel.xy, texel.z).rg * 2.0 - 1.0;
            n = vec3(xy, sqrt(max(0.0, 1.0 - dot(xy, xy))));
        }
        normal += vec4(basis * n * share, share);
    }
}

void main() {
    vec4 colour = vec4(0.0), normal = vec4(0.0);
    float covered = 0.0;
    sampleFrame(frames.x, weights.x, colour, normal, covered);
    sampleFrame(frames.y, weights.y, colour, normal, covered);
    sampleFrame(frames.z, weights.z, colour, normal, covered);
    float total = weights.x + weights.y + weights.z;
    if ((Variant & 16) != 0) {
        // What glows on the figure: at full light, dimmer where only part of a pixel does.
        float lit = colour.a / total;
        if (lit < GLOW_CUTOUT) {
            discard;
        }
        vec4 glow = vec4(colour.rgb / colour.a * min(1.0, 2.0 * lit), 1.0) * ColorModulator;
        fragColor = linear_fog(glow, vertexDistance, FogStart, FogEnd, FogColor);
        return;
    }
    if (covered < 0.5 * total || colour.a <= 0.0) {
        discard;
    }
    vec4 color = vec4(colour.rgb / colour.a, 1.0);
    if ((Variant & 4) != 0) {
        vec3 n = length(normal.xyz) < 1e-4 ? vec3(0.0, 1.0, 0.0) : normalize(normal.xyz);
#ifndef CAMERA_RELATIVE
        // The lights of these versions are turned with the camera, as their models' normals are.
        n = transpose(IViewRotMat) * n;
#endif
        // Baked lit evenly: shaded here as a model is, from its own normals.
        color = minecraft_mix_light(Light0_Direction, Light1_Direction, n, color);
    }
    // Without normal maps the frames carry the game's shading already.
    color *= ColorModulator;
    color *= lightMapColor;
    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}
