package fr.clixmods.livinghorizon.compat.mob;

import fr.clixmods.livinghorizon.compat.mob.MobCompatRegistry.Entry;
import fr.clixmods.livinghorizon.compat.mob.mod.AmbientBirdsMobCompat;
import fr.clixmods.livinghorizon.compat.mob.mod.CobblemonMobCompat;
import fr.clixmods.livinghorizon.compat.mob.mod.EntityModelFeaturesMobCompat;
import fr.clixmods.livinghorizon.compat.mob.mod.EntityCullingMobCompat;
import fr.clixmods.livinghorizon.compat.mob.mod.EpicFightMobCompat;
import fr.clixmods.livinghorizon.compat.mob.mod.EntityTextureFeaturesMobCompat;
import fr.clixmods.livinghorizon.compat.mob.mod.FaunaEngineMobCompat;
import fr.clixmods.livinghorizon.compat.mob.mod.GeckoLibMobCompat;
import fr.clixmods.livinghorizon.compat.mob.mod.GraveyardMobCompat;
import fr.clixmods.livinghorizon.compat.mob.mod.IceAndFireMobCompat;
import fr.clixmods.livinghorizon.compat.mob.mod.LycanitesMobCompat;
import fr.clixmods.livinghorizon.compat.mob.mod.MinecraftComesAliveMobCompat;
import fr.clixmods.livinghorizon.compat.mob.mod.MinecraftComesAliveLook;
import fr.clixmods.livinghorizon.compat.mob.mod.RagdollifiedMobCompat;
import fr.clixmods.livinghorizon.compat.mob.mod.UselessReptileMobCompat;
import fr.clixmods.livinghorizon.compat.mob.mod.ValkyrienSkiesMobCompat;
import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.track.MobFlight;
import fr.clixmods.livinghorizon.track.RestingPuppet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * The creatures of other mods: every hook of the {@link MobCompat} roles, asked of the
 * adapters of the mods installed, and how their answers combine. The rest of the mod calls these,
 * never a mod by name.
 *
 * <p>Supporting another mod's creatures is one adapter class in {@code compat/mob/mod/}, taking the roles it
 * needs, and one line in {@link #KNOWN} (the {@code creature-mod} skill). A hook none has yet is one
 * default method in its role and one method here; a new role, one interface and one line in
 * {@link MobCompatRegistry#ROLES}.
 *
 * <p>Client only: nothing a dedicated server loads reaches this class.
 */
public final class MobCompats {
    /** Every adapter, in the order they are asked; each made only when its mod is installed. */
    static final List<Entry> KNOWN = List.of(
            new Entry("Ambient Birds", () -> Platform.isModLoaded("ambientbirds"), AmbientBirdsMobCompat::new),
            new Entry("The Graveyard", () -> Platform.isModLoaded("graveyard"), GraveyardMobCompat::new),
            new Entry("Ice and Fire", () -> Platform.isModLoaded("iceandfire"), IceAndFireMobCompat::new),
            new Entry("Entity Culling", () -> Platform.isModLoaded("entityculling"), EntityCullingMobCompat::new),
            new Entry("Valkyrien Skies", () -> Platform.isModLoaded("valkyrienskies"), ValkyrienSkiesMobCompat::new),
            new Entry("Ragdollified", () -> Platform.isModLoaded("ragdollified"), RagdollifiedMobCompat::new),
            new Entry("GeckoLib", () -> Platform.isModLoaded("geckolib"), GeckoLibMobCompat::new),
            new Entry("Lycanites Mobs", () -> Platform.isModLoaded("lycanitesmobs"), LycanitesMobCompat::new),
            new Entry("FAUNA Engine", () -> Platform.isModLoaded("faunaengine"), FaunaEngineMobCompat::new),
            new Entry("Cobblemon", () -> Platform.isModLoaded("cobblemon"), CobblemonMobCompat::new),
            new Entry("Useless Reptile", () -> Platform.isModLoaded("uselessreptile"), UselessReptileMobCompat::new),
            new Entry("Entity Texture Features", EntityTextureFeaturesMobCompat::installed, EntityTextureFeaturesMobCompat::new),
            new Entry("Entity Model Features", EntityModelFeaturesMobCompat::installed, EntityModelFeaturesMobCompat::new),
            new Entry("Minecraft Comes Alive", MinecraftComesAliveLook::present, MinecraftComesAliveMobCompat::new),
            new Entry("Epic Fight", () -> Platform.isModLoaded("epicfight"), EpicFightMobCompat::new)
    );

    private static final Runnable NOTHING = () -> {
    };

    private MobCompats() {
    }

    /** Made the first time a hook is asked, once the game has loaded every mod. */
    private static final class Holder {
        static final MobCompatRegistry REGISTRY = new MobCompatRegistry(MobCompatRegistry.installed(KNOWN));
    }

    private static MobCompatRegistry registry() {
        return Holder.REGISTRY;
    }

    /** How a remembered mob of another mod flies far away, by its type id: null for one that walks. Any thread. */
    public static @Nullable MobFlight flight(String type) {
        for (MobCopyCompat compat : registry().all(MobCompatRegistry.COPY)) {
            MobFlight flight = compat.flight(type);
            if (flight != null) return flight;
        }
        return null;
    }

    /** Adds to the data a copy will be made from what its mod's own save leaves out on the client: a Pokémon's look. */
    public static void saved(Entity entity, CompoundTag tag) {
        for (MobCopyCompat compat : registry().of(MobCompatRegistry.COPY, entity.getClass())) compat.saved(entity, tag);
    }

    /** Gives a copy just loaded from {@code tag} what its mod's own load threw away on the client. */
    public static void loaded(Entity copy, CompoundTag tag) {
        for (MobCopyCompat compat : registry().of(MobCompatRegistry.COPY, copy.getClass())) compat.loaded(copy, tag);
    }

    /** Makes the copy of a remembered mob ready to be drawn as its mod draws it: its wings out, say. */
    public static void prepareCopy(String type, Entity copy) {
        for (MobCopyCompat compat : registry().of(MobCompatRegistry.COPY, copy.getClass())) compat.prepareCopy(type, copy);
    }

    /** One tick of a copy's animation, for a mod that picks it in the tick a copy never runs: Useless Reptile's dragons. */
    public static void animate(Entity copy, boolean moving) {
        for (MobCopyCompat compat : registry().of(MobCompatRegistry.COPY, copy.getClass())) compat.animate(copy, moving);
    }

    /**
     * Whether another mod draws this entity itself, or hides it, never the mod far away: Valkyrien Skies'
     * ships carry it, Ragdollified laid its ragdoll in its place.
     */
    public static boolean leftToGame(Entity entity) {
        for (MobDrawCompat compat : registry().of(MobCompatRegistry.DRAW, entity.getClass())) {
            if (compat.leftToGame(entity)) return true;
        }
        return false;
    }

    /** The mod draws this live entity this frame, in the game's place: Entity Culling ticks it in full. */
    public static void drawn(Entity entity) {
        for (MobDrawCompat compat : registry().of(MobCompatRegistry.DRAW, entity.getClass())) compat.drawn(entity);
    }

    /**
     * A figure is about to be drawn through its renderer, outside the game's own draw of an entity,
     * in this light (before 1.21.9): Entity Texture Features is told which, GeckoLib 5 given the light,
     * FAUNA Engine told to draw it at once.
     * Run what it gives back once drawn.
     */
    public static Runnable drawing(Object state, int light) {
        MobDrawCompat[] told = registry().all(MobCompatRegistry.DRAW);
        Runnable undo = null;
        Runnable[] more = null;
        for (int i = 0; i < told.length; i++) {
            Runnable back = told[i].drawing(state, light);
            if (back == null) continue;
            if (undo == null) {
                undo = back;
            } else {
                // Two mods to put back: only then is anything made per figure.
                if (more == null) more = new Runnable[told.length];
                more[i] = back;
            }
        }
        if (more == null) return undo == null ? NOTHING : undo;
        Runnable first = undo;
        Runnable[] rest = more;
        return () -> {
            for (int i = rest.length - 1; i >= 0; i--) {
                if (rest[i] != null) rest[i].run();
            }
            first.run();
        };
    }

    /**
     * Whether the figure another mod animates right now is one the mod draws seated, which that mod
     * would take for standing: an Entity Model Features pack asks the entity whether it rides, and a
     * figure drawn seated (a far player on its mount, a player who logged off sitting) rides nothing
     * the game knows of. Its entity never says it does.
     */
    public static boolean animatesSeated() {
        for (MobDrawCompat compat : registry().all(MobCompatRegistry.DRAW)) {
            if (compat.animatesSeated()) return true;
        }
        return false;
    }

    /** Draws now what other mods queued for later: Lycanites Mobs' models, into a picture or inside the far depth. */
    public static void drawDeferred() {
        for (MobDrawCompat compat : registry().all(MobCompatRegistry.DRAW)) compat.drawDeferred();
    }

    /** Whether another mod says the picture of this entity is taken from several heights: Ice and Fire's dragons. */
    public static boolean picturedFromHeights(Entity entity) {
        for (MobLookCompat compat : registry().of(MobCompatRegistry.LOOK, entity.getClass())) {
            if (compat.picturedFromHeights(entity)) return true;
        }
        return false;
    }

    /**
     * A number that changes with the look another mod gives this entity, 0 for none: a player
     * Minecraft Comes Alive draws as a villager.
     */
    public static int lookHash(Entity entity) {
        for (MobLookCompat compat : registry().of(MobCompatRegistry.LOOK, entity.getClass())) {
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
        for (MobLookCompat compat : registry().of(MobCompatRegistry.LOOK, entity.getClass())) {
            int variant = compat.modelVariant(entity);
            if (variant != 0) return variant;
        }
        return 0;
    }

    /** Resource packs were reloaded: their models are new. */
    public static void reloaded() {
        for (MobLookCompat compat : registry().all(MobCompatRegistry.LOOK)) compat.reloaded();
    }

    /** Whether a mod may dress entities of this one's class in another texture than its renderer names: ETF. */
    public static boolean dressesTextures(Entity entity) {
        return registry().of(MobCompatRegistry.TEXTURE, entity.getClass()).length > 0;
    }

    /** The texture other mods dress this entity in, in place of the one its renderer names: {@code texture} without. */
    public static Identifier wornTexture(Entity entity, Identifier texture) {
        for (MobTextureCompat compat : registry().of(MobCompatRegistry.TEXTURE, entity.getClass())) {
            texture = compat.wornTexture(entity, texture);
        }
        return texture;
    }

    /** How another mod draws the player of this id, as this client knows it now (MCA's look); null for none. */
    public static @Nullable String seenLook(UUID player) {
        for (OfflinePlayerLookCompat compat : registry().all(MobCompatRegistry.OFFLINE_LOOK)) {
            String look = compat.seenLook(player);
            if (look != null) return look;
        }
        return null;
    }

    /** The puppet of a player who logged off is made or dressed again, with the look kept with them. */
    public static void dressOffline(Level level, UUID player, @Nullable String look) {
        for (OfflinePlayerLookCompat compat : registry().all(MobCompatRegistry.OFFLINE_LOOK)) compat.dressOffline(level, player, look);
    }

    /** The client leaves its server. */
    public static void leftServer() {
        for (OfflinePlayerLookCompat compat : registry().all(MobCompatRegistry.OFFLINE_LOOK)) compat.leftServer();
    }

    /** At the head of the tick of a player who logged off: Epic Fight's hooks, as the level would call them. */
    public static void beforePuppetTick(RestingPuppet puppet) {
        for (OfflinePlayerTickCompat compat : registry().of(MobCompatRegistry.PUPPET_TICK, puppet.getClass())) compat.beforePuppetTick(puppet);
    }

    /** At every end of that tick. */
    public static void afterPuppetTick(RestingPuppet puppet) {
        for (OfflinePlayerTickCompat compat : registry().of(MobCompatRegistry.PUPPET_TICK, puppet.getClass())) compat.afterPuppetTick(puppet);
    }

    /** Whether a mod's class is there, found without running anything of it. */
    public static boolean hasClass(String name) {
        try {
            Class.forName(name, false, MobCompats.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError absent) {
            return false;
        }
    }
}
