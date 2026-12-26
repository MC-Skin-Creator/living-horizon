#version 150

// Living Horizon: one octahedral impostor (render/impostor/OctahedralImpostors), Minecraft 1.20.1 to
// 1.21.5. The same as octahedral_impostor.vsh, with the game's plain uniforms of those versions.
// The variant (OctahedralImpostors.BLEND, PARALLAX, NORMALS) is the define VARIANT where the game
// takes defines (from 1.21.2), a uniform before. CAMERA_RELATIVE: the vertices come relative to the
// camera along the world's axes (from 1.20.5); before, turned with the camera, which IViewRotMat undoes.
// LIVE (Variant 32): the figure's tile in the live texture (render/impostor/LiveTiles), for a shader
// pack to draw: the corner goes to the tile, while the point of the quad stays where it is on screen,
// so that the frames, their weights and the parallax are worked out as on screen. Its vertices come
// along the world's axes whatever the version.
// CLASSIC (Variant 64): a classic picture coming in or going out (render/Dissolve), its quad drawn as the
// game's entity shader draws it. Its vertices are any entity's, the alpha of their colour what there is of
// the figure; worldPos holds where the page is read, middleSize the normal.

#ifdef VARIANT
const int Variant = VARIANT;
#else
uniform int Variant;
#endif

#moj_import <livinghorizon:octahedral_impostor.glsl>

// The figure's middle, from the camera.
in vec3 Position;
// Red and green: the figure's yaw, 16 bits, in the game's degrees (0 south, 90 west); blue: frames along a side.
in vec4 Color;
// x: blocks along a side of a frame; y: the sheet's first tile row + 256 * (tile rows of the page - 1) + 65536 * its own.
in vec2 UV0;
// x: the corner (0 to 3) + 4 * the band's first strip; y: its left column, its right one * 16, its strips * 256.
// LIVE: x the corner, y the pixels along a side of the tile.
in ivec2 UV1;
// LIVE: where the tile starts in the live texture, in pixels from its left and top.
in ivec2 UV2;
in vec3 Normal;

uniform sampler2D Sampler2;

uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform int FogShape;
#ifndef CAMERA_RELATIVE
uniform mat3 IViewRotMat;
#endif

out float vertexDistance;
out vec4 lightMapColor;
// The point of the quad, from the camera, along the world's axes.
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
// How much of the figure is there as it comes or goes (render/Dissolve): 255 for one drawn whole.
flat out int shown;

void main() {
    bool live = (Variant & 32) != 0;
    shown = int(Color.a * 255.0 + 0.5);
    if ((Variant & 64) != 0) {
        gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
#ifdef CAMERA_RELATIVE
        vec3 from = Position;
#else
        vec3 from = IViewRotMat * Position;
#endif
        vertexDistance = FogShape == 0 ? length(from) : max(length(from.xz), abs(from.y));
        lightMapColor = texelFetch(Sampler2, UV2 / 16, 0);
        worldPos = vec3(UV0, 0.0);
        middleSize = vec4(Normal, 0.0);
        frames = ivec3(0);
        weights = vec3(0.0);
        sheetV = vec2(0.0);
        gridTall = ivec2(0);
        yaw = 0.0;
        return;
    }
#ifdef CAMERA_RELATIVE
    vec3 middle = Position;
#else
    vec3 middle = live ? Position : IViewRotMat * Position;
#endif
    float size = UV0.x;
    int code = int(UV0.y + 0.5);
    int tiles = code / 256 % 256 + 1, tall = code / 65536;
    sheetV = vec2(float(code % 256) / float(tiles), float(tall) / float(tiles));
    int grid = int(Color.b * 255.0 + 0.5);
    gridTall = ivec2(grid, tall);
    yaw = radians((floor(Color.r * 255.0 + 0.5) * 256.0 + floor(Color.g * 255.0 + 0.5)) / 65536.0 * 360.0);
    middleSize = vec4(middle, size);

    int band = UV1.y, corner = live ? UV1.x : UV1.x % 4;
    // LIVE: the whole quad, as the shader pack draws it (ImpostorRenderer.liveQuad).
    vec3 position = live ? octaCorner(middle, corner, 0, 8, 0, 15, size)
            : octaCorner(middle, corner, UV1.x / 4, band / 256, band % 16, band / 16 % 16, size);
    octaPick(-normalize(middle), yaw, grid, (Variant & 1) != 0, frames, weights);
    worldPos = position;

    if (live) {
        // In the live texture's pixels (an orthographic projection, y down): the top of the quad at the
        // top of the tile. No fog nor light where the figure stands: the pack adds its own.
        bool right = corner == 1 || corner == 2, top = corner >= 2;
        vec2 pixel = vec2(UV2) + vec2(right ? 1.0 : 0.0, top ? 0.0 : 1.0) * float(UV1.y);
        gl_Position = ProjMat * vec4(pixel, 0.0, 1.0);
        vertexDistance = 0.0;
        lightMapColor = vec4(1.0);
        return;
    }
#ifdef CAMERA_RELATIVE
    gl_Position = ProjMat * ModelViewMat * vec4(position, 1.0);
#else
    // Back into the camera's turn, which the vertices of these versions carry.
    gl_Position = ProjMat * ModelViewMat * vec4(transpose(IViewRotMat) * position, 1.0);
#endif
    vertexDistance = FogShape == 0 ? length(position) : max(length(position.xz), abs(position.y));
    lightMapColor = texelFetch(Sampler2, UV2 / 16, 0);
}
