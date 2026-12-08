// Living Horizon: what the octahedral impostor shaders share (render/impostor/OctahedralImpostors).
// 1.21.6 to 26.2 take it with #moj_import, 26.3 with #include. Mirrored in Java by ImpostorViews
// (frameDirection, pick, frameX, frameY), which ImpostorViewsTest checks: a change here goes there too.

// Tiles across a page (ImpostorViews.VIEWS), and the strip of a frame never read (ImpostorRenderer.INSET).
const float OCTA_TILES = 8.0;
const float OCTA_INSET = 1.0 / 16.0;
// Mip levels of a page (ImpostorAtlas.MIPS).
const int OCTA_LEVELS = 4;

// The alpha the pages store for half coverage, where the game's cut-out shader cuts a picture
// (ImpostorPixels.CUT, 26 of 255): their alpha is a steep ramp through it.
const float OCTA_CUTOUT = 0.1;

// How much of a pixel a frame covers, from the alpha it stores: half at the cut, none at 0, all at 1.
// The frames' coverages are blended, and the figure kept where they cover half: one frame alone is
// cut where the game cuts a classic picture, and a frame weighing little shows no fringe round the
// others. Cut at 0.5 on the alpha itself, every edge lost part of a pixel at each mip level, and a
// mob seen front on far away shrank to a sliver.
float octaCoverage(float alpha) {
    return alpha < OCTA_CUTOUT ? 0.5 * alpha / OCTA_CUTOUT : 0.5 + 0.5 * (alpha - OCTA_CUTOUT) / (1.0 - OCTA_CUTOUT);
}

// A direction from the figure, given by its angle round in the game's yaw (0 south, 90 west).
vec3 octaYawDirection(float angle, float across, float up) {
    return vec3(-sin(angle) * across, up, cos(angle) * across);
}

// The way to the camera of grid point (i, j), in the figure's own frame.
vec3 octaGridDirection(ivec2 point, int grid) {
    vec2 g = vec2(point) * (2.0 / float(grid - 1)) - 1.0;
    vec3 d = vec3((g.x + g.y) * 0.5, 0.0, (g.x - g.y) * 0.5);
    d.y = 1.0 - abs(d.x) - abs(d.z);
    return normalize(d);
}

// The camera of one frame, in the world: right, up, back towards the camera.
mat3 octaFrameBasis(int frame, int grid, float yaw) {
    vec3 local = octaGridDirection(ivec2(frame % grid, frame / grid), grid);
    float across = length(local.xz);
    // Straight above, the frame was drawn facing the figure's front.
    float around = across < 1e-4 ? 0.0 : atan(-local.x, local.z);
    vec3 back = octaYawDirection(around + yaw, across, local.y);
    vec3 forward = -octaYawDirection(around + yaw, 1.0, 0.0);
    vec3 right = normalize(vec3(-forward.z, 0.0, forward.x));
    vec3 up = cross(right, -back);
    return mat3(right, up, back);
}

// Where a point of the world, seen from the camera, falls in a frame, 0 to 1, v down: its line of
// sight met with the frame's plane through the figure's middle.
vec2 octaFrameUv(vec3 point, vec3 middle, mat3 basis, float size) {
    vec3 ray = normalize(point);
    float along = dot(ray, basis[2]);
    float t = abs(along) < 1e-4 ? length(middle) : dot(middle, basis[2]) / along;
    vec3 on = ray * t - middle;
    return vec2(dot(on, basis[0]) / size + 0.5, 0.5 - dot(on, basis[1]) / size);
}

// The three frames round the camera's way from the figure (toCamera, in the world), and their
// weights; with blend false, the nearest of the cell's four corners alone (ImpostorViews.pick).
void octaPick(vec3 toCamera, float yaw, int grid, bool blend, out ivec3 frames, out vec3 weights) {
    float across = length(toCamera.xz);
    float around = atan(-toCamera.x, toCamera.z) - yaw;
    vec3 local = octaYawDirection(around, across, max(toCamera.y, 0.0));
    vec3 dir = normalize(local);
    local /= abs(local.x) + abs(local.y) + abs(local.z);
    vec2 g = vec2(local.x + local.z, local.x - local.z);
    vec2 at = (g * 0.5 + 0.5) * float(grid - 1);
    ivec2 cell = clamp(ivec2(floor(at)), ivec2(0), ivec2(grid - 2));
    vec2 f = clamp(at - vec2(cell), 0.0, 1.0);
    if (!blend) {
        // The nearest by angle: on the unfolded grid a lighter corner can be nearer.
        int nearest = cell.x + grid * cell.y;
        float best = -2.0;
        for (int corner = 0; corner < 4; corner++) {
            ivec2 point = cell + ivec2(corner % 2, corner / 2);
            float d = dot(octaGridDirection(point, grid), dir);
            if (d > best) {
                best = d;
                nearest = point.x + grid * point.y;
            }
        }
        frames = ivec3(nearest);
        weights = vec3(1.0, 0.0, 0.0);
        return;
    }
    ivec2 a, b = cell + ivec2(1, 0), c = cell + ivec2(0, 1);
    if (f.x + f.y <= 1.0) {
        a = cell;
        weights = vec3(1.0 - f.x - f.y, f.x, f.y);
    } else {
        a = cell + ivec2(1, 1);
        weights = vec3(f.x + f.y - 1.0, 1.0 - f.y, 1.0 - f.x);
    }
    frames = ivec3(a.x + grid * a.y, b.x + grid * b.y, c.x + grid * c.y);
}

// Where a point of a frame is in the page. sheetV: the v of the sheet's top and the height of its
// row; tall: tiles down that row. Eight tiles a row, a frame a tile (ImpostorViews.frameX, frameY).
vec2 octaAtlas(int frame, vec2 uv, vec2 sheetV, int tall) {
    float column = float(frame % 8), row = float(frame / 8);
    uv = clamp(uv, OCTA_INSET, 1.0 - OCTA_INSET);
    return vec2((column + uv.x) / OCTA_TILES, sheetV.x + (row + uv.y) / float(tall) * sheetV.y);
}

// A corner of the quad, or of one of its bands, square to the line of sight. corner: 0 to 3
// (bottom left, bottom right, top right, top left); band: its first strip, how many strips, its
// left and right columns of 16 (ImpostorPixels.bands); a whole quad is strip 0, 8 strips, 0 to 15.
vec3 octaCorner(vec3 middle, int corner, int first, int strips, int left, int right, float size) {
    vec3 forward = normalize(middle);
    vec3 side = vec3(-forward.z, 0.0, forward.x);
    side = length(side) < 1e-4 ? vec3(1.0, 0.0, 0.0) : normalize(side);
    vec3 up = cross(side, forward);
    bool far = corner == 1 || corner == 2;
    bool high = corner >= 2;
    float x = (far ? float(right + 1) : float(left)) / 16.0 - 0.5;
    float y = 0.5 - (high ? float(first) : float(first + strips)) / 8.0;
    return middle + (side * x + up * y) * size;
}

// The texel of a page a frame is read from at a point (xy) and its level (z): the level whose texels
// are nearest the pixel's size on screen, rounded to the finer one, as the game reads a model's
// texture. dx, dy: how far the point moves across the page from one pixel to the next. Read whole
// (texelFetch), never blended with the texels round it nor with another level: blended, a picture was
// blurred next to its model, whose low resolution texels the game draws as hard squares.
ivec3 octaTexel(vec2 at, ivec2 size, vec2 dx, vec2 dy) {
    vec2 x = dx * vec2(size), y = dy * vec2(size);
    float lod = 0.5 * log2(max(max(dot(x, x), dot(y, y)), 1e-8));
    int level = clamp(int(floor(lod)), 0, OCTA_LEVELS - 1);
    ivec2 levelSize = max(size / (1 << level), ivec2(1));
    return ivec3(clamp(ivec2(at * vec2(levelSize)), ivec2(0), levelSize - 1), level);
}

// A packed texel (ImpostorAtlas.PACKED; mirrored in Java by PackedTexels: a change here goes there
// too), its four bytes as read: red the colour's place in the sheet's palette, green and blue the
// normal's five bits across and down with three of the alpha's six bits above each, alpha the depth.
ivec4 octaBytes(vec4 texel) {
    return ivec4(texel * 255.0 + 0.5);
}

// The packed alpha, 0 to 1: the code'th value the ramp stores (OCTA_CUTOUT exact), 63 whole.
float octaPackedAlpha(ivec4 bytes) {
    int code = (bytes.g >> 5) | ((bytes.b >> 5) << 3);
    return code == 0 ? 0.0 : code == 63 ? 1.0 : float(4 * code - 2) / 255.0;
}

// The packed normal, as the frame's camera saw it: its hemi-octahedral place, 31 steps each way.
vec3 octaPackedNormal(ivec4 bytes) {
    vec2 ab = vec2(float(min(bytes.g & 31, 30)), float(min(bytes.b & 31, 30))) / 30.0 * 2.0 - 1.0;
    vec2 uv = vec2(ab.x + ab.y, ab.x - ab.y) * 0.5;
    return normalize(vec3(uv, 1.0 - abs(uv.x) - abs(uv.y)));
}

// The row of the palettes beside a sheet's first tile row: sheetV is that row's top and the sheet's
// height, as fractions of the page's, and tall its tile rows.
int octaPaletteRow(vec2 sheetV, int tall) {
    return int(sheetV.x / sheetV.y * float(tall) + 0.5);
}
