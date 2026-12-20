package fr.clixmods.livinghorizon.render;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Monster;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A renderer that answers for the light its mob stands in is told by the shape of the method. */
class OwnLightTest {
    /** Stands in for the game's renderer, which answers for every mob. */
    static class Base {
        protected int light(Entity entity, BlockPos at) {
            return 0;
        }
    }

    static class Cow extends Base {
        int count(String text, BlockPos at) {
            return 0;
        }
    }

    static class Blaze extends Base {
        protected int light(Monster entity, BlockPos at) {
            return 15;
        }
    }

    static class SoulBlaze extends Blaze {
    }

    @Test
    void onlyARendererWithALightOfItsOwnAnswers() {
        assertTrue(OwnLight.answers(Blaze.class, Base.class));
        assertTrue(OwnLight.answers(SoulBlaze.class, Base.class), "inherited from the mob it is made from");
        assertFalse(OwnLight.answers(Cow.class, Base.class));
        assertFalse(OwnLight.answers(Base.class, Base.class), "the game's own answer is the world's light");
    }
}
