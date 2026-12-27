package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.compat.terrain.world.DrawnGround;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorldSource;
import fr.clixmods.livinghorizon.debug.DebugMarks;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.livinghorizon.track.SeedDraws;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Guessed mobs over Distant Horizons' terrain (`--with distanthorizons`, 26.3): with <i>Only Over
 * Terrain</i> on, a guessed mob standing where Distant Horizons holds terrain must not be judged
 * over the void. Reads, for a sample of the guessed mobs chosen, whether Distant Horizons has their
 * column (through its API) and what the mod decided, and fails when terrain is there and the mod
 * says void.
 */
public final class GuessedGroundScenario implements Scenario {
    @Override
    public String name() {
        return "guessedground";
    }

    @Override
    public void run(ClientGameTestContext context) {
        if (!Platform.isModLoaded("distanthorizons")) {
            Scene.log("guessedground skipped: Distant Horizons is not installed (run.sh guessedground --with distanthorizons)");
            return;
        }
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(4));
        Scene.configure(context, config -> {
            config.seedMobs = true;
            config.onlyOverTerrain = true;
            config.hideOccludedMobs = false;
            config.mobMaxDistance = 512;
            config.debugBoxes = true;
        });
        try (TestSingleplayerContext world = context.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("living horizon"))
                .create()) {
            Scene.verdict(this, () -> look(context, world));
        } finally {
            Scene.configure(context, config -> config.debugBoxes = false);
        }
    }

    private void look(ClientGameTestContext context, TestSingleplayerContext world) {
        Scene.command(world, "gamerule advance_time false");
        Scene.command(world, "time set noon");
        Scene.command(world, "weather clear");
        // Of the looks that compared something: from 3.4, Distant Horizons answers no read for a minute at a
        // time while it makes its terrain on a slow machine, the last look's among them now and then.
        int[] last = null;
        for (int round = 0; round < 18; round++) {
            context.waitTicks(200);
            int[] counts = count(context, (round + 1) * 10);
            if (counts[0] > 0) last = counts;
            if (counts[1] > 20 && round >= 5) break;
        }
        Scene.screenshotFrame(context, this, "guessed");
        if (last == null) throw new AssertionError("guessedground: no column read directly, nothing was compared");
        if (last[2] > Math.max(2, last[1] / 20)) {
            throw new AssertionError("guessedground: " + last[2] + " guessed mobs judged over the void where Distant Horizons has terrain, of "
                    + last[1]);
        }
    }

    /** Guessed mobs whose column is read through Distant Horizons' API, a quarter of a second each. */
    private static final int SAMPLE = 40;
    private static final long AGAIN_NANOS = 15_000_000_000L;
    private static final long REFERENCE_NANOS = 30_000_000_000L;
    private static volatile boolean failureLogged;

    /**
     * {sampled, with terrain in Distant Horizons, void though terrain, void without, unknown,
     * terrain} for a sample of the guessed mobs chosen now: the mod's answer asked of DrawnGround
     * as the frame does, then Distant Horizons read directly, outside the mod's
     * readers, whose queue the guessed mobs' own ground reads fill.
     */
    private static int[] count(ClientGameTestContext context, int seconds) {
        List<double[]> spots = context.computeOnClient(minecraft -> {
            List<double[]> found = new ArrayList<>();
            for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) {
                if (SeedDraws.foreseen(mob.id())) found.add(new double[]{mob.x(), mob.z()});
            }
            List<double[]> sample = new ArrayList<>();
            int n = Math.min(SAMPLE, found.size());
            for (int i = 0; i < n; i++) sample.add(found.get(i * found.size() / n));
            return sample;
        });
        String[] answers = context.computeOnClient(minecraft -> {
            String[] out = new String[spots.size()];
            for (int i = 0; i < out.length; i++) out[i] = answer(minecraft, spots.get(i)[0], spots.get(i)[1]);
            return out;
        });
        int[] answered = new int[3];
        for (String answer : answers) answered[answer.equals("VOID") ? 0 : answer.equals("UNKNOWN") ? 1 : 2]++;
        Scene.log("guessedground after " + seconds + " s: the mod says, of " + answers.length + " guessed mobs sampled: void "
                + answered[0] + ", unknown " + answered[1] + ", terrain " + answered[2] + "; marks void "
                + context.computeOnClient(minecraft -> DebugMarks.count(DebugMarks.Mark.VOID)) + "; "
                + context.computeOnClient(minecraft -> DrawnGround.status() + "; " + FarWorld.status() + " " + FarWorld.details()
                + " drawn to " + (int) FarWorld.drawnDistance()));
        int[] counts = new int[6];
        FarWorldSource source = source();
        Object opened = source == null ? null : context.computeOnClient(minecraft -> open(source));
        long started = System.nanoTime();
        List<CompletableFuture<Boolean>> reads = new ArrayList<>();
        for (double[] spot : opened == null ? List.<double[]>of() : spots) {
            reads.add(column(source, opened, (int) Math.floor(spot[0]), (int) Math.floor(spot[1])));
        }
        // The game goes on meanwhile: a read may wait for its thread, which this one holds.
        while (!reads.stream().allMatch(CompletableFuture::isDone) && System.nanoTime() - started < REFERENCE_NANOS) {
            context.waitTick();
        }
        askAgain(context, spots, answers, reads);
        for (int i = 0; i < reads.size(); i++) {
            Boolean terrain = reads.get(i).getNow(null);
            if (terrain == null) continue;
            counts[0]++;
            if (terrain) counts[1]++;
            switch (answers[i]) {
                case "VOID" -> counts[terrain ? 2 : 3]++;
                case "UNKNOWN" -> counts[4]++;
                default -> counts[5]++;
            }
        }
        Scene.log("guessedground after " + seconds + " s: read directly " + counts[0] + " in " + (System.nanoTime() - started) / 1_000_000
                + " ms, Distant Horizons has their column " + counts[1] + ", judged void with terrain there " + counts[2]
                + ", void without terrain " + counts[3] + ", unknown " + counts[4] + ", terrain " + counts[5]);
        return counts;
    }

    /**
     * Asks the mod again about the mobs it said over the void where Distant Horizons has terrain:
     * that terrain may have come since, and a chunk found empty is asked again after 10 s at most.
     */
    private static void askAgain(ClientGameTestContext context, List<double[]> spots, String[] answers, List<CompletableFuture<Boolean>> reads) {
        long started = System.nanoTime();
        int before = 0, late;
        do {
            late = 0;
            for (int i = 0; i < reads.size(); i++) {
                if (!answers[i].equals("VOID") || !Boolean.TRUE.equals(reads.get(i).getNow(null))) continue;
                double[] spot = spots.get(i);
                answers[i] = context.computeOnClient(minecraft -> answer(minecraft, spot[0], spot[1]));
                if (answers[i].equals("VOID")) late++;
            }
            before = Math.max(before, late);
            if (late > 0) context.waitTick();
        } while (late > 0 && System.nanoTime() - started < AGAIN_NANOS);
        if (before > 0) {
            Scene.log("guessedground: " + before + " judged void as terrain came, " + late + " still after "
                    + (System.nanoTime() - started) / 1_000_000 + " ms");
        }
    }

    private static FarWorldSource source() {
        try {
            Method source = FarWorld.class.getDeclaredMethod("source");
            source.setAccessible(true);
            return (FarWorldSource) source.invoke(null);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("FarWorld.source: " + e, e);
        }
    }

    private static Object open(FarWorldSource source) {
        try {
            return source.open();
        } catch (Throwable e) {
            throw new AssertionError("Distant Horizons' world did not open: " + e, e);
        }
    }

    /**
     * Whether Distant Horizons holds blocks at this column, through its API; null when it did not
     * answer. On a thread of its own: Distant Horizons asks for the game, refused on the tests' one.
     */
    private static CompletableFuture<Boolean> column(FarWorldSource source, Object opened, int x, int z) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return source.column(opened, x, z) != null;
            } catch (Throwable e) {
                // Unanswered: not counted, and the first reason logged.
                if (!failureLogged) {
                    failureLogged = true;
                    Scene.log("guessedground: a direct read of Distant Horizons gave no answer: " + e);
                }
                return null;
            }
        });
    }

    /** What the mod knows of the ground there, as a frame asks it: TERRAIN, VOID or UNKNOWN. */
    static String answer(Minecraft minecraft, double x, double z) {
        try {
            Class<?> ground = Class.forName("fr.clixmods.livinghorizon.compat.terrain.world.DrawnGround");
            Method answer = ground.getDeclaredMethod("answer", net.minecraft.client.multiplayer.ClientLevel.class, Vec3.class,
                    double.class, double.class);
            answer.setAccessible(true);
            return String.valueOf(answer.invoke(null, minecraft.level, minecraft.player.getEyePosition(), x, z));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("DrawnGround.answer: " + e, e);
        }
    }
}
