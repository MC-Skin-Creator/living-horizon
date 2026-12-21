package fr.clixmods.livinghorizon.compat.shader;

/**
 * The shader packs Living Horizon knows, in order: the first whose {@link ShaderPackProfile#matches}
 * says yes is the pack in use, {@link #DEFAULT} when none does. Knowing a new pack is a profile
 * and a line in {@link #KNOWN}.
 */
final class ShaderPackProfiles {
    private ShaderPackProfiles() {
    }

    /** Any pack the mod does not know: what it has always assumed of a pack. */
    static final ShaderPackProfile DEFAULT = new ShaderPackProfile() {
        @Override
        public String name() {
            return "default";
        }

        @Override
        public boolean matches(ShaderPackOptions options) {
            return true;
        }
    };

    /**
     * Photon, known by its TAAU options: TAAU shrinks the world into the bottom left corner in its
     * vertex shaders and stretches it afterwards, by {@code TAAU_RENDER_SCALE}. Voxy is told
     * through the pack's {@code voxy.json}; Distant Horizons is not, so the pack's own option is
     * read.
     */
    static final ShaderPackProfile PHOTON = new ShaderPackProfile() {
        @Override
        public String name() {
            return "Photon";
        }

        @Override
        public boolean matches(ShaderPackOptions options) {
            return options.hasBoolean("TAAU") && options.hasString("TAAU_RENDER_SCALE");
        }

        @Override
        public float renderScale(ShaderPackOptions options) {
            if (!options.bool("TAAU")) return 1f;
            String value = options.string("TAAU_RENDER_SCALE");
            if (value == null) return 1f;
            float read = Float.parseFloat(value);
            return read >= 0.25f && read <= 1f ? read : 1f;
        }
    };

    private static final ShaderPackProfile[] KNOWN = {PHOTON};

    /** The profile of a pack with these options: the first of {@link #KNOWN} that matches, or {@link #DEFAULT}. */
    static ShaderPackProfile choose(ShaderPackOptions options) {
        for (ShaderPackProfile profile : KNOWN) {
            if (profile.matches(options)) return profile;
        }
        return DEFAULT;
    }
}
