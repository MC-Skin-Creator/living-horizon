#version 330
#extension GL_ARB_separate_shader_objects : require

#include <livinghorizon:far_depth.glsl>

// Distant Horizons' depth, turned into the game's: back to a distance in front of the camera
// through Distant Horizons' projection, then forward through the game's. Drawn where it is
// nearer than what is there, before the entities, so that its hills hide the distant mobs.
// The same as FarDepth's OpenGL program (compileDh), both from far_depth.glsl.
//
// Only its terrain past the chunks the game holds: this depth stays for the rest of the frame,
// and the game's water, drawn after the entities, would fight with Distant Horizons' own water
// over the game's chunks, where the game draws its terrain itself. A chunk within the render
// distance the game has not loaded is Distant Horizons' to draw, and merged as past them.

uniform sampler2D DhDepth;
// A texel per chunk of Chunks, red where the game holds it.
uniform sampler2D LhChunks;

layout(std140) uniform LhFarDepth {
    // Distant Horizons' projection terms a and b, 1 when its depth is -1..1, its empty depth.
    vec4 Dh;
    // The game's terms a and b, 1 when its depth is reversed, 1 when it is 0..1.
    vec4 Game;
    // The inverse of Distant Horizons' whole projection: view bobbing moves its depth too.
    mat4 DhInverse;
    // 1 when DhInverse is known; the fraction of the texture the world is drawn to (a pack's render scale).
    vec4 Exact;
    // The game's view and projection undone: from the screen back to the world, relative to the camera.
    mat4 InverseViewProjection;
    // The game's chunks, relative to the camera: lowest x, lowest z, highest x, highest z.
    vec4 Chunks;    // The camera's height in its section, Sodium's render distance in blocks (0 without Sodium).
    vec4 Vertical;
};

layout(location = 0) in vec2 texCoord;

void main() {
    float d = texture(DhDepth, texCoord).r;
    // Where on the screen: a pack may draw the world in the bottom left corner of the texture.
    vec2 at = texCoord / Exact.y;
    if (d == Dh.w || at.x > 1.0 || at.y > 1.0) discard;
    float z = lhDhViewZ(d, Dh, Exact.x > 0.5, DhInverse, at);
    if (!(z < 0.0)) discard;
    float depth = lhGameDepth(z, Game.xy, Game.w > 0.5);
    if (Game.z > 0.5 ? !(depth > 0.0) : !(depth < 1.0)) discard;
    depth = clamp(depth, 0.0, 1.0);
    vec4 world = InverseViewProjection * vec4(at * 2.0 - 1.0, Game.w > 0.5 ? depth : depth * 2.0 - 1.0, 1.0);
    if (lhGameChunk(world.xyz / world.w, Chunks, LhChunks, Vertical)) discard;
    gl_FragDepth = depth;
}
