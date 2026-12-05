package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Optional;

/**
 * The flying mobs of Alex's Mobs, Alex's Caves and Ice and Fire (all built on Citadel): their
 * models spread the wings by a {@code flyProgress} that the mob's tick moves, a step at a time,
 * towards full while it flies and back to nothing once it lands. A copy never ticks, so one left
 * behind in the air kept nothing: a crow, an eagle or a dragon hung in the sky with folded wings,
 * standing as on the ground. A copy that was in the air is put in flight here, its wings spread
 * as the mod spreads them once it has flown a while, and flies its loop ({@code ModdedMobs}).
 *
 * <p>Reached by the names of their fields and methods, so that the mod loads without them; any
 * failure turns this off.
 */
public final class AlexsFlyers {
    /** Where one of these mods' flyers keeps its flight: its fields, and how far its progress goes. */
    private record Pose(Field progress, @Nullable Field previous, @Nullable Field previousAll, int previousIndex,
                        float full, @Nullable Method setFlying, boolean large) {
    }

    /** Each mod by its package, how far its {@code flyProgress} goes, and whether its flyers are large. */
    private record Family(String packagePrefix, float full) {
    }

    private static final Family[] FAMILIES = {
            new Family("com.github.alexthe666.alexsmobs.", 5f),
            new Family("com.github.alexmodguy.alexscaves.", 5f),
            new Family("com.github.alexthe666.iceandfire.", 20f),
    };

    /** Ice and Fire's dragons: what they lerp their pose from, all their progresses in one array, flying fourth. */
    private static final String DRAGON = "com.github.alexthe666.iceandfire.entity.EntityDragonBase";
    private static final int DRAGON_FLY = 3;

    private static final ClassValue<Optional<Pose>> POSES = new ClassValue<>() {
        @Override
        protected Optional<Pose> computeValue(Class<?> type) {
            return Optional.ofNullable(find(type));
        }
    };

    private static boolean broken;

    private AlexsFlyers() {
    }

    /**
     * Puts the copy of one of these mods' flyers in flight, wings spread, when it was in the air as
     * it was remembered. Does nothing to one that stood on the ground, nor to any other mob.
     */
    public static void prepare(Entity copy) {
        if (broken) return;
        Pose pose = POSES.get(copy.getClass()).orElse(null);
        if (pose == null || copy.onGround() || swims(copy)) return;
        try {
            if (pose.setFlying() != null) pose.setFlying().invoke(copy, true);
            pose.progress().setFloat(copy, pose.full());
            if (pose.previous() != null) pose.previous().setFloat(copy, pose.full());
            if (pose.previousAll() != null && pose.previousAll().get(copy) instanceof float[] all && all.length > pose.previousIndex()) {
                all[pose.previousIndex()] = pose.full();
            }
        } catch (ReflectiveOperationException | RuntimeException error) {
            fail(error);
        }
    }

    /**
     * Whether the copy flies: one of these mods' flyers {@link #prepare put in flight}. Null for
     * any other mob or one that stood; true for a large one (a dragon), which flies wide rounds.
     */
    public static @Nullable Boolean flies(Entity copy) {
        if (broken) return null;
        Pose pose = POSES.get(copy.getClass()).orElse(null);
        if (pose == null) return null;
        try {
            return pose.progress().getFloat(copy) >= pose.full() ? pose.large() : null;
        } catch (ReflectiveOperationException | RuntimeException error) {
            fail(error);
            return null;
        }
    }

    /** A fish that leaps (Alex's Mobs' flying fish) swims far away, whatever it was doing. */
    private static boolean swims(Entity copy) {
        MobCategory category = copy.getType().getCategory();
        return category == MobCategory.WATER_CREATURE || category == MobCategory.WATER_AMBIENT
                || category == MobCategory.UNDERGROUND_WATER_CREATURE;
    }

    private static @Nullable Pose find(Class<?> type) {
        Family family = null;
        for (Family candidate : FAMILIES) {
            if (type.getName().startsWith(candidate.packagePrefix())) family = candidate;
        }
        if (family == null) return null;
        Field progress = field(type, "flyProgress");
        if (progress == null || progress.getType() != float.class) return null;
        Field previous = field(type, "prevFlyProgress");
        if (previous != null && previous.getType() != float.class) previous = null;
        Field previousAll = null;
        boolean dragon = false;
        for (Class<?> at = type; at != null; at = at.getSuperclass()) {
            if (at.getName().equals(DRAGON)) dragon = true;
        }
        if (dragon) {
            previousAll = field(type, "prevAnimationProgresses");
            if (previousAll != null && previousAll.getType() != float[].class) previousAll = null;
        }
        Method setFlying = Links.optionalMethod(type, "setFlying", boolean.class);
        return new Pose(progress, previous, previousAll, DRAGON_FLY, family.full(), setFlying, dragon);
    }

    /** A field of the class or one it extends, public or not; null when there is none. */
    private static @Nullable Field field(Class<?> type, String name) {
        for (Class<?> at = type; at != null && at != Object.class; at = at.getSuperclass()) {
            try {
                Field field = at.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException next) {
                // Declared higher up, or nowhere.
            } catch (RuntimeException | LinkageError error) {
                return null;
            }
        }
        return null;
    }

    private static void fail(Throwable error) {
        LivingHorizonClient.LOGGER.warn("Alex's Mobs, Alex's Caves or Ice and Fire found, but not the version this mod knows:"
                + " their flying mobs fold their wings far away", error);
        broken = true;
    }
}
