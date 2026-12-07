package fr.clixmods.livinghorizon.compat;

import net.minecraft.world.entity.Entity;

/**
 * Ice and Fire's flying mobs: its dragons, amphitheres and hippogryphs, which all share its
 * {@code IFlyingMount}. Seen from below as they fly over, or from above by a player riding one,
 * they are pictured from several heights, as a phantom or an aircraft is. Left in the air, a
 * dragon or a hippogryph keeps flying far away, wings spread, a dragon soaring ({@link FlyerCompat}).
 */
final class IceAndFire extends FlyerCompat implements LookCompat {
    private static final String FLYING_MOUNT = "com.github.alexthe666.iceandfire.entity.util.IFlyingMount";

    IceAndFire() {
        super("Ice and Fire", "its dragons are pictured from the side only, and fold their wings far away", 20f);
    }

    @Override
    protected boolean link() throws ReflectiveOperationException {
        cover(Class.forName(FLYING_MOUNT));
        return true;
    }

    /** One of Ice and Fire's flying mobs: the only ones it covers. */
    @Override
    public boolean picturedFromHeights(Entity entity) {
        return working();
    }
}
