package fr.clixmods.livinghorizon.compat;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class CobblemonTest {
    @Test
    void aLookComesBackAsItWasKept() {
        Set<String> aspects = new LinkedHashSet<>(List.of("alolan", "female", "shiny"));
        Cobblemon.Look look = Cobblemon.unpack(Cobblemon.pack("cobblemon:vulpix", aspects));
        assertEquals(new Cobblemon.Look("cobblemon:vulpix", aspects), look);
    }

    @Test
    void aPokemonWithoutAspectsKeepsItsSpecies() {
        assertEquals(new Cobblemon.Look("cobblemon:snorlax", Set.of()), Cobblemon.unpack(Cobblemon.pack("cobblemon:snorlax", Set.of())));
    }

    @Test
    void nothingKeptGivesNothingBack() {
        // A copy saved before this was kept, or by a server without it: Cobblemon's own look stays.
        assertNull(Cobblemon.unpack(""));
        assertNull(Cobblemon.unpack("\nshiny"));
    }
}
