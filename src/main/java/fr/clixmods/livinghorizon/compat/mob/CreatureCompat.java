package fr.clixmods.livinghorizon.compat.mob;

/**
 * What the mod does for the creatures of another mod: one adapter per mod, made only when that
 * mod is installed ({@link CreatureCompats#KNOWN}), and reached by reflection inside, so that the
 * mod loads without it ({@link ReflectiveCompat}).
 *
 * <p>An adapter takes the roles its mod needs, each a small interface of hooks about one thing, and
 * no other: {@link CopyCompat} (the copies of remembered mobs, which never tick), {@link DrawCompat}
 * (a figure drawn outside the game's own draw of an entity), {@link LookCompat} (what tells two
 * pictures apart), {@link TextureCompat} (the texture a mob is dressed in), {@link OfflineLookCompat}
 * (how a player who logged off looks) and {@link PuppetTickCompat} (the tick of their puppet). A
 * hook it does not override does nothing.
 *
 * <p>The hooks that take an entity are asked only for the classes the adapter {@link #covers},
 * worked out once per class ({@link CreatureRegistry}); the others of every adapter in that role.
 * Client only: nothing a dedicated server loads reaches an adapter.
 */
public interface CreatureCompat {
    /**
     * Whether the hooks that take an entity may apply to entities of this class. Asked once per
     * class, from any thread. False for a class whose entities the hooks would leave alone anyway
     * only spares the calls: it never changes what they do.
     */
    default boolean covers(Class<?> type) {
        return true;
    }
}
