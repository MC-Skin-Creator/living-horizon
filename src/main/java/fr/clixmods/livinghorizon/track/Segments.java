package fr.clixmods.livinghorizon.track;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * Mobs of other mods drawn as a chain of entities, a head pulling a line of body parts: Alex's
 * Mobs' anaconda, bone serpent, cave centipede and void worm, each part an entity of its own
 * that follows the one before it. Found by shape, so that no such mod is needed: the head and
 * the parts have a {@code getChild()} that returns an entity, the next one down the chain, or
 * (a part that is not a mob, the bone serpent's) a {@code getParent()} that returns the one before.
 *
 * <p>Far away the chain is kept whole: its parts are remembered even when they are not mobs
 * (the anaconda's are bare living entities, and a copy was a head alone), none of them strolls,
 * since each would walk its own way and the body would come apart, and a part takes again what
 * its head hands it in the tick and never saves ({@link #inherit}: the anaconda's colour and age).
 */
public final class Segments {
    /** Whether the entities of a class are links of a chain, worked out once per class. */
    private static final ClassValue<Boolean> CHAINED = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            return linked(type);
        }
    };

    /** A link's {@code getParentId()}, empty for one without. */
    private static final ClassValue<Optional<Method>> PARENT_ID = new ClassValue<>() {
        @Override
        protected Optional<Method> computeValue(Class<?> type) {
            Method method = find(type, "getParentId");
            return Optional.ofNullable(method != null && method.getReturnType() == UUID.class ? method : null);
        }
    };

    /** A part's {@code copyDataFrom(head)}, empty for one without. */
    private static final ClassValue<Optional<Method>> COPY_FROM = new ClassValue<>() {
        @Override
        protected Optional<Method> computeValue(Class<?> type) {
            for (Method method : type.getMethods()) {
                if (method.getName().equals("copyDataFrom") && method.getParameterCount() == 1
                        && Entity.class.isAssignableFrom(method.getParameterTypes()[0])) {
                    return Optional.of(method);
                }
            }
            return Optional.empty();
        }
    };

    /** The most links walked up to a head: Alex's Mobs' longest chain has a few dozen. */
    private static final int MOST_LINKS = 64;

    private static boolean broken;

    private Segments() {
    }

    /** Whether the entity is the head or a part of a chain of entities. */
    public static boolean chained(Entity entity) {
        return CHAINED.get(entity.getClass());
    }

    /** The game's own entities never are; another mod's when it can hand a link of its chain over. */
    static boolean linked(Class<?> type) {
        if (type.getName().startsWith("net.minecraft.")) return false;
        if (handsOver(type, "getChild")) return true;
        // A mob's parent is its mother: only a part that is no mob of its own has its parent as a link.
        return LivingEntity.class.isAssignableFrom(type) && !Mob.class.isAssignableFrom(type) && handsOver(type, "getParent");
    }

    private static boolean handsOver(Class<?> type, String name) {
        Method method = find(type, name);
        return method != null && Entity.class.isAssignableFrom(method.getReturnType())
                && !method.getDeclaringClass().getName().startsWith("net.minecraft.");
    }

    private static @Nullable Method find(Class<?> type, String name) {
        try {
            return type.getMethod(name);
        } catch (NoSuchMethodException | SecurityException | LinkageError none) {
            return null;
        }
    }

    /**
     * Hands the copy of a part what its head hands the real one every tick, and the game never
     * saves (Alex's Mobs' anaconda: its colour, whether it sheds, whether it is a baby): up the
     * chain by each link's {@code getParentId()} to the head, then the part's own
     * {@code copyDataFrom(head)}. {@code copyOf} gives the copy of a link by its id, null when there
     * is none. Does nothing to a part that takes nothing from its head, nor to any other entity.
     */
    public static void inherit(Entity part, Function<UUID, @Nullable Entity> copyOf) {
        if (broken || !chained(part)) return;
        Method copy = COPY_FROM.get(part.getClass()).orElse(null);
        if (copy == null) return;
        Class<?> head = copy.getParameterTypes()[0];
        try {
            Entity link = part;
            for (int i = 0; i < MOST_LINKS; i++) {
                Method parentId = PARENT_ID.get(link.getClass()).orElse(null);
                if (parentId == null) return;
                UUID id = (UUID) parentId.invoke(link);
                Entity parent = id == null ? null : copyOf.apply(id);
                if (parent == null) return;
                if (head.isInstance(parent)) {
                    copy.invoke(part, parent);
                    return;
                }
                link = parent;
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            LivingHorizonClient.LOGGER.warn("A chained mob ({}) is not one this mod knows: its body parts keep their own look far away",
                    part.getType().getDescriptionId(), error);
            broken = true;
        }
    }
}
