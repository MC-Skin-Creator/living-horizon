#version 330
#extension GL_ARB_separate_shader_objects : require

#include <livinghorizon:far_depth.glsl>

// Before Distant Horizons fades the game's picture into its terrain: the entities' pixels are brought
// in front of where the fade starts, which leaves them alone. An entity is where the depth changed as
// the entities were drawn and nothing was drawn over it since (water, which must fade). All the rest
// keeps its depth: the game's terrain and water fade as without the mod.
//
// Never emptied to read as sky: the fade reads this depth with a linear filter, and a trace of a
// neighbour's depth made an emptied pixel ground at the end of the world, faded out completely, a rim
// along the entities' outline.

uniform sampler2D InSampler;
// The depth before a step's entities, and after them.
uniform sampler2D Before;
uniform sampler2D After;

// As far_depth_merge.fsh has it.
layout(std140) uniform LhFarDepth {
    vec4 Dh;
    vec4 Game;
    mat4 DhInverse;
    vec4 Exact;
    mat4 InverseViewProjection;
    vec4 Chunks;
    vec4 Vertical;
};

layout(location = 0) in vec2 texCoord;

// Blocks from the camera: every Distant Horizons starts its fade at 24 or farther, (near plane + 16) * 1.5.
const float UNFADED = 20.0;

void main() {
    float drawn = texture(After, texCoord).r;
    if (drawn == texture(Before, texCoord).r || texture(InSampler, texCoord).r != drawn) discard;
    bool zeroToOne = Game.w > 0.5;
    vec4 at = InverseViewProjection * vec4(texCoord / Exact.y * 2.0 - 1.0, zeroToOne ? drawn : drawn * 2.0 - 1.0, 1.0);
    float away = length(at.xyz / at.w);
    if (!(away > UNFADED)) discard;
    gl_FragDepth = lhBroughtTo(drawn, Game.xy, zeroToOne, away, UNFADED);
}
