package fr.clixmods.livinghorizon.compat.terrain.depth;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the hidden-mob test hands over of a mob ({@code OcclusionQueries.sight}), kept by the
 * frame beside its copy: it must say so once it is no longer the one the answers go to, or a
 * copy would be asked about from answers that never come.
 */
class OcclusionSightTest {
    private final UUID mob = UUID.randomUUID();

    @BeforeEach
    @AfterEach
    void forgetEverything() {
        OcclusionQueries.clear();
    }

    @Test
    void nothingIsHandedOverBeforeAnAnswer() {
        assertNull(OcclusionQueries.sight(mob));
    }

    @Test
    void theSameIsHandedOverWhileItsMobIsKept() {
        OcclusionQueries.answer(mob, false, OcclusionQueries.frame());
        Object sight = OcclusionQueries.sight(mob);
        assertNotNull(sight);
        assertTrue(OcclusionQueries.kept(sight));
        OcclusionQueries.answer(mob, true, OcclusionQueries.frame());
        assertSame(sight, OcclusionQueries.sight(mob));
        assertTrue(OcclusionQueries.kept(sight));
    }

    @Test
    void letGoWhenTheGameDrawsTheMobItself() {
        OcclusionQueries.answer(mob, false, OcclusionQueries.frame());
        Object sight = OcclusionQueries.sight(mob);
        OcclusionQueries.forget(mob);
        assertFalse(OcclusionQueries.kept(sight));
        assertNull(OcclusionQueries.sight(mob));
        // The next answers go to another: never to the one handed over before.
        OcclusionQueries.answer(mob, true, OcclusionQueries.frame());
        assertNotSame(sight, OcclusionQueries.sight(mob));
        assertFalse(OcclusionQueries.kept(sight));
    }

    @Test
    void letGoWithAnotherWorld() {
        OcclusionQueries.answer(mob, false, OcclusionQueries.frame());
        Object sight = OcclusionQueries.sight(mob);
        OcclusionQueries.clear();
        assertFalse(OcclusionQueries.kept(sight));
    }

    @Test
    void keptWhenACopyTakesOverWithARecentAnswer() {
        OcclusionQueries.answer(mob, false, OcclusionQueries.frame());
        Object sight = OcclusionQueries.sight(mob);
        OcclusionQueries.takesOver(mob);
        assertTrue(OcclusionQueries.kept(sight));
        assertSame(sight, OcclusionQueries.sight(mob));
    }
}
