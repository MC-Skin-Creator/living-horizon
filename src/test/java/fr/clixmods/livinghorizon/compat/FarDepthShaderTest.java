package fr.clixmods.livinghorizon.compat;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code FarDepthGpu}'s fragment shaders compile as OpenGL reads them only with the defines
 * their pipelines give them: both come from {@link FarDepthShader}, and nothing goes round it.
 */
class FarDepthShaderTest {
    private static final Path MAIN = Path.of("..", "..", "src", "main");
    private static final Path SHADERS = MAIN.resolve(Path.of("resources", "assets", "livinghorizon", "shaders", "core"));
    private static final Path PIPELINES = MAIN.resolve(Path.of("java", "fr", "clixmods", "livinghorizon", "compat", "FarDepthGpu.java"));

    /** A constant, by the way these shaders write one: capitals, never a uniform or a function. */
    private static final Pattern CONSTANT = Pattern.compile("\\b[A-Z][A-Z0-9_]+\\b");
    private static final Pattern DECLARED = Pattern.compile("(?m)^\\s*(?:#define\\s+|const\\s+\\w+\\s+)([A-Z][A-Z0-9_]+)\\b");
    private static final Pattern COMMENT = Pattern.compile("//[^\\n]*|/\\*.*?\\*/", Pattern.DOTALL);
    private static final Pattern DIRECTIVE = Pattern.compile("(?m)^\\s*#(?!define)[^\\n]*");

    @Test
    void definesFollowTheVersionLine() {
        String source = "#version 330\nvoid main() {\n    gl_FragDepth = EMPTY;\n}\n";
        assertEquals("#version 330\n#define EMPTY 1.0\n#define STEPS 4.0\nvoid main() {\n    gl_FragDepth = EMPTY;\n}\n",
                FarDepthShader.withDefines(source, List.of(new FarDepthShader.Define("EMPTY", 1f), new FarDepthShader.Define("STEPS", 4f))));
        assertEquals(source, FarDepthShader.withDefines(source, List.of()));
    }

    /** What {@code depthview} found in the game: {@code far_fade_mask} reading an {@code EMPTY} only its pipeline defined. */
    @Test
    void everyConstantAShaderReadsIsDeclaredOrDefined() {
        for (FarDepthShader shader : FarDepthShader.values()) {
            String source = shader.openGlSource();
            assertTrue(source.startsWith("#version "), shader + " does not start with its #version line");
            Set<String> declared = new TreeSet<>();
            for (Matcher m = DECLARED.matcher(source); m.find(); ) declared.add(m.group(1));
            String code = DIRECTIVE.matcher(COMMENT.matcher(source).replaceAll("")).replaceAll("");
            Set<String> missing = new TreeSet<>();
            for (Matcher m = CONSTANT.matcher(code); m.find(); ) {
                if (!declared.contains(m.group())) missing.add(m.group());
            }
            assertTrue(missing.isEmpty(), shader.path + ".fsh reads " + missing + ", which neither it nor FarDepthShader's defines declare");
        }
    }

    @Test
    void everyFarDepthShaderFileIsListed() throws IOException {
        Set<String> files = new TreeSet<>(), listed = new TreeSet<>();
        try (Stream<Path> list = Files.list(SHADERS)) {
            list.map(p -> p.getFileName().toString()).filter(n -> n.startsWith("far_") && n.endsWith(".fsh"))
                    .forEach(n -> files.add(n.substring(0, n.length() - ".fsh".length())));
        }
        for (FarDepthShader shader : FarDepthShader.values()) listed.add(shader.file());
        assertEquals(files, listed, "the far_*.fsh files of " + SHADERS.toAbsolutePath() + " against FarDepthShader");
    }

    /** A fragment shader or a define written on a pipeline itself is one {@code FarDepth.compileAll()} never hears of. */
    @Test
    void pipelinesTakeTheirShaderAndDefinesFromTheTable() throws IOException {
        String source = Files.readString(PIPELINES, StandardCharsets.UTF_8);
        List<String> found = new ArrayList<>();
        for (String call : new String[]{".withFragmentShader(", ".withShaderDefine("}) {
            int count = 0;
            for (int at = source.indexOf(call); at >= 0; at = source.indexOf(call, at + 1)) count++;
            if (count != 1) found.add(call + " " + count + " times");
        }
        assertTrue(found.isEmpty(), "FarDepthGpu names a fragment shader or a define outside its one helper, which reads FarDepthShader: " + found);
    }
}
