package fr.clixmods.livinghorizon.track;

import fr.clixmods.livinghorizon.GameBoot;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld.Surface;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import net.minecraft.world.level.dimension.DimensionType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The animals guessed from what Voxy or Distant Horizons recorded, where no seed is known. */
class RecordedLandTest {
    private static final String OVERWORLD = "minecraft:overworld";
    /** Some of what the game's tags hold; the {@code noseed} game test reads the real ones. */
    private static Map<TagKey<Block>, Set<Block>> tags;

    @BeforeAll
    static void boot() {
        GameBoot.start();
        // Once the game is started: its blocks cannot be made before.
        tags = Map.of(
                BlockTags.ANIMALS_SPAWNABLE_ON, Set.of(Blocks.GRASS_BLOCK),
                BlockTags.GOATS_SPAWNABLE_ON, Set.of(Blocks.GRASS_BLOCK, Blocks.STONE, Blocks.SNOW, Blocks.SNOW_BLOCK),
                BlockTags.MOOSHROOMS_SPAWNABLE_ON, Set.of(Blocks.MYCELIUM),
                BlockTags.SAND, Set.of(Blocks.SAND),
                BlockTags.FLOWERS, Set.of(Blocks.POPPY),
                BlockTags.REPLACEABLE, Set.of(Blocks.WATER, Blocks.LAVA, Blocks.FERN, Blocks.SNOW, Blocks.TALL_GRASS));
    }

    private static RecordedLand.World world(boolean end) {
        DimensionType type = SeedDraws.vanillaLookup().lookupOrThrow(Registries.DIMENSION_TYPE)
                .getOrThrow(end ? BuiltinDimensionTypes.END : BuiltinDimensionTypes.OVERWORLD).value();
        return new RecordedLand.World(end ? "minecraft:the_end" : OVERWORLD, RecordedLand.seed(7), type, 63, end, SeedDraws.Tags.of(null));
    }

    /** Every animal of 40 by 40 chunks of one land. */
    private static List<PositionsMessage.Mob> all(RecordedLand.World world, RecordedLand.Columns land) {
        List<PositionsMessage.Mob> mobs = new ArrayList<>();
        for (int cx = 0; cx < 40; cx++) {
            for (int cz = 0; cz < 40; cz++) mobs.addAll(RecordedLand.draw(world, land, cx, cz));
        }
        return mobs;
    }

    /** A block tag is what a server sent: there is none here, and the ground is known by its height alone. */
    private static Surface grass(String biome) {
        return new Surface(69, biome, false, null);
    }

    private static Set<String> kinds(List<PositionsMessage.Mob> mobs) {
        return mobs.stream().map(mob -> MobKinds.type(mob.kind())).collect(Collectors.toSet());
    }

    @Test
    void drawsTheAnimalsOfTheBiomeOnTheGround() {
        List<PositionsMessage.Mob> plains = all(world(false), (x, z) -> grass("minecraft:plains"));
        assertTrue(plains.size() > 200, "too few animals on 1600 chunks of plains: " + plains.size());
        assertTrue(kinds(plains).containsAll(Set.of("minecraft:cow", "minecraft:sheep", "minecraft:horse")), "" + kinds(plains));
        for (PositionsMessage.Mob mob : plains) {
            assertEquals(70, mob.y());
            assertEquals(OVERWORLD, mob.dimension());
            assertTrue(SeedDraws.foreseen(mob.id()));
        }
        Set<String> snowy = kinds(all(world(false), (x, z) -> grass("minecraft:snowy_plains")));
        assertTrue(snowy.contains("minecraft:polar_bear") && !snowy.contains("minecraft:cow"), "" + snowy);
    }

    @Test
    void drawsTheSameEveryTimeAndOthersInAnotherWorld() {
        RecordedLand.Columns land = (x, z) -> grass("minecraft:plains");
        assertEquals(all(world(false), land), all(world(false), land));
        assertNotEquals(RecordedLand.seed(7), RecordedLand.seed(8));
        assertNotEquals(7, RecordedLand.seed(7), "a number of its own, never taken for the world's");
    }

    @Test
    void leavesOutWhatItCannotTell() {
        // Nothing recorded: not the same as no animal, it is asked again.
        assertNull(RecordedLand.draw(world(false), (x, z) -> null, 0, 0));
        // A mod's biome, or a far terrain that keeps none.
        assertTrue(all(world(false), (x, z) -> grass("terralith:yellowstone")).isEmpty());
        assertTrue(all(world(false), (x, z) -> grass("")).isEmpty());
        // Only part of the chunk recorded: none stands on the rest.
        for (PositionsMessage.Mob mob : all(world(false), (x, z) -> (x & 15) < 9 ? grass("minecraft:plains") : null)) {
            assertTrue(((int) Math.floor(mob.x()) & 15) < 11, "on a column nobody recorded, at " + mob.x());
        }
    }

    @Test
    void standsThemOnNaturalGroundOnly() {
        for (BlockState no : List.of(Blocks.WATER.defaultBlockState(), Blocks.LAVA.defaultBlockState(), Blocks.OAK_LEAVES.defaultBlockState(),
                Blocks.OAK_PLANKS.defaultBlockState(), Blocks.STONE_BRICKS.defaultBlockState(), Blocks.GLASS.defaultBlockState(),
                Blocks.WHEAT.defaultBlockState(), Blocks.FARMLAND.defaultBlockState(), Blocks.TORCH.defaultBlockState())) {
            assertEquals(Integer.MIN_VALUE, stand(no), "on " + no);
        }
        for (BlockState yes : List.of(Blocks.GRASS_BLOCK.defaultBlockState(), Blocks.SAND.defaultBlockState(),
                Blocks.SNOW_BLOCK.defaultBlockState(), Blocks.MYCELIUM.defaultBlockState(), Blocks.STONE.defaultBlockState())) {
            assertEquals(70, stand(yes), "on " + yes);
        }
        // The top block is what grew on the ground: their feet are beside it, not over it.
        assertEquals(69, stand(Blocks.FERN.defaultBlockState()));
        assertEquals(69, stand(Blocks.POPPY.defaultBlockState()));
        assertEquals(69, stand(Blocks.SNOW.defaultBlockState()));
        assertEquals(68, stand(Blocks.TALL_GRASS.defaultBlockState().setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER)));
        // A mod that keeps the height alone.
        assertEquals(70, RecordedLand.stand(new Surface(69, "minecraft:plains", false, null), false));
        assertEquals(Integer.MIN_VALUE, RecordedLand.stand(new Surface(62, "minecraft:plains", true, null), false));
    }

    private static int stand(BlockState block) {
        return RecordedLand.stand(new Surface(69, "minecraft:plains", false, block), false,
                (state, tag) -> tags.getOrDefault(tag, Set.of()).contains(state.getBlock()));
    }

    @Test
    void fillsTheEndWithEndermenOnItsStone() {
        List<PositionsMessage.Mob> end = all(world(true), (x, z) -> new Surface(60, "minecraft:end_highlands", false,
                (x >> 4 & 1) == 0 ? Blocks.END_STONE.defaultBlockState() : Blocks.CHORUS_PLANT.defaultBlockState()));
        assertFalse(end.isEmpty());
        assertEquals(Set.of("minecraft:enderman"), kinds(end));
        for (PositionsMessage.Mob mob : end) {
            assertEquals(61, mob.y());
            assertEquals(0, (int) Math.floor(mob.x()) >> 4 & 1, "on a chorus plant");
        }
    }
}
