package fr.clixmods.livinghorizon.track;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * What a player's full update costs the server's thread, the mobs around them found by a look at
 * every mob remembered (as before the grid) and by {@link RememberedMobs}' grid, each with its
 * message encoded. Run on demand only, timings being no test for CI:
 * {@code LH_BENCH=1 ./gradlew :1.21.11:test --tests '*MobGridBenchmarkTest'}; with
 * {@code LH_POSITIONS_FILE=<a server's livinghorizon-positions.dat>}, that server's mobs and
 * players too, as they are and grown as if it had no limit. The report goes to the console and
 * {@code build/reports/mob-grid-bench.md}; never commit a server's file, it names its players.
 */
class MobGridBenchmarkTest {
    private static final double RANGE = 2048;
    private static final String OVERWORLD = "minecraft:overworld";
    /** Seconds played by {@link #play}, after a warm-up. */
    private static final int SECONDS = 60;
    private static final int WARM_UP = 20;
    /** How far round a player the server simulates mobs, in blocks: a simulation distance of 10 chunks. */
    private static final double LOADED_REACH = 160;
    /** Mobs in the chunks loaded round 9 players, seen again at each refresh. */
    private static final int LOADED = 5_000;
    private static final String WORN = "{equipment:{head:{id:\"minecraft:iron_helmet\",count:1}}}";

    private record Viewer(String dimension, double x, double z) {
    }

    private record Result(String name, int mobs, int viewers, double before, double after, double findBefore,
            double findAfter, double refreshBefore, double refreshAfter, double cycleBefore, double cycleAfter,
            int sentBefore, int sentAfter) {
    }

    @Test
    void measures() throws IOException {
        assumeTrue(System.getenv("LH_BENCH") != null, "LH_BENCH not set");
        List<Result> results = new ArrayList<>();
        Random random = new Random(7);

        List<Viewer> apart = new ArrayList<>();
        for (int i = 0; i < 9; i++) apart.add(new Viewer(OVERWORLD, (i % 3) * 6000 - 6000, (i / 3) * 6000 - 6000));
        results.add(run("9 players far apart, 4,000 mobs (the old cap)", around(apart, 4_000, 800, random), apart));
        results.add(run("9 players far apart, 20,000 mobs (the default)", around(apart, 20_000, 800, random), apart));
        results.add(run("9 players far apart, 200,000 mobs (no limit)", around(apart, 200_000, 2500, random), apart));
        List<Viewer> crowd = List.of(new Viewer(OVERWORLD, 0, 0));
        results.add(run("1 player in a crowd of 60,000 mobs (message cut)", around(crowd, 60_000, 900, random), crowd));

        String file = System.getenv("LH_POSITIONS_FILE");
        if (file != null) {
            PositionsMessage.Saved saved = PositionsMessage.readSaved(Files.readAllBytes(Path.of(file)));
            assertNotNull(saved, "the file does not read");
            List<Viewer> players = new ArrayList<>();
            for (PositionsMessage.Player player : saved.players()) players.add(new Viewer(player.dimension(), player.x(), player.z()));
            results.add(run("real server: its " + saved.mobs().size() + " mobs, its " + players.size() + " players",
                    saved.mobs(), players));
            for (int times : new int[] {5, 25}) {
                results.add(run("real server grown x" + times + " (no limit)", grown(saved.mobs(), times, random), players));
            }
            played.add(play("real server: its " + saved.mobs().size() + " mobs, its " + players.size() + " players",
                    saved.mobs(), players, random));
            played.add(play("real server grown x5 (no limit)", grown(saved.mobs(), 5, random), players, random));
        }
        played.add(play("9 players far apart, 20,000 mobs (the default)", around(apart, 20_000, 800, random), apart, random));
        report(results);
    }

    private final List<Played> played = new ArrayList<>();

    /** Thirty seconds of a server, sent whole every five seconds or square by square every second. */
    private record Played(String name, int mobs, int viewers, double bytesWhole, double bytesSquares,
            double msWhole, double msSquares, int loaded) {
    }

    /**
     * Plays {@link #SECONDS} seconds of a server: every second the mobs within {@link #LOADED_REACH}
     * of a player (those the server simulates) move, a third of them by a couple of blocks, and the
     * players walk on. Each player is sent either everything every five seconds, as before, or what
     * changed every second. Answers the bytes a player is sent per second, and the server's time
     * per second for the messages, on average.
     */
    private static Played play(String name, List<PositionsMessage.Mob> list, List<Viewer> start, Random random) {
        RememberedMobs whole = new RememberedMobs(), squares = new RememberedMobs();
        for (PositionsMessage.Mob mob : list) {
            whole.put(mob);
            squares.put(mob);
        }
        List<SquareSync> syncs = new ArrayList<>();
        for (int i = 0; i < start.size(); i++) syncs.add(new SquareSync());
        List<Viewer> viewers = new ArrayList<>(start);
        long bytesWhole = 0, bytesSquares = 0, nanosWhole = 0, nanosSquares = 0;
        int loaded = 0;
        for (int second = -WARM_UP; second < SECONDS; second++) {
            boolean counted = second >= 0;
            // Those the server simulates now, moved.
            List<PositionsMessage.Mob> moved = new ArrayList<>();
            for (PositionsMessage.Mob mob : whole.values()) {
                if (!nearAny(mob, viewers)) continue;
                if (counted && second == 0) loaded++;
                if (random.nextInt(3) != 0) continue;
                moved.add(new PositionsMessage.Mob(mob.id(), mob.x() + random.nextGaussian() * 2, mob.y(),
                        mob.z() + random.nextGaussian() * 2, mob.kind(), mob.dimension(), mob.baby(), mob.variant(),
                        mob.extra()));
            }
            for (PositionsMessage.Mob mob : moved) {
                whole.putLast(mob);
                squares.putLast(mob);
            }
            // Before: everything, to a fifth of the players each second.
            long started = System.nanoTime();
            for (int i = 0; i < viewers.size(); i++) {
                if ((i + second) % 5 != 0) continue;
                byte[] message = fullUpdateAfter(whole, viewers.get(i));
                if (counted) bytesWhole += message.length;
            }
            if (counted) nanosWhole += System.nanoTime() - started;
            // Now: what changed, to every player.
            started = System.nanoTime();
            for (int i = 0; i < viewers.size(); i++) {
                Viewer viewer = viewers.get(i);
                byte[] message = syncs.get(i).next(squares, viewer.dimension(), viewer.x(), viewer.z(), RANGE);
                if (counted && message != null) bytesSquares += message.length;
            }
            if (counted) nanosSquares += System.nanoTime() - started;
            // The players walk on, each their own way.
            for (int i = 0; i < viewers.size(); i++) {
                Viewer viewer = viewers.get(i);
                double angle = i * 2.4;
                viewers.set(i, new Viewer(viewer.dimension(), viewer.x() + Math.cos(angle) * 4, viewer.z() + Math.sin(angle) * 4));
            }
        }
        double perPlayerSecond = (double) SECONDS * viewers.size();
        return new Played(name, list.size(), viewers.size(), bytesWhole / perPlayerSecond, bytesSquares / perPlayerSecond,
                nanosWhole / 1e6 / SECONDS, nanosSquares / 1e6 / SECONDS, loaded);
    }

    private static boolean nearAny(PositionsMessage.Mob mob, List<Viewer> viewers) {
        for (Viewer viewer : viewers) {
            double dx = mob.x() - viewer.x(), dz = mob.z() - viewer.z();
            if (viewer.dimension().equals(mob.dimension()) && dx * dx + dz * dz <= LOADED_REACH * LOADED_REACH) return true;
        }
        return false;
    }

    /** {@code count} mobs spread round the viewers. */
    private static List<PositionsMessage.Mob> around(List<Viewer> viewers, int count, double spread, Random random) {
        List<PositionsMessage.Mob> mobs = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            Viewer near = viewers.get(i % viewers.size());
            mobs.add(new PositionsMessage.Mob(new UUID(9, i), near.x() + random.nextGaussian() * spread, 64,
                    near.z() + random.nextGaussian() * spread, 1 + i % 5, near.dimension(), i % 3 == 0, i % 7,
                    i % 4 == 0 ? WORN : null));
        }
        return mobs;
    }

    /** A server's mobs, each with {@code times - 1} more round it: the same land, explored for longer. */
    private static List<PositionsMessage.Mob> grown(List<PositionsMessage.Mob> mobs, int times, Random random) {
        List<PositionsMessage.Mob> grown = new ArrayList<>(mobs.size() * times);
        int id = 0;
        for (PositionsMessage.Mob mob : mobs) {
            grown.add(mob);
            for (int t = 1; t < times; t++) {
                grown.add(new PositionsMessage.Mob(new UUID(8, id++), mob.x() + random.nextGaussian() * 64, mob.y(),
                        mob.z() + random.nextGaussian() * 64, mob.kind(), mob.dimension(), mob.baby(), mob.variant(),
                        mob.extra()));
            }
        }
        return grown;
    }

    private static Result run(String name, List<PositionsMessage.Mob> list, List<Viewer> viewers) {
        LinkedHashMap<UUID, PositionsMessage.Mob> before = new LinkedHashMap<>();
        RememberedMobs after = new RememberedMobs();
        for (PositionsMessage.Mob mob : list) {
            before.put(mob.id(), mob);
            after.put(mob);
        }
        // Both send the same mobs whenever everything fits.
        int sentBefore = 0, sentAfter = 0;
        for (Viewer viewer : viewers) {
            PositionsMessage.Mobs old = PositionsMessage.read(fullUpdateBefore(before, viewer)).mobs();
            PositionsMessage.Mobs now = PositionsMessage.read(fullUpdateAfter(after, viewer)).mobs();
            sentBefore += old.mobs().size();
            sentAfter += now.mobs().size();
            if (old.radius() == RANGE && now.radius() == RANGE) assertEquals(ids(old), ids(now), name);
        }
        double[] full = timeBoth(() -> {
            for (Viewer viewer : viewers) sink(fullUpdateBefore(before, viewer).length);
        }, () -> {
            for (Viewer viewer : viewers) sink(fullUpdateAfter(after, viewer).length);
        });
        double[] find = timeBoth(() -> {
            for (Viewer viewer : viewers) sink(findBefore(before, viewer).mobs().size());
        }, () -> {
            for (Viewer viewer : viewers) {
                sink(after.around(viewer.dimension(), viewer.x(), viewer.z(), RANGE, List.of()).size());
            }
        });
        double fullBefore = full[0] / viewers.size(), fullAfter = full[1] / viewers.size();
        double findBefore = find[0] / viewers.size(), findAfter = find[1] / viewers.size();
        // A second's refresh: the mobs of the loaded chunks seen again, each moved last, a step to and fro.
        // Their number follows the chunks loaded round the players, not how many the server remembers.
        List<PositionsMessage.Mob> seen = list.subList(0, Math.min(list.size(), LOADED));
        int[] step = {0};
        double[] refresh = timeBoth(() -> {
            double by = (step[0]++ & 1) == 0 ? 0.5 : -0.5;
            for (PositionsMessage.Mob mob : seen) {
                before.remove(mob.id());
                before.put(mob.id(), moved(mob, by));
            }
        }, () -> {
            double by = (step[0]++ & 1) == 0 ? 0.5 : -0.5;
            for (PositionsMessage.Mob mob : seen) after.putLast(moved(mob, by));
        });
        double refreshBefore = refresh[0], refreshAfter = refresh[1];
        // The two together: the loaded mobs moved, then every player sent everything, so that the
        // records of the mobs that moved are encoded again.
        double[] cycle = timeBoth(() -> {
            double by = (step[0]++ & 1) == 0 ? 0.5 : -0.5;
            for (PositionsMessage.Mob mob : seen) {
                before.remove(mob.id());
                before.put(mob.id(), moved(mob, by));
            }
            for (Viewer viewer : viewers) sink(fullUpdateBefore(before, viewer).length);
        }, () -> {
            double by = (step[0]++ & 1) == 0 ? 0.5 : -0.5;
            for (PositionsMessage.Mob mob : seen) after.putLast(moved(mob, by));
            for (Viewer viewer : viewers) sink(fullUpdateAfter(after, viewer).length);
        });
        return new Result(name, list.size(), viewers.size(), fullBefore, fullAfter, findBefore, findAfter,
                refreshBefore, refreshAfter, cycle[0], cycle[1],
                sentBefore / viewers.size(), sentAfter / viewers.size());
    }

    private static PositionsMessage.Mob moved(PositionsMessage.Mob mob, double by) {
        return new PositionsMessage.Mob(mob.id(), mob.x() + by, mob.y(), mob.z(), mob.kind(), mob.dimension(), mob.baby(),
                mob.variant(), mob.extra());
    }

    /** As the server did before the grid: a look at every mob, then the message, sorted and encoded again when cut. */
    private static byte[] fullUpdateBefore(LinkedHashMap<UUID, PositionsMessage.Mob> mobs, Viewer viewer) {
        return PositionsMessage.mobs(findBefore(mobs, viewer));
    }

    private static PositionsMessage.Mobs findBefore(LinkedHashMap<UUID, PositionsMessage.Mob> mobs, Viewer viewer) {
        PositionsMessage.Mobs around = new PositionsMessage.Mobs(new ArrayList<>(), viewer.dimension(), viewer.x(),
                viewer.z(), RANGE);
        for (PositionsMessage.Mob mob : mobs.values()) {
            if (around.covers(mob.dimension(), mob.x(), mob.z())) around.mobs().add(mob);
        }
        return around;
    }

    private static byte[] fullUpdateAfter(RememberedMobs mobs, Viewer viewer) {
        return PositionsMessage.mobs(viewer.dimension(), viewer.x(), viewer.z(), RANGE,
                mobs.around(viewer.dimension(), viewer.x(), viewer.z(), RANGE, List.of()));
    }

    private static Set<UUID> ids(PositionsMessage.Mobs mobs) {
        Set<UUID> ids = new HashSet<>();
        for (PositionsMessage.Mob mob : mobs.mobs()) ids.add(mob.id());
        return ids;
    }

    private static long sunk;

    private static void sink(long value) {
        sunk += value;
    }

    /** The medians of the runs of each, in milliseconds, after a warm-up, taken in turns so that neither pays for the other's garbage. */
    private static double[] timeBoth(Runnable before, Runnable after) {
        for (int i = 0; i < 10; i++) {
            before.run();
            after.run();
        }
        long[] a = new long[31], b = new long[31];
        for (int i = 0; i < a.length; i++) {
            a[i] = timed(before);
            b[i] = timed(after);
        }
        Arrays.sort(a);
        Arrays.sort(b);
        return new double[] {a[a.length / 2] / 1e6, b[b.length / 2] / 1e6};
    }

    private static long timed(Runnable work) {
        long started = System.nanoTime();
        work.run();
        return System.nanoTime() - started;
    }

    private void report(List<Result> results) throws IOException {
        StringBuilder text = new StringBuilder();
        text.append("| Case | Mobs | Players | Full update per player, before | After | Gain "
                + "| Finding the mobs alone, before | After | Mobs sent per player, before / after "
                + "| Refresh of 5,000 loaded mobs, before | After "
                + "| Refresh, then every player's full update, before | After | Gain |\n");
        text.append("|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|\n");
        for (Result r : results) {
            text.append(String.format(Locale.ROOT, "| %s | %,d | %d | %.3f ms | %.3f ms | x%.1f | %.3f ms | %.3f ms | %,d / %,d | %.2f ms | %.2f ms | %.2f ms | %.2f ms | x%.1f |%n",
                    r.name(), r.mobs(), r.viewers(), r.before(), r.after(), r.before() / Math.max(r.after(), 1e-6),
                    r.findBefore(), r.findAfter(), r.sentBefore(), r.sentAfter(), r.refreshBefore(), r.refreshAfter(),
                    r.cycleBefore(), r.cycleAfter(), r.cycleBefore() / Math.max(r.cycleAfter(), 1e-6)));
        }
        if (!played.isEmpty()) {
            text.append("\n| Played for a minute | Mobs | Players | Loaded mobs | Sent per player, whole every 5 s "
                    + "| Squares every second | Less | Server, whole every 5 s | Squares every second |\n");
            text.append("|---|---:|---:|---:|---:|---:|---:|---:|---:|\n");
            for (Played p : played) {
                text.append(String.format(Locale.ROOT, "| %s | %,d | %d | %,d | %.1f kB/s | %.1f kB/s | x%.1f | %.2f ms/s | %.2f ms/s |%n",
                        p.name(), p.mobs(), p.viewers(), p.loaded(), p.bytesWhole() / 1000, p.bytesSquares() / 1000,
                        p.bytesWhole() / Math.max(p.bytesSquares(), 1e-6), p.msWhole(), p.msSquares()));
            }
        }
        System.out.println(text);
        Path out = Path.of("build", "reports", "mob-grid-bench.md");
        Files.createDirectories(out.getParent());
        Files.writeString(out, text);
        assertTrue(sunk != 0);
    }
}
