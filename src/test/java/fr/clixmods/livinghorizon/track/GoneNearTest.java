package fr.clixmods.livinghorizon.track;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A mob the server stops sending close by is forgotten, unless the server sends that kind no farther. */
class GoneNearTest {
    @Test
    void aServerThatSendsFarForgetsWhatGoesWithin32Blocks() {
        assertEquals(32, MobMemory.goneNear(160, 192));
        assertEquals(32, MobMemory.goneNear(48, 192));
    }

    @Test
    void aServerThatSendsMobsTo24BlocksKeepsThoseItDrops() {
        // The mobs of mc.peacefulvanilla.club stop being sent at 24 blocks, as the player walks away.
        double near = MobMemory.goneNear(24, 192);
        assertTrue(near < 23, "a mob dropped at the edge of 24 blocks is out of range, not gone: " + near);
        assertTrue(near > 0, "one gone right next to the player is still forgotten: " + near);
    }

    @Test
    void aShortRenderDistanceKeepsTheMobsItDrops() {
        // Two chunks: animals the server could send to 80 blocks stop at 32. The player turned back
        // meanwhile, and the mob is a block or two closer than that as this client hears of it.
        assertTrue(MobMemory.goneNear(80, 32) < 30, "dropped at the edge of two chunks, not gone");
        assertTrue(MobMemory.goneNear(80, 32) > 0);
    }

    @Test
    void nothingIsForgottenForItsDistanceBeforeTheReachIsKnown() {
        assertTrue(MobMemory.goneNear(0, 192) <= 0);
    }
}
