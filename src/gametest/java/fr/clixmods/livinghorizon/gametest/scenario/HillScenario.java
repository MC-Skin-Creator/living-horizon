package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.compat.terrain.depth.FarDepth;
import fr.clixmods.livinghorizon.compat.terrain.depth.OcclusionQueries;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.track.MobMemory;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CloudStatus;
import net.minecraft.util.Mth;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Mobs before and behind a hill of a far-terrain mod's own terrain, past the render distance
 * ({@link DhHillScenario}, {@link VoxyHillScenario}; with a shader pack too: `--shaders`). Those in front,
 * on the left of the picture, are drawn; those behind, on the right, are not, though they show through it
 * with *Hide Behind Far Terrain* off. And the mod changes nothing else of the picture: with its
 * mobs off, merging the depth or not gives the same one. The mobs stand still for the pictures; at the
 * end, the cows before the hill walk on the ground read from the far-terrain mod.
 */
abstract class HillScenario implements Scenario {
    /** The first block over the ground, and the hill's: 80 blocks wide, 14 high, {@code HILL} blocks south. */
    static final int GROUND = -60, HILL = 104, HILL_TOP = GROUND + 13;
    /** Two pictures differ at a pixel whose red, green and blue differ by more than this in all. */
    private static final int CHANGED = 45;
    /** The mobs' pixels that must be seen for the picture to say anything. */
    static final int ENOUGH = 80;
    /** The pixels a hill's edge may change by itself. */
    private static final int NOISE = 10;
    /** Columns left out at each edge: Photon's antialiasing flickers there, the mod off too. */
    private static final int EDGE = 3;
    /** Ticks the mod is given to draw the whole hill. */
    private static final int BUILT_WITHIN = 6000;
    /** Pictures of each kind (with the mobs or not, with the merge or not), taken by turns. */
    private static final int ROUNDS = 3;
    /** Cows before the hill, and as many behind it. */
    private static final int COWS = 5;
    /** Where the player steps back to for the cows to walk. */
    private static final int BACK = -48;
    /** Ticks they are given to walk. */
    private static final int WALKED_WITHIN = 2400;

    private final String name, project, mod;
    /** Whether hiding the mobs behind the hill takes the mod's merge: a mod that writes its depth into the game's itself hides them without. */
    private final boolean needsMerge;

    /** The scenario's name, the far-terrain mod's id (its Modrinth project too) and its name. */
    HillScenario(String name, String project, String mod, boolean needsMerge) {
        this.name = name;
        this.project = project;
        this.mod = mod;
        this.needsMerge = needsMerge;
    }

    @Override
    public final String name() {
        return name;
    }

    /** What the scene of one mod has more than the hill and its mobs, before the player looks at it. */
    void prepare(ClientGameTestContext context, TestSingleplayerContext world) {
    }

    /** Hands the hill, just built, to the far-terrain mod. */
    abstract void handOver(ClientGameTestContext context, TestSingleplayerContext world);

    /** What else is checked of one mod, once its hill is drawn: {@code bare} are pictures of it without a mob. */
    void check(ClientGameTestContext context, List<BufferedImage> bare) {
    }

    @Override
    public final void run(ClientGameTestContext context) {
        if (!Platform.isModLoaded(project)) {
            Scene.log(name + " skipped: " + mod + " is not installed (run.sh " + name + " --sodium --with " + project + ")");
            return;
        }
        context.runOnClient(minecraft -> {
            minecraft.options.cloudStatus().set(CloudStatus.OFF);
            minecraft.options.bobView().set(false);
        });
        Scene.configure(context, config -> {
            config.impostors = Simplification.OFF;
            config.mobTypes.add("minecraft:slime");
            config.hideOccludedMobs = false;
            config.onlyOverTerrain = false;
            Scene.still(config, "cow", "slime");
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.verdict(this, () -> {
                build(context, world);
                look(context);
                walk(context, world);
            });
        } finally {
            context.runOnClient(minecraft -> {
                minecraft.options.renderDistance().set(12);
                minecraft.options.fov().set(70);
                minecraft.options.bobView().set(true);
                minecraft.options.cloudStatus().set(CloudStatus.FANCY);
            });
        }
    }

    private void build(ClientGameTestContext context, TestSingleplayerContext world) {
        context.waitTicks(200);
        // Slimes are gone at once in a peaceful world.
        Scene.command(world, "difficulty easy");
        Scene.command(world, "fill -40 " + GROUND + " " + HILL + " 40 " + HILL_TOP + " " + (HILL + 4) + " stone");
        // Facing south, east is on the left: in front of the hill there, behind it on the right.
        for (int i = 0; i < COWS; i++) {
            String still = " {NoAI:1b,Silent:1b,PersistenceRequired:1b";
            Scene.command(world, "summon cow " + (8 + i * 5) + " " + GROUND + " 96" + still + "}");
            Scene.command(world, "summon cow " + (-8 - i * 5) + " " + GROUND + " 116" + still + "}");
            // Its outer layer is drawn in the translucent step, after the others.
            Scene.command(world, "summon slime " + (-8 - i * 5) + " " + GROUND + " 122" + still + ",Size:5}");
        }
        prepare(context, world);
        Scene.command(world, "fill 0 " + GROUND + " 0 0 " + (GROUND + 5) + " 0 glass");
        Scene.command(world, "tp @a 0.5 " + (GROUND + 6) + " 0.5 0 1");
        context.waitTicks(100);
        handOver(context, world);
        context.waitTicks(100);
    }

    private static boolean hill(BufferedImage picture) {
        return hill(picture, 0.2) && hill(picture, 0.4) && hill(picture, 0.6) && hill(picture, 0.8);
    }

    /** Whether the hill stands over the horizon at a place of the picture: not the colour of the sky above it. */
    private static boolean hill(BufferedImage picture, double across) {
        int x = (int) (picture.getWidth() * across);
        int p = picture.getRGB(x, picture.getHeight() * 4 / 10), q = picture.getRGB(x, picture.getHeight() * 3 / 10);
        return difference(p, q) > 2 * CHANGED;
    }

    private void look(ClientGameTestContext context) {
        context.waitTicks(300);
        context.runOnClient(minecraft -> {
            minecraft.options.renderDistance().set(4);
            minecraft.options.fov().set(30);
        });
        waitForHill(context);

        BufferedImage merged = shot(context, "merged", config -> { });
        String depth = context.computeOnClient(minecraft -> FarDepth.state());
        BufferedImage mergedBare = shot(context, "merged-bare", config -> config.distantMobs = false);
        BufferedImage alone = shot(context, "alone", config -> config.depthOcclusion = false);
        BufferedImage aloneBare = shot(context, "alone-bare", config -> {
            config.depthOcclusion = false;
            config.distantMobs = false;
        });
        // The edges of the far terrain itself move a pixel now and then, merge or not, and its grass
        // changes: a pixel counts only when every picture of one kind differs from every one of the other.
        List<BufferedImage> mobs = new ArrayList<>(List.of(merged)), mobsAlone = new ArrayList<>(List.of(alone));
        List<BufferedImage> with = new ArrayList<>(List.of(mergedBare)), without = new ArrayList<>(List.of(aloneBare));
        for (int round = 1; round < ROUNDS; round++) {
            mobs.add(shot(context, "merged-" + round, config -> { }));
            with.add(shot(context, "merged-bare-" + round, config -> config.distantMobs = false));
            mobsAlone.add(shot(context, "alone-" + round, config -> config.depthOcclusion = false));
            without.add(shot(context, "alone-bare-" + round, config -> {
                config.depthOcclusion = false;
                config.distantMobs = false;
            }));
        }
        int front = changed(mobs, with, true), behind = changed(mobs, with, false);
        int through = changed(mobsAlone, without, false);
        int untouched = changed(with, without);
        Scene.log(name + ": with no mob, one picture with the merge and one without differ by " + changed(mergedBare, aloneBare)
                + " pixels, two without it by " + changed(without.get(0), without.get(1)) + " and " + changed(without.get(1), without.get(2))
                + ", all of those with it from all of those without by " + untouched);
        Scene.log(String.format(name + ": %d pixels of mobs before the hill, %d behind it, %d through it with the far depth off;"
                + " %d pixels changed with no mob; far depth: %s", front, behind, through, untouched, depth));
        shot(context, "view", config -> config.debugDepthView = 2);

        shot(context, "skipped", config -> config.hideOccludedMobs = true);
        context.waitTicks(60);
        int skipped = context.computeOnClient(minecraft -> OcclusionQueries.culled());
        Scene.log(name + ": " + skipped + " mobs skipped as hidden; " + context.computeOnClient(minecraft -> OcclusionQueries.state()));

        if (!hill(aloneBare)) {
            throw new AssertionError(name + ": " + mod + " does not draw the whole hill, the picture says nothing");
        }
        if (front < ENOUGH) throw new AssertionError(name + ": the mobs before the hill are not drawn (" + front + " pixels)");
        if (needsMerge && through < ENOUGH) throw new AssertionError(name + ": no mob to hide behind the hill (" + through + " pixels)");
        if (behind > Math.max(needsMerge ? 0 : NOISE, through / 20)) {
            throw new AssertionError(name + ": mobs show through " + mod + "'s hill, " + behind + " pixels of " + through);
        }
        if (untouched > ENOUGH) throw new AssertionError(name + ": merging the depth changed " + untouched + " pixels with no mob there");
        if (skipped < 10) throw new AssertionError(name + ": Skip Hidden Mobs skips " + skipped + " of the 10 mobs behind the hill");
        check(context, without);
    }

    /**
     * The cows before the hill walk on the ground read from the far-terrain mod. The player steps back first:
     * from where the pictures are taken, the cows stand at the edge of the chunks held, and walk on those alone.
     */
    private void walk(ClientGameTestContext context, TestSingleplayerContext world) {
        Scene.command(world, "tp @a 0.5 " + GROUND + " " + BACK + " 0 0");
        context.waitTicks(100);
        Scene.configure(context, config -> {
            config.distantMobs = true;
            config.hideOccludedMobs = false;
            config.optFreezeHidden = false;
            config.animationMinPixels = 0;
            config.animationMaxDistance = 0;
            config.stillMobTypes.remove("minecraft:cow");
        });
        int cows = 0, walked = 0;
        // A ground read before the mod had it is read again, later and later.
        for (int waited = 0; waited < WALKED_WITHIN && walked < COWS; waited += 200) {
            cows = walked = 0;
            for (Map.Entry<MobMemory.Remembered, Double> path : FarGroundScenario.paths(context, 200, minecraft -> { }).entrySet()) {
                MobMemory.Remembered mob = path.getKey();
                if (!mob.type().equals("minecraft:cow") || mob.z() > HILL) continue;
                // The nearest of the ground read around it, and a little more.
                if (context.computeOnClient(minecraft -> minecraft.level.getChunkSource().hasChunk(Mth.floor(mob.x()) >> 4, Mth.floor(mob.z() - 16) >> 4))) continue;
                cows++;
                if (path.getValue() > 1) walked++;
            }
        }
        Scene.log(name + ": " + walked + " of " + cows + " cows before the hill walk on " + mod + "'s ground");
        if (walked < COWS) throw new AssertionError(name + ": only " + walked + " of " + COWS + " cows walk on " + mod + "'s ground");
    }

    /** The mod builds the hill into its own terrain at its own pace: minutes on a busy machine, seconds on another. */
    private void waitForHill(ClientGameTestContext context) {
        for (int waited = 0; waited < BUILT_WITHIN; waited += 200) {
            context.waitTicks(200);
            BufferedImage bare = shot(context, "waiting", config -> {
                config.depthOcclusion = false;
                config.distantMobs = false;
            });
            if (!hill(bare)) continue;
            Scene.log(name + ": the whole hill drawn within " + (waited + 200) + " ticks");
            // Its neighbours, and the finer sections still to come.
            context.waitTicks(200);
            return;
        }
    }

    final BufferedImage shot(ClientGameTestContext context, String name, Consumer<FarConfig> change) {
        Scene.configure(context, config -> {
            config.distantMobs = true;
            config.depthOcclusion = true;
            config.hideOccludedMobs = false;
            config.debugDepthView = 0;
            change.accept(config);
        });
        // A pack keeps some of the last frames in the next ones.
        context.waitTicks(40);
        Path shot = Scene.screenshotFrame(context, this, name);
        try {
            return ImageIO.read(shot.toFile());
        } catch (IOException e) {
            throw new AssertionError("cannot read " + shot, e);
        }
    }

    private static int changed(BufferedImage a, BufferedImage b) {
        return changed(List.of(a), List.of(b));
    }

    private static int changed(List<BufferedImage> some, List<BufferedImage> others) {
        return changed(some, others, true) + changed(some, others, false);
    }

    /**
     * The pixels of one half of the picture that differ between each of some and each of others, where the mobs stand: under the horizon,
     * since a mod's clouds may move, over the hand, and short of the picture's edges.
     */
    static int changed(List<BufferedImage> some, List<BufferedImage> others, boolean left) {
        int w = some.get(0).getWidth(), h = some.get(0).getHeight(), changed = 0;
        for (int y = h / 2; y < h * 7 / 10; y++) {
            for (int x = left ? EDGE : w / 2; x < (left ? w / 2 : w - EDGE); x++) {
                if (differs(some, others, x, y)) changed++;
            }
        }
        return changed;
    }

    private static boolean differs(List<BufferedImage> some, List<BufferedImage> others, int x, int y) {
        for (BufferedImage a : some) {
            for (BufferedImage b : others) {
                if (difference(a.getRGB(x, y), b.getRGB(x, y)) <= CHANGED) return false;
            }
        }
        return true;
    }

    private static int difference(int p, int q) {
        return Math.abs((p >> 16 & 255) - (q >> 16 & 255)) + Math.abs((p >> 8 & 255) - (q >> 8 & 255)) + Math.abs((p & 255) - (q & 255));
    }
}
