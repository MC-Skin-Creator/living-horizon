package fr.clixmods.livinghorizon.compat.terrain;

//? if >=1.21.6 {
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.systems.RenderSystem;
//?}
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.compat.shader.ShaderPacks;
import fr.clixmods.livinghorizon.compat.terrain.mod.DistantHorizonsFog;
import org.jspecify.annotations.Nullable;
import java.util.function.Supplier;

/**
 * The far-terrain mods' fog on the world's entities, without a shader pack: each mod's
 * {@link FarTerrainFog}, asked in the order of {@link FarTerrainMods}, those that take the
 * game's fog away and fog their terrain themselves before those that cap the game's. The first
 * that answers gives the entities its fog; none, and they keep the game's.
 *
 * <p>From 1.21.6 the game writes that fog next to its own ({@code FogRendererMixin}), and it is
 * bound while the world's entities are drawn, nowhere else: the sky, the clouds and the terrain
 * keep the game's. Before 1.21.6 the game's fog is one value, set for whatever is drawn next
 * ({@link GameFog}): the mod's is set while the world's entities are drawn, and the game's put
 * back after.
 */
public final class FarFog {
    /** Where our fog sits in the game's fog buffer, after its own: a multiple of any uniform offset alignment. */
    public static final int OFFSET = 256;
    /** A fog starting past this is off: a far-terrain mod moved it out, to a billion blocks or more. */
    public static final float NO_RENDER_DISTANCE_FOG = 1e8f;

    private FarFog() {
    }

    /**
     * The fog the entities get, from the game's this frame: a far-terrain mod's, which caps the
     * game's or takes its place. Null where it is the game's: no mod's fog, its fix switched off,
     * a shader pack, or the mod's fog changing nothing.
     */
    public static DistantHorizonsFog.@Nullable Ramps capped(float environmentalStart, float environmentalEnd,
                                              float renderDistanceStart, float renderDistanceEnd) {
        DistantHorizonsFog.Ramps ramps = choose(environmentalStart, environmentalEnd, renderDistanceStart, renderDistanceEnd);
        written = ramps;
        return ramps;
    }

    /**
     * The fog the entities get before 1.21.6, from the game's start this frame: a far-terrain
     * mod's where it took the game's away. Null where it is the game's.
     */
    static DistantHorizonsFog.@Nullable Smooth cappedSmooth(float start) {
        DistantHorizonsFog.Smooth fog = chooseSmooth(start);
        written = fog;
        return fog;
    }

    private static DistantHorizonsFog.@Nullable Smooth chooseSmooth(float start) {
        FarConfig config = FarConfig.get();
        if (!config.anyFar()) return game("no distant figure or bird shown");
        if (ShaderPacks.fogsEntities()) return game("a shader pack fogs them");
        DistantHorizonsFog.Smooth smooth = askSmooth(FarTerrainMods.all(), start, NOTE);
        // A fog that ends close (water, lava, blindness), or no mod's.
        return smooth != FarTerrainFog.PASS_SMOOTH ? smooth : game("its own fog is on");
    }

    private static DistantHorizonsFog.@Nullable Ramps choose(float environmentalStart, float environmentalEnd,
                                               float renderDistanceStart, float renderDistanceEnd) {
        FarConfig config = FarConfig.get();
        if (!Float.isNaN(limitForTests)) {
            if (!config.optVoxyFog) return game("Voxy Fog Fix off");
            float[] far = environmentalEnd - environmentalStart > 1 ? limited(environmentalStart, environmentalEnd, limitForTests) : null;
            source = "a limit for the tests";
            return far == null ? null : new DistantHorizonsFog.Ramps(environmentalStart, far[0], renderDistanceStart, renderDistanceEnd, far[1]);
        }
        if (!config.anyFar()) return game("no distant figure or bird shown");
        if (ShaderPacks.fogsEntities()) return game("a shader pack fogs them");
        DistantHorizonsFog.Ramps ramps = ask(FarTerrainMods.all(), environmentalStart, environmentalEnd, renderDistanceStart, renderDistanceEnd, NOTE);
        return ramps != FarTerrainFog.PASS ? ramps : game("no far-terrain mod's fog");
    }

    /**
     * Asks the mods' fogs in order, those that take the game's fog away first, then those that cap
     * it: the first answer that is not {@link FarTerrainFog#PASS} is the entities' fog. {@code PASS}
     * when none answers. No game in it: the tests give it mods of their own.
     */
    static DistantHorizonsFog.@Nullable Ramps ask(FarTerrainMod[] mods, float environmentalStart, float environmentalEnd,
                                    float renderDistanceStart, float renderDistanceEnd, FarTerrainFog.Note note) {
        for (int pass = 0; pass < 2; pass++) {
            for (FarTerrainMod mod : mods) {
                FarTerrainFog fog = mod.fog();
                if (fog == null || fog.replaces() != (pass == 0)) continue;
                DistantHorizonsFog.Ramps ramps = fog.ramps(environmentalStart, environmentalEnd, renderDistanceStart, renderDistanceEnd, note);
                if (ramps != FarTerrainFog.PASS) return ramps;
            }
        }
        return FarTerrainFog.PASS;
    }

    /** {@link #ask}, before 1.21.6: {@link FarTerrainFog#PASS_SMOOTH} when none answers. */
    static DistantHorizonsFog.@Nullable Smooth askSmooth(FarTerrainMod[] mods, float start, FarTerrainFog.Note note) {
        for (int pass = 0; pass < 2; pass++) {
            for (FarTerrainMod mod : mods) {
                FarTerrainFog fog = mod.fog();
                if (fog == null || fog.replaces() != (pass == 0)) continue;
                DistantHorizonsFog.Smooth smooth = fog.smooth(start, note);
                if (smooth != FarTerrainFog.PASS_SMOOTH) return smooth;
            }
        }
        return FarTerrainFog.PASS_SMOOTH;
    }

    /** A ramp that never starts: the shaders' fog is 0 short of its start. */
    public static final float NO_FOG = 1e9f;

    private static <T> @Nullable T game(String why) {
        source = "the game's: " + why;
        return null;
    }

    /** Where the mods' fogs say whose fog the entities get. */
    private static final FarTerrainFog.Note NOTE = new FarTerrainFog.Note() {
        @Override
        public void source(String whose) {
            source = whose;
        }

        @Override
        public void source(Supplier<String> whose) {
            source = whose;
        }

        @Override
        public <T> @Nullable T game(String why) {
            return FarFog.game(why);
        }
    };

    // --- What /livinghorizon lod says --------------------------------------------------------

    /**
     * Whose fog the figures got last, and why: a {@code String}, or a {@code Supplier<String>}
     * put in words only when asked (a mod's settings, formatted on every fog update, were a cost
     * of every frame with Distant Horizons).
     */
    private static volatile Object source = "not written yet";

    /** The ramps ({@link DistantHorizonsFog.Ramps} or {@link DistantHorizonsFog.Smooth}) the figures got last, put in words when asked; null for the game's. */
    private static volatile @Nullable Object written;
    /** Frames ours was bound, and frames it was not though written, and why the last one. */
    private static volatile long bound, missed;
    private static volatile String missedWhy = "";

    /** The fog the distant figures get, for {@code /livinghorizon lod}. */
    public static String status() {
        Object from = source;
        StringBuilder text = new StringBuilder(from instanceof Supplier<?> words ? String.valueOf(words.get()) : String.valueOf(from));
        Object ramps = written;
        if (ramps instanceof DistantHorizonsFog.Ramps r) {
            text.append(String.format(java.util.Locale.ROOT, "; every way %.0f..%.0f, across %.0f..%.0f blocks, at most %.2f",
                    r.environmentalStart(), r.environmentalEnd(), r.renderDistanceStart(), r.renderDistanceEnd(), r.alpha()));
        } else if (ramps instanceof DistantHorizonsFog.Smooth fog) {
            text.append(String.format(java.util.Locale.ROOT, "; %s %.0f..%.0f blocks, at most %.2f",
                    fog.spherical() ? "every way" : "across", fog.start(), fog.end(), fog.alpha()));
        }
        text.append("; bound ").append(bound).append(" frames");
        if (missed > 0) text.append(", not ").append(missed).append(" (").append(missedWhy).append(')');
        return text.toString();
    }

    /**
     * A fog from {@code start} to {@code end} that stops growing at {@code limit} blocks: its
     * end, then the factor on its colour's alpha. Null where the limit changes nothing.
     */
    public static float @Nullable [] limited(float start, float end, float limit) {
        if (!(limit < end)) return null; // NaN too: no limit
        float reached = Math.max(0, (limit - start) / (end - start));
        return new float[]{Math.max(limit, start + 1), reached};
    }

    /** A limit in place of the capping mod's, NaN for none. */
    private static float limitForTests = Float.NaN;

    /**
     * Makes the fog stop growing at {@code blocks}, as a mod's that caps it does, with or without
     * that mod; NaN for the mods' again. For the client game tests, where no far-terrain mod runs.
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
    /*// Before 1.21.6: the game's fog, put back after the entities while a mod's is set.
    private static float @Nullable [] saved;

    // Just before the world's entities are drawn: a mod's fog is set in place of the game's.
    public static void begin(@Nullable Object by) {
        if (!armed) return;
        armed = false;
        owner = by;
        if (saved != null) return;
        float[] game = GameFog.read();
        DistantHorizonsFog.Smooth fog = cappedSmooth(game[0]);
        if (fog == null) return;
        bound++;
        saved = game;
        float[] colour = GameFog.colour(game);
        GameFog.set(new float[]{fog.start(), fog.end(), fog.spherical() ? 0 : 1, colour[0], colour[1], colour[2], colour[3] * fog.alpha()});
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
