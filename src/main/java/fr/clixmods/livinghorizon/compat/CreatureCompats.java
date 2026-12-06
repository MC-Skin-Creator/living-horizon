package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.compat.CreatureRegistry.Entry;
import fr.clixmods.livinghorizon.compat.CreatureRegistry.Hook;
import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.track.MobFlight;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * The creatures of other mods: every hook of {@link CreatureCompat}, asked of the adapters of the
 * mods installed. The rest of the mod calls these, never a mod by name.
 *
 * <p>Supporting another mod's creatures is one adapter class in {@code compat/} and one line in
 * {@link #KNOWN}; a hook it needs that none has yet is one default method in {@link CreatureCompat},
 * one {@link Hook} and one method here.
 *
 * <p>Client only: nothing a dedicated server loads reaches this class.
 */
public final class CreatureCompats {
    /** Every adapter, in the order they are asked; each made only when its mod is installed. */
    static final List<Entry> KNOWN = List.of(
            new Entry("Ambient Birds", () -> Platform.isModLoaded("ambientbirds"), AmbientBirds::new),
            new Entry("The Graveyard", () -> Platform.isModLoaded("graveyard"), Graveyard::new),
            new Entry("Ice and Fire", () -> Platform.isModLoaded("iceandfire"), IceAndFire::new),
            new Entry("Entity Culling", () -> Platform.isModLoaded("entityculling"), EntityCulling::new),
            new Entry("Valkyrien Skies", () -> Platform.isModLoaded("valkyrienskies"), ValkyrienSkies::new),
            new Entry("GeckoLib", () -> Platform.isModLoaded("geckolib"), GeckoLib::new),
            new Entry("Lycanites Mobs", () -> Platform.isModLoaded("lycanitesmobs"), LycaniteMobs::new),
            new Entry("Useless Reptile", () -> Platform.isModLoaded("uselessreptile"), UselessReptile::new)
    );

    private CreatureCompats() {
    }

    /** Made the first time a hook is asked, once the game has loaded every mod. */
    private static final class Holder {
        static final CreatureRegistry REGISTRY = new CreatureRegistry(CreatureRegistry.installed(KNOWN));
    }

    private static CreatureRegistry registry() {
        return Holder.REGISTRY;
    }

    /** How a remembered mob of another mod flies far away, by its type id: null for one that walks. Any thread. */
    public static @Nullable MobFlight flight(String type) {
        for (CreatureCompat compat : registry().all(Hook.FLIGHT)) {
            MobFlight flight = compat.flight(type);
            if (flight != null) return flight;
        }
        return null;
    }

    /** Makes the copy of a remembered mob ready to be drawn as its mod draws it: its wings out, say. */
    public static void prepareCopy(String type, Entity copy) {
        for (CreatureCompat compat : registry().of(Hook.PREPARE_COPY, copy.getClass())) compat.prepareCopy(type, copy);
    }

    /** One tick of a copy's animation, for a mod that picks it in the tick a copy never runs: Useless Reptile's dragons. */
    public static void animate(Entity copy, boolean moving) {
        for (CreatureCompat compat : registry().of(Hook.ANIMATE, copy.getClass())) compat.animate(copy, moving);
    }

    /** Whether another mod draws this entity itself, never the mod far away: Valkyrien Skies' ships carry it. */
    public static boolean leftToGame(Entity entity) {
        for (CreatureCompat compat : registry().of(Hook.LEFT_TO_GAME, entity.getClass())) {
            if (compat.leftToGame(entity)) return true;
        }
        return false;
    }

    /** Whether another mod says its impostor is pictured from several heights: Ice and Fire's dragons. */
    public static boolean picturedFromHeights(Entity entity) {
        for (CreatureCompat compat : registry().of(Hook.PICTURED_FROM_HEIGHTS, entity.getClass())) {
            if (compat.picturedFromHeights(entity)) return true;
        }
        return false;
    }

    /** The entity is drawn this frame by the mod, in the game's place: Entity Culling ticks it in full. */
    public static void drawn(Entity entity) {
        for (CreatureCompat compat : registry().of(Hook.DRAWN, entity.getClass())) compat.drawn(entity);
    }

    /** A figure's state is drawn through its renderer in this light: GeckoLib 5 reads it from the state. */
    public static void stateLight(Object state, int light) {
        for (CreatureCompat compat : registry().all(Hook.STATE_LIGHT)) compat.stateLight(state, light);
    }

    /** Draws now what other mods queued for later: Lycanites Mobs' models, into a picture or inside the far depth. */
    public static void drawDeferred() {
        for (CreatureCompat compat : registry().all(Hook.DRAW_DEFERRED)) compat.drawDeferred();
    }
}
