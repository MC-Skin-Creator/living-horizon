package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorKey;
import fr.clixmods.livinghorizon.render.impostor.ImpostorViews;
import fr.clixmods.livinghorizon.render.impostor.PolygonStats;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Octahedral pictures against the models they stand for (issue #459): a row of mobs, each turned
 * so that the camera sees it from the same side, as models, as classic pictures and as octahedral
 * ones (Always Simplify keeps them pictures however close). Close up, from the front, three-quarter,
 * the side, the back and 30 degrees above; then from the front and the side where a mob is a few
 * dozen pixels tall, as past the default Simplification Distance. Each picture is compared with its
 * model against a shot of the empty field: how much of their outlines overlap, how far their colours
 * are where both are drawn, and how many pixels the picture covers for each of the model's.
 *
 * <p>From the front, every mob's octahedral picture must cover about as much as its model, and be
 * about as sharp: cut out at half its alpha, the octahedral shader once left a horse or a chicken seen
 * front on far away a sliver, and every mob a tenth smaller up close; in frames of 32 pixels, averaged
 * down and read through the filter, a villager's eyes and a pig's snout were a blur.
 */
public final class OctaFrontScenario implements Scenario {
    /** Mobs a row holds at most: as many as the close shot shows side by side. */
    private static final int ROW = 7;

    /** The mobs, with what keeps each one the same from shot to shot. */
    private static final String[][] MOBS = {
            {"cow", ""}, {"pig", ""}, {"sheep", ",Color:0b"}, {"villager", ""},
            {"husk", ",IsBaby:0b"}, {"chicken", ""}, {"horse", ",Variant:0"},
    };

    /**
     * Figures whose pictures are hard to store compactly: see-through layers (slimes, bees, allays,
     * vexes), glowing eyes (spiders, endermen, blazes), many colours (parrots, axolotls, a dyed sheep,
     * a charged creeper, a desert librarian), long or tall shapes. Each row of {@link #ROW}.
     */
    private static final String[][] HARD = {
            {"slime", ",Size:1"}, {"magma_cube", ",Size:1"}, {"spider", ""}, {"enderman", ""},
            {"blaze", ""}, {"bee", ""}, {"allay", ""},
            {"parrot", ",Variant:0"}, {"mooshroom", ""}, {"sheep", ",Color:14b"}, {"axolotl", ",Variant:3"},
            {"iron_golem", ""}, {"snow_golem", ""}, {"creeper", ",powered:1b"},
            {"villager", ",VillagerData:{profession:\"minecraft:librarian\",level:2,type:\"minecraft:desert\"}"},
            {"zombie_villager", ""}, {"vex", ""}, {"fox", ""}, {"panda", ""}, {"horse", ",Variant:513"}, {"witch", ""},
    };

    private final String name;
    /** The mobs, a row of at most {@link #ROW} at a time. */
    private final String[][][] rows;
    /** Whether the octahedral pictures seen from the front must stay close to their models (else measured only). */
    private final boolean check;

    /** The seven everyday mobs, checked. */
    public OctaFrontScenario() {
        this("octafront", MOBS, true);
    }

    /** The figures hard to store compactly, measured only: {@code run.sh octahard}, to compare two builds. */
    public static OctaFrontScenario hard() {
        return new OctaFrontScenario("octahard", HARD, false);
    }

    private OctaFrontScenario(String name, String[][] mobs, boolean check) {
        this.name = name;
        this.check = check;
        this.rows = new String[(mobs.length + ROW - 1) / ROW][][];
        for (int row = 0; row < rows.length; row++) {
            rows[row] = java.util.Arrays.copyOfRange(mobs, row * ROW, Math.min(mobs.length, (row + 1) * ROW));
        }
    }

    /** Where the row is seen from: blocks to it, between two mobs, the field of view, the angles round each mob's front. */
    private record Pass(String name, double distance, double spacing, int fov, float[] angles, String[] angleNames, boolean above) {
        /** Pixels on screen per block, at the row. */
        double perBlock(int height) {
            return height / 2.0 / Math.tan(Math.toRadians(fov / 2.0)) / distance;
        }
    }

    private static final Pass NEAR = new Pass("near", 22, 2.8, 30, new float[]{0f, 45f, 90f, 180f},
            new String[]{"front", "threequarter", "side", "back"}, true);
    private static final Pass FAR = new Pass("far", 44, 3.2, 50, new float[]{0f, 90f}, new String[]{"front", "side"}, false);

    /** Blocks the camera is raised by to look down on the row, about 30 degrees. */
    private static final int ABOVE = 12;

    /** A pixel differing from the empty field by more than this, over the three colours, is a figure's. */
    private static final int FIGURE = 40;

    /**
     * Pixels an octahedral picture seen from the front covers for each of its model's, at least and at most
     * (far away a model loses thin parts to its texels from one shot to the next: a classic picture covers
     * a third more), and the most colour difference.
     */
    private static final double MIN_AREA = 0.9, MAX_AREA = 1.5, MAX_COLOUR = 40;

    /**
     * How sharp the octahedral pictures seen from the front must be, all mobs together, against their
     * models: the colour steps between neighbouring pixels inside the figures, at least this share of
     * the models'. Averaged down and read through the filter, they had 0.7 of it close up and 0.5 far
     * away, a villager's eyes and a pig's snout a blur.
     */
    private static final double MIN_SHARPNESS = 0.8;

    private record Mode(String name, Consumer<FarConfig> set) {
    }

    private static final Mode MODELS = new Mode("models", c -> c.impostors = Simplification.OFF);
    private static final Mode CLASSIC = new Mode("classic", c -> c.picturesIn(Simplification.CLASSIC));
    private static final Mode OCTAHEDRAL = new Mode("octahedral", c -> {
    });
    private static final Mode[] MODES = {MODELS, CLASSIC, OCTAHEDRAL};

    @Override
    public String name() {
        return name;
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            minecraft.options.entityDistanceScaling().set(0.5);
            hideGui(minecraft, true);
        });
        Scene.configure(context, OctaFrontScenario::defaults);
        List<String> failures = new ArrayList<>();
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            double ground = context.computeOnClient(minecraft -> minecraft.player.getY());
            boolean[] baked = new boolean[rows.length];
            for (Pass pass : new Pass[]{NEAR, FAR}) {
                context.runOnClient(minecraft -> minecraft.options.fov().set(pass.fov));
                for (int height = 0; height < (pass.above ? 2 : 1); height++) {
                    boolean above = height == 1;
                    double eye = ground + (above ? ABOVE : 0);
                    if (above) Scene.command(world, String.format(Locale.ROOT, "setblock 0 %d 0 glass", (int) Math.floor(eye) - 1));
                    float pitch = (float) Math.toDegrees(Math.atan2(eye + 1.62 - ground - 0.7, pass.distance));
                    Scene.command(world, String.format(Locale.ROOT, "tp @p 0.5 %.2f 0.5 0 %.1f", Math.floor(eye), pitch));
                    clear(world);
                    context.waitTicks(40);
                    BufferedImage empty = read(Scene.screenshot(context, this, pass.name + (above ? "-above" : "-level") + "-empty"));
                    for (int a = 0; a < pass.angles.length; a++) {
                        if (above && a != 0) continue;
                        for (int r = 0; r < rows.length; r++) {
                            String[][] row = rows[r];
                            String view = pass.name + "-" + (above ? "above-" : "") + pass.angleNames[a] + (rows.length > 1 ? "-row" + r : "");
                            clear(world);
                            context.waitTicks(20);
                            summonRow(world, pass, row, ground, pass.angles[a]);
                            context.waitTicks(40);
                            if (!baked[r]) {
                                bake(context, false);
                                bake(context, true);
                                baked[r] = true;
                                context.waitTicks(40);
                                context.runOnClient(minecraft -> logMemory(name));
                            }
                            BufferedImage[] shots = new BufferedImage[MODES.length];
                            for (int m = 0; m < MODES.length; m++) {
                                Mode mode = MODES[m];
                                Scene.configure(context, config -> {
                                    defaults(config);
                                    mode.set.accept(config);
                                });
                                context.waitTicks(15);
                                context.runOnClient(minecraft -> Scene.log(name + " " + view + " " + mode.name
                                        + " baked=" + ImpostorAtlas.sheets() + " waiting=" + ImpostorAtlas.waiting()
                                        + " impostors=" + PolygonStats.impostors() + " models=" + PolygonStats.models()));
                                shots[m] = read(Scene.screenshot(context, this, view + "-" + mode.name));
                            }
                            boolean front = a == 0 && !above;
                            compare(pass, row, view, empty, shots, front && check ? failures : null);
                            if (front) sharpness(pass, row, view, empty, shots, check ? failures : null);
                        }
                    }
                }
            }
            context.runOnClient(minecraft -> hideGui(minecraft, false));
        }
        if (!failures.isEmpty()) {
            throw new AssertionError("Octahedral pictures seen from the front differ from their models: " + String.join("; ", failures));
        }
    }

    /** The row, each mob turned so that the camera sees it {@code angle} degrees round from its front. */
    private static void summonRow(TestSingleplayerContext world, Pass pass, String[][] row, double ground, float angle) {
        for (int i = 0; i < row.length; i++) {
            double x = 0.5 + offset(pass, row, i), z = 0.5 + pass.distance;
            // Facing the camera: the yaw whose facing (-sin, cos) points from the mob to it.
            float yaw = (float) Math.toDegrees(Math.atan2(x - 0.5, 0.5 - z)) + angle;
            Scene.command(world, String.format(Locale.ROOT, "summon %s %.2f %.2f %.2f {NoAI:1b,Silent:1b,PersistenceRequired:1b,"
                    + "Rotation:[%.1ff,0f]%s}", row[i][0], x, ground, z, yaw, row[i][1]));
        }
    }

    /**
     * The video memory the mobs' pictures take, and what of it their sheets fill: pages are opened
     * whole, several sheets tall, so a kind with one look holds rows no sheet uses.
     */
    private static void logMemory(String name) {
        long pixels = 0;
        for (int number = 0; number < ImpostorAtlas.pages(); number++) {
            pixels += (long) ImpostorAtlas.pageWidth(number) * ImpostorAtlas.pageHeight(number);
        }
        long used = 0;
        int octahedral = 0, classic = 0;
        for (ImpostorAtlas.Baked row : ImpostorAtlas.baked()) {
            used += (long) ImpostorViews.TILE * ImpostorViews.VIEWS * ImpostorViews.TILE * row.sheet().tall();
            if (row.sheet().octahedral()) octahedral++;
            else classic++;
        }
        Scene.log(String.format(Locale.ROOT, name + " memory: mobs %.1f MB in %d pages (%.1f Mpx), sheets %d octahedral + %d classic"
                        + " filling %.1f Mpx (%.0f %%)", ImpostorAtlas.memory(false) / 1048576.0, ImpostorAtlas.pages(), pixels / 1e6,
                octahedral, classic, used / 1e6, pixels == 0 ? 0 : 100.0 * used / pixels));
    }

    /** Takes the mobs away out of sight, below the world, so that no puff of theirs drifts into the next shots. */
    private static void clear(TestSingleplayerContext world) {
        Scene.command(world, "tp @e[type=!player] 0 -200 0");
        Scene.command(world, "kill @e[type=!player]");
    }

    /**
     * The columns of the screen mob {@code i} stands in, left included, right not: its share of the row.
     * The camera looks south, so east (+x) is on the left of the screen.
     */
    private static int[] columns(Pass pass, String[][] row, BufferedImage shot, int i) {
        int width = shot.getWidth();
        double perBlock = pass.perBlock(shot.getHeight());
        int middle = (int) Math.round(width / 2.0 - offset(pass, row, i) * perBlock);
        int half = (int) (pass.spacing * perBlock / 2) - 2;
        return new int[]{Math.max(0, middle - half), Math.min(width, middle + half)};
    }

    /** Blocks across from the middle of mob {@code i}. */
    private static double offset(Pass pass, String[][] row, int i) {
        return (i - (row.length - 1) / 2.0) * pass.spacing;
    }

    /**
     * Each picture against its model, mob by mob: the share of the model's outline and the
     * picture's that overlap (their intersection over their union), the mean colour difference
     * where both are drawn, and the pixels the picture covers for each of the model's. With
     * {@code failures}, an octahedral picture too far from its model is added to them.
     */
    private void compare(Pass pass, String[][] row, String view, BufferedImage empty, BufferedImage[] shots, List<String> failures) {
        for (int i = 0; i < row.length; i++) {
            int[] columns = columns(pass, row, empty, i);
            int left = columns[0], right = columns[1];
            boolean[][] masks = new boolean[shots.length][];
            for (int m = 0; m < shots.length; m++) masks[m] = mask(empty, shots[m], left, right);
            for (int m = 1; m < shots.length; m++) {
                int both = 0, either = 0, model = 0, picture = 0;
                long colour = 0;
                for (int p = 0; p < masks[0].length; p++) {
                    boolean a = masks[0][p], b = masks[m][p];
                    if (a) model++;
                    if (b) picture++;
                    if (a || b) either++;
                    if (!(a && b)) continue;
                    both++;
                    int x = left + p % (right - left), y = p / (right - left);
                    colour += distance(shots[0].getRGB(x, y), shots[m].getRGB(x, y));
                }
                double overlap = either == 0 ? 1 : both / (double) either;
                double difference = both == 0 ? 255 : colour / (double) both / 3;
                double area = model == 0 ? 0 : picture / (double) model;
                Scene.log(String.format(Locale.ROOT, "%s %s %s %s: overlap %.3f, colour %.1f, area %.2f",
                        name, view, row[i][0], MODES[m].name, overlap, difference, area));
                if (failures != null && MODES[m] == OCTAHEDRAL && (area < MIN_AREA || area > MAX_AREA || difference > MAX_COLOUR)) {
                    failures.add(String.format(Locale.ROOT, "%s %s area %.2f (%.1f to %.1f), colour %.1f (at most %.0f)",
                            view, row[i][0], area, MIN_AREA, MAX_AREA, difference, MAX_COLOUR));
                }
            }
        }
    }

    /**
     * How sharp the classic and octahedral pictures are against the models, all mobs together: the
     * mean colour step between a pixel inside a figure and its neighbours right and below. An
     * octahedral picture less sharp than {@link #MIN_SHARPNESS} of its model is added to {@code failures}, if any.
     */
    private void sharpness(Pass pass, String[][] row, String view, BufferedImage empty, BufferedImage[] shots, List<String> failures) {
        double[] steps = new double[shots.length];
        for (int i = 0; i < row.length; i++) {
            int[] columns = columns(pass, row, empty, i);
            int left = columns[0], right = columns[1], band = right - left;
            for (int m = 0; m < shots.length; m++) {
                boolean[] mask = mask(empty, shots[m], left, right);
                long sum = 0;
                int count = 0;
                for (int p = 0; p + band + 1 < mask.length; p++) {
                    if (p % band == band - 1 || !mask[p] || !mask[p + 1] || !mask[p + band]) continue;
                    int x = left + p % band, y = p / band;
                    int here = shots[m].getRGB(x, y);
                    sum += distance(here, shots[m].getRGB(x + 1, y)) + distance(here, shots[m].getRGB(x, y + 1));
                    count++;
                }
                steps[m] += count == 0 ? 0 : sum / (double) count / row.length;
            }
        }
        double classic = steps[0] == 0 ? 0 : steps[1] / steps[0], octahedral = steps[0] == 0 ? 0 : steps[2] / steps[0];
        Scene.log(String.format(Locale.ROOT, "%s %s sharpness against the models: classic %.2f, octahedral %.2f",
                name, view, classic, octahedral));
        if (failures != null && octahedral < MIN_SHARPNESS) {
            failures.add(String.format(Locale.ROOT, "%s sharpness %.2f of the models' (at least %.2f)", view, octahedral, MIN_SHARPNESS));
        }
    }

    /**
     * Pixels of a column band that differ from the empty field: a figure's. The top of the window,
     * sky the figures never reach, is left out.
     */
    private static boolean[] mask(BufferedImage empty, BufferedImage shot, int left, int right) {
        int width = right - left, height = empty.getHeight(), top = height * 3 / 10;
        boolean[] out = new boolean[width * height];
        for (int y = top; y < height; y++) {
            for (int x = left; x < right; x++) {
                out[y * width + x - left] = distance(empty.getRGB(x, y), shot.getRGB(x, y)) > FIGURE;
            }
        }
        return out;
    }

    /** The sum of the three colours' differences. */
    private static int distance(int a, int b) {
        return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255)) + Math.abs((a & 255) - (b & 255));
    }

    private static BufferedImage read(Path path) {
        try {
            return ImageIO.read(path.toFile());
        } catch (IOException e) {
            throw new AssertionError("Could not read " + path, e);
        }
    }

    /** Pictures of every mob in view baked in one mode, classic or octahedral. */
    private static void bake(ClientGameTestContext context, boolean octahedral) {
        Scene.configure(context, config -> {
            defaults(config);
            config.picturesIn(octahedral ? Simplification.OCTAHEDRAL : Simplification.CLASSIC);
        });
        context.waitTicks(10);
        context.runOnClient(minecraft -> {
            for (Entity entity : minecraft.level.entitiesForRendering()) {
                if (entity instanceof LivingEntity && entity != minecraft.player) ImpostorAtlas.request(ImpostorKey.of(entity), entity);
            }
        });
        context.waitTicks(120);
        boolean failed = context.computeOnClient(minecraft -> {
            Scene.log("octafront bake octahedral=" + octahedral + " baked=" + ImpostorAtlas.sheets()
                    + " waiting=" + ImpostorAtlas.waiting() + " failed=" + ImpostorAtlas.failed());
            return ImpostorAtlas.failed();
        });
        if (failed) throw new AssertionError("The pictures were not baked, see the log");
    }

    private static void hideGui(net.minecraft.client.Minecraft minecraft, boolean hide) {
        //? if >=26.2 {
        /*if (minecraft.gui.hud.isHidden() != hide) minecraft.gui.hud.toggle();
        *///?} else
        minecraft.options.hideGui = hide;
    }

    private static void defaults(FarConfig config) {
        config.impostors = Simplification.OCTAHEDRAL;
        config.picturesIn(Simplification.OCTAHEDRAL);
        config.debugAllPictured = true;
        config.impostorDistance = 0;
        config.impostorPixels = 0;
        config.hideOccludedMobs = false;
    }
}
