package fr.clixmods.livinghorizon.track;

import fr.clixmods.livinghorizon.ServerConfig;

import java.util.Iterator;
import java.util.LinkedHashMap;

/**
 * How many mobs a server remembers ({@link ServerConfig#maxSharedMobs}): past it, those seen
 * longest ago, first in the map, are forgotten. No type of the game's, so tests need none.
 */
final class MobLimit {
    private MobLimit() {
    }

    /** Drops the first entries of {@code mobs} until {@code limit} are left, none for {@link ServerConfig#UNLIMITED}; whether any went. */
    static boolean trim(LinkedHashMap<?, ?> mobs, int limit) {
        if (limit == ServerConfig.UNLIMITED || mobs.size() <= limit) return false;
        Iterator<?> oldest = mobs.keySet().iterator();
        for (int extra = mobs.size() - Math.max(0, limit); extra > 0; extra--) {
            oldest.next();
            oldest.remove();
        }
        return true;
    }
}
