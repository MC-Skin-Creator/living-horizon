package fr.clixmods.livinghorizon.compat.mob;

import fr.clixmods.livinghorizon.compat.mob.mod.AmbientBirdsMobCompat;
import fr.clixmods.livinghorizon.compat.mob.mod.GraveyardMobCompat;
import fr.clixmods.livinghorizon.track.MobFlight;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** What the adapters answer by type id alone, without their mod: which of its mobs fly far away. */
class MobCompatAdaptersTest {
    @Test
    void ambientBirdsWheelAndTheirOtherMobsWalk() {
        AmbientBirdsMobCompat adapter = new AmbientBirdsMobCompat();
        for (String bird : new String[]{"tit", "crow", "jay", "bullfinch", "sparrow", "lark", "seagull", "owl", "woodpecker"}) {
            assertEquals(MobFlight.WHEEL, adapter.flight("ambientbirds:" + bird), bird);
        }
        assertNull(adapter.flight("ambientbirds:dodo"));
        assertNull(adapter.flight("othermod:crow"));
    }

    @Test
    void theGraveyardsBirdsWheel() {
        GraveyardMobCompat adapter = new GraveyardMobCompat();
        for (String bird : new String[]{"crow", "raven", "magpie"}) {
            assertEquals(MobFlight.WHEEL, adapter.flight("graveyard:" + bird), bird);
        }
        assertNull(adapter.flight("graveyard:ghoul"));
        assertNull(adapter.flight("othermod:crow"));
    }
}
