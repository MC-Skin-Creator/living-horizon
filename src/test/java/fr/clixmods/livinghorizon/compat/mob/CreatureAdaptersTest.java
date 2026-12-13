package fr.clixmods.livinghorizon.compat.mob;

import fr.clixmods.livinghorizon.compat.mob.mod.AmbientBirds;
import fr.clixmods.livinghorizon.compat.mob.mod.Graveyard;
import fr.clixmods.livinghorizon.track.MobFlight;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** What the adapters answer by type id alone, without their mod: which of its mobs fly far away. */
class CreatureAdaptersTest {
    @Test
    void ambientBirdsWheelAndTheirOtherMobsWalk() {
        AmbientBirds adapter = new AmbientBirds();
        for (String bird : new String[]{"tit", "crow", "jay", "bullfinch", "sparrow", "lark", "seagull", "owl", "woodpecker"}) {
            assertEquals(MobFlight.WHEEL, adapter.flight("ambientbirds:" + bird), bird);
        }
        assertNull(adapter.flight("ambientbirds:dodo"));
        assertNull(adapter.flight("othermod:crow"));
    }

    @Test
    void theGraveyardsBirdsWheel() {
        Graveyard adapter = new Graveyard();
        for (String bird : new String[]{"crow", "raven", "magpie"}) {
            assertEquals(MobFlight.WHEEL, adapter.flight("graveyard:" + bird), bird);
        }
        assertNull(adapter.flight("graveyard:ghoul"));
        assertNull(adapter.flight("othermod:crow"));
    }
}
