package fr.clixmods.livinghorizon.debug;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.ModVersion;
import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.render.DepthFar;
import fr.clixmods.livinghorizon.render.impostor.PolygonStats;
import org.lwjgl.opengl.GL11C;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A performance log for a player's game, to be read later: with {@code -Dlh.perfLog=true}, every
 * five seconds of play, the frame rate and frame times, what each section of the mod cost per frame
 * ({@link Profile}, CPU and GPU), what was drawn, the garbage collector, and the debug panel's lines,
 * each line starting with {@code [LH-PERF]}. Once, at the start, the settings and the graphics card.
 * Without the switch nothing is measured or written.
 */
public final class PerfLog {
    public static final boolean ON = Boolean.getBoolean("lh.perfLog");
    private static final long EVERY = 5_000_000_000L;
    private static final String TAG = "[LH-PERF] ";

    private static long windowStart, lastFrame, worstFrame, gcTime, gcCount;
    private static int frames, window;
    private static boolean headerWritten;
    /** Frame times of the window in tenths of a millisecond, for the slow frames: 0 to 100 ms. */
    private static final int[] HISTOGRAM = new int[1001];

    private PerfLog() {
    }

    /** Once a frame, after the mod's own drawing. */
    public static void frame() {
        if (!ON) return;
        long now = System.nanoTime();
        if (!headerWritten) {
            headerWritten = true;
            header();
        }
        if (lastFrame != 0) {
            long frame = now - lastFrame;
            worstFrame = Math.max(worstFrame, frame);
            HISTOGRAM[(int) Math.min(HISTOGRAM.length - 1, frame / 100_000L)]++;
            frames++;
        }
        lastFrame = now;
        if (windowStart == 0) {
            start(now);
            return;
        }
        if (now - windowStart < EVERY) return;
        try {
            write(now);
        } catch (RuntimeException e) {
            LivingHorizonClient.LOGGER.warn(TAG + "could not write the window", e);
        }
        start(now);
    }

    private static void start(long now) {
        windowStart = now;
        frames = 0;
        worstFrame = 0;
        java.util.Arrays.fill(HISTOGRAM, 0);
        for (Profile.Section section : Profile.Section.values()) {
            section.cpu().drain();
            section.gpuTime().drain();
        }
        long[] gc = gc();
        gcTime = gc[0];
        gcCount = gc[1];
        allocated = Allocation.thread();
        Allocation.taken();
    }

    /** What the game's thread had allocated as the window started, -1 where unknown. */
    private static long allocated = -1;

    private static void header() {
        List<String> out = new ArrayList<>();
        out.add("Living Horizon " + ModVersion.get() + ", performance log every " + EVERY / 1_000_000_000L + " s");
        Runtime runtime = Runtime.getRuntime();
        out.add("java " + System.getProperty("java.version") + ", " + runtime.availableProcessors() + " cores, max heap "
                + runtime.maxMemory() / (1 << 20) + " MB, os " + System.getProperty("os.name"));
        if (DepthFar.openGl()) {
            try {
                out.add("gl " + GL11C.glGetString(GL11C.GL_RENDERER) + " | " + GL11C.glGetString(GL11C.GL_VERSION));
            } catch (RuntimeException | LinkageError e) {
                out.add("gl unknown");
            }
        } else {
            out.add("gl none (Vulkan)");
        }
        // Every setting, as saved.
        StringBuilder settings = new StringBuilder("settings");
        FarConfig config = FarConfig.get();
        for (Field field : FarConfig.class.getFields()) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            try {
                settings.append(' ').append(field.getName()).append('=').append(field.get(config));
            } catch (IllegalAccessException ignored) {
            }
        }
        out.add(settings.toString());
        for (String line : out) LivingHorizonClient.LOGGER.info(TAG + line);
    }

    private static void write(long now) {
        window++;
        double seconds = (now - windowStart) / 1e9;
        List<String> out = new ArrayList<>();
        out.add(String.format(Locale.ROOT, "window %d: %.1f s, %d frames, %.1f fps, frame %.2f ms average, p50 %.1f, p95 %.1f, p99 %.1f, worst %.1f ms",
                window, seconds, frames, frames / seconds, frames == 0 ? 0 : seconds * 1000 / frames,
                percentile(0.50), percentile(0.95), percentile(0.99), worstFrame / 1e6));
        // The mod's sections, the costliest first: milliseconds per frame, calls per second, per call.
        List<String> cpu = new ArrayList<>();
        List<long[]> order = new ArrayList<>();
        Profile.Section[] sections = Profile.Section.values();
        long[][] cpuDrained = new long[sections.length][], gpuDrained = new long[sections.length][];
        double totalPerFrame = 0;
        for (int i = 0; i < sections.length; i++) {
            cpuDrained[i] = sections[i].cpu().drain();
            gpuDrained[i] = sections[i].gpuTime().drain();
            if (cpuDrained[i][1] > 0) order.add(new long[]{cpuDrained[i][0], i});
        }
        order.sort((a, b) -> Long.compare(b[0], a[0]));
        for (long[] entry : order) {
            int i = (int) entry[1];
            long nanos = cpuDrained[i][0], calls = cpuDrained[i][1];
            double perFrame = frames == 0 ? 0 : nanos / 1e6 / frames;
            totalPerFrame += perFrame;
            cpu.add(String.format(Locale.ROOT, "%s %.3f ms/frame (%.1f calls/s, %.3f ms each, worst %.2f ms)", sections[i].id(), perFrame,
                    calls / seconds, nanos / 1e6 / calls, sections[i].cpu().worst(now) / 1e6));
        }
        out.add(String.format(Locale.ROOT, "cpu %.3f ms/frame in all: ", totalPerFrame) + String.join(" | ", cpu));
        List<String> gpu = new ArrayList<>();
        for (int i = 0; i < sections.length; i++) {
            if (gpuDrained[i][1] == 0) continue;
            gpu.add(String.format(Locale.ROOT, "%s %.3f ms/frame", sections[i].id(), frames == 0 ? 0 : gpuDrained[i][0] / 1e6 / frames));
        }
        if (!gpu.isEmpty()) out.add("gpu " + String.join(" | ", gpu));
        out.add("drawn last frame: " + PolygonStats.models() + " models (" + PolygonStats.modelPolygons() + " polygons), "
                + PolygonStats.impostors() + " pictures");
        long[] gc = gc();
        Runtime runtime = Runtime.getRuntime();
        out.add(String.format(Locale.ROOT, "gc %d collections, %d ms; heap %d / %d MB", gc[1] - gcCount, gc[0] - gcTime,
                (runtime.totalMemory() - runtime.freeMemory()) / (1 << 20), runtime.maxMemory() / (1 << 20)));
        // A collection's pause is a frame's worst spike, wherever it falls: how much of what this
        // thread allocates is the mod's, in megabytes a second.
        long thread = Allocation.thread();
        long[] mod = Allocation.taken();
        if (thread >= 0 && allocated >= 0 && seconds > 0) {
            out.add(String.format(Locale.ROOT, "allocated by this thread: %.1f MB/s in all, of which the mod's ticks %.2f, "
                            + "its extraction %.2f (%.1f KB a frame)", (thread - allocated) / 1048576.0 / seconds,
                    mod[0] / 1048576.0 / seconds, mod[1] / 1048576.0 / seconds, frames == 0 ? 0 : mod[1] / 1024.0 / frames));
        }
        // The debug panel as it reads now: the counts of mobs, pictures, occlusion and the far terrain.
        try {
            for (String line : DebugHud.f3Lines()) out.add("panel " + line.replaceAll("§.", ""));
        } catch (RuntimeException e) {
            out.add("panel unavailable: " + e);
        }
        for (String line : out) LivingHorizonClient.LOGGER.info(TAG + line);
    }

    /** The frame time below which {@code part} of the window's frames fall, in milliseconds. */
    private static double percentile(double part) {
        int wanted = (int) Math.ceil(frames * part), seen = 0;
        for (int i = 0; i < HISTOGRAM.length; i++) {
            seen += HISTOGRAM[i];
            if (seen >= wanted && wanted > 0) return i / 10.0;
        }
        return 0;
    }

    /** The garbage collectors' time in milliseconds and their collections so far. */
    private static long[] gc() {
        long time = 0, count = 0;
        for (GarbageCollectorMXBean bean : ManagementFactory.getGarbageCollectorMXBeans()) {
            time += Math.max(0, bean.getCollectionTime());
            count += Math.max(0, bean.getCollectionCount());
        }
        return new long[]{time, count};
    }
}
