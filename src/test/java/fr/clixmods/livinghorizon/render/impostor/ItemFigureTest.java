package fr.clixmods.livinghorizon.render.impostor;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** An item on the ground turned for its picture as the game turns it on the ground. */
class ItemFigureTest {
    @Test
    void isPicturedFacingTheWayAskedHalfwayThroughItsBobbing() {
        for (float yaw = -180; yaw < 180; yaw += 22.5f) {
            float age = ItemFigure.age(yaw), offset = ItemFigure.offset(yaw);
            assertEquals(0, net.minecraft.util.Mth.wrapDegrees(ItemFigure.yaw(age, offset) - yaw), 1e-3, "facing " + yaw);
            assertEquals(0, ItemFigure.lift(age, offset), 1e-5, "raised facing " + yaw);
        }
    }

    @Test
    void turnsOnceInTwentyTicksTimesAWholeTurn() {
        assertEquals(ItemFigure.yaw(0, 1), ItemFigure.yaw((float) (40 * Math.PI), 1), 1e-2);
        assertEquals(0.1, ItemFigure.lift((float) (5 * Math.PI), 0), 1e-4);
    }

    @Test
    void aStackIsAsManyModelsAsTheGameDraws() {
        int[] counts = {1, 2, 16, 17, 32, 33, 48, 49, 64, 99}, models = {1, 2, 2, 3, 3, 4, 4, 5, 5, 5};
        for (int i = 0; i < counts.length; i++) assertEquals(models[i], ItemFigure.models(counts[i]), counts[i] + " items");
    }
}
