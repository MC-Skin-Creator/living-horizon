#version 330
#extension GL_ARB_separate_shader_objects : require

// Living Horizon: one octahedral impostor (render/impostor/OctahedralImpostors), Minecraft 26.3.
// The four vertices of a figure, or of each of its bands, carry the same values but their corner:
// this shader places the corner, square to the camera, and picks the frames of the figure's
// hemi-octahedron round the camera's direction. BLEND: the three round it, weighted; else the nearest.
// LIVE: the figure's tile in the live texture (render/impostor/LiveTiles), for a shader pack to draw:
// the corner goes to the tile, while the point of the quad stays where it is on screen, so that the
// frames, their weights and the parallax are worked out as on screen.
// CLASSIC: a classic picture coming in or going out (render/Dissolve), its quad drawn as the game's entity
// shader draws it. Its vertices are any entity's, the alpha of their colour what there is of the figure;
// worldPos holds where the page is read, middleSize the normal.

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:sample_lightmap.glsl>
#include <livinghorizon:octahedral_impostor.glsl>

// The figure's middle, from the camera.
layout(location = 0) in vec3 Position;
// Red and green: the figure's yaw, 16 bits, in the game's degrees (0 south, 90 west); blue: frames along a side.
layout(location = 1) in vec4 Color;
// x: blocks along a side of a frame; y: the sheet's first tile row + 256 * (tile rows of the page - 1) + 65536 * its own.
layout(location = 2) in vec2 UV0;
// x: the corner (0 to 3) + 4 * the band's first strip; y: its left column, its right one * 16, its strips * 256.
// LIVE: x the corner, y the pixels along a side of the tile.
layout(location = 3) in ivec2 UV1;
// LIVE: where the tile starts in the live texture, in pixels from its left and top.
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec3 Normal;

uniform sampler2D Sampler2;

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec4 lightMapColor;
// The point of the quad, from the camera.
layout(location = 3) out vec3 worldPos;
// The figure's middle, and blocks along a side of a frame.
layout(location = 4) flat out vec4 middleSize;
layout(location = 5) flat out ivec3 frames;
layout(location = 6) flat out vec3 weights;
// The page's v of the sheet's top, and the height of its row.
layout(location = 7) flat out vec2 sheetV;
// Frames along a side, and tiles down the sheet's row.
layout(location = 8) flat out ivec2 gridTall;
// The figure's yaw, in radians.
layout(location = 9) flat out float yaw;
// LIVE: where the shader pack's sun or moon is (ImpostorRenderer.liveLight), zero when not known.
layout(location = 10) flat out vec3 packLight;
// How much of the figure is there as it comes or goes (render/Dissolve): 255 for one drawn whole.
layout(location = 11) flat out int shown;

void main() {
    shown = int(Color.a * 255.0 + 0.5);
#ifdef CLASSIC
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);
    lightMapColor = sample_lightmap(Sampler2, UV2);
    worldPos = vec3(UV0, 0.0);
    middleSize = vec4(Normal, 0.0);
    frames = ivec3(0);
    weights = vec3(0.0);
    sheetV = vec2(0.0);
    gridTall = ivec2(0);
    yaw = 0.0;
    packLight = vec3(0.0);
#else
    vec3 middle = Position;
    float size = UV0.x;
    int code = int(UV0.y + 0.5);
    int tiles = code / 256 % 256 + 1, tall = code / 65536;
    sheetV = vec2(float(code % 256) / float(tiles), float(tall) / float(tiles));
    int grid = int(Color.b * 255.0 + 0.5);
    gridTall = ivec2(grid, tall);
    yaw = radians((floor(Color.r * 255.0 + 0.5) * 256.0 + floor(Color.g * 255.0 + 0.5)) / 65536.0 * 360.0);
    middleSize = vec4(middle, size);

#ifdef LIVE
    // The whole quad, as the shader pack draws it (ImpostorRenderer.liveQuad).
    int corner = UV1.x;
    vec3 position = octaCorner(middle, corner, 0, 8, 0, 15, size);
#else
    int band = UV1.y;
    vec3 position = octaCorner(middle, UV1.x % 4, UV1.x / 4, band / 256, band % 16, band / 16 % 16, size);
#endif
#ifdef BLEND
    octaPick(-normalize(middle), yaw, grid, true, frames, weights);
#else
    octaPick(-normalize(middle), yaw, grid, false, frames, weights);
#endif
    worldPos = position;

#ifdef LIVE
    // In the live texture's pixels (an orthographic projection, y down): the top of the quad at the
    // top of the tile. No fog nor light where the figure stands: the pack adds its own.
    bool right = corner == 1 || corner == 2, top = corner >= 2;
    vec2 pixel = vec2(UV2) + vec2(right ? 1.0 : 0.0, top ? 0.0 : 1.0) * float(UV1.y);
    gl_Position = ProjMat * vec4(pixel, 0.0, 1.0);
    sphericalVertexDistance = 0.0;
    cylindricalVertexDistance = 0.0;
    lightMapColor = vec4(1.0);
    packLight = Normal;
#else
    packLight = vec3(0.0);
    gl_Position = ProjMat * ModelViewMat * vec4(position, 1.0);
    sphericalVertexDistance = fog_spherical_distance(position);
    cylindricalVertexDistance = fog_cylindrical_distance(position);
    lightMapColor = sample_lightmap(Sampler2, UV2);
#endif
#endif
}
