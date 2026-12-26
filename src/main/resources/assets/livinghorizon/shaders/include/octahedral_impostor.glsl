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

// The alpha a coverage is stored as (octaCoverage's inverse): half at the cut, so that a shader pack
// cutting a live tile (LiveTiles) where it cuts a classic picture cuts it where the mod's shader would.
float octaCutoutAlpha(float coverage) {
    coverage = clamp(coverage, 0.0, 1.0);
    return coverage < 0.5 ? 2.0 * coverage * OCTA_CUTOUT : OCTA_CUTOUT + (2.0 * coverage - 1.0) * (1.0 - OCTA_CUTOUT);
}

// Whether a figure coming in or going out (render/Dissolve) leaves this pixel out: shown of 254 of
// them are drawn, all of them at 255, spread evenly by an 8x8 Bayer matrix on the target drawn into.
// Asked last: a pixel leaving before its frames are read spoils the level its neighbours read theirs at.
bool octaDissolved(int shown, vec2 pixel) {
    if (shown == 255) return false;
    int x = int(pixel.x) & 7, y = int(pixel.y) & 7, m = x ^ y;
    int order = (m & 1) << 5 | (y & 1) << 4 | (m & 2) << 2 | (y & 2) << 1 | (m & 4) >> 1 | (y & 4) >> 2;
    return float(order) + 0.5 >= float(shown) * (64.0 / 254.0);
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

// Where a point of a frame would be in the page with a frame a tile, eight tiles a row
// (ImpostorViews.frameX, frameY). sheetV: the v of the sheet's top and the height of its row; tall:
// tiles down that row. Every sheet's frames are trimmed (octaTrimmedTexel), which moves a frame but
// never scales it: the fragment shaders take only how this point moves from one pixel to the next,
// for the level, and never read the page there (it may even fall past the sheet).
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

// The level of detail a frame is read at, from how far a point moves across the page (size, its
// pixels) from one pixel to the next (dx, dy). Its floor is the level whose texels are nearest the
// pixel's size on screen, rounded to the finer one, as the game reads a model's texture. A texel is
// read whole there (octaTrimmedTexel, texelFetch), never blended with the texels round it nor with
// another level: blended, a picture was blurred next to its model, whose low resolution texels the
// game draws as hard squares.
float octaLod(vec2 dx, vec2 dy, ivec2 size) {
    vec2 x = dx * vec2(size), y = dy * vec2(size);
    return 0.5 * log2(max(max(dot(x, x), dot(y, y)), 1e-8));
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

// The row of the frames' table beside a sheet's first tile row (octaTableRect): sheetV is that row's
// top and the sheet's height, as fractions of the page's, and tall its tile rows.
int octaTableRow(vec2 sheetV, int tall) {
    return int(sheetV.x / sheetV.y * float(tall) + 0.5);
}

// Every sheet's frames are trimmed (TrimmedFrames, which mirrors this), whatever its page holds: each
// frame keeps the rectangle of its tile where it shows, its edges on texels of every level (multiples
// of 8 pixels), packed with the others into the sheet's rows. Its rectangle is one value (octaRect):
// a texel of the frames' table after the palette's colours, which only a packed page fills; beside a
// normal map, four bytes in its alpha (octaNormalMapRect).
const int OCTA_COLOURS = 256;
// Pixels across a frame (ImpostorViews.FRAME).
const float OCTA_FRAME = 64.0;
// Texels across a page's first level (ImpostorViews.TILE times VIEWS), along whose rows a normal map
// keeps the rectangles of its sheets.
const int OCTA_PAGE_WIDTH = 512;

// A point of a frame, in its tile's pixels, kept off the strip of it never read (OCTA_INSET).
vec2 octaFramePoint(vec2 uv) {
    return clamp(uv, OCTA_INSET, 1.0 - OCTA_INSET) * OCTA_FRAME;
}

// A frame's rectangle in its tile, in pixels: where it starts (xy) and its size (zw), 0 wide for a
// frame that shows nothing; at: where it starts in the sheet.
ivec4 octaRect(vec4 texel, out ivec2 at) {
    ivec4 b = octaBytes(texel);
    int code = b.r | (b.g << 8) | (b.b << 16) | (b.a << 24);
    at = ivec2(code >> 12 & 63, code >> 18 & 255) * 8;
    if ((code & (1 << 26)) != 0) return ivec4(0);
    return ivec4(code & 7, code >> 3 & 7, (code >> 6 & 7) + 1, (code >> 9 & 7) + 1) * 8;
}

// A frame's rectangle from the frames' table (a plain or a packed page's Sampler1): its texel after
// the colours, in the sheet's row of the table (octaTableRow).
ivec4 octaTableRect(sampler2D table, int frame, int row, out ivec2 at) {
    return octaRect(texelFetch(table, ivec2(OCTA_COLOURS + frame, row), 0), at);
}

// A frame's rectangle beside a normal map, which leaves no room for a table: the four bytes of its
// value, lowest first, in the alpha of texels 4 * frame to 4 * frame + 3 of the normal map's first
// level, counted row by row from the sheet's first row (top, pixels down the page); the four on one
// row, a page's width being a multiple of four. The shaders read no other alpha of a normal map.
ivec4 octaNormalMapRect(sampler2D normalMap, int frame, int top, out ivec2 at) {
    int first = 4 * frame;
    ivec2 t = ivec2(first % OCTA_PAGE_WIDTH, top + first / OCTA_PAGE_WIDTH);
    return octaRect(vec4(texelFetch(normalMap, t, 0).a, texelFetch(normalMap, t + ivec2(1, 0), 0).a,
            texelFetch(normalMap, t + ivec2(2, 0), 0).a, texelFetch(normalMap, t + ivec2(3, 0), 0).a), at);
}

// The texel of a trimmed frame at a point of its tile (p, pixels) at a level, top the sheet's first
// row down the page in pixels; false outside its rectangle, where the frame shows nothing.
bool octaTrimmedTexel(vec2 p, int level, ivec4 rect, ivec2 at, int top, out ivec2 texel) {
    ivec2 local = (ivec2(floor(p)) >> level) - (rect.xy >> level);
    texel = (at >> level) + local + ivec2(0, top >> level);
    return all(greaterThanEqual(local, ivec2(0))) && all(lessThan(local, rect.zw >> level));
}

// Where a page keeps a texel's depth, as a mask for dot(): a packed page in alpha, a normal map in
// blue. Its empty texels hold 0.5 in either, the frame's plane.
const vec4 OCTA_PACKED_DEPTH = vec4(0.0, 0.0, 0.0, 1.0);
const vec4 OCTA_NORMAL_MAP_DEPTH = vec4(0.0, 0.0, 1.0, 0.0);

// One texel's depth in a trimmed frame, in the channel of the page that holds it: kept in its
// rectangle, the edge standing for the depth its tile held round the figure (3 texels at each level);
// farther, the frame's plane.
float octaTrimmedDepthAt(sampler2D page, vec4 channel, ivec2 t, int level, ivec4 rect, ivec2 at, int top) {
    ivec2 lo = rect.xy >> level, hi = ((rect.xy + rect.zw) >> level) - 1;
    ivec2 c = clamp(t, lo, hi);
    if (any(greaterThan(abs(t - c), ivec2(3)))) return 0.5;
    return dot(texelFetch(page, (at >> level) + c - lo + ivec2(0, top >> level), level), channel);
}

// The depth of a trimmed frame at a point of its tile (p, pixels), at a level, blended between the
// four texels round it.
float octaTrimmedDepthLinear(sampler2D page, vec4 channel, vec2 p, int level, ivec4 rect, ivec2 at, int top) {
    vec2 q = p / float(1 << level) - 0.5;
    ivec2 i = ivec2(floor(q));
    vec2 f = q - floor(q);
    float d00 = octaTrimmedDepthAt(page, channel, i, level, rect, at, top);
    float d10 = octaTrimmedDepthAt(page, channel, i + ivec2(1, 0), level, rect, at, top);
    float d01 = octaTrimmedDepthAt(page, channel, i + ivec2(0, 1), level, rect, at, top);
    float d11 = octaTrimmedDepthAt(page, channel, i + ivec2(1, 1), level, rect, at, top);
    return mix(mix(d00, d10, f.x), mix(d01, d11, f.x), f.y);
}

// The depth of a trimmed frame at a point of its tile (p, pixels), read as the page's sampler read it
// before the frames were trimmed: the nearest texel magnified, blended between two levels farther
// (lod: octaLod). Read at one level only, a texel here and there moved across the figure. channel:
// OCTA_PACKED_DEPTH or OCTA_NORMAL_MAP_DEPTH, for the page read.
float octaTrimmedDepth(sampler2D page, vec4 channel, vec2 p, float lod, ivec4 rect, ivec2 at, int top) {
    if (lod <= 0.0) return octaTrimmedDepthAt(page, channel, ivec2(floor(p)), 0, rect, at, top);
    float l = min(lod, float(OCTA_LEVELS - 1));
    int level = int(floor(l));
    float depth = octaTrimmedDepthLinear(page, channel, p, level, rect, at, top);
    if (level < OCTA_LEVELS - 1) depth = mix(depth, octaTrimmedDepthLinear(page, channel, p, level + 1, rect, at, top), l - float(level));
    return depth;
}

// How much of a shader pack's light on a figure is ambient (its sky), the rest coming from its sun or
// moon along the normal: the ratio octaPackShade works with.
const float OCTA_PACK_AMBIENT = 0.45;

// About what a shader pack lights a side facing n with (a normal in the world), its shadow light at
// light: the sky's part, a little more for a side facing up, and the sun's or moon's.
float octaPackLight(vec3 n, vec3 light) {
    return OCTA_PACK_AMBIENT * (0.75 + 0.25 * n.y) + (1.0 - OCTA_PACK_AMBIENT) * max(dot(n, light), 0.0);
}

// What a live tile's pixel facing n is multiplied by for a shader pack: the pack lights the tile's quad,
// square to the line of sight through the figure's middle (ImpostorRenderer.liveQuad), as one side
// facing the camera, and the figure's sides as the light falls on each. The pack's light on the quad,
// times this, is about what it gives the model's side there. A side facing the camera, as most of what
// shows of a model does, gets exactly the quad's light, whatever the pack's share of ambient light.
float octaPackShade(vec3 n, vec3 light, vec3 middle) {
    return octaPackLight(n, light) / max(octaPackLight(-normalize(middle), light), 0.05);
}
