package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.ambient.Ambience;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tits on a tree top, ducks on a pond, robins in a field crossed by rows of slabs, left to
 * themselves: a perched bird must stand on what it belongs on (leaves, water, dry ground) at
 * its height, on a slab half a block lower than on a full block (issue #396), and a
 * hop must never cross more ground than a hop. Then the player walks up to the tits and
 * away again, and the leaves under one of them are broken: each time the birds must land
 * properly, without darting to and fro. Last, the player walks up to the ducks: they must
 * fly off and land farther along the pond, out of reach, not vanish.
 */
public final class PerchersScenario implements Scenario {
    /** Blocks a bird may cross in a tick while it is not flying: a hop is about 0.1. */
    private static final double HOP = 0.45;
    /** Takeoffs a bird left alone may make in a minute: hopping or swimming about, it flies now and then. */
    private static final int TAKEOFFS = 3;

    private TestSingleplayerContext world;
    private int ground;
    private final Map<Ambience.Flyer, double[]> last = new IdentityHashMap<>();
    private int misplaced, darts, checked, onSlabs;
    /** Per species, how many times a bird took off. */
    private final Map<Ambience.Species, Integer> takeoffs = new java.util.EnumMap<>(Ambience.Species.class);
    /** Per species, how many birds were seen. */
    private final Map<Ambience.Species, Integer> seen = new java.util.EnumMap<>(Ambience.Species.class);

    @Override
    public String name() {
        return "perchers";
    }

    @Override
    public void run(ClientGameTestContext context) {
        Scene.configure(context, config -> {
            config.skyBirds = true;
            config.birdDensity = 500;
            config.hiddenBirds = new ArrayList<>(List.of("flocks", "geese", "raptors", "gulls", "pigeons", "bats", "parrots"));
        });
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(6));
        try (TestSingleplayerContext flat = Scene.flatWorld(context)) {
            world = flat;
            ground = context.computeOnClient(minecraft -> minecraft.player.getBlockY());
            int canopy = ground + 5;
            // A wide tree top, with a few bumps a block higher, on trunks.
            Scene.command(world, "fill -24 " + canopy + " 20 24 " + canopy + " 68 oak_leaves[persistent=true]");
            for (int x = -20; x <= 20; x += 8) {
                Scene.command(world, "fill " + x + " " + (canopy + 1) + " 24 " + (x + 2) + " " + (canopy + 1) + " 64 oak_leaves[persistent=true]");
                Scene.command(world, "fill " + x + " " + ground + " 30 " + x + " " + (canopy - 1) + " 30 oak_log");
            }
            // A pond, and a field of wheat beside it.
            Scene.command(world, "fill -24 " + (ground - 1) + " -68 24 " + (ground - 1) + " -20 water");
            Scene.command(world, "fill 30 " + (ground - 1) + " -24 70 " + (ground - 1) + " 24 farmland");
            Scene.command(world, "fill 30 " + ground + " -24 70 " + ground + " 24 wheat");
            // Rows of bottom slabs across the field, where robins stand half a block lower.
            for (int z = -23; z <= 23; z += 3) {
                Scene.command(world, "fill 30 " + ground + " " + z + " 70 " + ground + " " + z + " air");
                Scene.command(world, "fill 30 " + (ground - 1) + " " + z + " 70 " + (ground - 1) + " " + z
                        + " smooth_stone_slab[type=bottom]");
            }

            int waited = 0;
            while (waited < 3000 && (count(context, Ambience.Species.TIT) == 0 || count(context, Ambience.Species.DUCK) == 0)) {
                context.waitTicks(20);
                waited += 20;
            }
            Scene.log("perchers settled after " + waited + " ticks: tits=" + count(context, Ambience.Species.TIT)
                    + " ducks=" + count(context, Ambience.Species.DUCK) + " robins=" + count(context, Ambience.Species.ROBIN));
            // A minute left alone: ducks swim about and robins and tits hop; each takes off now
            // and then, not at every move. Groups come and go meanwhile: every bird seen counts.
            takeoffs.clear();
            seen.clear();
            watch(context, 1200, "left alone");
            for (Ambience.Species species : List.of(Ambience.Species.DUCK, Ambience.Species.ROBIN, Ambience.Species.TIT)) {
                int took = takeoffs.getOrDefault(species, 0), birds = seen.getOrDefault(species, 0);
                Scene.log("perchers " + species + " left alone: " + birds + " birds, " + took + " takeoffs");
                if (took > birds * TAKEOFFS) throw new AssertionError(species + " taking off at every move: " + took);
            }

            // From the edge of the tree top and of the pond, out of their reach, zoomed in.
            // Spectating, so as not to fall from where the camera is put.
            Scene.command(world, "gamemode spectator @a");
            context.runOnClient(minecraft -> minecraft.options.fov().set(40));
            look(context, 0, canopy + 5, 8, 0f, 30f);
            Scene.screenshot(context, this, "tits");
            look(context, 0, ground + 6, -6, 180f, 25f);
            Scene.screenshot(context, this, "ducks");
            // A robin resting on a slab, close up from beside it: its feet on the slab's top.
            double[] robin = onSlab(context);
            Scene.log("perchers robin on a slab: " + (robin == null ? "none" : robin[0] + " " + robin[1] + " " + robin[2]));
            if (robin != null) {
                // Along the row of slabs, at the robin's height, the farmland a step higher each
                // side; zoomed in from past the distance that scares it off.
                context.runOnClient(minecraft -> minecraft.options.fov().set(30));
                Scene.command(world, "tp @a " + (robin[0] - 9) + " " + (robin[1] + 0.2) + " " + robin[2] + " -90 1");
                context.waitTicks(3);
                Scene.screenshot(context, this, "robin-slab");
                Scene.command(world, "tp @a " + (robin[0] - 4) + " " + (robin[1] + 7) + " " + robin[2] + " -90 60");
                context.waitTicks(3);
                Scene.screenshot(context, this, "robin-slab-above");
            }
            context.runOnClient(minecraft -> minecraft.options.fov().set(70));
            Scene.command(world, "gamemode survival @a");

            // Up to the tits, a while, then away again.
            double[] tit = position(context, Ambience.Species.TIT);
            if (tit != null) {
                look(context, tit[0] + 2, canopy + 1, tit[2] + 2, 0f, 30f);
                watch(context, 200, "scared");
                look(context, 0, ground, 0, 0f, 30f);
                watch(context, 600, "coming back");
            }

            // The leaves under a tit broken: it must not stay standing on nothing.
            tit = position(context, Ambience.Species.TIT);
            if (tit != null) {
                int bx = Mth.floor(tit[0]), bz = Mth.floor(tit[2]);
                Scene.command(world, "fill " + (bx - 1) + " " + (canopy - 1) + " " + (bz - 1) + " " + (bx + 1) + " "
                        + (canopy + 1) + " " + (bz + 1) + " air");
                watch(context, 200, "leaves broken");
            }
            // Up to the ducks: the same ducks must be on the water afterwards, out of reach.
            double[] duck = position(context, Ambience.Species.DUCK);
            List<Ambience.Flyer> ducks = context.computeOnClient(minecraft -> {
                List<Ambience.Flyer> all = new ArrayList<>();
                for (Ambience.Flyer flyer : FarPlayerTracker.get().ambience().flyers()) {
                    if (flyer.species == Ambience.Species.DUCK) all.add(flyer);
                }
                return all;
            });
            if (duck != null) {
                pond(context, "ducks-before");
                look(context, duck[0] + 3, ground, duck[2], 0f, 20f);
                watch(context, 300, "ducks approached");
                pond(context, "ducks-after");
                String lost = context.computeOnClient(minecraft -> {
                    List<Ambience.Flyer> now = FarPlayerTracker.get().ambience().flyers();
                    for (Ambience.Flyer flyer : ducks) {
                        if (!now.contains(flyer) || flyer.scale < 1f) return "a duck left";
                        double away = Math.hypot(flyer.x - minecraft.player.getX(), flyer.z - minecraft.player.getZ());
                        if (away < 14) return "a duck " + away + " blocks away";
                    }
                    return null;
                });
                Scene.log("perchers ducks after being approached: " + (lost == null ? "all moved on the water" : lost));
                if (lost != null) throw new AssertionError("Ducks approached: " + lost);
            }
            Scene.log("perchers checked=" + checked + " misplaced=" + misplaced + " darts=" + darts
                    + " onSlabs=" + onSlabs);
            if (checked == 0) throw new AssertionError("No perched bird to check");
            if (misplaced * 50 > checked) throw new AssertionError("Birds standing where they should not: " + misplaced);
            if (darts > 0) throw new AssertionError("Birds darting faster than a hop: " + darts);
        }
    }

    /** The whole pond from above its south bank, out of the ducks' reach. */
    private void pond(ClientGameTestContext context, String name) {
        Scene.command(world, "gamemode spectator @a");
        context.runOnClient(minecraft -> minecraft.options.fov().set(60));
        look(context, 0, ground + 22, 6, 180f, 38f);
        Scene.screenshot(context, this, name);
        context.runOnClient(minecraft -> minecraft.options.fov().set(70));
        Scene.command(world, "gamemode survival @a");
    }

    private void look(ClientGameTestContext context, double x, double y, double z, float yaw, float pitch) {
        Scene.command(world, "tp @a " + x + " " + y + " " + z + " " + yaw + " " + pitch);
        context.waitTicks(10);
    }

    private static int count(ClientGameTestContext context, Ambience.Species species) {
        return context.computeOnClient(minecraft -> {
            int n = 0;
            for (Ambience.Flyer flyer : FarPlayerTracker.get().ambience().flyers()) if (flyer.species == species) n++;
            return n;
        });
    }

    private static double[] position(ClientGameTestContext context, Ambience.Species species) {
        return context.computeOnClient(minecraft -> {
            for (Ambience.Flyer flyer : FarPlayerTracker.get().ambience().flyers()) {
                if (flyer.species == species && flyer.perched) return new double[]{flyer.x, flyer.y, flyer.z};
            }
            return null;
        });
    }

    /** A robin resting on a slab, still for a moment, or null. */
    private static double[] onSlab(ClientGameTestContext context) {
        for (int tries = 0; tries < 200; tries++) {
            double[] found = context.computeOnClient(minecraft -> {
                for (Ambience.Flyer flyer : FarPlayerTracker.get().ambience().flyers()) {
                    if (flyer.species != Ambience.Species.ROBIN || !flyer.perched) continue;
                    BlockPos under = BlockPos.containing(flyer.x, flyer.y - 0.25, flyer.z);
                    if (minecraft.level.getBlockState(under).getBlock() instanceof SlabBlock
                            && Math.abs(flyer.y - (under.getY() + 0.5)) < 0.05) {
                        return new double[]{flyer.x, flyer.y, flyer.z};
                    }
                }
                return null;
            });
            if (found != null) return found;
            context.waitTick();
        }
        return null;
    }

    /** Every tick for a while: where each perched bird stands, and how far it moved. */
    private void watch(ClientGameTestContext context, int ticks, String phase) {
        int before = misplaced, dartsBefore = darts;
        last.clear();
        for (int tick = 0; tick < ticks; tick++) {
            context.waitTick();
            context.runOnClient(minecraft -> {
                ClientLevel level = minecraft.level;
                for (Ambience.Flyer flyer : FarPlayerTracker.get().ambience().flyers()) {
                    if (flyer.kind != Ambience.Kind.SILHOUETTE) continue;
                    double[] was = last.put(flyer, new double[]{flyer.x, flyer.z, flyer.perched ? 1 : 0});
                    if (was == null) seen.merge(flyer.species, 1, Integer::sum);
                    if (was != null && was[2] == 1 && !flyer.perched) takeoffs.merge(flyer.species, 1, Integer::sum);
                    if (!flyer.perched || flyer.scale < 1f) continue;
                    if (was != null && was[2] == 1 && Math.hypot(flyer.x - was[0], flyer.z - was[1]) > HOP) {
                        darts++;
                        Scene.log("perchers dart " + flyer.species + " " + Math.hypot(flyer.x - was[0], flyer.z - was[1]));
                    }
                    int bx = Mth.floor(flyer.x), bz = Mth.floor(flyer.z);
                    if (!level.hasChunk(bx >> 4, bz >> 4)
                            || level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz) <= level.getMinY()) continue;
                    checked++;
                    boolean tree = flyer.species == Ambience.Species.TIT, duck = flyer.species == Ambience.Species.DUCK;
                    int top = level.getHeight(tree || duck ? Heightmap.Types.WORLD_SURFACE
                            : Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
                    BlockState below = level.getBlockState(new BlockPos(bx, top - 1, bz));
                    boolean water = below.getFluidState().is(FluidTags.WATER);
                    boolean on = tree ? below.is(BlockTags.LEAVES) : duck == water;
                    // Where the block under it ends: a slab or farmland lower than a full block.
                    BlockPos under = new BlockPos(bx, top - 1, bz);
                    VoxelShape shape = below.getCollisionShape(level, under);
                    double surface = water || shape.isEmpty() ? top : top - 1 + shape.max(Direction.Axis.Y);
                    if (below.getBlock() instanceof SlabBlock) onSlabs++;
                    // A peck dips a bird a little, a duck rocks a little below the surface.
                    double off = flyer.y - surface;
                    if (!on || off > 0.4 || off < -0.25) {
                        misplaced++;
                        if (misplaced - before <= 3) {
                            Scene.log("perchers misplaced " + flyer.species + " on " + below.getBlock() + " off=" + off);
                        }
                    }
                }
            });
        }
        Scene.log("perchers " + phase + ": misplaced=" + (misplaced - before) + " darts=" + (darts - dartsBefore));
    }
}
