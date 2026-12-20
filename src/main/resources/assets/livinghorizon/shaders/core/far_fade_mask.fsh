#version 330
#extension GL_ARB_separate_shader_objects : require

// Before Distant Horizons fades the game's picture into its terrain: the entities' pixels read as
// sky, which the fade leaves alone. An entity is where the depth changed as the entities were drawn
// and nothing was drawn over it since (water, which must fade). All the rest keeps its depth: the
// game's terrain and water fade as without the mod.

uniform sampler2D InSampler;
// The depth before a step's entities, and after them.
uniform sampler2D Before;
uniform sampler2D After;

layout(location = 0) in vec2 texCoord;

void main() {
    float drawn = texture(After, texCoord).r;
    if (drawn == texture(Before, texCoord).r || texture(InSampler, texCoord).r != drawn) discard;
    gl_FragDepth = EMPTY;
}
