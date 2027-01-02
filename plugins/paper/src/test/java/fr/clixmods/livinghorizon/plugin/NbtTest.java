package fr.clixmods.livinghorizon.plugin;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Saved data read from the bytes Paper hands out, and written as the game writes it. */
class NbtTest {
    /** Every type of tag, read back as written, and as text the game's own {@code toString()} gives. */
    @Test
    void readsAndWritesAsTheGame() throws IOException {
        Map<String, Object> tag = new LinkedHashMap<>();
        tag.put("Variant", 513);
        tag.put("Tame", (byte) 1);
        tag.put("Air", (short) 300);
        tag.put("UUIDish", 5L);
        tag.put("Health", 20.5f);
        tag.put("Pos", new Nbt.Tagged(6, List.of(1.5, 64.0, -2.25)));
        tag.put("UUID", new int[]{1, -2, 3, 4});
        tag.put("Bytes", new byte[]{1, 2});
        tag.put("Longs", new long[]{7L});
        tag.put("CustomName", "Rose's \"pony\"");
        tag.put("weird key", "x");
        tag.put("Empty", new Nbt.Tagged(0, List.of()));
        Map<String, Object> saddle = new LinkedHashMap<>();
        saddle.put("id", "minecraft:saddle");
        saddle.put("count", 1);
        tag.put("SaddleItem", saddle);

        Map<String, Object> read = Nbt.read(NbtWriter.gzipped(tag));
        assertEquals(tag.keySet(), read.keySet());
        assertArrayEquals((int[]) tag.get("UUID"), (int[]) read.get("UUID"));
        assertEquals("{Air:300s,Bytes:[B;1B,2B],CustomName:\"Rose's \\\"pony\\\"\",Empty:[],Health:20.5f,Longs:[L;7L],"
                + "Pos:[1.5d,64.0d,-2.25d],SaddleItem:{count:1,id:\"minecraft:saddle\"},Tame:1b,UUID:[I;1,-2,3,4],"
                + "UUIDish:5L,Variant:513,\"weird key\":\"x\"}", Nbt.text(read));
    }

    @Test
    void quotesAsTheGame() {
        assertEquals("\"plain\"", Nbt.quote("plain"));
        assertEquals("'say \"hi\"'", Nbt.quote("say \"hi\""));
        assertEquals("\"it's\"", Nbt.quote("it's"));
        assertEquals("\"back\\\\slash\"", Nbt.quote("back\\slash"));
    }

    @Test
    void refusesWhatIsNotACompound() {
        assertThrows(IOException.class, () -> Nbt.read(new byte[]{8, 0, 0, 0, 1, 'x'}));
        assertThrows(IOException.class, () -> Nbt.read(new byte[]{10, 0, 0, 3, 0}));
    }

    /** The text the game writes reads back into the same values: what Spigot's {@code getAsString()} hands out. */
    @Test
    void parsesTheGamesText() throws IOException {
        String game = "{Air:300s,Bytes:[B;1B,2B],CustomName:'{\"text\":\"Rose\"}',Empty:[],Health:20.5f,Longs:[L;7L],"
                + "Motion:[0.0d,-0.0784000015258789d,0.0d],Pos:[1.5d,64.0d,-2.25d],SaddleItem:{count:1,id:\"minecraft:saddle\"},"
                + "Tame:1b,UUID:[I;1,-2,3,4],UUIDish:5L,Variant:513,\"weird key\":\"x\"}";
        Map<String, Object> read = Nbt.parse(game);
        assertEquals(513, read.get("Variant"));
        assertEquals((byte) 1, read.get("Tame"));
        assertEquals((short) 300, read.get("Air"));
        assertEquals(5L, read.get("UUIDish"));
        assertEquals(20.5f, read.get("Health"));
        assertEquals("{\"text\":\"Rose\"}", read.get("CustomName"));
        assertArrayEquals(new int[]{1, -2, 3, 4}, (int[]) read.get("UUID"));
        assertEquals(new Nbt.Tagged(6, List.of(1.5, 64.0, -2.25)), read.get("Pos"));
        // Written back as the game writes it: the same text.
        assertEquals(game, Nbt.text(read));
    }

    @Test
    void parsesLooseText() throws IOException {
        Map<String, Object> read = Nbt.parse(" { a : true , b : 1.5 , c : 2e3 , d : word , e : \"q\\\"uote\" , f:[{x:1},{x:2}] } ");
        assertEquals((byte) 1, read.get("a"));
        assertEquals(1.5, read.get("b"));
        assertEquals(2000.0, read.get("c"));
        assertEquals("word", read.get("d"));
        assertEquals("q\"uote", read.get("e"));
        assertEquals(2, ((Nbt.Tagged) read.get("f")).values().size());
        assertThrows(IOException.class, () -> Nbt.parse("{a:1"));
        assertThrows(IOException.class, () -> Nbt.parse("[1,2]"));
        assertThrows(IOException.class, () -> Nbt.parse("{a:1} b"));
    }
}
