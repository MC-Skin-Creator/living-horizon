package fr.clixmods.livinghorizon.render.impostor;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Under a shader pack the live tiles are shaded as the pack lights each side of the model, against
 * the light it gives the tile's quad, which faces the camera. Shaded with the game's light, and leant
 * up towards the sun, the pictures were lit twice: far brighter than their models by day, and flat.
 */
class LiveShadeTest {
    private static final Path SHADERS = Path.of("..", "..", "src", "main", "resources", "assets", "livinghorizon", "shaders");

    @Test
    void theQuadFacesTheCameraAsTheShaderAssumes() throws IOException {
        // The tile's quad is square to the line of sight (ImpostorRenderer.liveQuad), never leant back:
        // the shader divides by the pack's light on a side facing the camera.
        assertTrue(read("include/octahedral_impostor.glsl").contains("octaPackLight(-normalize(middle), light)"));
    }

    @Test
    void theLiveTilesAreShadedForThePackNotForTheGame() throws IOException {
        for (String shader : List.of("octahedral_impostor.fsh", "octahedral_impostor_renderpearl.fsh")) {
            String text = read("core/" + shader);
            assertTrue(text.contains("octaPackShade(n, normalize(packLight), middleSize.xyz)"), shader);
        }
        for (String shader : List.of("octahedral_impostor.vsh", "octahedral_impostor_renderpearl.vsh")) {
            assertTrue(read("core/" + shader).contains("packLight = Normal;"), shader);
        }
    }

    private static String read(String file) throws IOException {
        return Files.readString(SHADERS.resolve(file), StandardCharsets.UTF_8);
    }
}
