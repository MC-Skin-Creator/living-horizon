package fr.clixmods.livinghorizon.compat;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Optional;

/**
 * How Alex's Mobs, Alex's Caves and Ice and Fire (all built on Citadel) pose a flying mob: their
 * models spread the wings by a {@code flyProgress} field that the mob's tick moves a step at a time
 * towards full while it flies, and back to nothing once it lands. A copy never ticks, so one left
 * behind in the air kept nothing: a crow, a vesper or a dragon hung in the sky with folded wings.
 * Their adapters ({@link AlexsMobs}, {@link AlexsCaves}, {@link IceAndFire}) put such a copy in
 * flight here, as the mod spreads it once it has flown a while.
 *
 * <p>Found by the names of their fields and methods, once per class; not an adapter itself.
 */
final class FlyProgress {
    /** Where one class of flyer keeps its flight; {@code dragon} for Ice and Fire's, which soar far away. */
    record Pose(Field progress, @Nullable Field previous, @Nullable Field previousAll, int previousIndex,
                @Nullable Method setFlying, boolean dragon) {
    }

    /** An Ice and Fire dragon lerps its pose from all its progresses in one array, flying fourth. */
    private static final String DRAGON = "com.github.alexthe666.iceandfire.entity.EntityDragonBase";
    private static final int DRAGON_FLY = 3;

    private static final ClassValue<Optional<Pose>> POSES = new ClassValue<>() {
        @Override
        protected Optional<Pose> computeValue(Class<?> type) {
            return Optional.ofNullable(find(type));
        }
    };

    private FlyProgress() {
    }

    /** Where the entities of this class keep their flight; null for a class without a {@code flyProgress}. */
    static @Nullable Pose of(Class<?> type) {
        return POSES.get(type).orElse(null);
    }

    private static boolean dragon(Class<?> type) {
        for (Class<?> at = type; at != null; at = at.getSuperclass()) {
            if (at.getName().equals(DRAGON)) return true;
        }
        return false;
    }

    /**
     * Puts the copy in flight, its progress at {@code full}, when it was in the air as it was
     * remembered (not on the ground, not a fish). True when it was; false for one that stood.
     */
    static boolean spread(Pose pose, Entity copy, float full) throws ReflectiveOperationException {
        if (copy.onGround() || swims(copy)) return false;
        if (pose.setFlying() != null) pose.setFlying().invoke(copy, true);
        pose.progress().setFloat(copy, full);
        if (pose.previous() != null) pose.previous().setFloat(copy, full);
        if (pose.previousAll() != null && pose.previousAll().get(copy) instanceof float[] all && all.length > pose.previousIndex()) {
            all[pose.previousIndex()] = full;
        }
        return true;
    }

    /** Whether the copy was put in flight: its progress full. */
    static boolean flying(Pose pose, Entity copy, float full) throws ReflectiveOperationException {
        return pose.progress().getFloat(copy) >= full;
    }

    /** A fish that leaps (Alex's Mobs' flying fish) swims far away, whatever it was doing. */
    private static boolean swims(Entity copy) {
        MobCategory category = copy.getType().getCategory();
        return category == MobCategory.WATER_CREATURE || category == MobCategory.WATER_AMBIENT
                || category == MobCategory.UNDERGROUND_WATER_CREATURE;
    }

    private static @Nullable Pose find(Class<?> type) {
        Field progress = field(type, "flyProgress");
        if (progress == null || progress.getType() != float.class) return null;
        Field previous = field(type, "prevFlyProgress");
        if (previous != null && previous.getType() != float.class) previous = null;
        Field previousAll = null;
        boolean dragon = dragon(type);
        if (dragon) {
            previousAll = field(type, "prevAnimationProgresses");
            if (previousAll != null && previousAll.getType() != float[].class) previousAll = null;
        }
        return new Pose(progress, previous, previousAll, DRAGON_FLY, Links.optionalMethod(type, "setFlying", boolean.class), dragon);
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
}
