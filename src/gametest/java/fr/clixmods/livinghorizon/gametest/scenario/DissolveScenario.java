package fr.clixmods.livinghorizon.gametest.scenario;

import com.mojang.blaze3d.platform.NativeImage;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.compat.shader.ShaderPacks;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.Dissolve;
import fr.clixmods.livinghorizon.render.impostor.PolygonStats;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Distant mobs come in and go out dithered ({@link Dissolve}) as they pass the distance they are drawn
 * to, have a place among the most shown or lose it, and die far away; those the player merely looks
 * away from come back whole. Through a spyglass they come in at once, and still go out dithered.
 * {@code dissolve} plays it with octahedral pictures, {@code dissolveclassic} with classic ones.
 */
public final class DissolveScenario implements Scenario {
    private static final String[] MOBS = {"cow", "villager", "sheep", "pig", "horse"};
    private static final int DISTANCE = 70, STEPS = 16;
    private static final long STEP = 50_000_000L;

    private final Simplification mode;

    public DissolveScenario(Simplification mode) {
        this.mode = mode;
    }

    @Override
    public String name() {
        return mode.octahedral() ? "dissolve" : "dissolve" + mode.id();
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            // The game stops drawing mobs itself well before them.
            minecraft.options.entityDistanceScaling().set(0.5);
            minecraft.options.simulationDistance().set(12);
            minecraft.options.fov().set(30);
            Scene.hideGui(minecraft, true);
        });
        Scene.configure(context, config -> {
            config.picturesIn(mode);
            config.hideOccludedMobs = false;
            config.onlyOverTerrain = false;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            double ground = context.computeOnClient(minecraft -> minecraft.player.getY());
            look(world, ground, 0);
            clock(context, 0);
            for (int i = 0; i < MOBS.length; i++) {
                Scene.command(world, String.format(Locale.ROOT,
                        "summon %s %.2f %.2f %.2f {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[%df,0f]}",
                        MOBS[i], 0.5 + (i - (MOBS.length - 1) / 2.0) * 5, ground, 0.5 + DISTANCE, 130 + i * 25));
            }
            distance(context, 512);
            context.waitTicks(100);
            // Their pictures are baked, and none of them is there yet, the clock standing still: the empty
            // field the other shots are compared with. One brought in at once would be no difference later.
            field = shot(context, "held");
            film(context, "in", 0);
            // A moment before they are whole, every pixel is there, still drawn as they come in; then as they
            // are drawn for good: the same picture, or they would jump as they get there.
            context.runOnClient(minecraft -> Dissolve.held = STEPS * STEP - 1000);
            context.waitTicks(2);
            Path almost = shot(context, "almost");
            clock(context, STEPS);
            int whole = drawn(context, "whole");
            // A shader pack moves a few pixels from one frame to the next, and cuts classic pictures into
            // squares, whose texels round one way or the other at their edges.
            boolean pack = context.computeOnClient(minecraft -> ShaderPacks.packOn());
            int jump = differing(almost, shot(context, "whole-again"), pack ? 40 : 12);
            Scene.log(name() + " as they get there: " + jump + " pixels change of " + whole);
            check(jump < whole * (pack ? 0.1 : 0.02), "they jump as they get there: " + jump + " pixels change of " + whole);
            check(whole > 200, "not brought in little by little: " + whole + " pixels more once whole"
                    + context.computeOnClient(minecraft -> ", " + PolygonStats.impostors() + " pictures, " + PolygonStats.models()
                    + " models, " + FarPlayerTracker.get().mobs().live().size() + " mobs sent"));

            // Past the distance set, then back within it half way through.
            distance(context, DISTANCE - 10);
            film(context, "out", 100);
            check(drawn(context, "gone") < 20, "still there past their distance");
            clock(context, 200);
            distance(context, 512);
            context.waitTicks(3);
            clock(context, 200 + STEPS / 2);
            int half = drawn(context, "half");
            check(half > whole * 0.35 && half < whole * 0.65, "half way in, " + half + " pixels of " + whole);
            distance(context, DISTANCE - 10);
            context.waitTicks(3);
            distance(context, 512);
            context.waitTicks(3);
            int back = drawn(context, "back");
            check(Math.abs(back - half) < whole * 0.1, "coming back half way out, " + back + " pixels, " + half + " before");
            clock(context, 300);

            // Looked away from for a while: there all along, whole as the camera comes back.
            look(world, ground, 180);
            context.waitTicks(40);
            look(world, ground, 0);
            context.waitTicks(3);
            int again = drawn(context, "again");
            check(again > whole * 0.9, "not whole as the camera comes back: " + again + " pixels of " + whole);
            Scene.log(name() + " pixels: whole " + whole + ", half " + half + ", back " + back + ", again " + again);

            // Turned off: gone and back at once, the clock standing still.
            Scene.configure(context, config -> config.dissolveMobs = false);
            distance(context, DISTANCE - 10);
            context.waitTicks(3);
            int cut = drawn(context, "off-gone");
            distance(context, 512);
            context.waitTicks(3);
            int shown = drawn(context, "off-back");
            check(cut < 20 && shown > whole * 0.9, "turned off, " + cut + " pixels then " + shown + " of " + whole);
            Scene.configure(context, config -> config.dissolveMobs = true);

            spyglass(context, world);
            copies(context, world, ground);
            context.runOnClient(minecraft -> Scene.hideGui(minecraft, false));
        } finally {
            Dissolve.held = -1;
        }
    }

    /** Through a spyglass, the clock standing still as they come in; then half way out. */
    private void spyglass(ClientGameTestContext context, TestSingleplayerContext world) {
        Scene.command(world, "item replace entity @p weapon.mainhand with minecraft:spyglass");
        distance(context, DISTANCE - 10);
        clock(context, 320);
        context.waitTicks(10);
        clock(context, 340);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(40);
        check(context.computeOnClient(minecraft -> minecraft.player.isScoping()), "not looking through the spyglass");
        Path plain = field;
        field = shot(context, "scoped-empty");
        distance(context, 512);
        context.waitTicks(3);
        int shown = drawn(context, "scoped-in");
        distance(context, DISTANCE - 10);
        context.waitTicks(3);
        clock(context, 340 + STEPS / 2);
        int half = drawn(context, "scoped-half-out");
        clock(context, 360);
        int gone = drawn(context, "scoped-gone");
        Scene.log(name() + " through a spyglass: " + shown + " pixels at once, " + half + " half way out, " + gone + " gone");
        check(shown > 2000, "not there at once through a spyglass: " + shown + " pixels");
        check(half > shown * 0.35 && half < shown * 0.65, "half way out through a spyglass, " + half + " pixels of " + shown);
        check(gone < 20, "still there past their distance through a spyglass: " + gone + " pixels");
        context.getInput().releaseKey(options -> options.keyUse);
        field = plain;
        distance(context, 512);
        context.waitTicks(20);
        clock(context, 380);
    }

    /** The copies of mobs no longer sent: past the most shown at once, then dead far away. */
    private void copies(ClientGameTestContext context, TestSingleplayerContext world, double ground) {
        Scene.command(world, String.format(Locale.ROOT, "tp @p 0.5 %.2f -80 0 0", ground));
        context.waitTicks(100);
        long copies = context.computeOnClient(minecraft -> FarPlayerTracker.get().mobs().shown().stream()
                .filter(mob -> Dissolve.lately(mob.drawnAt())).count());
        check(copies == MOBS.length, copies + " copies drawn");
        check(leaving(context) == 0, "a copy goes as it takes over from its mob");
        Scene.configure(context, config -> config.maxDistantMobs = 2);
        context.waitTicks(40);
        int cut = leaving(context);
        clock(context, 400);
        context.waitTicks(3);
        check(cut == MOBS.length - 2 && leaving(context) == 0, cut + " on their way out past Max Mobs, " + leaving(context) + " later");
        Scene.command(world, "kill @e[type=!player]");
        context.waitTicks(60);
        int dead = leaving(context);
        clock(context, 500);
        context.waitTicks(3);
        Scene.log(name() + " copies: " + cut + " past Max Mobs, " + dead + " dead");
        check(dead == 2 && leaving(context) == 0, dead + " on their way out once dead, " + leaving(context) + " later");
    }

    private static int leaving(ClientGameTestContext context) {
        return context.computeOnClient(minecraft -> Dissolve.leaving());
    }

    private static void distance(ClientGameTestContext context, int blocks) {
        Scene.configure(context, config -> config.mobMaxDistance = blocks);
    }

    private static void look(TestSingleplayerContext world, double ground, int yaw) {
        Scene.command(world, String.format(Locale.ROOT, "tp @p 0.5 %.2f 0.5 %d 0.7", ground, yaw));
    }

    /** Holds the mobs' clock at a step: a figure takes {@link #STEPS} of them to come or to go. */
    private static void clock(ClientGameTestContext context, int step) {
        context.runOnClient(minecraft -> {
            Dissolve.lasts = STEPS * STEP;
            Dissolve.held = 1 + step * STEP;
        });
    }

    private void film(ClientGameTestContext context, String way, int from) {
        clock(context, from);
        context.waitTicks(3);
        for (int step = 0; step <= STEPS; step++) {
            clock(context, from + step);
            context.waitTick();
            shot(context, String.format(Locale.ROOT, "%s-%02d", way, step));
        }
    }

    private Path shot(ClientGameTestContext context, String shot) {
        // At the window's own size: before 1.21.5, one asked for at another misses every figure the mod draws.
        return context.takeScreenshot(TestScreenshotOptions.of(name() + "-" + shot));
    }

    private Path field;

    /** The pixels of the picture that are not the empty field's. */
    private int drawn(ClientGameTestContext context, String shot) {
        context.waitTicks(2);
        return differing(shot(context, shot), field, 40);
    }

    /** The pixels more than this far apart in two pictures. */
    private static int differing(Path shot, Path from, int apart) {
        try (InputStream one = Files.newInputStream(shot); InputStream other = Files.newInputStream(from);
             NativeImage picture = NativeImage.read(one); NativeImage empty = NativeImage.read(other)) {
            int differ = 0;
            // Round the horizon, where they stand: the sky's clouds are left out.
            for (int y = picture.getHeight() * 5 / 12; y < picture.getHeight() * 7 / 12; y++) {
                // The line of the horizon, which comes and goes from one shot to the next.
                if (Math.abs(y - picture.getHeight() / 2 + 3) <= 1) continue;
                for (int x = 0; x < picture.getWidth(); x++) {
                    if (apart(picture.getPixel(x, y), empty.getPixel(x, y)) > apart) differ++;
                }
            }
            return differ;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** How far apart two colours are, so that the haze of the horizon is no difference. */
    private static int apart(int one, int other) {
        int apart = 0;
        for (int shift = 0; shift < 24; shift += 8) apart += Math.abs((one >> shift & 0xFF) - (other >> shift & 0xFF));
        return apart;
    }

    private static void check(boolean holds, String otherwise) {
        if (!holds) throw new AssertionError(otherwise);
    }
}
