package fr.clixmods.livinghorizon.render.impostor;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The octahedral shaders cut their pictures out where the game's cut-out shader cuts the classic
 * ones: at the alpha the pages' ramp gives half coverage ({@link ImpostorPixels#CUT}). Cut at 0.5,
 * every edge lost part of a pixel at each mip level, and a mob seen front on far away shrank to a
 * sliver (issue #459).
 */
class OctahedralCutoutTest {
    private static final Path SHADERS = Path.of("..", "..", "src", "main", "resources", "assets", "livinghorizon", "shaders", "core");
    private static final Pattern CUTOUT = Pattern.compile("const float CUTOUT = ([0-9.]+);");

    @Test
    void everyOctahedralShaderCutsWhereThePagesRampDoes() throws IOException {
        for (String shader : List.of("octahedral_impostor.fsh", "octahedral_impostor_legacy.fsh", "octahedral_impostor_renderpearl.fsh")) {
            Matcher matcher = CUTOUT.matcher(Files.readString(SHADERS.resolve(shader), StandardCharsets.UTF_8));
            assertTrue(matcher.find(), shader + " has no CUTOUT");
            assertEquals(ImpostorPixels.CUT / 255.0, Double.parseDouble(matcher.group(1)), 1.0 / 255, shader);
        }
    }
}
