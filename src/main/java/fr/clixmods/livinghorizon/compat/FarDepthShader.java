package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.render.DepthFar;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * The fragment shaders {@code FarDepthGpu}'s pipelines draw with (26.3), each with the defines
 * its pipelines give it. Named here and nowhere else: the pipelines take the file and the defines
 * from this table, and so does {@link FarDepth#compileAll()}, which compiles the same shaders as
 * OpenGL reads them on a game that has no such pipeline. A define written on a pipeline alone
 * is one that compile never hears of.
 */
enum FarDepthShader {
    MERGE("far_depth_merge"),
    /** {@code EMPTY}: the depth of a pixel nothing was drawn on, the sky's. */
    FADE_MASK("far_fade_mask", new Define("EMPTY", DepthFar.REVERSED ? 0f : 1f)),
    RESTORE("far_depth_restore"),
    VIEW("far_depth_view"),
    VISIBILITY("far_visibility"),
    /** Read by a pipeline from 26.4 only: before, the game has one of its own. */
    BLIT("far_blit_depth");

    /** A name the game's shader loader defines for a shader, as {@code withShaderDefine} takes it. */
    record Define(String name, float value) {
    }

    /** The shader's path in the mod's namespace, as a pipeline names it: {@code core/far_fade_mask}. */
    final String path;
    final List<Define> defines;

    FarDepthShader(String file, Define... defines) {
        this.path = "core/" + file;
        this.defines = List.of(defines);
    }

    /** The file's name without its extension, which the errors of a compile name it by. */
    String file() {
        return path.substring(path.indexOf('/') + 1);
    }

    /**
     * The shader as OpenGL compiles it, without the game's shader loader: its defines and the
     * shared depth arithmetic ({@link GlPrograms#withDepthMath}) written into it.
     */
    String openGlSource() {
        String resource = "/assets/livinghorizon/shaders/" + path + ".fsh";
        try (InputStream in = FarDepthShader.class.getResourceAsStream(resource)) {
            if (in == null) throw new IllegalStateException("missing " + resource);
            String source = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return GlPrograms.withDepthMath(withDefines(source, defines));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * {@code source} with {@code defines} on the lines after its first, the {@code #version}
     * one: where the game's shader loader writes them, and the only place GLSL takes them.
     */
    static String withDefines(String source, List<Define> defines) {
        if (defines.isEmpty()) return source;
        int afterVersion = source.indexOf('\n') + 1;
        StringBuilder written = new StringBuilder(source.length() + 32 * defines.size()).append(source, 0, afterVersion);
        for (Define define : defines) written.append("#define ").append(define.name()).append(' ').append(define.value()).append('\n');
        return written.append(source, afterVersion, source.length()).toString();
    }
}
