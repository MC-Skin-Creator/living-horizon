// The depth arithmetic every far-depth shader shares: those FarDepth compiles for OpenGL
// splice this file in, those of FarDepthGpu (26.3) take it with #include. Mirrored in Java by
// DepthMath (dhViewZ, depth, distance), which DepthMathTest checks: a change here goes there too.

// How far in front of the camera a stored depth is, through a projection's two terms a and b
// (see DepthMath.terms), its depth 0..1 or -1..1.
float lhDistance(float depth, vec2 terms, bool zeroToOne) {
    float ndc = zeroToOne ? depth : depth * 2.0 - 1.0;
    return terms.y / (ndc + terms.x);
}

// The depth the game stores for a point at view-space z (negative in front of the camera),
// through its projection's two terms a and b, before any reversal: 0..1 or -1..1 mapped to 0..1.
float lhGameDepth(float z, vec2 terms, bool zeroToOne) {
    float depth = (terms.x * z + terms.y) / -z;
    return zeroToOne ? depth : depth * 0.5 + 0.5;
}

// The depth of a point brought along its line of sight from away to only to blocks from the camera
// (DepthMath.broughtTo), through the game's projection's two terms a and b.
float lhBroughtTo(float depth, vec2 terms, bool zeroToOne, float away, float to) {
    return lhGameDepth(-lhDistance(depth, terms, zeroToOne) * to / away, terms, zeroToOne);
}

// Blocks from the camera: every Distant Horizons starts its fade at 24 or farther, (near plane + 16) * 1.5.
const float LH_UNFADED = 20.0;

// Whether the fade could reach a depth of the game's, seen at at (0..1 from the bottom left corner)
// through the inverse of its view-projection; brought is then that depth in front of where the fade starts.
//
// Never the sky's depth instead: the fade reads the game's depth with a linear filter, and a trace of a
// neighbour's made such a pixel ground at the end of the world, faded out completely, a rim along the
// entities' outline.
bool lhOutOfFade(float depth, vec2 at, mat4 inverseViewProjection, vec2 terms, bool zeroToOne, out float brought) {
    vec4 point = inverseViewProjection * vec4(at * 2.0 - 1.0, zeroToOne ? depth : depth * 2.0 - 1.0, 1.0);
    float away = length(point.xyz / point.w);
    brought = lhBroughtTo(depth, terms, zeroToOne, away, LH_UNFADED);
    return away > LH_UNFADED;
}

// Distant Horizons' stored depth d back to view-space z (negative in front of the camera).
// dh: its projection's terms a and b, 1 when its depth is -1..1, its empty depth. With its whole
// projection's inverse known (exact), through that: view bobbing moves its depth too. at: where
// on the screen, 0..1 from the bottom left corner.
float lhDhViewZ(float d, vec4 dh, bool exact, mat4 dhInverse, vec2 at) {
    float ndc = dh.z > 0.5 ? d * 2.0 - 1.0 : d;
    if (exact) {
        vec4 p = dhInverse * vec4(at * 2.0 - 1.0, ndc, 1.0);
        return -1.0 / p.w;
    }
    return -dh.y / (ndc + dh.x);
}

// Whether two depths are the same one worked out twice (DepthMath.sameDepth), a few last digits
// apart. Reversed, a depth shrinks with distance and its digits with it: a fixed margin there is a
// hair up close and a whole block 200 blocks away.
bool lhSameDepth(float depth, float other, bool reversed) {
    return abs(depth - other) <= (reversed ? other * 2.0e-6 : 2.5e-7);
}

// Whether a point, relative to the camera, stands over the game's own chunks: chunks holds
// their lowest x, lowest z, highest x and highest z, relative to the camera (DepthMath.chunks).
bool lhOverChunks(vec3 at, vec4 chunks) {
    return at.x >= chunks.x && at.x <= chunks.z && at.z >= chunks.y && at.z <= chunks.w;
}

// Whether a point, relative to the camera, stands where the game draws its own terrain: over a
// chunk it holds and draws (marked in loaded, a texel per chunk from the lowest x and z of chunks:
// DepthMath.chunkCell), and, with Sodium, within its render distance up or down (vertical: the
// camera's height in its section, Sodium's distance or 0 without it; DepthMath.sodiumDrawsHeight).
// Elsewhere Distant Horizons draws alone, as past the render distance.
float lhSectionGap(float low) {
    float near = low - 1.0, far = low + 17.0;
    return near > 0.0 ? near : (far < 0.0 ? -far : 0.0);
}

bool lhGameChunk(vec3 at, vec4 chunks, sampler2D loaded, vec4 vertical) {
    if (!lhOverChunks(at, chunks)) return false;
    ivec2 size = textureSize(loaded, 0);
    ivec2 cell = clamp(ivec2(floor((at.xz - chunks.xy) / 16.0)), ivec2(0), size - 1);
    if (!(texelFetch(loaded, cell, 0).r > 0.5)) return false;
    if (vertical.y > 0.0) {
        float bottom = floor((vertical.x + at.y) / 16.0) * 16.0 - vertical.x;
        if (!(abs(lhSectionGap(bottom)) < vertical.y)) return false;
    }
    return true;
}

// The depth view's colour for a stored depth: near white to black at planes.y, logarithmic so
// that a block away and the horizon are both readable; the sky in dark blue.
vec4 lhDepthShade(float d, vec2 terms, vec2 planes, bool reversed, bool zeroToOne) {
    if (reversed ? d <= 0.0 : d >= 1.0) return vec4(0.08, 0.12, 0.32, 1.0);
    float near = planes.x, far = planes.y;
    float linear = lhDistance(d, terms, zeroToOne);
    float shade = 1.0 - log(max(linear, near) / near) / log(far / near);
    return vec4(vec3(clamp(shade, 0.0, 1.0)), 1.0);
}
