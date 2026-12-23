package fr.clixmods.livinghorizon.ambient;

import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Where the burning rocks of easter eggs 27 and 31 burst: between far and high, and near and low. */
class FireballTest {
    @Test
    void burstsBetweenFarAndHighAndNearAndLow() {
        RandomSource random = RandomSource.create(1);
        double nearest = Double.MAX_VALUE, farthest = 0, lowest = Double.MAX_VALUE;
        for (int i = 0; i < 2000; i++) {
            Fireball.Path path = Fireball.burstPoint(0, 64, 0, random.nextDouble() * Math.PI * 2, random);
            Vec3 burst = path.burst();
            double across = Math.hypot(burst.x, burst.z), above = burst.y - 64;
            assertTrue(across >= 119 && across <= 801, "bursts " + (int) across + " blocks across");
            assertTrue(above >= 44 && above <= 321, "bursts " + (int) above + " blocks above the eye");
            assertTrue(path.before(path.fall()).y > burst.y, "does not come down");
            nearest = Math.min(nearest, across);
            farthest = Math.max(farthest, across);
            lowest = Math.min(lowest, above);
        }
        assertTrue(nearest < 160, "never near: " + (int) nearest);
        assertTrue(farthest > 600, "never far: " + (int) farthest);
        assertTrue(lowest < 70, "never low: " + (int) lowest);
    }
}
