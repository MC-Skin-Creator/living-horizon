package fr.clixmods.livinghorizon.track;

import fr.clixmods.livinghorizon.GameBoot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Chained mobs are told by their shape, other mods' included, without their names. */
class SegmentsTest {
    @BeforeAll
    static void boot() {
        GameBoot.start();
    }

    /** A snake's head, as Alex's Mobs' anaconda: a mob that hands over its first body part. */
    abstract static class Snake extends Animal {
        Snake(EntityType<? extends Animal> type, Level level) {
            super(type, level);
        }

        public Entity getChild() {
            return null;
        }
    }

    /** One of its body parts: a bare living entity, not a mob, between its parent and its child. */
    abstract static class SnakePart extends LivingEntity {
        SnakePart(EntityType<? extends LivingEntity> type, Level level) {
            super(type, level);
        }

        public Entity getParent() {
            return null;
        }

        public Entity getChild() {
            return null;
        }
    }

    /** The last body part, which declares nothing of its own. */
    abstract static class SnakeTail extends SnakePart {
        SnakeTail(EntityType<? extends LivingEntity> type, Level level) {
            super(type, level);
        }
    }

    /** A bone serpent's body part: no mob, it only knows the link before it. */
    abstract static class BonePart extends LivingEntity {
        BonePart(EntityType<? extends LivingEntity> type, Level level) {
            super(type, level);
        }

        public Entity getParent() {
            return null;
        }
    }

    /** A mob that only knows its mother: not a chain. */
    abstract static class Calf extends Animal {
        Calf(EntityType<? extends Animal> type, Level level) {
            super(type, level);
        }

        public Entity getParent() {
            return null;
        }
    }

    /** A "child" that is not an entity: not a chain either. */
    abstract static class Nest extends Animal {
        Nest(EntityType<? extends Animal> type, Level level) {
            super(type, level);
        }

        public String getChild() {
            return "";
        }
    }

    @Test
    void headsAndPartsOfChainsAreLinked() {
        assertTrue(Segments.linked(Snake.class));
        assertTrue(Segments.linked(SnakePart.class));
        assertTrue(Segments.linked(SnakeTail.class));
        assertTrue(Segments.linked(BonePart.class));
    }

    @Test
    void otherMobsAreNot() {
        assertFalse(Segments.linked(Calf.class));
        assertFalse(Segments.linked(Nest.class));
        assertFalse(Segments.linked(Animal.class));
        assertFalse(Segments.linked(LivingEntity.class));
    }
}
