package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.track.MobFlight;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/**
 * An adapter for a mod whose flyers spread their wings by a {@code flyProgress} its tick moves
 * ({@link FlyProgress}): the copy of one left in the air is put in flight as it is made, and flies
 * far away, a dragon soaring, any other wheeling like a bird. One seen on the ground walks.
 */
abstract class FlyerCompat extends ReflectiveCompat implements CopyCompat {
    private final float full;

    /** {@code full}: how far its mod's {@code flyProgress} goes once it has flown a while. */
    protected FlyerCompat(String mod, String lost, float full) {
        super(mod, lost);
        this.full = full;
    }

    @Override
    public void prepareCopy(String type, Entity copy) {
        if (!working()) return;
        FlyProgress.Pose pose = FlyProgress.of(copy.getClass());
        if (pose == null) return;
        try {
            FlyProgress.spread(pose, copy, full);
        } catch (ReflectiveOperationException | RuntimeException error) {
            fail(error);
        }
    }

    @Override
    public @Nullable MobFlight copyFlight(Entity copy) {
        if (!working()) return null;
        FlyProgress.Pose pose = FlyProgress.of(copy.getClass());
        if (pose == null) return null;
        try {
            if (!FlyProgress.flying(pose, copy, full)) return null;
        } catch (ReflectiveOperationException | RuntimeException error) {
            fail(error);
            return null;
        }
        return pose.dragon() ? MobFlight.SOAR : MobFlight.WHEEL;
    }
}
