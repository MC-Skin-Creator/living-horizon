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
}
