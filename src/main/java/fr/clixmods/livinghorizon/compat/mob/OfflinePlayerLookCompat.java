package fr.clixmods.livinghorizon.compat.mob;

import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * How a player who logged off looks with a mod that changes how players are drawn, which it knows
 * only while they are online: kept with them as they leave, and handed back to the mod as their
 * puppet is made.
 */
public interface OfflinePlayerLookCompat extends MobCompat {
    /**
     * How the player of this id looks with this mod, as this client knows it now, kept with them as
     * they log off (a spot's {@code mca}, the one such look a spot has room for); null for none.
     */
    default @Nullable String seenLook(UUID player) {
        return null;
    }

    /** The puppet of a player who logged off is made, or dressed again: hands its mod the look kept with them. */
    default void dressOffline(Level level, UUID player, @Nullable String look) {
    }

    /** The client leaves its server: what was handed to the mod for it is forgotten. */
    default void leftServer() {
    }
}
