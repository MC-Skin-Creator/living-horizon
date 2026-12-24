package fr.clixmods.livinghorizon.track;

import fr.clixmods.livinghorizon.GameBoot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The chests and other blocks drawn as entities, kept from one game to the next and the nearest chosen. */
class BlockMemoryTest {
    private static HolderGetter<Block> known;

    @TempDir
    Path folder;

    @BeforeAll
    static void boot() {
        GameBoot.start();
        //? if >=1.21.2 {
        known = BuiltInRegistries.BLOCK;
        //?} else
        /*known = BuiltInRegistries.BLOCK.asLookup();*/
    }

    @Test
    void aFileGivesBackWhatWasSaved() {
        BlockState chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.WEST);
        CompoundTag data = new CompoundTag();
        data.putString("id", "minecraft:chest");
        BlockPos pos = new BlockPos(-1_200_000, -60, 3_000_001);
        Path file = folder.resolve("blocks").resolve("overworld.dat");
        BlockMemory.write(file, List.of(new BlockMemory.Saved(pos, chest, data, false),
                new BlockMemory.Saved(BlockPos.ZERO, Blocks.BELL.defaultBlockState(), data, null)));

        List<BlockMemory.Placed> read = BlockMemory.read(file, known);
        assertEquals(2, read.size());
        assertEquals(pos, read.get(0).pos());
        assertEquals(chest, read.get(0).state());
        assertEquals(Blocks.BELL.defaultBlockState(), read.get(1).state());
    }

    /** A world never entered has no file, and one cut short gives nothing rather than stopping the game. */
    @Test
    void aFileMissingOrBrokenGivesNothing() throws IOException {
        assertTrue(BlockMemory.read(folder.resolve("none.dat"), known).isEmpty());
        Path broken = Files.write(folder.resolve("broken.dat"), new byte[]{31, -117, 8, 0});
        assertTrue(BlockMemory.read(broken, known).isEmpty());
    }

    @Test
    void theNearestAreChosen() {
        List<BlockMemory.Placed> all = new ArrayList<>();
        for (int x = 0; x < 100; x++) {
            all.add(new BlockMemory.Placed(new BlockPos(x * 7 % 100, 64, 0), Blocks.CHEST.defaultBlockState(), null, null));
        }
        Set<Integer> chosen = BlockMemory.nearest(all, 10, 0, 64, 0).stream()
                .map(block -> block.pos().getX()).collect(Collectors.toSet());
        assertEquals(Set.of(0, 1, 2, 3, 4, 5, 6, 7, 8, 9), chosen);
        assertEquals(100, BlockMemory.nearest(all, 512, 0, 64, 0).size());
        assertTrue(BlockMemory.nearest(all, 0, 0, 64, 0).isEmpty());
    }
}
