package fr.clixmods.livinghorizon.plugin;

import fr.clixmods.livinghorizon.track.PublisherCore;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** What the plugin takes from Paper's serialized entities and items: what the mod's server takes from the game's. */
class SavedDataTest {
    /** As {@code Entity.saveWithoutId}: no id, data version, passengers, nor the platform's own keys. */
    @Test
    void savesAnEntityAsTheMod() throws IOException {
        Map<String, Object> tag = new LinkedHashMap<>();
        tag.put("id", "minecraft:horse");
        tag.put("DataVersion", 4671);
        tag.put("Tame", (byte) 1);
        tag.put("Passengers", new Nbt.Tagged(10, List.of(Map.of("id", "minecraft:pig"))));
        tag.put("Bukkit.updateLevel", 2);
        tag.put("Paper.SpawnReason", "NATURAL");
        tag.put("Spigot.ticksLived", 40);
        tag.put("WorldUUIDMost", 1L);
        tag.put("WorldUUIDLeast", 2L);
        tag.put("BukkitValues", Map.of("other:plugin", "secret"));
        assertEquals("{Tame:1b}", Nbt.text(SavedData.entity(NbtWriter.gzipped(tag))));
    }

    /** Its variant by the field the mod reads it from, and what it wears, as text. */
    @Test
    void readsAMobAsTheMod() {
        Map<String, Object> tag = new LinkedHashMap<>();
        tag.put("Variant", 513);
        tag.put("Health", 20f);
        tag.put("SaddleItem", Map.of("id", "minecraft:saddle", "count", 1));
        assertEquals(new PublisherCore.Saved(513, "{SaddleItem:{count:1,id:\"minecraft:saddle\"}}"),
                SavedData.mob("minecraft:horse", tag));
        Map<String, Object> sheep = new LinkedHashMap<>();
        sheep.put("Color", (byte) 14);
        assertEquals(new PublisherCore.Saved(14, null), SavedData.mob("minecraft:sheep", sheep));
        assertEquals(new PublisherCore.Saved(0, null), SavedData.mob("minecraft:cow", sheep));
    }

    /** A cow, a pig or a fox saves its variant by name: the same number as the mod's server shares. */
    @Test
    void readsANamedVariantAsTheMod() {
        assertEquals(new PublisherCore.Saved(2, null), SavedData.mob("minecraft:cow", Map.of("variant", "minecraft:cold")));
        assertEquals(new PublisherCore.Saved(1, null), SavedData.mob("minecraft:fox", Map.of("Type", "snow")));
        assertEquals(new PublisherCore.Saved(0, null), SavedData.mob("minecraft:pig", Map.of("variant", "somepack:golden")));
    }

    /** An item without its data version; nothing for one too long or unreadable. */
    @Test
    void savesAnItemAsTheModsGear() throws IOException {
        Map<String, Object> helmet = new LinkedHashMap<>();
        helmet.put("id", "minecraft:iron_helmet");
        helmet.put("count", 1);
        helmet.put("DataVersion", 4671);
        assertEquals("{count:1,id:\"minecraft:iron_helmet\"}", SavedData.item(NbtWriter.gzipped(helmet)));
        Map<String, Object> book = new LinkedHashMap<>();
        book.put("id", "minecraft:written_book");
        book.put("text", "x".repeat(SavedData.MAX_ITEM));
        assertEquals("", SavedData.item(NbtWriter.gzipped(book)));
        assertEquals("", SavedData.item(new byte[]{1, 2, 3}));
        assertEquals("", SavedData.item(null));
        assertNull(Nbt.compound(helmet, "components"));
    }

    /**
     * Spigot writes an item's components as the game's commands take them; the item's saved data
     * holds them as a compound, which the client reads.
     */
    @Test
    void readsSpigotsComponents() throws IOException {
        assertEquals(Map.of(), SavedData.components("[]"));
        assertEquals(Map.of(), SavedData.components(null));
        Map<String, Object> components = SavedData.components(
                "[minecraft:damage=5,minecraft:custom_name='\"Rose\"',minecraft:enchantments={levels:{\"minecraft:unbreaking\":3}},!minecraft:food]");
        assertEquals("{\"!minecraft:food\":{},\"minecraft:custom_name\":'\"Rose\"',\"minecraft:damage\":5,"
                + "\"minecraft:enchantments\":{levels:{\"minecraft:unbreaking\":3}}}", Nbt.text(components));
    }

    /** Spigot's text of an entity goes through the same cut as Paper's bytes. */
    @Test
    void stripsSpigotsText() throws IOException {
        assertEquals("{Tame:1b}", Nbt.text(SavedData.strip(Nbt.parse(
                "{id:\"minecraft:horse\",Tame:1b,Bukkit.updateLevel:2,WorldUUIDMost:1L,Passengers:[{id:\"minecraft:pig\"}]}"))));
    }
}
