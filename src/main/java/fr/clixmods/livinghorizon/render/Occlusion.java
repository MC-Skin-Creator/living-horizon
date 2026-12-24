package fr.clixmods.livinghorizon.render;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.compat.terrain.depth.FarDepth;
import fr.clixmods.livinghorizon.compat.terrain.mod.FarViewLink;
import fr.clixmods.livinghorizon.compat.terrain.depth.OcclusionQueries;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Whether a distant mob stands behind terrain, for {@link FarConfig#hideOccludedMobs}.
 *
 * <p>The GPU answers ({@link OcclusionQueries}): a mob is hidden when not one pixel of its
 * box passes the depth test against the terrain drawn in front of it.
 *
 * <p>With {@link FarConfig#optOcclusionQueries} off, once the queries failed, or with Vulkan, the far terrain's world
 * answers instead. A frame only reads the last answer. Twice a second, the mobs the frames
 * asked about are tested in one go on the reader threads: a line from the eye to the middle
 * of the mob and one to its top. Hidden means both meet a block before the mob.
 */
public final class Occlusion {
    /** Ticks between two tests. */
    private static final int EVERY = 10;

    private static final Map<Object, Boolean> HIDDEN = new ConcurrentHashMap<>();
    /**
     * Asked about: where, how tall, and the round of tests it was last asked in. An entry is
     * written over while its mob is asked about, and dropped at the first test it misses.
     */
    private static final Map<Object, double[]> ASKED = new HashMap<>();
    /** The round of tests the frames ask for now. */
    private static int round;
    private static volatile boolean busy;
    private static int clock;

    private Occlusion() {
    }

    /**
     * With Vulkan, once Distant Horizons' depth is merged: the depth test hides each mob pixel by
     * pixel, and the far terrain's world - coarse, twice a second - would only get it wrong.
     */
    private static boolean byPixels() {
        return !DepthFar.openGl() && FarDepth.mergedLastFrame() && !byDepth();
    }

    /** Whether the depth answers rather than the far terrain's world. */
    private static boolean byDepth() {
        // Through the game's device where the far terrain goes that way (Vulkan, or Distant
        // Horizons on 26.3), else OpenGL's queries; without either, the far terrain's world.
        if (!FarConfig.get().optOcclusionQueries || !OcclusionQueries.usable()) return false;
        // Far View's Seamless option squeezes its terrain into the back of the depth, with a
        // projection of its own: a mob's depth cannot be compared with it.
        if (FarViewLink.squeezesDepth()) return false;
        return FarDepth.gpuPath() ? OcclusionQueries.gpuReady() : DepthFar.openGl();
    }

    /**
     * The last answer for this mob, its culling box {@code box} (its feet in the middle of the
     * box's bottom) seen from the eye, drawn {@code scale} times its size. Until there is one, hidden
     * if it was, or if it {@code waits}: not one the player was looking at already.
     */
    static boolean hidden(Object key, AABB box, double eyeX, double eyeY, double eyeZ, double scale, boolean waits) {
        // Asked about, so the far terrain's depth must be in the picture this frame.
        FarDepth.needed();
        if (byPixels()) return false;
        double x = (box.minX + box.maxX) * 0.5, z = (box.minZ + box.maxZ) * 0.5;
        double width = Math.max(box.getXsize(), box.getZsize()), tall = box.getYsize();
        // The GPU's answer is the better one: what the player sees, no world to read.
        // Never mixed with the world's answer, which disagrees often enough to make mobs blink.
        if (byDepth()) {
            double half = Math.max(width * 0.5, tall * 0.35) * scale;
            double height = tall * scale;
            double dx = x - eyeX, dy = box.minY - eyeY, dz = z - eyeZ;
            // The box is tested against the far terrain's depth: it must be merged there. Half a
            // block more than its sides and the queries' own margin.
            FarDepth.around(dx, dy + height * 0.5, dz, Math.max(half, height * 0.5) + 0.5);
            return OcclusionQueries.hidden(key, dx, dy, dz, half, height, waits);
        }
        double[] at = ASKED.get(key);
        if (at == null) ASKED.put(key, at = new double[5]);
        at[0] = x;
        at[1] = box.minY;
        at[2] = z;
        at[3] = tall;
        at[4] = round;
        return HIDDEN.getOrDefault(key, false);
    }

    /**
     * Whether a mob can be tested from what was kept of it ({@link #hiddenAtAGlance}) this frame:
     * while the depth answers, the only way that keeps anything worth handing back.
     */
    static boolean atAGlance() {
        return !byPixels() && byDepth();
    }

    /**
     * {@link #hidden} for a mob that was hidden before, from what was kept of it then: its box as
     * numbers, and what {@link OcclusionQueries#sight} gave. The mob itself is not read. Only
     * while {@link #atAGlance}.
     *
     * @param x     the middle of its culling box from the eye, with {@code z}
     * @param y     the bottom of that box from the eye
     * @param width the wider of the box's two sides across, {@code tall} its height
     */
    static boolean hiddenAtAGlance(Object key, Object sight, double x, double y, double z, double width, double tall,
                                   double scale) {
        FarDepth.needed();
        double half = Math.max(width * 0.5, tall * 0.35) * scale;
        double height = tall * scale;
        FarDepth.around(x, y + height * 0.5, z, Math.max(half, height * 0.5) + 0.5);
        return OcclusionQueries.hidden(key, sight, x, y, z, half, height);
    }

    /** Mobs asked about under their feet, and those the GPU saw terrain under, since the game started: for the game tests. */
    public static long groundAsked, groundSeen;
    /** For the game tests only: look under the feet even where the terrain is known already (the game's own chunks). */
    public static boolean lookWhereKnown;

    /** A key for a box on the line of sight under a mob's feet, nearer ({@code far} false) or farther. */
    private record Underfoot(Object key, boolean far) {
    }

    /**
     * Whether {@link #groundSeen} looks at all. The boxes are drawn only for Skip Hidden Mobs:
     * without it, the far world is asked as before.
     */
    public static boolean looksUnderfoot() {
        return FarConfig.get().hideOccludedMobs && byDepth() && (FarDepth.gpuPath() || OcclusionQueries.oneDraw());
    }

    /**
     * Whether the GPU sees terrain right under a mob's feet, for {@link FarConfig#onlyOverTerrain}.
     * Two small boxes along the line of sight through the feet: one a little nearer and just above
     * them, one a little farther and just under them. The surface lies between them when the farther
     * is hidden and the nearer shows: terrain drawn right there (the game's, the far terrain's merged
     * in). Both hidden is something nearer in the way, both shown the sky or the void: neither says
     * terrain, and the far world is asked, as before. Seen almost edge on, a point a little under the
     * ground is hidden by ground far in front of it: the nearer box is kept above the ground for that. False too while not answered,
     * or where the GPU does not answer in one draw (two more queries a mob would cost frames).
     *
     * @param x the feet, relative to the camera, with {@code y} and {@code z}
     */
    public static boolean groundSeen(Object key, double x, double y, double z) {
        if (!looksUnderfoot()) return false;
        // Without a far-terrain mod nothing is drawn past the game's chunks, which answer already.
        if (!lookWhereKnown && !FarWorld.present() && !FarWorld.unreadable()) return false;
        FarDepth.needed();
        double distance = Math.sqrt(x * x + y * y + z * z);
        if (distance < 1) return false;
        // How far either side of the feet: a few blocks, more far off, where the far terrain is coarse.
        double step = Math.max(2.0, distance * 0.02), size = Math.max(0.25, distance * 0.002);
        double ux = x / distance, uy = y / distance, uz = z / distance;
        FarDepth.around(x, y, z, step + 2 * size + 1.0);
        groundAsked++;
        // Each a cube of 2 size, its bottom given: the nearer's a little over the feet, the farther's top a little under.
        double lift = 0.1;
        Boolean near = OcclusionQueries.probe(new Underfoot(key, false), x - ux * step, y - uy * step + lift,
                z - uz * step, size, 2 * size);
        Boolean far = OcclusionQueries.probe(new Underfoot(key, true), x + ux * step, y + uy * step - lift - 2 * size,
                z + uz * step, size, 2 * size);
        boolean seen = Boolean.TRUE.equals(near) && Boolean.FALSE.equals(far);
        if (seen) groundSeen++;
        return seen;
    }

    /** Every client tick, from where the camera is. */
    public static void tick(Vec3 eye) {
        if (!FarConfig.get().hideOccludedMobs || byDepth() || byPixels()) {
            ASKED.clear();
            HIDDEN.clear();
            return;
        }
        if (++clock % EVERY != 0 || busy || ASKED.isEmpty()) return;
        // Only the mobs asked about since the last test; the others are forgotten.
        ASKED.values().removeIf(at -> at[4] != round);
        if (ASKED.isEmpty()) return;
        round++;
        List<Object> keys = new ArrayList<>(ASKED.keySet());
        int n = keys.size();
        double[] xs = new double[n * 2], ys = new double[n * 2], zs = new double[n * 2];
        for (int i = 0; i < n; i++) {
            double[] at = ASKED.get(keys.get(i));
            xs[2 * i] = xs[2 * i + 1] = at[0];
            zs[2 * i] = zs[2 * i + 1] = at[2];
            ys[2 * i] = at[1] + at[3] * 0.5;
            ys[2 * i + 1] = at[1] + at[3] * 0.95;
        }
        busy = true;
        FarWorld.blocked(eye, xs, ys, zs, 1.0).whenComplete((blocked, error) -> {
            try {
                if (blocked != null) {
                    for (int i = 0; i < n; i++) HIDDEN.put(keys.get(i), blocked[2 * i] && blocked[2 * i + 1]);
                    HIDDEN.keySet().retainAll(new HashSet<>(keys));
                } else {
                    // No answer (no world, a failed read): better a mob too many than one hidden for good.
                    HIDDEN.clear();
                }
            } finally {
                busy = false;
            }
        });
    }

    /** How many of the mobs tested last are hidden, for the debug panel. */
    public static int hiddenCount() {
        if (byDepth()) return OcclusionQueries.culled();
        int hidden = 0;
        for (boolean value : HIDDEN.values()) if (value) hidden++;
        return hidden;
    }
}
