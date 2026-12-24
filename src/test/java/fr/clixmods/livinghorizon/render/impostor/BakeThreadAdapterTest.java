package fr.clixmods.livinghorizon.render.impostor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** How the picture thread draws a render type, from its name. */
class BakeThreadAdapterTest {
    @Test
    void anOutlineIsNotDrawnButABannersPatternsAre() {
        assertEquals(BakeThread.Adapter.SKIPPED, BakeThread.adapter("minecraft:pipeline/outline_cull", false));
        assertEquals(BakeThread.Adapter.SKIPPED, BakeThread.adapter("minecraft:pipeline/entity_shadow", true));
        assertEquals(BakeThread.Adapter.TRANSLUCENT, BakeThread.adapter("minecraft:pipeline/entity_no_outline", true));
        assertEquals(BakeThread.Adapter.TRANSLUCENT, BakeThread.adapter("entity_no_outline", true));
    }

    @Test
    void theOthersFollowTheirFamily() {
        assertEquals(BakeThread.Adapter.EYES, BakeThread.adapter("minecraft:pipeline/eyes", true));
        assertEquals(BakeThread.Adapter.SOLID, BakeThread.adapter("minecraft:pipeline/entity_cutout", false));
        assertEquals(BakeThread.Adapter.TRANSLUCENT, BakeThread.adapter("minecraft:pipeline/entity_translucent", true));
    }
}
