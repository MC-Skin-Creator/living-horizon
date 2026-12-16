package fr.clixmods.livinghorizon.plugin;

import org.jspecify.annotations.Nullable;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.zip.GZIPInputStream;

/**
 * The game's saved data, read from the bytes a server's API hands out (Paper's
 * {@code serializeEntity}, {@code ItemStack.serializeAsBytes}) and written back as the text the
 * game itself writes ({@code CompoundTag.toString()}), which the mod's clients read. Plain Java:
 * the plugin reaches none of the game's classes.
 *
 * <p>A compound is a {@link Map} in the order it was read, a list a {@link Tagged}, the numbers
 * their boxed Java types, the arrays {@code byte[]}, {@code int[]} and {@code long[]}.
 */
public final class Nbt {
    private static final int END = 0, BYTE = 1, SHORT = 2, INT = 3, LONG = 4, FLOAT = 5, DOUBLE = 6, BYTES = 7,
            STRING = 8, LIST = 9, COMPOUND = 10, INTS = 11, LONGS = 12;
    /** Deeper than this, the data is taken for damaged: the game stops at 512 too. */
    private static final int MAX_DEPTH = 512;
    /** A key the game writes without quotes. */
    private static final Pattern SIMPLE = Pattern.compile("[A-Za-z0-9._+-]+");

    /** A list, with the type of its elements, which an empty one keeps too. */
    public record Tagged(int type, List<Object> values) {
    }

    private Nbt() {
    }

    /** The compound these bytes hold, gzipped or not. */
    public static Map<String, Object> read(byte[] data) throws IOException {
        InputStream in = new ByteArrayInputStream(data);
        if (data.length >= 2 && (data[0] & 0xFF) == 0x1F && (data[1] & 0xFF) == 0x8B) {
            in = new BufferedInputStream(new GZIPInputStream(in));
        }
        try (DataInputStream stream = new DataInputStream(in)) {
            int type = stream.readUnsignedByte();
            if (type != COMPOUND) throw new IOException("not a compound: " + type);
            stream.readUTF();
            return compound(stream, 0);
        }
    }

    private static Map<String, Object> compound(DataInputStream in, int depth) throws IOException {
        if (depth > MAX_DEPTH) throw new IOException("too deep");
        Map<String, Object> compound = new LinkedHashMap<>();
        while (true) {
            int type = in.readUnsignedByte();
            if (type == END) return compound;
            String key = in.readUTF();
            compound.put(key, value(in, type, depth + 1));
        }
    }

    private static Object value(DataInputStream in, int type, int depth) throws IOException {
        return switch (type) {
            case BYTE -> in.readByte();
            case SHORT -> in.readShort();
            case INT -> in.readInt();
            case LONG -> in.readLong();
            case FLOAT -> in.readFloat();
            case DOUBLE -> in.readDouble();
            case BYTES -> {
                byte[] bytes = new byte[length(in)];
                in.readFully(bytes);
                yield bytes;
            }
            case STRING -> in.readUTF();
            case LIST -> {
                if (depth > MAX_DEPTH) throw new IOException("too deep");
                int of = in.readUnsignedByte();
                int count = length(in);
                List<Object> values = new ArrayList<>(Math.min(count, 1024));
                for (int i = 0; i < count; i++) values.add(value(in, of, depth + 1));
                yield new Tagged(count == 0 ? END : of, values);
            }
            case COMPOUND -> compound(in, depth);
            case INTS -> {
                int[] ints = new int[length(in)];
                for (int i = 0; i < ints.length; i++) ints[i] = in.readInt();
                yield ints;
            }
            case LONGS -> {
                long[] longs = new long[length(in)];
                for (int i = 0; i < longs.length; i++) longs[i] = in.readLong();
                yield longs;
            }
            default -> throw new IOException("unknown tag type " + type);
        };
    }

    private static int length(DataInputStream in) throws IOException {
        int length = in.readInt();
        // A damaged length allocates nothing much: no saved entity of the game comes near 16 MiB.
        if (length < 0 || length > 1 << 24) throw new IOException("length out of bounds: " + length);
        return length;
    }

    // --- As text -------------------------------------------------------------------------

    /** The text the game writes for this compound or value: keys sorted, numbers with their suffix. */
    public static String text(Object value) {
        StringBuilder out = new StringBuilder();
        write(out, value);
        return out.toString();
    }

    @SuppressWarnings("unchecked")
    private static void write(StringBuilder out, Object value) {
        if (value instanceof Map<?, ?> map) {
            List<String> keys = new ArrayList<>((java.util.Set<String>) map.keySet());
            Collections.sort(keys);
            out.append('{');
            for (int i = 0; i < keys.size(); i++) {
                if (i > 0) out.append(',');
                String key = keys.get(i);
                out.append(SIMPLE.matcher(key).matches() ? key : quote(key)).append(':');
                write(out, map.get(key));
            }
            out.append('}');
        } else if (value instanceof Tagged list) {
            out.append('[');
            for (int i = 0; i < list.values().size(); i++) {
                if (i > 0) out.append(',');
                write(out, list.values().get(i));
            }
            out.append(']');
        } else if (value instanceof Byte b) {
            out.append(b).append('b');
        } else if (value instanceof Short s) {
            out.append(s).append('s');
        } else if (value instanceof Integer n) {
            out.append(n);
        } else if (value instanceof Long l) {
            out.append(l).append('L');
        } else if (value instanceof Float f) {
            out.append(f).append('f');
        } else if (value instanceof Double d) {
            out.append(d).append('d');
        } else if (value instanceof String s) {
            out.append(quote(s));
        } else if (value instanceof byte[] bytes) {
            out.append("[B;");
            for (int i = 0; i < bytes.length; i++) out.append(i > 0 ? "," : "").append(bytes[i]).append('B');
            out.append(']');
        } else if (value instanceof int[] ints) {
            out.append("[I;");
            for (int i = 0; i < ints.length; i++) out.append(i > 0 ? "," : "").append(ints[i]);
            out.append(']');
        } else if (value instanceof long[] longs) {
            out.append("[L;");
            for (int i = 0; i < longs.length; i++) out.append(i > 0 ? "," : "").append(longs[i]).append('L');
            out.append(']');
        } else {
            throw new IllegalArgumentException("not a tag: " + value);
        }
    }

    /** As the game quotes a text: in double quotes, or single ones when it holds a double quote first. */
    static String quote(String text) {
        StringBuilder out = new StringBuilder(" ");
        char quote = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\\') {
                out.append('\\');
            } else if (c == '"' || c == '\'') {
                if (quote == 0) quote = c == '"' ? '\'' : '"';
                if (quote == c) out.append('\\');
            }
            out.append(c);
        }
        if (quote == 0) quote = '"';
        out.setCharAt(0, quote);
        return out.append(quote).toString();
    }

    // --- Reading values ------------------------------------------------------------------

    /** A whole number of the compound, whatever its type; 0 when it has none. */
    public static int number(Map<String, Object> compound, String key) {
        return compound.get(key) instanceof Number number ? number.intValue() : 0;
    }

    /** A compound inside it; null when it has none. */
    @SuppressWarnings("unchecked")
    public static @Nullable Map<String, Object> compound(Map<String, Object> compound, String key) {
        return compound.get(key) instanceof Map<?, ?> map ? (Map<String, Object>) map : null;
    }
}
