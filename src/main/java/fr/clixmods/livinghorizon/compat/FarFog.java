package fr.clixmods.livinghorizon.compat;

//? if >=1.21.6 {
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
//?}
import fr.clixmods.livinghorizon.FarConfig;
import org.jspecify.annotations.Nullable;

/**
 * The far-terrain mods' fog on the world's entities, without a shader pack: each mod's
 * {@link FarTerrainMod.Fog}, asked in the order of {@link FarTerrainMods}, those that take the
 * game's fog away (Distant Horizons, Lodistance, Ecstatic) before the one that caps it (Voxy).
 * Voxy fogs its terrain the way the
 * game fogs the world (the environmental fog: none at its start, full at its end, 1024 blocks in
 * a clear overworld), but stops it growing past a distance of its own: the render distance, at
 * least 320 blocks, times the square root of 3 (1.5 render distances before 0.2.6). The game's
 * fog on entities keeps growing: a mob past that distance was paler than the hill it stood on,
 * down to a flat patch of fog colour near the fog's end.
 *
 * <p>The game's shaders mix an entity's colour with the fog colour by the fog times that
 * colour's alpha, the fog going linearly from its start to its end. Ending it at Voxy's
 * distance and scaling the alpha by the fog Voxy reaches there gives Voxy's curve exactly: the
 * same fog up to that distance, all the way from the camera, and Voxy's from there on. The
 * game writes that fog next to its own ({@code FogRendererMixin}), and it is bound while the
 * world's entities are drawn, nowhere else: the sky, the clouds and the terrain keep the game's.
 * Only the enchantment glint and lightning, which read the fog without its alpha, fade a little
 * sooner.
 *
 * <p>Before 1.21.6 the game's fog is one value, set for whatever is drawn next ({@link GameFog}):
 * Distant Horizons' is set while the world's entities are drawn ({@link DhFog#fitSmooth}), and
 * the game's put back after. Voxy is not there before 1.21.6.
 */
public final class FarFog {
    /** Where our fog sits in the game's fog buffer, after its own: a multiple of any uniform offset alignment. */
    public static final int OFFSET = 256;
    /** A render distance fog starting past this is off: Voxy moves it to a billion blocks. */
    static final float NO_RENDER_DISTANCE_FOG = 1e8f;

    private FarFog() {
    }

    /**
     * The fog the entities get, from the game's this frame: Voxy's changes in it, or Distant
     * Horizons' fog where it took the game's away ({@link DhFog}). Null where it is the game's:
     * switched off ({@code optVoxyFog}, {@code optDhFog}), neither mod's fog, a shader pack, the
     * game's render distance fog on, or Voxy's limit past the fog's end.
     */
    public static DhFog.@Nullable Ramps capped(float environmentalStart, float environmentalEnd,
                                              float renderDistanceStart, float renderDistanceEnd) {
        DhFog.Ramps ramps = choose(environmentalStart, environmentalEnd, renderDistanceStart, renderDistanceEnd);
        written = ramps == null ? "" : String.format(java.util.Locale.ROOT, "; every way %.0f..%.0f, across %.0f..%.0f blocks, at most %.2f",
                ramps.environmentalStart(), ramps.environmentalEnd(), ramps.renderDistanceStart(),
                ramps.renderDistanceEnd(), ramps.alpha());
        return ramps;
    }

    /**
     * The fog the entities get before 1.21.6, from the game's start this frame: Distant
     * Horizons' where it took the game's away. Null where it is the game's.
     */
    static DhFog.@Nullable Smooth cappedSmooth(float start) {
        DhFog.Smooth fog = chooseSmooth(start);
        written = fog == null ? "" : String.format(java.util.Locale.ROOT, "; %s %.0f..%.0f blocks, at most %.2f",
                fog.spherical() ? "every way" : "across", fog.start(), fog.end(), fog.alpha());
        return fog;
    }

    private static DhFog.@Nullable Smooth chooseSmooth(float start) {
        FarConfig config = FarConfig.get();
        if (!config.anyFar()) return game("no distant figure or bird shown");
        if (IrisLink.shaderPackOn()) return game("a shader pack fogs them");
        // A mod that takes the game's fog away is asked first, then one that caps it.
        for (int pass = 0; pass < 2; pass++) {
            for (FarTerrainMod mod : FarTerrainMods.all()) {
                FarTerrainMod.Fog fog = mod.fog();
                if (fog == null || fog.replaces() != (pass == 0)) continue;
                DhFog.Smooth smooth = fog.smooth(start);
                if (smooth != FarTerrainMod.Fog.PASS_SMOOTH) return smooth;
            }
        }
        // A fog that ends close (water, lava, blindness), or no mod's.
        return game("its own fog is on");
    }

    private static DhFog.@Nullable Ramps choose(float environmentalStart, float environmentalEnd,
                                               float renderDistanceStart, float renderDistanceEnd) {
        FarConfig config = FarConfig.get();
        if (!Float.isNaN(limitForTests)) {
            if (!config.optVoxyFog) return game("Voxy Fog Fix off");
            float[] far = environmentalEnd - environmentalStart > 1 ? limited(environmentalStart, environmentalEnd, limitForTests) : null;
            source = "a limit for the tests";
            return far == null ? null : new DhFog.Ramps(environmentalStart, far[0], renderDistanceStart, renderDistanceEnd, far[1]);
        }
        if (!config.anyFar()) return game("no distant figure or bird shown");
        if (IrisLink.shaderPackOn()) return game("a shader pack fogs them");
        // A mod that takes the game's fog away is asked first (Distant Horizons both ramps,
        // Lodistance the render distance's), then one that caps it (Voxy).
        for (int pass = 0; pass < 2; pass++) {
            for (FarTerrainMod mod : FarTerrainMods.all()) {
                FarTerrainMod.Fog fog = mod.fog();
                if (fog == null || fog.replaces() != (pass == 0)) continue;
                DhFog.Ramps ramps = fog.ramps(environmentalStart, environmentalEnd, renderDistanceStart, renderDistanceEnd);
                if (ramps != FarTerrainMod.Fog.PASS) return ramps;
            }
        }
        return game("neither Voxy's nor Distant Horizons' fog");
    }

    /** A ramp that never starts: the shaders' fog is 0 short of its start. */
    static final float NO_FOG = 1e9f;

    static <T> @Nullable T game(String why) {
        source = "the game's: " + why;
        return null;
    }

    // --- What /livinghorizon lod says --------------------------------------------------------

    /** Whose fog the figures got last, and why. */
    private static volatile String source = "not written yet";

    /** Whose fog the figures get this frame: a mod's {@link FarTerrainMod.Fog} says. */
    static void source(String whose) {
        source = whose;
    }
    /** The ramps the figures got last, in words. */
    private static volatile String written = "";
    /** Frames ours was bound, and frames it was not though written, and why the last one. */
    private static volatile long bound, missed;
    private static volatile String missedWhy = "";

    /** The fog the distant figures get, for {@code /livinghorizon lod}. */
    public static String status() {
        StringBuilder text = new StringBuilder(source).append(written);
        text.append("; bound ").append(bound).append(" frames");
        if (missed > 0) text.append(", not ").append(missed).append(" (").append(missedWhy).append(')');
        return text.toString();
    }

    /**
     * A fog from {@code start} to {@code end} that stops growing at {@code limit} blocks: its
     * end, then the factor on its colour's alpha. Null where the limit changes nothing.
     */
    static float @Nullable [] limited(float start, float end, float limit) {
        if (!(limit < end)) return null; // NaN too: no limit
        float reached = Math.max(0, (limit - start) / (end - start));
        return new float[]{Math.max(limit, start + 1), reached};
    }

    /** A limit in place of Voxy's, NaN for none. */
    private static float limitForTests = Float.NaN;

    /**
     * Makes the fog stop growing at {@code blocks}, as Voxy's does, with or without Voxy; NaN
     * for Voxy's again. For the client game tests, where Voxy cannot run.
     */
    public static void limitForTests(float blocks) {
        limitForTests = blocks;
    }

    // --- While the entities are drawn ---------------------------------------------------------

    /** The world's entities are submitted: the next drawing of features is theirs, not the hand's. */
    private static boolean armed;
    /** What drew the solid part of the world's entities: its translucent step follows, from 26.1. */
    private static @Nullable Object owner;

    /** Just before the world's entities are drawn; see {@code FarDepth.arm()}. */
    public static void arm() {
        armed = true;
    }

    //? if >=1.21.6 {
    /** The game's fog this frame, and ours next to it, or null where the game's stays. */
    private static @Nullable GpuBufferSlice world, far;
    /** The fog put back after the entities, while ours is bound. */
    private static @Nullable GpuBufferSlice saved;

    /** Where the game wrote this frame's fog, and ours if it wrote it. */
    public static void written(GpuBufferSlice game, @Nullable GpuBufferSlice ours) {
        world = game;
        far = ours;
    }

    /**
     * Just before the world's entities are drawn, by {@code by}: ours is bound in place of the
     * game's, and returned. Null where the game's stays.
     */
    public static @Nullable GpuBufferSlice begin(@Nullable Object by) {
        if (!armed) return null;
        armed = false;
        owner = by;
        return swap();
    }

    /** Just before the translucent parts of the world's entities are drawn, from 26.1: see {@link #begin}. */
    public static @Nullable GpuBufferSlice beginTranslucent(Object by) {
        return by == owner ? swap() : null;
    }

    private static @Nullable GpuBufferSlice swap() {
        if (far == null || saved != null) return null;
        GpuBufferSlice current = RenderSystem.getShaderFog();
        // The fog turned off (F3 + F), or this frame's fog not written yet.
        if (current == null || !current.equals(world)) {
            missed++;
            missedWhy = current == null ? "no fog bound" : "another fog bound than the game's";
            return null;
        }
        bound++;
        saved = current;
        RenderSystem.setShaderFog(far);
        return far;
    }

    /** Whether ours is bound: what is left of the entities in the buffers is drawn before {@link #end}. */
    public static boolean active() {
        return saved != null;
    }

    /** Just after the world's entities (or their translucent parts) are drawn: the game's fog is bound again, and returned. */
    public static @Nullable GpuBufferSlice end() {
        if (saved == null) return null;
        GpuBufferSlice back = saved;
        saved = null;
        RenderSystem.setShaderFog(back);
        return back;
    }

    /** Just after the translucent parts of the world's entities are drawn. */
    public static @Nullable GpuBufferSlice endTranslucent() {
        owner = null;
        return end();
    }
    //?} else {
    /*// Before 1.21.6: the game's fog, put back after the entities while Distant Horizons' is set.
    private static float @Nullable [] saved;

    // Just before the world's entities are drawn: Distant Horizons' fog is set in place of the game's.
    public static void begin(@Nullable Object by) {
        if (!armed) return;
        armed = false;
        owner = by;
        if (saved != null) return;
        float[] game = GameFog.read();
        DhFog.Smooth fog = cappedSmooth(game[0]);
        if (fog == null) return;
        bound++;
        saved = game;
        GameFog.set(new float[]{fog.start(), fog.end(), fog.spherical() ? 0 : 1, game[3], game[4], game[5], game[6] * fog.alpha()});
    }

    public static boolean active() {
        return saved != null;
    }

    // Just after the world's entities are drawn: the game's fog is set again.
    public static void end() {
        float[] back = saved;
        if (back == null) return;
        saved = null;
        GameFog.set(back);
    }
    *///?}
}
