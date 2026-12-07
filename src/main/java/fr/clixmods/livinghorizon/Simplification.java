package fr.clixmods.livinghorizon;

import com.google.gson.TypeAdapter;
import com.google.gson.annotations.JsonAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.util.Locale;

/**
 * How a kind of distant figure is simplified ({@link FarConfig#impostors} and the others): its
 * whole model, a classic picture (eight views round it, turned to the camera), or an octahedral
 * one: baked from {@code impostorOctaGrid}² directions round and above it, with a normal map for
 * each, the graphics card blending the three nearest to the camera and lighting them as the game
 * lights a model (see {@code OctahedralImpostors}); under a shader pack, or on a version without
 * that shader, the CPU picks the nearest frame.
 */
@JsonAdapter(Simplification.Adapter.class)
public enum Simplification {
    OFF, CLASSIC, OCTAHEDRAL;

    /** Every mode, for the kinds that can be pictured from all round. */
    public static final Simplification[] ALL = values();
    /** The modes of a kind that has classic pictures only (the birds). */
    public static final Simplification[] FLAT = {OFF, CLASSIC};

    /** Whether the kind is drawn as pictures at all. */
    public boolean on() {
        return this != OFF;
    }

    public boolean octahedral() {
        return this == OCTAHEDRAL;
    }

    /** Its name in the settings file and the lang keys. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The mode of that name, or null for none. */
    public static @Nullable Simplification of(String id) {
        for (Simplification mode : values()) if (mode.id().equalsIgnoreCase(id)) return mode;
        return null;
    }

    /**
     * Written by name; read by name, or from the Yes/No switch of settings version 16 and older
     * (on: {@link #CLASSIC}, which the migration then turns into the old Octahedral Mode's choice).
     * Anything else reads as null, which the migration sets back to the default.
     */
    static final class Adapter extends TypeAdapter<Simplification> {
        @Override
        public void write(JsonWriter out, @Nullable Simplification value) throws IOException {
            if (value == null) out.nullValue();
            else out.value(value.id());
        }

        @Override
        public @Nullable Simplification read(JsonReader in) throws IOException {
            JsonToken token = in.peek();
            if (token == JsonToken.BOOLEAN) return in.nextBoolean() ? CLASSIC : OFF;
            if (token == JsonToken.STRING) return of(in.nextString());
            in.skipValue();
            return null;
        }
    }
}
