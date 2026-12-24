package fr.clixmods.livinghorizon.track;

import fr.clixmods.livinghorizon.GameBoot;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.entity.item.ItemEntity;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What builders leave in the world is told from the mobs, by its class for other mods' too. */
class DecorationsTest {
    /** Another mod's frame, built on the game's. */
    private abstract static class ModFrame extends ItemFrame {
        private ModFrame() {
            super(null, null);
        }
    }

    @BeforeAll
    static void boot() {
        GameBoot.start();
    }

    @Test
    void decorationsAreToldByTheirClass() {
        assertTrue(Decorations.kindOf(ArmorStand.class));
        assertTrue(Decorations.kindOf(ItemFrame.class));
        assertTrue(Decorations.kindOf(ModFrame.class));
        assertTrue(Decorations.kindOf(Display.ItemDisplay.class));
        //? if >=26.3
        /*assertTrue(Decorations.kindOf(net.minecraft.world.entity.decoration.Cushion.class));*/
    }

    /** The knot of a lead goes with the mob it holds; an item on the ground is gone in minutes. */
    @Test
    void whatDoesNotStayIsNone() {
        assertFalse(Decorations.kindOf(LeashFenceKnotEntity.class));
        assertFalse(Decorations.kindOf(ItemEntity.class));
    }

    /** They go by the settings of the entities, an armour stand too, though the game calls it living. */
    @Test
    void decorationsAreNoMobs() {
        for (String type : new String[]{"minecraft:armor_stand", "minecraft:painting", "minecraft:text_display",
                //? if >=26.3
                /*"minecraft:cushion",*/
        }) {
            assertTrue(Decorations.known(type), type);
            assertFalse(MobKinds.creature(type), type);
        }
        assertFalse(Decorations.known("minecraft:cow"));
        assertTrue(MobKinds.creature("minecraft:cow"));
    }
}
