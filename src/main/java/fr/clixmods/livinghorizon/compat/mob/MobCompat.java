package fr.clixmods.livinghorizon.compat.mob;

/**
 * What the mod does for the creatures of another mod: one adapter per mod, made only when that
 * mod is installed ({@link MobCompats#KNOWN}), and reached by reflection inside, so that the
 * mod loads without it ({@link ReflectiveMobCompat}).
 *
 * <p>An adapter takes the roles its mod needs, each a small interface of hooks about one thing, and
 * no other: {@link MobCopyCompat} (the copies of remembered mobs, which never tick), {@link MobDrawCompat}
 * (a figure drawn outside the game's own draw of an entity), {@link MobLookCompat} (what tells two
 * pictures apart), {@link MobTextureCompat} (the texture a mob is dressed in), {@link OfflinePlayerLookCompat}
 * (how a player who logged off looks) and {@link OfflinePlayerTickCompat} (the tick of their puppet). A
 * hook it does not override does nothing.
 *
 * <p>The hooks that take an entity are asked only for the classes the adapter {@link #covers},
 * worked out once per class ({@link MobCompatRegistry}); the others of every adapter in that role.
 * Client only: nothing a dedicated server loads reaches an adapter.
 */
public interface MobCompat {
    /**
     * Whether the hooks that take an entity may apply to entities of this class. Asked once per
     * class, from any thread. False for a class whose entities the hooks would leave alone anyway
     * only spares the calls: it never changes what they do.
     */
    default boolean covers(Class<?> type) {
        return true;
    }
}
