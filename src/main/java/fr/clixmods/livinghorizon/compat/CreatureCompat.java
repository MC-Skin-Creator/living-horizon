package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.track.MobFlight;
import fr.clixmods.livinghorizon.track.RestingPuppet;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

/**
 * What the mod does for the creatures of another mod: one adapter per mod, made only when that
 * mod is installed ({@link CreatureCompats#KNOWN}), and reached by reflection inside, so that the
 * mod loads without it. Every hook does nothing unless the adapter overrides it, and the registry
 * calls an adapter only for the hooks it overrides.
 *
 * <p>A hook that takes an entity is called only for the classes the adapter {@link #covers}, worked
 * out once per class: a vanilla mob pays one cached lookup at most, nothing when no installed mod
 * has that hook. The other hooks are called on every installed adapter that has them.
 *
 * <p>Client only: nothing a dedicated server loads reaches an adapter.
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

    // --- Remembered mobs: their copies, which never tick -------------------------------------

    /** How a remembered mob of this type id flies far away, null for one of another mod or that walks. Any thread. */
    default @Nullable MobFlight flight(String type) {
        return null;
    }

    /** Makes the copy of a remembered mob of this type id ready to be drawn as its mod draws it. */
    default void prepareCopy(String type, Entity copy) {
    }

    /**
     * One tick of a copy's animation, which its mod would play from the tick a copy never runs:
     * {@code moving} as it walks. Every tick its animation moves it, and once as it comes to rest.
     */
    default void animate(Entity copy, boolean moving) {
    }

    // --- Drawing ----------------------------------------------------------------------------

    /** Whether the game alone may draw this entity, never the mod far away: its mod places it itself. */
    default boolean leftToGame(Entity entity) {
        return false;
    }

    /** Whether its impostor is pictured from several heights, as a flyer seen from below often is. */
    default boolean picturedFromHeights(Entity entity) {
        return false;
    }

    /** The entity is drawn this frame, by the mod in the game's place: told as the game's own draw tells it. */
    default void drawn(Entity entity) {
    }

    /**
     * A figure's state is about to be drawn through its renderer, outside the game's own draw of an
     * entity, in this light: given to the state where the mod's hook on that draw would put it.
     * Up to 1.21.8, where a state may be the game's or the mod's stand-in.
     */
    default void stateLight(Object state, int light) {
    }

    /**
     * Draws now what its mod queued to draw later, with the target and matrices in use: after each
     * view of a picture is baked, and after the far figures, before the far terrain's depth is
     * taken back.
     */
    default void drawDeferred() {
    }

    /**
     * A figure is about to be drawn through its renderer, outside the game's own draw of an entity,
     * from this state (the entity before 1.21.2): told to its mod as that draw would tell it. Gives
     * back what undoes it once drawn, or null. Before 1.21.9 only.
     */
    default @Nullable Runnable drawing(Object state) {
        return null;
    }

    // --- Impostors: what tells two looks apart --------------------------------------------

    /**
     * The texture its mod dresses this entity in, in place of {@code texture}, the one its renderer
     * names: {@code texture} itself when it has no other. The same whatever the frame.
     */
    default Identifier wornTexture(Entity entity, Identifier texture) {
        return texture;
    }

    /** A number that changes with the look its mod gives this entity, 0 for none: two looks never share a picture. */
    default int lookHash(Entity entity) {
        return 0;
    }

    /** Which of its models its mod gives this entity, when it gives its kind several: 0 for the only one. */
    default int modelVariant(Entity entity) {
        return 0;
    }

    /** Resource packs were reloaded: what was learnt of their models is out of date. */
    default void reloaded() {
    }

    // --- Players who logged off -------------------------------------------------------------

    /**
     * How the player of this id looks with this mod, as this client knows it now, kept with them
     * as they log off (a spot's {@code mca}, the one such look a spot has room for); null for none.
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

    /** At the head of the tick of a player who logged off, which the level never ticks: as the level would. */
    default void beforePuppetTick(RestingPuppet puppet) {
    }

    /** At every end of that tick. */
    default void afterPuppetTick(RestingPuppet puppet) {
    }
}
