package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.platform.Platform;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Cobblemon's Pokémon. On the client, a Pokémon entity loaded from a save throws away the
 * Pokémon the save holds and makes a blank one of its own, of a random species, which is what
 * it is then drawn as: every copy of a Pokémon far away was another, random one. What it looks
 * like (its species and its aspects: form, shiny, gender) is in its synched values, which the
 * server keeps right on the live one. They go with its copy's data ({@link #remember}) and are
 * given back to the copy once it is loaded ({@link #restore}), which Cobblemon's own client code
 * turns into the right model. A server with the mod writes it too, into the mobs it shares.
 * Reached by reflection, so that the mod loads without Cobblemon; any failure turns this off.
 * Loaded on a dedicated server as well: nothing here reaches a client class.
 */
public final class Cobblemon {
    private static final Logger LOGGER = LoggerFactory.getLogger("Living Horizon");
    private static final String ENTITY = "com.cobblemon.mod.common.entity.pokemon.PokemonEntity";
    /** Where a Pokémon's look is kept in its copy's data: never a key of Cobblemon's or the game's. */
    static final String KEY = "livinghorizon:pokemon";

    private static @Nullable Class<?> pokemon;
    private static @Nullable EntityDataAccessor<String> species;
    private static @Nullable EntityDataAccessor<Set<String>> aspects;
    private static boolean looked, broken;

    private Cobblemon() {
    }

    /** Writes a live Pokémon's look into the data its copy is made from. Nothing for any other entity. */
    public static void remember(Entity entity, CompoundTag tag) {
        if (!is(entity)) return;
        try {
            tag.putString(KEY, pack(entity.getEntityData().get(species), entity.getEntityData().get(aspects)));
        } catch (RuntimeException error) {
            fail(error);
        }
    }

    /** Gives a copy loaded from {@code tag} the look its Pokémon had. Nothing for any other entity. */
    public static void restore(Entity copy, CompoundTag tag) {
        if (!is(copy)) return;
        Look look = unpack(text(tag));
        if (look == null) return;
        try {
            copy.getEntityData().set(species, look.species());
            copy.getEntityData().set(aspects, look.aspects());
        } catch (RuntimeException error) {
            fail(error);
        }
    }

    /** A Pokémon's look: its species' id and its aspects. */
    record Look(String species, Set<String> aspects) {
    }

    /** A look as one line: the species, then the aspects after a line break, by commas. */
    static String pack(String species, Set<String> aspects) {
        return species + "\n" + String.join(",", aspects);
    }

    /** A look read back from {@link #pack}; null for nothing kept, or something else. */
    static @Nullable Look unpack(String packed) {
        int cut = packed.indexOf('\n');
        if (cut <= 0) return null;
        Set<String> aspects = new LinkedHashSet<>();
        for (String aspect : Arrays.asList(packed.substring(cut + 1).split(","))) {
            if (!aspect.isEmpty()) aspects.add(aspect);
        }
        return new Look(packed.substring(0, cut), aspects);
    }

    private static String text(CompoundTag tag) {
        //? if >=1.21.5 {
        return tag.getStringOr(KEY, "");
        //?} else
        /*return tag.getString(KEY);*/
    }

    private static boolean is(Entity entity) {
        if (!looked) find();
        Class<?> type = pokemon;
        return !broken && type != null && type.isInstance(entity);
    }

    @SuppressWarnings("unchecked")
    private static void find() {
        looked = true;
        if (!Platform.isModLoaded("cobblemon")) return;
        Class<?> type = Links.optionalClass(ENTITY);
        try {
            if (type == null) throw new ClassNotFoundException(ENTITY);
            Object companion = type.getField("Companion").get(null);
            species = (EntityDataAccessor<String>) companion.getClass().getMethod("getSPECIES").invoke(companion);
            aspects = (EntityDataAccessor<Set<String>>) companion.getClass().getMethod("getASPECTS").invoke(companion);
            pokemon = type;
        } catch (ReflectiveOperationException | RuntimeException error) {
            fail(error);
        }
    }

    private static void fail(Throwable error) {
        broken = true;
        LOGGER.warn("Cobblemon found, but not the version this mod knows: distant Pokémon may"
                + " not look like themselves", error);
    }
}
