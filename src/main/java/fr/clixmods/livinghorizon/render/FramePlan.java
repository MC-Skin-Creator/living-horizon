package fr.clixmods.livinghorizon.render;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.track.Foresight;
import fr.clixmods.livinghorizon.track.MobMemory;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The first tests of every remembered mob's copy, on threads of their own ({@link FarConfig#optCopyThreads}):
 * whether it is shown at all, out of view or too small to see, as {@link GhostRenderer} tests it.
 * Most copies stop there, behind the camera or specks far off, and with thousands of them those tests
 * were most of the mod's time in a frame.
 *
 * <p>They start as soon as the frame's camera is set ({@link #frameStart}, {@link #entitiesStart}) and
 * run while the game sets up its terrain and extracts its own entities, which never touch a copy: the
 * copies are not in the level, and only the tick, the server's packets and the render thread's own
 * drawing of the copies change them, none of which runs meanwhile. The render thread takes the answers
 * where it draws the figures ({@link #join}), after doing itself what no thread had started. A part a
 * thread is still on a moment later is not read at all: the render thread tests its copies itself, as
 * before. A copy whose culling box is due to be asked of its renderer again, which only the render thread
 * may do, is left to it ({@link #ASK}), as is everything after these tests: the far terrain, the
 * occlusion, the picture.
 *
 * <p>A thread may still be on a part after the join, into the frame's drawing and the next tick: it
 * reads the copies, never writes them, and writes nothing but its own plan's arrays, which no later plan
 * takes over until it is done.
 *
 * <p>Every answer is the one the render thread would have found: the same view ({@link Sight}), the same
 * culling boxes, the same frame. A plan made for another view, frame or tick is dropped at the join, and
 * the render thread tests every copy as before. Any failure turns the threads off for the session.
 */
public final class FramePlan {
    /** Left to the render thread, which tests it as before. */
    static final byte ASK = 0;
    /** No copy built yet. */
    static final byte NONE = 1;
    /** Not shown: its kind is off, or it is past its distance and out of the spyglass's scope. */
    static final byte HIDDEN = 2;
    /** In view, and large enough: on to the far terrain, the occlusion and the picture. */
    static final byte SHOWN = 3;
    /** Outside the view. */
    static final byte OUTSIDE = 4;
    /** Smaller than about half a pixel. */
    static final byte TINY = 5;

    /** Copies a thread takes at a time. */
    static final int CHUNK = 128;
    /** Fewer copies than this are tested on the render thread alone: handing them over costs more. */
    private static final int MIN_COPIES = 2 * CHUNK;
    /** How long the render thread waits, at most, for the parts threads are still on, before testing those copies itself. */
    private static final long WAIT_NANOS = 50_000L;

    /**
     * The threads: one to three, leaving the render thread and one more core to the game; none with
     * fewer than four cores, where one would take its time from the game's own threads.
     */
    public static final int THREADS = threads(Runtime.getRuntime().availableProcessors());
    private static final @Nullable ExecutorService POOL = pool();
    private static volatile boolean broken;

    /** This frame's plan, not yet taken by the render thread: only the render thread reads or writes it. */
    private static @Nullable Plan current;
    /** Whether {@link #current} was started at the head of the frame's drawing, before the entities. */
    private static boolean startedEarly;
    /**
     * The arrays of a plan the render thread is done with, emptied, for the next plan: none are made
     * each frame. Never a plan itself, which holds the copies, and through them the level.
     */
    private static @Nullable Slots spare;
    /** The client ticks counted so far: a plan made before a tick is of copies that moved since. */
    private static int ticks;
    /** The frames counted so far, from the top of the game's loop: a plan is used in the frame it was made in. */
    private static int frames;
    /** The render thread's time starting the plan this frame, not given to the frame's cost yet. */
    private static long startNanos;

    /** Copies tested by the threads and by the render thread, and plans used, since the game started: for the debug panel. */
    private static long byThreads, byRenderThread, plans, dropped;

    private FramePlan() {
    }

    /** The threads for this many cores: none under four, then the cores less two, three at most. */
    static int threads(int cores) {
        return cores < 4 ? 0 : Math.min(3, cores - 2);
    }

    private static @Nullable ExecutorService pool() {
        if (THREADS == 0) return null;
        try {
            AtomicInteger names = new AtomicInteger();
            return Executors.newFixedThreadPool(THREADS, task -> {
                Thread thread = new Thread(task, "Living Horizon copies " + names.incrementAndGet());
                thread.setDaemon(true);
                return thread;
            });
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** A client tick went by: the copies may have moved, a plan made before is not of this frame. */
    public static void ticked() {
        ticks++;
    }

    /**
     * A frame starts, at the top of the game's loop, before its packets and its ticks: a plan made
     * before is of another frame.
     */
    public static void newFrame() {
        frames++;
    }

    /**
     * The frame's camera is set, its entities not yet extracted: the plan of this frame is started,
     * any older one left unused dropped. From the head of {@code LevelRenderer.renderLevel} up to
     * 1.21.11, of {@code LevelRenderer.update} on 26.1 and of {@code LevelExtractor.extract} from 26.2.
     */
    public static void frameStart() {
        long began = System.nanoTime();
        drop();
        startedEarly = start();
        startNanos = System.nanoTime() - began;
    }

    /**
     * The game starts on its own entities: the plan is started now unless it was earlier in this
     * frame, at {@link #frameStart}.
     */
    static void entitiesStart() {
        if (startedEarly && current != null && current.frame == frames) return;
        long began = System.nanoTime();
        drop();
        start();
        startNanos += System.nanoTime() - began;
    }

    /**
     * The render thread's time spent starting this frame's plan, given once to the frame's cost
     * ({@code Stats}), with the wait for it, which the join's caller times.
     */
    static long startNanos() {
        long spent = startNanos;
        startNanos = 0;
        return spent;
    }

    /**
     * The world or the dimension is left: the plan not taken is given up, and nothing of the copies
     * is held any more.
     */
    public static void forget() {
        drop();
        spare = null;
    }

    /** The plan not taken, if any, given up: its threads take no more of it. */
    private static void drop() {
        Plan unused = current;
        current = null;
        startedEarly = false;
        if (unused != null) unused.parts.cancel();
    }

    /** Hands this frame's copies to the threads: false when there is no plan for this frame. */
    private static boolean start() {
        FarConfig config = FarConfig.get();
        if (POOL == null || broken || !config.optCopyThreads || !config.enabled) return false;
        if (!config.distantMobs && !config.distantEntities) return false;
        // Without kept culling boxes every copy is left to the render thread, which asks its renderer.
        if (!config.optCullBoxCache) return false;
        net.minecraft.client.Minecraft minecraft = net.minecraft.client.Minecraft.getInstance();
        if (minecraft.level == null) return false;
        net.minecraft.client.Camera camera = minecraft.gameRenderer.getMainCamera();
        if (!camera.isInitialized()) return false;
        MobMemory memory = fr.clixmods.livinghorizon.track.FarPlayerTracker.get().mobs();
        List<MobMemory.Remembered> mobs = memory.shown(minecraft.level);
        if (mobs.size() < MIN_COPIES) return false;
        Plan plan = new Plan(GhostRenderer.sight(camera, minecraft, config), CullBox.frameNumber() + 1, ticks, frames,
                config, mobs, memory.foresight(), slots(mobs.size()));
        try {
            int threads = Math.min(THREADS, plan.parts.parts);
            for (int i = 0; i < threads; i++) {
                plan.pending.incrementAndGet();
                POOL.execute(plan::work);
            }
        } catch (RuntimeException e) {
            // Refused (the pool shut down with the game): the render thread does it all at the join.
            off("the threads refused it", e);
        }
        current = plan;
        return true;
    }

    /** Arrays for {@code count} copies: those of the last plan if they are large enough. */
    private static Slots slots(int count) {
        Slots kept = spare;
        spare = null;
        return kept != null && kept.verdicts.length >= count ? kept : new Slots(count + count / 2);
    }

    /**
     * The render thread is done with this frame's answers: the plan's arrays are emptied and kept for
     * the next one, unless a thread is still on a part, when they go with the plan.
     */
    static void release(@Nullable Plan plan) {
        if (plan == null || plan.pending.get() != 0) return;
        java.util.Arrays.fill(plan.judged, 0, plan.count, null);
        spare = plan.slots;
    }

    /**
     * This frame's answers, once the render thread has done what no thread had started and waited a
     * moment for the rest; null when there is no plan for this view, frame and tick, and the render
     * thread tests every copy itself.
     *
     * @param sight     the view the render thread works out for this frame
     * @param cullFrame the frame number of the culling boxes ({@link CullBox#frameNumber}), once moved on for this frame
     */
    static @Nullable Plan join(Sight sight, long cullFrame) {
        Plan plan = current;
        current = null;
        startedEarly = false;
        if (plan == null) return null;
        try {
            plan.finish();
        } catch (RuntimeException | LinkageError e) {
            off("a test failed on the render thread", e);
            return null;
        }
        Throwable failure = plan.failure;
        if (failure != null) {
            off("a test failed", failure);
            return null;
        }
        if (!plan.sight.equals(sight) || plan.cullFrame != cullFrame || plan.ticks != ticks || plan.frame != frames) {
            dropped++;
            release(plan);
            return null;
        }
        plans++;
        return plan;
    }

    private static void off(String why, Throwable error) {
        if (broken) return;
        broken = true;
        LivingHorizonClient.LOGGER.warn("Distant figures are tested on the game's thread: {}", why, error);
    }

    /** Whether the threads are in use: switched on, started and never failed. */
    public static boolean running() {
        return POOL != null && !broken && FarConfig.get().optCopyThreads;
    }

    /** For the debug panel: the share of the copies the threads tested, in percent. */
    public static int share() {
        long all = byThreads + byRenderThread;
        return all == 0 ? 0 : (int) Math.round(100.0 * byThreads / all);
    }

    /** For the game tests' log: the threads, their share, the plans used and those dropped. */
    public static String status() {
        return THREADS + " threads, " + share() + "% by them, " + plans + " frames, " + dropped + " dropped";
    }

    /** What the threads tested, for the game tests: copies by them and by the render thread, plans used and dropped. */
    public static long[] counts() {
        return new long[]{byThreads, byRenderThread, plans, dropped};
    }

    /**
     * For the game tests: the render thread tests again every copy the threads answered, and counts
     * the answers that differ ({@link #differed}).
     */
    public static volatile boolean checking;
    private static long compared, differed;

    static void compare(byte threads, byte renderThread) {
        compared++;
        if (threads != renderThread) {
            differed++;
            if (differed <= 5) {
                LivingHorizonClient.LOGGER.warn("A copy thread answered {} where the render thread finds {}", threads, renderThread);
            }
        }
    }

    /**
     * For the game tests: whether a plan's lists say what its answers say, as the render thread reads
     * them without {@link #checking}: every copy in view or left to it listed, in order, and the others
     * counted as left out. Counted as one answer more, differing if not.
     */
    static void compareLists(Plan plan) {
        compared++;
        int out = 0;
        boolean agree = true;
        for (int part = 0; part < plan.parts.parts && agree; part++) {
            if (!plan.parts.settled(part)) continue;
            int first = part * CHUNK, end = Math.min(plan.count, first + CHUNK), listed = 0;
            for (int i = first; i < end; i++) {
                byte verdict = plan.verdicts[i];
                if (verdict == SHOWN || verdict == ASK) {
                    agree &= listed < plan.wanted[part] && plan.todo[first + listed] == i;
                    listed++;
                } else if (verdict == OUTSIDE || verdict == TINY) {
                    out++;
                }
            }
            agree &= listed == plan.wanted[part];
        }
        if (!agree || out != plan.unseen()) {
            differed++;
            LivingHorizonClient.LOGGER.warn("A copy threads' plan lists other copies than its answers say");
        }
    }

    /** Copies tested again with {@link #checking}, and how many answers differed. */
    public static long[] compared() {
        return new long[]{compared, differed};
    }

    /** The arrays a plan writes its answers into, taken over from one plan to the next. */
    static final class Slots {
        final byte[] verdicts;
        final @Nullable Entity[] judged;
        final int[] todo;

        Slots(int size) {
            verdicts = new byte[size];
            judged = new Entity[size];
            todo = new int[size];
        }
    }

    /**
     * One frame's tests. Its inputs are set before any thread sees it (handed over through the pool),
     * each part of the copies is taken by one thread ({@link Parts}), and the render thread reads the
     * answers once every part is done ({@link #finish}).
     */
    static final class Plan {
        final Sight sight;
        final long cullFrame;
        final int ticks, frame;
        final boolean cache, distantMobs, distantEntities;
        final int mobMaxDistance, entityMaxDistance;
        final List<MobMemory.Remembered> mobs;
        final Foresight foresight;
        final int count;
        final Parts parts;
        final Slots slots;
        final byte[] verdicts;
        final @Nullable Entity[] judged;
        /**
         * The copies the render thread still has to look at ({@link #SHOWN}, {@link #ASK}), part by
         * part: those of part {@code p} from {@code p * CHUNK}, {@link #wanted}{@code [p]} of them, in
         * the order of the list.
         */
        final int[] todo;
        /** How many copies of each part are in {@link #todo}, and how many it found outside the view or too small. */
        final int[] wanted, unseen;
        /** Tasks handed to the pool that have not ended: the arrays are not taken over until none is left. */
        final AtomicInteger pending = new AtomicInteger();
        volatile @Nullable Throwable failure;

        Plan(Sight sight, long cullFrame, int ticks, int frame, FarConfig config, List<MobMemory.Remembered> mobs,
             Foresight foresight, Slots slots) {
            this.sight = sight;
            this.cullFrame = cullFrame;
            this.ticks = ticks;
            this.frame = frame;
            this.cache = config.optCullBoxCache;
            this.distantMobs = config.distantMobs;
            this.distantEntities = config.distantEntities;
            this.mobMaxDistance = config.mobMaxDistance;
            this.entityMaxDistance = config.entityMaxDistance;
            this.mobs = mobs;
            this.foresight = foresight;
            this.count = mobs.size();
            this.parts = new Parts(count, CHUNK);
            this.slots = slots;
            this.verdicts = slots.verdicts;
            this.judged = slots.judged;
            this.todo = slots.todo;
            this.wanted = new int[parts.parts];
            this.unseen = new int[parts.parts];
        }

        /** On a thread of the pool: every part no one has taken. */
        void work() {
            try {
                parts.take(this::test);
            } catch (Throwable e) {
                failure = e;
            } finally {
                pending.decrementAndGet();
            }
        }

        /**
         * On the render thread: the parts no thread took, then a moment for those threads are on. A
         * part still not done is never read ({@link #settled}): its copies are tested by the render
         * thread itself, while the thread on it writes on into arrays no later plan takes over until
         * it is done.
         */
        void finish() {
            FramePlan.byRenderThread += parts.finish(this::test, WAIT_NANOS);
            FramePlan.byThreads += parts.taken();
        }

        /** The copies from {@code first} to {@code end}, excluded: one part. */
        private void test(int first, int end) {
            int left = 0, out = 0;
            for (int i = first; i < end; i++) {
                MobMemory.Remembered mob = mobs.get(i);
                Entity puppet = mob.puppet();
                byte verdict = puppet == null ? NONE : verdict(mob, puppet);
                judged[i] = puppet;
                verdicts[i] = verdict;
                if (verdict == SHOWN || verdict == ASK) todo[first + left++] = i;
                else if (verdict == OUTSIDE || verdict == TINY) out++;
            }
            wanted[first / CHUNK] = left;
            unseen[first / CHUNK] = out;
        }

        /**
         * Whether the render thread may go through {@link #todo} alone for {@code shown}: the very
         * list this plan tested. Otherwise, it reads each copy's answer ({@link #verdict(int, MobMemory.Remembered, Entity)}).
         */
        boolean covers(List<MobMemory.Remembered> shown) {
            return shown == mobs;
        }

        /** The copies found outside the view or too small in the parts done, which the render thread counts as left out. */
        int unseen() {
            int all = 0;
            for (int part = 0; part < parts.parts; part++) {
                if (parts.settled(part)) all += unseen[part];
            }
            return all;
        }

        /**
         * What {@code GhostRenderer.mobs} would find of a copy, up to its view and size tests. Reads the
         * copy, never writes it: whether it is a mob is left to the render thread until it knows.
         */
        private byte verdict(MobMemory.Remembered mob, Entity puppet) {
            byte kind = mob.creatureKnown();
            if (kind == 0) return ASK;
            boolean creature = kind == 1;
            if (!(creature ? distantMobs : distantEntities)) return HIDDEN;
            double x = puppet.getX(), y = puppet.getY(), z = puppet.getZ();
            int limit = creature ? mobMaxDistance : entityMaxDistance;
            if (limit > 0) {
                // Entity.distanceToSqr's arithmetic, without calling what another mod may override.
                double dx = x - sight.eyeX(), dy = y - sight.eyeY(), dz = z - sight.eyeZ();
                if (dx * dx + dy * dy + dz * dz > (double) limit * limit
                        && !foresight.inScope(x, y + puppet.getBbHeight() / 2, z)) {
                    return HIDDEN;
                }
            }
            CullBox.Kept kept = mob.cull;
            // Never asked, or due to be asked again: only the render thread may ask its renderer.
            if (!kept.known() || !CullBox.fresh(puppet, kept, cullFrame, cache)) return ASK;
            if (kept.none) return SHOWN;
            return switch (sight.why(x + kept.minX, y + kept.minY, z + kept.minZ, x + kept.maxX, y + kept.maxY, z + kept.maxZ, true)) {
                case Sight.OUTSIDE -> OUTSIDE;
                case Sight.TINY -> TINY;
                default -> SHOWN;
            };
        }

        /**
         * The answer for copy {@code i} of the list being drawn, if this plan tested that copy and the
         * copy it has now; {@link #ASK} otherwise.
         */
        byte verdict(int i, MobMemory.Remembered mob, @Nullable Entity puppet) {
            if (i >= count || !parts.settled(parts.partOf(i)) || mobs.get(i) != mob || judged[i] != puppet) return ASK;
            return verdicts[i];
        }
    }
}
