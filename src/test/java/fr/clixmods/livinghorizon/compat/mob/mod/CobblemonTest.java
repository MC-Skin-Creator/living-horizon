package fr.clixmods.livinghorizon.compat.mob.mod;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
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
        assertEquals(new Cobblemon.Look("cobblemon:vulpix", aspects), Cobblemon.unpack(Cobblemon.pack("cobblemon:vulpix", aspects)));
        assertEquals(new Cobblemon.Look("cobblemon:snorlax", Set.of()), Cobblemon.unpack(Cobblemon.pack("cobblemon:snorlax", Set.of())));
    }

    @Test
    void nothingKeptGivesNothingBack() {
        assertNull(Cobblemon.unpack(""));
        assertNull(Cobblemon.unpack("\nshiny"));
    }

    @Test
    void aSaveWithoutTheLookGivesItsSpeciesAndShine() {
        // Cobblemon's own save of a shiny Pikachu, as a server shares it.
        CompoundTag pokemon = new CompoundTag();
        pokemon.putString("Species", "cobblemon:pikachu");
        pokemon.putBoolean("Shiny", true);
        ListTag forced = new ListTag();
        forced.add(StringTag.valueOf("female"));
        pokemon.put("ForcedAspects", forced);
        assertEquals(new Cobblemon.Look("cobblemon:pikachu", new LinkedHashSet<>(List.of("female", "shiny"))), Cobblemon.fromSave(pokemon));
        assertNull(Cobblemon.fromSave(new CompoundTag()));
    }
}
