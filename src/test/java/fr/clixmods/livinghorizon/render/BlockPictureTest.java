package fr.clixmods.livinghorizon.render;

import fr.clixmods.livinghorizon.GameBoot;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which blocks share a simplified image, and which way each is turned. */
class BlockPictureTest {
    @BeforeAll
    static void boot() {
        GameBoot.start();
    }

    private static CompoundTag data(String name, String value) {
        CompoundTag data = new CompoundTag();
        data.putString(name, value);
        return data;
    }

    private static long look(CompoundTag data) {
        return BlockPicture.look("chest", data, true, false);
    }

    @Test
    void chestsFacingAnyWayShareAnImage() {
        BlockState chest = Blocks.CHEST.defaultBlockState();
        for (Direction way : Direction.Plane.HORIZONTAL) {
            BlockState turned = chest.setValue(ChestBlock.FACING, way).setValue(ChestBlock.WATERLOGGED, true);
            assertEquals(chest, BlockPicture.unturned(turned));
            assertEquals(way.toYRot(), BlockPicture.yaw(turned));
        }
        BlockState half = chest.setValue(ChestBlock.TYPE, ChestType.LEFT);
        assertNotEquals(chest, BlockPicture.unturned(half), "half of a double chest looks otherwise");
    }

    @Test
    void aHeadTurnsBySixteenths() {
        BlockState head = Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 5);
        assertEquals(112.5f, BlockPicture.yaw(head));
        assertEquals(Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, 0), BlockPicture.unturned(head));
    }

    @Test
    void whatNeverShowsMakesNoOtherLook() {
        long empty = look(new CompoundTag());
        assertEquals(empty, look(data("Items", "diamonds")));
        assertEquals(empty, look(data("CustomName", "Mine")));
        assertNotEquals(empty, look(data("patterns", "creeper")));
        CompoundTag placed = data("id", "minecraft:chest");
        placed.putInt("x", 12);
        assertEquals(empty, look(placed));
        // Another mod may draw what a chest holds: only its place is left out.
        assertNotEquals(BlockPicture.look("chest", new CompoundTag(), false, false),
                BlockPicture.look("chest", data("Items", "diamonds"), false, false));
    }

    @Test
    void theChestsOfChristmasHaveImagesOfTheirOwn() {
        assertFalse(BlockPicture.christmas(LocalDate.of(2026, 12, 23)));
        assertTrue(BlockPicture.christmas(LocalDate.of(2026, 12, 24)));
        assertTrue(BlockPicture.christmas(LocalDate.of(2026, 12, 26)));
        assertFalse(BlockPicture.christmas(LocalDate.of(2026, 12, 27)));
        assertNotEquals(BlockPicture.look("chest", new CompoundTag(), true, false), BlockPicture.look("chest", new CompoundTag(), true, true));
    }
}
