package fr.clixmods.livinghorizon.compat.terrain.mod;

import me.cortex.voxy.client.core.IrisVoxyRenderPipeline;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The link to Voxy, against stand-ins of its classes (in {@code me.cortex.voxy} under the tests)
 * whose shader pipeline data fails to load, as Voxy 0.2.21's does without Iris (issue #467).
 */
class VoxyLinkTest {
    @Test
    void linksWithoutIrisWhenTheShaderPipelineCannotLoad() {
        assertDoesNotThrow(() -> VoxyLink.link(false));
        assertFalse(VoxyLink.underShaders(new IrisVoxyRenderPipeline()), "without Iris Voxy never draws through a pack");
    }

    @Test
    void withIrisTheShaderPipelineIsStillNeeded() {
        assertThrows(NoClassDefFoundError.class, () -> VoxyLink.link(true));
    }
}
