package fr.clixmods.livinghorizon.plugin;

import fr.clixmods.livinghorizon.track.MobKinds;
import fr.clixmods.livinghorizon.track.PublisherCore;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * What the mod's server takes from an entity's or an item's saved data, from the bytes a server's
 * API gives ({@link Nbt}): the same text as the mod's {@code EntityNbt.save} and {@code Gear}, so
 * that a client reads it as it reads a modded server's.
 */
public final class SavedData {
    /** Past this, an item is left out, as the mod's {@code Gear.MAX_ITEM}: a message's text is at most 64 KiB. */
    static final int MAX_ITEM = 8000;

    private SavedData() {
    }

    /**
     * An entity's saved data as the mod's server writes it ({@code Entity.saveWithoutId}): without
     * its id, its data version, its passengers, nor what the server platform adds of its own
     * (Bukkit's, Spigot's and Paper's keys, the world it was in).
     */
    public static Map<String, Object> entity(byte[] serialized) throws IOException {
        return strip(Nbt.read(serialized));
    }

    /** The same, from saved data already read: what the platform adds, left out. */
    public static Map<String, Object> strip(Map<String, Object> tag) {
        tag.remove("id");
        tag.remove("DataVersion");
        tag.remove("Passengers");
        tag.remove("WorldUUIDMost");
        tag.remove("WorldUUIDLeast");
        tag.keySet().removeIf(key -> key.startsWith("Bukkit.") || key.startsWith("Spigot.") || key.startsWith("Paper.")
                || key.equals("Paper") || key.equals("Bukkit") || key.equals("BukkitValues"));
        return tag;
    }

    /**
     * An item's components as an item's saved data holds them, from the text Spigot writes
     * ({@code ItemMeta.getAsComponentString()}, as the game's commands take them:
     * {@code [minecraft:damage=5,!minecraft:food]}); a component taken away is kept as the game
     * saves it, under its name after {@code !}, with an empty compound.
     */
    public static Map<String, Object> components(@Nullable String text) throws IOException {
        Map<String, Object> components = new LinkedHashMap<>();
        if (text == null || text.isBlank() || text.equals("[]")) return components;
        Nbt.Parser parser = new Nbt.Parser(text.trim());
        parser.open('[');
        while (true) {
            String name = parser.componentName();
            if (name.startsWith("!")) {
                components.put(name, new LinkedHashMap<String, Object>());
            } else {
                parser.open('=');
                components.put(name, parser.value(0));
            }
            if (parser.next(',')) continue;
            parser.open(']');
            return components;
        }
    }

    /** A mob's variant and what it wears ({@link PublisherCore#EXTRA_KEYS}), from its saved data. */
    public static PublisherCore.Saved mob(String type, Map<String, Object> tag) {
        String field = MobKinds.variantField(type);
        int variant = field == null ? 0
                : MobKinds.named(type) ? MobKinds.variant(type, tag.get(field) instanceof String name ? name : "")
                : Nbt.number(tag, field) & 2047;
        Map<String, Object> kept = new LinkedHashMap<>();
        for (String key : PublisherCore.EXTRA_KEYS) {
            Object value = tag.get(key);
            if (value != null) kept.put(key, value);
        }
        return new PublisherCore.Saved(variant, kept.isEmpty() ? null : Nbt.text(kept));
    }

    /** An item as the mod's {@code Gear} keeps it, from its saved bytes; empty when too long or unreadable. */
    public static String item(byte @Nullable [] serialized) {
        if (serialized == null) return "";
        try {
            Map<String, Object> tag = Nbt.read(serialized);
            tag.remove("DataVersion");
            String text = Nbt.text(tag);
            return text.length() > MAX_ITEM ? "" : text;
        } catch (IOException | RuntimeException e) {
            return "";
        }
    }
}
