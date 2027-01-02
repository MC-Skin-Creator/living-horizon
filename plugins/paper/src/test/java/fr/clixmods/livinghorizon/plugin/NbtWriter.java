package fr.clixmods.livinghorizon.plugin;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

/** Writes saved data as the game's binary form, gzipped as Paper's serializers hand it out: for the tests. */
final class NbtWriter {
    private NbtWriter() {
    }

    static byte[] gzipped(Map<String, Object> compound) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(bytes))) {
            out.writeByte(10);
            out.writeUTF("");
            compound(out, compound);
        }
        return bytes.toByteArray();
    }

    @SuppressWarnings("unchecked")
    private static void compound(DataOutputStream out, Map<String, Object> compound) throws IOException {
        for (Map.Entry<String, Object> entry : compound.entrySet()) {
            out.writeByte(type(entry.getValue()));
            out.writeUTF(entry.getKey());
            value(out, entry.getValue());
        }
        out.writeByte(0);
    }

    @SuppressWarnings("unchecked")
    private static void value(DataOutputStream out, Object value) throws IOException {
        if (value instanceof Byte b) out.writeByte(b);
        else if (value instanceof Short s) out.writeShort(s);
        else if (value instanceof Integer i) out.writeInt(i);
        else if (value instanceof Long l) out.writeLong(l);
        else if (value instanceof Float f) out.writeFloat(f);
        else if (value instanceof Double d) out.writeDouble(d);
        else if (value instanceof String s) out.writeUTF(s);
        else if (value instanceof byte[] bytes) {
            out.writeInt(bytes.length);
            out.write(bytes);
        } else if (value instanceof int[] ints) {
            out.writeInt(ints.length);
            for (int i : ints) out.writeInt(i);
        } else if (value instanceof long[] longs) {
            out.writeInt(longs.length);
            for (long l : longs) out.writeLong(l);
        } else if (value instanceof Nbt.Tagged list) {
            out.writeByte(list.type());
            out.writeInt(list.values().size());
            for (Object each : list.values()) value(out, each);
        } else if (value instanceof Map<?, ?> map) {
            compound(out, (Map<String, Object>) map);
        } else {
            throw new IllegalArgumentException(String.valueOf(value));
        }
    }

    private static int type(Object value) {
        if (value instanceof Byte) return 1;
        if (value instanceof Short) return 2;
        if (value instanceof Integer) return 3;
        if (value instanceof Long) return 4;
        if (value instanceof Float) return 5;
        if (value instanceof Double) return 6;
        if (value instanceof byte[]) return 7;
        if (value instanceof String) return 8;
        if (value instanceof Nbt.Tagged) return 9;
        if (value instanceof Map) return 10;
        if (value instanceof int[]) return 11;
        if (value instanceof long[]) return 12;
        throw new IllegalArgumentException(String.valueOf(value));
    }
}
