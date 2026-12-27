package fr.clixmods.livinghorizon.compat;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * One part of another mod that changed from version to version, and how this mod reads each: a
 * behaviour of its own per range of versions, the newest first.
 *
 * <pre>{@code
 * VersionTable<Layout> VERSIONS = VersionTable.<Layout>of("depth layout")
 *         .from("3.3.2", FromItsApi::new)
 *         .from("3.1", FromItsRenderer::new)
 *         .older(mod -> new Usual());
 * }</pre>
 *
 * <p>A mod's new version that changes something gets a line of its own here, and the lines under it are
 * left as they are: what works with the older versions never changes with a newer one.
 *
 * <p>The behaviour is chosen once, by what the installed version has: a line's {@link Reading} looks up
 * what it needs of the mod, and one that does not find it hands over to the line under it. The number
 * alone would not do: forks and test builds carry numbers of their own, a build for one Minecraft
 * version may lack what the others of its number have, and not every loader says it. The number is
 * used to tell a newer version that no longer has what the newest line reads ({@link Chosen#renamed}).
 *
 * @param <T> what reads that part, one implementation per line
 */
public final class VersionTable<T> {
    /** Links one line's behaviour; throws, or gives null, where the version installed is not one of its versions. */
    @FunctionalInterface
    public interface Reading<T> {
        @Nullable T link(InstalledMod mod) throws ReflectiveOperationException;
    }

    /**
     * The behaviour chosen.
     *
     * @param versions the versions of its line, as the log says them: "from 3.3.2", "from 3.1, before 3.3.2"
     * @param renamed  what the newest line lacked, in a version it should have read: the mod changed again,
     *                 and an older version's behaviour may be wrong for it. Null otherwise
     */
    public record Chosen<T>(T reading, String part, String versions, @Nullable Throwable renamed) {
    }

    private record Line<T>(@Nullable ModVersion from, Reading<T> reading) {
    }

    private final String part;
    private final List<Line<T>> lines = new ArrayList<>();

    private VersionTable(String part) {
        this.part = part;
    }

    /** @param part what of the mod it reads, for the log and {@code /livinghorizon lod}: "depth layout" */
    public static <T> VersionTable<T> of(String part) {
        return new VersionTable<>(part);
    }

    /** The behaviour from a version on, up to the line above it. */
    public VersionTable<T> from(String version, Reading<T> reading) {
        ModVersion from = ModVersion.of(version);
        ModVersion above = lines.isEmpty() ? null : lines.get(lines.size() - 1).from;
        if (!lines.isEmpty() && (above == null || from.compareTo(above) >= 0)) {
            throw new IllegalArgumentException(part + ": " + version + " is under an older version");
        }
        lines.add(new Line<>(from, reading));
        return this;
    }

    /** The behaviour of every version before the line above it. Without one, those are not supported. */
    public VersionTable<T> older(Reading<T> reading) {
        if (lines.isEmpty() || lines.get(lines.size() - 1).from == null) throw new IllegalArgumentException(part + ": older than nothing");
        lines.add(new Line<>(null, reading));
        return this;
    }

    /** The behaviour for the version installed: the first line whose reading links. Throws where none does. */
    public Chosen<T> choose(InstalledMod mod) throws ReflectiveOperationException {
        Throwable newest = null;
        for (int i = 0; i < lines.size(); i++) {
            Throwable missing;
            try {
                T reading = lines.get(i).reading.link(mod);
                if (reading != null) return new Chosen<>(reading, part, versions(i), i > 0 && past(mod) ? newest : null);
                missing = new NoSuchElement(part + " is not as in " + versions(i));
            } catch (ReflectiveOperationException | LinkageError e) {
                missing = e;
            }
            if (newest == null) newest = missing;
        }
        throw new ReflectiveOperationException(mod.name() + (mod.version() == null ? "" : " " + mod.version())
                + " has its " + part + " as no version this mod knows", newest);
    }

    /** Whether the installed version is one the newest line is for, by its number. */
    private boolean past(InstalledMod mod) {
        ModVersion from = lines.get(0).from;
        return from != null && mod.version() != null && mod.version().compareTo(from) >= 0;
    }

    private String versions(int line) {
        ModVersion from = lines.get(line).from;
        if (line == 0) return "from " + from;
        ModVersion before = lines.get(line - 1).from;
        return from == null ? "before " + before : "from " + from + ", before " + before;
    }

    /** A line's reading said, without throwing, that this version is not one of its own. */
    private static final class NoSuchElement extends ReflectiveOperationException {
        NoSuchElement(String message) {
            super(message);
        }
    }
}
