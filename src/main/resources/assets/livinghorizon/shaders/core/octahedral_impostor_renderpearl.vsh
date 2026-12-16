#version 330
#extension GL_ARB_separate_shader_objects : require

// Living Horizon: one octahedral impostor (render/impostor/OctahedralImpostors), Minecraft 26.3.
// The four vertices of a figure, or of each of its bands, carry the same values but their corner:
// this shader places the corner, square to the camera, and picks the frames of the figure's
// hemi-octahedron round the camera's direction. BLEND: the three round it, weighted; else the nearest.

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
layout(location = 3) in ivec2 UV1;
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

void main() {
    vec3 middle = Position;
    float size = UV0.x;
    int code = int(UV0.y + 0.5);
    int tiles = code / 256 % 256 + 1, tall = code / 65536;
    sheetV = vec2(float(code % 256) / float(tiles), float(tall) / float(tiles));
    int grid = int(Color.b * 255.0 + 0.5);
    gridTall = ivec2(grid, tall);
    yaw = radians((floor(Color.r * 255.0 + 0.5) * 256.0 + floor(Color.g * 255.0 + 0.5)) / 65536.0 * 360.0);
    middleSize = vec4(middle, size);

    int band = UV1.y;
    vec3 position = octaCorner(middle, UV1.x % 4, UV1.x / 4, band / 256, band % 16, band / 16 % 16, size);
#ifdef BLEND
    octaPick(-normalize(middle), yaw, grid, true, frames, weights);
#else
    octaPick(-normalize(middle), yaw, grid, false, frames, weights);
#endif
    worldPos = position;

    gl_Position = ProjMat * ModelViewMat * vec4(position, 1.0);
    sphericalVertexDistance = fog_spherical_distance(position);
    cylindricalVertexDistance = fog_cylindrical_distance(position);
    lightMapColor = sample_lightmap(Sampler2, UV2);
}
