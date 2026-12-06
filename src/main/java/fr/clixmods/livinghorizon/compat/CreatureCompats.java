package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.compat.CreatureRegistry.Entry;
import fr.clixmods.livinghorizon.compat.CreatureRegistry.Hook;
import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.track.MobFlight;
import fr.clixmods.livinghorizon.track.RestingPuppet;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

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
            new Entry("Useless Reptile", () -> Platform.isModLoaded("uselessreptile"), UselessReptile::new),
            new Entry("Entity Texture Features", EtfLink::installed, EtfLink::new),
            new Entry("Entity Model Features", EmfLink::installed, EmfLink::new),
            new Entry("Minecraft Comes Alive", McaLook::present, Mca::new),
            new Entry("Epic Fight", () -> Platform.isModLoaded("epicfight"), EpicFight::new)
    );

    private static final Runnable NOTHING = () -> {
    };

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

    /**
     * A figure is about to be drawn through its renderer, outside the game's own draw of an entity:
     * Entity Texture Features is told which, before 1.21.9. Run what it gives back once drawn.
     */
    public static Runnable drawing(Object state) {
        CreatureCompat[] told = registry().all(Hook.DRAWING);
        if (told.length == 0) return NOTHING;
        if (told.length == 1) {
            Runnable undo = told[0].drawing(state);
            return undo == null ? NOTHING : undo;
        }
        Runnable[] undo = new Runnable[told.length];
        for (int i = 0; i < told.length; i++) undo[i] = told[i].drawing(state);
        return () -> {
            for (int i = undo.length - 1; i >= 0; i--) {
                if (undo[i] != null) undo[i].run();
            }
        };
    }

    /** Whether a mod may dress entities of this one's class in another texture than its renderer names: ETF. */
    public static boolean dressesTextures(Entity entity) {
        return registry().of(Hook.WORN_TEXTURE, entity.getClass()).length > 0;
    }

    /** The texture other mods dress this entity in, in place of the one its renderer names: {@code texture} without. */
    public static Identifier wornTexture(Entity entity, Identifier texture) {
        for (CreatureCompat compat : registry().of(Hook.WORN_TEXTURE, entity.getClass())) {
            texture = compat.wornTexture(entity, texture);
        }
        return texture;
    }

    /**
     * A number that changes with the look another mod gives this entity, 0 for none: a player
     * Minecraft Comes Alive draws as a villager.
     */
    public static int lookHash(Entity entity) {
        for (CreatureCompat compat : registry().of(Hook.LOOK_HASH, entity.getClass())) {
            int hash = compat.lookHash(entity);
            if (hash != 0) return hash;
        }
        return 0;
    }

    /**
     * Which of a pack's models this entity wears, through Entity Model Features: 0 without, or for a
     * kind given one model.
     */
    public static int modelVariant(Entity entity) {
        for (CreatureCompat compat : registry().of(Hook.MODEL_VARIANT, entity.getClass())) {
            int variant = compat.modelVariant(entity);
            if (variant != 0) return variant;
        }
        return 0;
    }

    /** Resource packs were reloaded: their models are new. */
    public static void reloaded() {
        for (CreatureCompat compat : registry().all(Hook.RELOADED)) compat.reloaded();
    }

    /** How another mod draws the player of this id, as this client knows it now (MCA's look); null for none. */
    public static @Nullable String seenLook(UUID player) {
        for (CreatureCompat compat : registry().all(Hook.SEEN_LOOK)) {
            String look = compat.seenLook(player);
            if (look != null) return look;
        }
        return null;
    }

    /** The puppet of a player who logged off is made or dressed again, with the look kept with them. */
    public static void dressOffline(Level level, UUID player, @Nullable String look) {
        for (CreatureCompat compat : registry().all(Hook.DRESS_OFFLINE)) compat.dressOffline(level, player, look);
    }

    /** The client leaves its server. */
    public static void leftServer() {
        for (CreatureCompat compat : registry().all(Hook.LEFT_SERVER)) compat.leftServer();
    }

    /** At the head of the tick of a player who logged off: Epic Fight's hooks, as the level would call them. */
    public static void beforePuppetTick(RestingPuppet puppet) {
        for (CreatureCompat compat : registry().of(Hook.BEFORE_PUPPET_TICK, puppet.getClass())) compat.beforePuppetTick(puppet);
    }

    /** At every end of that tick. */
    public static void afterPuppetTick(RestingPuppet puppet) {
        for (CreatureCompat compat : registry().of(Hook.AFTER_PUPPET_TICK, puppet.getClass())) compat.afterPuppetTick(puppet);
    }

    /** Whether a mod's class is there, found without running anything of it. */
    static boolean hasClass(String name) {
        try {
            Class.forName(name, false, CreatureCompats.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError absent) {
            return false;
        }
    }
}
