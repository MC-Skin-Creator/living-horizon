#version 330
#extension GL_ARB_separate_shader_objects : require

#include <livinghorizon:far_depth.glsl>

// The game's depth given back once the entities are drawn, with the world's pass split around
// them (SplitPass): where the depth is still what the merge wrote, nothing was drawn there since,
// and the depth before the merge comes back; anywhere else an entity was drawn, and it stays.
// What the merge wrote is worked out again here as far_depth_merge.fsh does, from the same
// Distant Horizons' depth and terms.

uniform sampler2D Saved;
uniform sampler2D Current;
uniform sampler2D DhDepth;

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
    float saved = texture(Saved, texCoord).r;
    float current = texture(Current, texCoord).r;
    float merged = saved;
    float d = texture(DhDepth, texCoord).r;
    vec2 at = texCoord / Exact.y;
    if (d != Dh.w && at.x <= 1.0 && at.y <= 1.0) {
        float z = lhDhViewZ(d, Dh, Exact.x > 0.5, DhInverse, at);
        if (z < 0.0) {
            float depth = lhGameDepth(z, Game.xy, Game.w > 0.5);
            if (Game.z > 0.5 ? depth > 0.0 : depth < 1.0) {
                depth = clamp(depth, 0.0, 1.0);
                // The merge's depth test: only where Distant Horizons' terrain was nearer.
                if (Game.z > 0.5 ? depth > saved : depth < saved) merged = depth;
            }
        }
    }
    gl_FragDepth = lhSameDepth(current, merged, Game.z > 0.5) ? saved : current;
}
