package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

/**
 * Ice and Fire's flying mobs: its dragons, amphitheres and hippogryphs, which all share its
 * {@code IFlyingMount}. Seen from below as they fly over, or from above by a player riding one,
 * they are pictured from several heights, as a phantom or an aircraft is. Reached by name, so
 * that the mod loads without Ice and Fire.
 */
final class IceAndFire implements CreatureCompat {
    private static final String FLYING_MOUNT = "com.github.alexthe666.iceandfire.entity.util.IFlyingMount";

    private @Nullable Class<?> flyingMount;
    private volatile boolean looked;

    @Override
    public boolean covers(Class<?> type) {
        if (!looked) find();
        Class<?> found = flyingMount;
        return found != null && found.isAssignableFrom(type);
    }

    /** Whether the entity is one of Ice and Fire's flying mobs. */
    @Override
    public boolean picturedFromHeights(Entity entity) {
        if (!looked) find();
        Class<?> type = flyingMount;
        return type != null && type.isInstance(entity);
    }

    private synchronized void find() {
        if (looked) return;
        flyingMount = Links.optionalClass(FLYING_MOUNT);
        if (flyingMount == null) {
            LivingHorizonClient.LOGGER.warn("Ice and Fire found, but not the version this mod knows: its dragons are"
                    + " pictured from the side only");
        }
        looked = true;
    }
}
