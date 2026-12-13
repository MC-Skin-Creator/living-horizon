package fr.clixmods.livinghorizon.compat.mob.mod;

import fr.clixmods.livinghorizon.compat.mob.MobCopyCompat;
import fr.clixmods.livinghorizon.compat.mob.ReflectiveMobCompat;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
//? if <1.21.5
/*import net.minecraft.nbt.Tag;*/
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Cobblemon's Pokémon (issue #97). On the client, a Pokémon entity loaded from a save throws away
 * the Pokémon the save holds and makes a blank one of its own, of a random species, which it is
 * then drawn as: every copy far away was another, random Pokémon, a new one at each load. What it
 * looks like (its species, and its aspects: form, shiny, gender) is in its synched values, right
 * on the live one. They go with its copy's data ({@link #saved}) and are given back to the copy
 * once it is loaded ({@link #loaded}), which Cobblemon's own client code turns into the right
 * model. Data saved without them (shared by a server, or kept before) gives its saved species and
 * shiny state, from Cobblemon's own save.
 */
public final class CobblemonMobCompat extends ReflectiveMobCompat implements MobCopyCompat {
    /** Where a Pokémon's look is kept in its copy's data: never a key of Cobblemon's or the game's. */
    static final String KEY = "livinghorizon:pokemon";

    private @Nullable EntityDataAccessor<String> species;
    private @Nullable EntityDataAccessor<Set<String>> aspects;

    public CobblemonMobCompat() {
        super("Cobblemon", "distant Pokémon may not look like themselves");
    }

    @Override
    @SuppressWarnings("unchecked")
    protected boolean link() throws ReflectiveOperationException {
        Class<?> type = Class.forName("com.cobblemon.mod.common.entity.pokemon.PokemonEntity");
        Object companion = type.getField("Companion").get(null);
        species = (EntityDataAccessor<String>) companion.getClass().getMethod("getSPECIES").invoke(companion);
        aspects = (EntityDataAccessor<Set<String>>) companion.getClass().getMethod("getASPECTS").invoke(companion);
        cover(type);
        return true;
    }

    @Override
    public void saved(Entity entity, CompoundTag tag) {
        if (!working()) return;
        try {
            tag.putString(KEY, pack(entity.getEntityData().get(species), entity.getEntityData().get(aspects)));
        } catch (RuntimeException error) {
            fail(error);
        }
    }

    @Override
    public void loaded(Entity copy, CompoundTag tag) {
        if (!working()) return;
        Look look = unpack(text(tag, KEY));
        if (look == null) look = fromSave(compound(tag, "Pokemon"));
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

    /**
     * What Cobblemon's own save of a Pokémon says of its look: its species, its forced aspects
     * (gender), shiny or not. Its form's aspects are not there: an Alolan one comes back in its
     * usual form. Null when it names no species.
     */
    static @Nullable Look fromSave(CompoundTag pokemon) {
        String name = text(pokemon, "Species");
        if (name.isEmpty()) return null;
        Set<String> aspects = new LinkedHashSet<>();
        //? if >=1.21.5 {
        ListTag forced = pokemon.getListOrEmpty("ForcedAspects");
        for (int i = 0; i < forced.size(); i++) forced.getString(i).ifPresent(aspects::add);
        if (pokemon.getBooleanOr("Shiny", false)) aspects.add("shiny");
        //?} else {
        /*ListTag forced = pokemon.getList("ForcedAspects", Tag.TAG_STRING);
        for (int i = 0; i < forced.size(); i++) aspects.add(forced.getString(i));
        if (pokemon.getBoolean("Shiny")) aspects.add("shiny");
        *///?}
        return new Look(name, aspects);
    }

    private static String text(CompoundTag tag, String key) {
        //? if >=1.21.5 {
        return tag.getStringOr(key, "");
        //?} else
        /*return tag.getString(key);*/
    }

    private static CompoundTag compound(CompoundTag tag, String key) {
        //? if >=1.21.5 {
        return tag.getCompoundOrEmpty(key);
        //?} else
        /*return tag.getCompound(key);*/
    }
}
