package fr.clixmods.livinghorizon.debug;

import fr.clixmods.livinghorizon.Profile;
import net.minecraft.client.resources.language.I18n;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** What each section costs, as lines of text: for the debug panel, the F3 screen and {@code /livinghorizon}. */
public final class ProfileLines {
    /** Sections that run several times in a frame: how many times is worth knowing. */
    private static final Set<Profile.Section> COUNTED = EnumSet.of(Profile.Section.BAKE,
            Profile.Section.BAKE_READ_BACK, Profile.Section.BAKE_STORE);
    private static final long IDLE_SECONDS = 5;
    private static final double SLOW_NANOS = 2_000_000, VERY_SLOW_NANOS = 8_000_000;

    /** A line and how bad its worst time is: 0 fine, 1 slow, 2 very slow. */
    public record Line(String content, int severity) {
    }

    private ProfileLines() {
    }

    /**
     * One section's numbers: its last, average and worst time of five seconds, the GPU's last and
     * worst where measured, how many calls a frame where that is worth knowing (else -1), how
     * long it has been idle when that is five seconds or more (else -1), what it wrote (-1 for
     * nothing to say), and how bad its worst time is: 0 fine, 1 slow, 2 very slow.
     */
    public record Cost(Profile.Section section, long last, double average, long worst, boolean gpuShown, long gpuLast,
                       long gpuWorst, long perFrame, long idleSeconds, long bytes, int severity) {
    }

    /** The numbers of every section that ran once, in the order of the sections. Reading them asks for the GPU's time. */
    public static List<Cost> costs() {
        ProfileHook.watch();
        long now = System.nanoTime();
        List<Cost> costs = new ArrayList<>();
        for (Profile.Section section : Profile.Section.values()) {
            Profile.Stat cpu = section.cpu();
            if (!cpu.seen()) continue;
            long worst = cpu.worst(now);
            Profile.Stat gpu = section.gpuTime();
            boolean gpuShown = section.gpu() && gpu.seen() && gpu.idleSeconds(now) < IDLE_SECONDS;
            long idle = cpu.idleSeconds(now);
            costs.add(new Cost(section, cpu.last(), cpu.average(), worst, gpuShown, gpuShown ? gpu.last() : 0,
                    gpuShown ? gpu.worst(now) : 0, COUNTED.contains(section) ? cpu.perFrame() : -1,
                    idle >= IDLE_SECONDS ? idle : -1, cpu.bytes(), severity(worst)));
        }
        return costs;
    }

    /** 0 fine, 1 slow, 2 very slow. */
    public static int severity(long worstNanos) {
        return worstNanos >= VERY_SLOW_NANOS ? 2 : worstNanos >= SLOW_NANOS ? 1 : 0;
    }

    /** The lines of every section that ran once, in the order of the sections. Reading them asks for the GPU's time. */
    public static List<Line> lines() {
        return lines(I18n::get, costs(), Allocation.kilobytesPerTick());
    }

    /** These costs in words, then the memory allocated per tick, in kilobytes (less than 0: not known). */
    static List<Line> lines(DebugPages.Lang lang, List<Cost> costs, double allocated) {
        List<Line> lines = new ArrayList<>();
        for (Cost cost : costs) {
            StringBuilder text = new StringBuilder(lang.get("livinghorizon.debug.hud.section", lang.get(cost.section().langKey()),
                    Profile.millis(cost.last()), Profile.millis(cost.average()), Profile.millis(cost.worst())));
            if (cost.gpuShown()) {
                text.append(lang.get("livinghorizon.debug.hud.sectionGpu", Profile.millis(cost.gpuLast()),
                        Profile.millis(cost.gpuWorst())));
            }
            if (cost.perFrame() >= 0) {
                text.append(lang.get("livinghorizon.debug.hud.sectionCount", String.valueOf(cost.perFrame())));
            }
            // The worst of five seconds is empty when nothing ran in them: say so, rather than a last time beside a worst of zero.
            if (cost.idleSeconds() >= 0) {
                text.append(lang.get("livinghorizon.debug.hud.sectionIdle", String.valueOf(cost.idleSeconds())));
            }
            if (cost.bytes() >= 0) {
                text.append(lang.get("livinghorizon.debug.hud.sectionBytes",
                        String.format(Locale.ROOT, "%.1f", cost.bytes() / 1024.0)));
            }
            lines.add(new Line(text.toString(), cost.severity()));
        }
        if (allocated >= 0) {
            lines.add(new Line(lang.get("livinghorizon.debug.hud.alloc", String.format(Locale.ROOT, "%.1f", allocated)), 0));
        }
        return lines;
    }
}
