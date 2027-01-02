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
    private static final int END = 0, BYTE = 1, SHORT = 2, INT_TAG = 3, LONG = 4, FLOAT = 5, DOUBLE_TAG = 6, BYTES = 7,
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
            case INT_TAG -> in.readInt();
            case LONG -> in.readLong();
            case FLOAT -> in.readFloat();
            case DOUBLE_TAG -> in.readDouble();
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

    // --- From text -----------------------------------------------------------------------

    /**
     * The compound a text holds, as the game writes it ({@code CompoundTag.toString()}, Spigot's
     * {@code Entity.getAsString()}): the inverse of {@link #text}. A number with no suffix is an
     * int, or a double with a point or an exponent; {@code true} and {@code false} are bytes.
     */
    public static Map<String, Object> parse(String text) throws IOException {
        Parser parser = new Parser(text);
        Object value = parser.value(0);
        parser.skipSpace();
        if (!parser.done()) throw new IOException("text after the compound at " + parser.at);
        if (!(value instanceof Map<?, ?>)) throw new IOException("not a compound");
        @SuppressWarnings("unchecked") Map<String, Object> compound = (Map<String, Object>) value;
        return compound;
    }

    /** Reads one value of the text after another. */
    static final class Parser {
        private static final Pattern INT = Pattern.compile("[-+]?(?:0|[1-9][0-9]*)");
        private static final Pattern DOUBLE = Pattern.compile("[-+]?(?:[0-9]+[.]?|[0-9]*[.][0-9]+)(?:e[-+]?[0-9]+)?",
                Pattern.CASE_INSENSITIVE);
        private final String text;
        private int at;

        Parser(String text) {
            this.text = text;
        }

        boolean done() {
            return at >= text.length();
        }

        void skipSpace() {
            while (!done() && Character.isWhitespace(text.charAt(at))) at++;
        }

        private char peek() throws IOException {
            skipSpace();
            if (done()) throw new IOException("the text ends too soon");
            return text.charAt(at);
        }

        private void expect(char c) throws IOException {
            if (peek() != c) throw new IOException("expected '" + c + "' at " + at);
            at++;
        }

        /** Takes {@code c} next, or throws. */
        void open(char c) throws IOException {
            expect(c);
        }

        /** Takes {@code c} if it comes next. */
        boolean next(char c) throws IOException {
            if (peek() != c) return false;
            at++;
            return true;
        }

        /** A component's name, as a command writes it: {@code minecraft:damage}, {@code !minecraft:food}. */
        String componentName() throws IOException {
            skipSpace();
            int start = at;
            while (!done()) {
                char c = text.charAt(at);
                if (Character.isLetterOrDigit(c) || "_-.:/!".indexOf(c) >= 0) at++;
                else break;
            }
            if (start == at) throw new IOException("a component's name is missing at " + at);
            return text.substring(start, at);
        }

        /** {@code [B;}, {@code [I;} or {@code [L;}: the array's type, or 0 when the list is a plain one. */
        private char arrayType() {
            if (at + 2 < text.length() && text.charAt(at + 2) == ';') {
                char type = Character.toUpperCase(text.charAt(at + 1));
                if (type == 'B' || type == 'I' || type == 'L') return type;
            }
            return 0;
        }

        Object value(int depth) throws IOException {
            if (depth > MAX_DEPTH) throw new IOException("too deep");
            char c = peek();
            if (c == '{') return compound(depth);
            if (c == '[') {
                char type = arrayType();
                return type != 0 ? array(type) : list(depth);
            }
            if (c == '"' || c == '\'') return quoted();
            return scalar(unquoted());
        }

        private Map<String, Object> compound(int depth) throws IOException {
            expect('{');
            Map<String, Object> compound = new LinkedHashMap<>();
            if (peek() == '}') {
                at++;
                return compound;
            }
            while (true) {
                char c = peek();
                String key = c == '"' || c == '\'' ? quoted() : unquoted();
                if (key.isEmpty()) throw new IOException("a key is missing at " + at);
                expect(':');
                compound.put(key, value(depth + 1));
                if (peek() == ',') {
                    at++;
                    continue;
                }
                expect('}');
                return compound;
            }
        }

        private Tagged list(int depth) throws IOException {
            expect('[');
            List<Object> values = new ArrayList<>();
            if (peek() == ']') {
                at++;
                return new Tagged(END, values);
            }
            while (true) {
                values.add(value(depth + 1));
                if (peek() == ',') {
                    at++;
                    continue;
                }
                expect(']');
                return new Tagged(typeOf(values.get(0)), values);
            }
        }

        private Object array(char type) throws IOException {
            at += 3;
            List<Long> values = new ArrayList<>();
            if (peek() != ']') {
                while (true) {
                    Object value = scalar(unquoted());
                    if (!(value instanceof Number number)) throw new IOException("not a number in an array at " + at);
                    values.add(number.longValue());
                    if (peek() == ',') {
                        at++;
                        continue;
                    }
                    break;
                }
            }
            expect(']');
            if (type == 'B') {
                byte[] bytes = new byte[values.size()];
                for (int i = 0; i < bytes.length; i++) bytes[i] = values.get(i).byteValue();
                return bytes;
            }
            if (type == 'I') {
                int[] ints = new int[values.size()];
                for (int i = 0; i < ints.length; i++) ints[i] = values.get(i).intValue();
                return ints;
            }
            long[] longs = new long[values.size()];
            for (int i = 0; i < longs.length; i++) longs[i] = values.get(i);
            return longs;
        }

        private String quoted() throws IOException {
            char quote = text.charAt(at++);
            StringBuilder out = new StringBuilder();
            while (!done()) {
                char c = text.charAt(at++);
                if (c == '\\') {
                    if (done()) break;
                    char next = text.charAt(at++);
                    switch (next) {
                        case 'n' -> out.append('\n');
                        case 't' -> out.append('\t');
                        case 'r' -> out.append('\r');
                        case 'b' -> out.append('\b');
                        case 'f' -> out.append('\f');
                        case 's' -> out.append(' ');
                        default -> out.append(next);
                    }
                } else if (c == quote) {
                    return out.toString();
                } else {
                    out.append(c);
                }
            }
            throw new IOException("a text is not closed");
        }

        private String unquoted() throws IOException {
            skipSpace();
            int start = at;
            while (!done()) {
                char c = text.charAt(at);
                if (Character.isLetterOrDigit(c) || c == '_' || c == '-' || c == '.' || c == '+') at++;
                else break;
            }
            if (start == at) throw new IOException("unexpected '" + (done() ? "end" : text.charAt(at)) + "' at " + at);
            return text.substring(start, at);
        }

        /** A word as the game reads it: a number with its suffix, true, false, or else a text. */
        private static Object scalar(String word) {
            if (word.equalsIgnoreCase("true")) return (byte) 1;
            if (word.equalsIgnoreCase("false")) return (byte) 0;
            char last = Character.toLowerCase(word.charAt(word.length() - 1));
            String number = word.substring(0, word.length() - 1);
            try {
                switch (last) {
                    case 'b' -> {
                        if (INT.matcher(number).matches()) return Byte.parseByte(number);
                    }
                    case 's' -> {
                        if (INT.matcher(number).matches()) return Short.parseShort(number);
                    }
                    case 'l' -> {
                        if (INT.matcher(number).matches()) return Long.parseLong(number);
                    }
                    case 'f' -> {
                        if (DOUBLE.matcher(number).matches()) return Float.parseFloat(number);
                    }
                    case 'd' -> {
                        if (DOUBLE.matcher(number).matches()) return Double.parseDouble(number);
                    }
                    default -> {
                    }
                }
                if (INT.matcher(word).matches()) return Integer.parseInt(word);
                if (DOUBLE.matcher(word).matches() && (word.contains(".") || word.toLowerCase().contains("e"))) {
                    return Double.parseDouble(word);
                }
            } catch (NumberFormatException e) {
                // Out of range: a text, as the game takes it.
            }
            return word;
        }

        private static int typeOf(Object value) {
            if (value instanceof Byte) return BYTE;
            if (value instanceof Short) return SHORT;
            if (value instanceof Integer) return INT_TAG;
            if (value instanceof Long) return LONG;
            if (value instanceof Float) return FLOAT;
            if (value instanceof Double) return DOUBLE_TAG;
            if (value instanceof byte[]) return BYTES;
            if (value instanceof String) return STRING;
            if (value instanceof Tagged) return LIST;
            if (value instanceof Map) return COMPOUND;
            if (value instanceof int[]) return INTS;
            return LONGS;
        }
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
