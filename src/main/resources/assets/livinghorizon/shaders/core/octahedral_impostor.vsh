#version 330

// Living Horizon: one octahedral impostor (render/impostor/OctahedralImpostors), Minecraft 1.21.6 to 26.2.
// The four vertices of a figure, or of each of its bands, carry the same values but their corner:
// this shader places the corner, square to the camera, and picks the frames of the figure's
// hemi-octahedron round the camera's direction. BLEND: the three round it, weighted; else the nearest.

#moj_import <minecraft:fog.glsl>
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>
#moj_import <livinghorizon:octahedral_impostor.glsl>

// The figure's middle, from the camera.
in vec3 Position;
// Red and green: the figure's yaw, 16 bits, in the game's degrees (0 south, 90 west); blue: frames along a side.
in vec4 Color;
// x: blocks along a side of a frame; y: the sheet's first tile row + 256 * (tile rows of the page - 1) + 65536 * its own.
in vec2 UV0;
// x: the corner (0 to 3) + 4 * the band's first strip; y: its left column, its right one * 16, its strips * 256.
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler2;

out float sphericalVertexDistance;
out float cylindricalVertexDistance;
out vec4 lightMapColor;
// The point of the quad, from the camera.
out vec3 worldPos;
// The figure's middle, and blocks along a side of a frame.
flat out vec4 middleSize;
flat out ivec3 frames;
flat out vec3 weights;
// The page's v of the sheet's top, and the height of its row.
flat out vec2 sheetV;
// Frames along a side, and tiles down the sheet's row.
flat out ivec2 gridTall;
// The figure's yaw, in radians.
flat out float yaw;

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
    lightMapColor = texelFetch(Sampler2, UV2 / 16, 0);
}
