package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.GameBoot;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.world.level.biome.Biomes;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A biome of Distant Horizons' terrain is named by the game's own: the name it gives is the registry's. */
class DistantHorizonsBiomeTest {
    private static final String ITS_NAME = "minecraft:worldgen/biome";

    @BeforeAll
    static void boot() {
        GameBoot.start();
    }

    @Test
    void namesTheBiomeAndNotItsRegistry() {
        //? if >=26.3 {
        /*HolderLookup.Provider registries = VanillaRegistries.createWorldLookup();
        *///?} else
        HolderLookup.Provider registries = VanillaRegistries.createLookup();
        Holder<?> plains = registries.lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.PLAINS);
        assertEquals("minecraft:plains", DistantHorizonsWorld.biomeId(plains, ITS_NAME));
        assertEquals("", DistantHorizonsWorld.biomeId(null, ITS_NAME), "no biome known, rather than one no game has");
        assertEquals("minecraft:desert", DistantHorizonsWorld.biomeId(null, "minecraft:desert"), "a version that names it right");
    }
}
