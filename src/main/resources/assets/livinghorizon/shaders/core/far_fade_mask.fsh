#version 330
#extension GL_ARB_separate_shader_objects : require

#include <livinghorizon:far_depth.glsl>

// Before Distant Horizons fades the game's picture into its terrain: the entities' pixels are brought
// in front of where the fade starts, which leaves them alone. An entity is where the depth changed as
// the entities were drawn and nothing was drawn over it since (water, which must fade). All the rest
// keeps its depth: the game's terrain and water fade as without the mod.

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

void main() {
    float drawn = texture(After, texCoord).r;
    if (drawn == texture(Before, texCoord).r || texture(InSampler, texCoord).r != drawn) discard;
    float brought;
    if (!lhOutOfFade(drawn, texCoord / Exact.y, InverseViewProjection, Game.xy, Game.w > 0.5, brought)) discard;
    gl_FragDepth = brought;
}
