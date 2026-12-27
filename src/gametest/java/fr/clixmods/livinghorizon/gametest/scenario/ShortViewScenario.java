package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.LiveTrace;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A render distance of two chunks, as players with Distant Horizons or Voxy choose: the server sends
 * mobs to 32 blocks only. The player walks away from sheep and cows free to walk about, and back, then
 * to and fro where the server stops sending them, turning back as it does. Every tick each of them is
 * there, as the real mob or as its copy, and none jumps or runs from where one was to where the other is.
 * Then cows walk out of the server's reach by themselves, with the player standing, and the player
 * walks off with their back to others and turns round: they are drawn at once.
 */
public final class ShortViewScenario implements Scenario {
    private static final int ROUNDS = 1, BACK = 60, MOBS = 12, LEAVING = 8;
    /** To and fro where the server stops sending the mobs: how many times, and blocks each way. */
    private static final int SWAYS = 8, SWAY = 3;
    /** Blinks let pass: one at most came in six runs, 38 when the hidden-mob test missed a mob's thin edge. */
    private static final int BLINKS = 5;
    /** Blocks a tick a mob may be seen moving at: a sheep or a cow hurried twice its pace is under this. */
    private static final double PACE_MAX = 0.3;

    @Override
    public String name() {
        return "shortview";
    }

    @Override
    public void run(ClientGameTestContext context) {
        int[] before = context.computeOnClient(minecraft -> new int[]{minecraft.options.renderDistance().get(),
                minecraft.options.simulationDistance().get()});
        double entities = context.computeOnClient(minecraft -> minecraft.options.entityDistanceScaling().get());
        context.runOnClient(minecraft -> {
            minecraft.options.renderDistance().set(2);
            minecraft.options.simulationDistance().set(5);
            minecraft.options.entityDistanceScaling().set(0.5);
        });
        // Without a far terrain nothing is drawn past the two chunks, and every copy would stand in the void.
        Scene.configure(context, config -> config.onlyOverTerrain = FarWorld.installed());
        int blinked;
        Watch watch = new Watch(), leaving = new Watch(), behind = new Watch();
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.command(world, "fill -14 -60 8 14 -60 26 oak_fence outline");
            Scene.command(world, "fill -13 -60 9 13 -60 25 air");
            for (int i = 0; i < MOBS; i++) {
                Scene.command(world, "summon " + (i % 2 == 0 ? "sheep " : "cow ") + (i * 2 - 11) + " -60 " + (12 + i % 4 * 3));
            }
            Scene.command(world, "tp @a 0 -60 0 0 10");
            context.waitTicks(100);
            context.runOnClient(minecraft -> {
                FarPlayerTracker.get().mobs().forgetAll();
                LiveTrace.clear();
                LiveTrace.on = true;
            });
            for (int round = 0; round < ROUNDS; round++) {
                walk(context, watch, false);
                if (round == 0) Scene.screenshot(context, this, "away");
                walk(context, watch, true);
            }
            Scene.screenshot(context, this, "back");
            sway(context, watch);
            walkOut(context, world, leaving);
            turnRound(context, world, behind);
            List<LiveTrace.Blink> blinks = context.computeOnClient(minecraft -> LiveTrace.blinks());
            for (int i = 0; i < Math.min(20, blinks.size()); i++) Scene.log("shortview blink " + blinks.get(i).describe());
            blinked = blinks.size();
            Scene.log("shortview " + blinked + " blinks");
        } finally {
            context.runOnClient(minecraft -> {
                LiveTrace.on = false;
                LiveTrace.clear();
                minecraft.options.renderDistance().set(before[0]);
                minecraft.options.simulationDistance().set(before[1]);
                minecraft.options.entityDistanceScaling().set(entities);
            });
        }
        watch.report();
        leaving.report();
        behind.report();
        watch.check(MOBS);
        leaving.check(LEAVING);
        if (blinked > BLINKS) throw new AssertionError("mobs blinked " + blinked + " times");
        // In the pen, the far terrain's fence may hide one; nothing stands before these.
        if (leaving.undrawn > 0) throw new AssertionError("copies were not drawn for " + leaving.undrawn + " ticks");
        behind.check(LEAVING);
        if (behind.undrawn > 0) throw new AssertionError("copies behind the player were not drawn for " + behind.undrawn + " ticks");
    }

    /** Backwards away from the mobs, then back to them, on foot as a player does: the client is ahead of the server. */
    private static void walk(ClientGameTestContext context, Watch watch, boolean back) {
        walkTo(context, watch, back ? 0 : -BACK);
        for (int i = 0; i < 40; i++) {
            context.waitTick();
            context.runOnClient(watch::look);
        }
    }

    /**
     * To and fro round 32 blocks from the mobs, which stand from 9 to 25 blocks ahead of the start,
     * turning back at another place each time. By the time this client hears that a mob is no longer
     * sent, the player may have turned back towards it.
     */
    private static void sway(ClientGameTestContext context, Watch watch) {
        for (int i = 0; i < SWAYS; i++) {
            double far = -8 - i * 7 % 15 - i % 4 * 0.25;
            walkTo(context, watch, far);
            walkTo(context, watch, far + SWAY);
        }
    }

    /**
     * Cows walking away from a player who stands still, until the server stops sending them. This client
     * hears where they are a moment late: they leave a little closer than where it stops.
     */
    private static void walkOut(ClientGameTestContext context, TestSingleplayerContext world, Watch watch) {
        Scene.command(world, "tp @a 0 -60 -80 0 10");
        context.waitTicks(40);
        for (int i = 0; i < LEAVING; i++) {
            Scene.command(world, "summon cow " + (i * 2 - LEAVING) + " -60 " + (-50 + i * 0.13) + " {NoAI:1b,Tags:[\"leaving\"]}");
        }
        context.waitTicks(20);
        for (int i = 0; i < 120; i++) {
            if (i < 60) Scene.command(world, "execute as @e[tag=leaving] at @s run tp @s ~ ~ ~0.1");
            context.waitTick();
            context.runOnClient(watch::look);
        }
    }

    /** Off with the player's back to the cows, where none is seen turning into its copy, then round. */
    private static void turnRound(ClientGameTestContext context, TestSingleplayerContext world, Watch watch) {
        Scene.command(world, "kill @e[tag=leaving]");
        Scene.command(world, "tp @a 200 -60 -80 180 10");
        context.waitTicks(40);
        for (int i = 0; i < LEAVING; i++) {
            Scene.command(world, "summon cow " + (200 + i * 2 - LEAVING) + " -60 -70 {NoAI:1b}");
        }
        context.waitTicks(20);
        context.runOnClient(watch::look);
        context.getInput().holdKey(options -> options.keyUp);
        context.waitTicks(200);
        context.getInput().releaseKey(options -> options.keyUp);
        context.runOnClient(minecraft -> {
            minecraft.player.setYRot(0);
            minecraft.player.setYHeadRot(0);
        });
        // The first frame turned round is drawn after this tick.
        context.waitTicks(2);
        context.runOnClient(watch::turned);
        for (int i = 0; i < 60; i++) {
            context.waitTick();
            context.runOnClient(watch::look);
        }
    }

    private static void walkTo(ClientGameTestContext context, Watch watch, double z) {
        boolean back = context.computeOnClient(minecraft -> minecraft.player.getZ() < z);
        context.getInput().holdKey(options -> back ? options.keyUp : options.keyDown);
        for (int i = 0; i < 600; i++) {
            context.waitTick();
            if (context.computeOnClient(minecraft -> {
                watch.look(minecraft);
                return back ? minecraft.player.getZ() >= z : minecraft.player.getZ() <= z;
            })) break;
        }
        context.getInput().releaseKey(options -> back ? options.keyUp : options.keyDown);
    }

    /** What the player sees of each mob, tick after tick. */
    private static final class Watch {
        final Set<UUID> known = new HashSet<>();
        private final Map<UUID, double[]> at = new HashMap<>();
        private final Map<UUID, Integer> gone = new HashMap<>();
        private final Set<UUID> copied = new HashSet<>();
        int missing, gaps, longest, handovers, fast, undrawn;
        private long lookedAt = System.nanoTime();
        double fastest, nearest = Double.MAX_VALUE;

        /** From here on: where they were before, out of view, does not count. */
        void turned(Minecraft minecraft) {
            look(minecraft);
            undrawn = fast = 0;
            fastest = 0;
        }

        void report() {
            Scene.log(String.format(Locale.ROOT, "shortview %d mobs seen, %d times a copy took over, from %.2f blocks; "
                            + "missing %d ticks in %d gaps, the longest %d; not drawn for %d ticks; fastest %.3f blocks a tick, %d ticks faster than %.2f",
                    known.size(), handovers, nearest, missing, gaps, longest, undrawn, fastest, fast, PACE_MAX));
        }

        void check(int mobs) {
            if (known.size() < mobs || handovers < mobs) {
                throw new AssertionError("the mobs never became copies: " + known.size() + " seen, " + handovers + " times");
            }
            if (gaps > 0) throw new AssertionError("mobs vanished " + gaps + " times, up to " + longest + " ticks");
            if (fast > 0) throw new AssertionError("mobs ran or jumped, at up to " + fastest + " blocks a tick");
        }

        void look(Minecraft minecraft) {
            MobMemory memory = FarPlayerTracker.get().mobs();
            Map<UUID, Entity> seen = new HashMap<>();
            Set<UUID> copies = new HashSet<>(), unseen = new HashSet<>();
            for (Entity entity : minecraft.level.entitiesForRendering()) {
                if ((entity.getType() == EntityType.SHEEP || entity.getType() == EntityType.COW) && !memory.hides(entity)) {
                    seen.put(entity.getUUID(), entity);
                    known.add(entity.getUUID());
                }
            }
            for (MobMemory.Remembered mob : memory.shown()) {
                if (mob.puppet() != null && known.contains(mob.id())) {
                    seen.put(mob.id(), mob.puppet());
                    copies.add(mob.id());
                    if (mob.drawnAt() < lookedAt) unseen.add(mob.id());
                }
            }
            lookedAt = System.nanoTime();
            for (UUID id : known) {
                Entity entity = seen.get(id);
                if (entity == null) {
                    missing++;
                    int ticks = gone.merge(id, 1, Integer::sum);
                    if (ticks == 1) {
                        gaps++;
                        double[] last = at.get(id);
                        Scene.log(String.format(Locale.ROOT, "shortview %s vanished %.1f blocks from the player",
                                id.toString().substring(0, 8), last == null ? -1 : Math.hypot(last[0] - minecraft.player.getX(),
                                        last[1] - minecraft.player.getZ())));
                    }
                    longest = Math.max(longest, ticks);
                    continue;
                }
                boolean copy = copies.contains(id);
                boolean turned = copy ? copied.add(id) : copied.remove(id);
                if (turned && copy) {
                    handovers++;
                    nearest = Math.min(nearest, Math.hypot(entity.getX() - minecraft.player.getX(),
                            entity.getZ() - minecraft.player.getZ()));
                }
                double[] last = at.put(id, new double[]{entity.getX(), entity.getZ()});
                Integer ticks = gone.remove(id);
                if (last == null) continue;
                double moved = Math.hypot(entity.getX() - last[0], entity.getZ() - last[1]);
                // Not drawn, it goes straight to its place: there when it shows again.
                if (unseen.contains(id)) {
                    // Two ticks may go by without a frame: a copy made just now has not had one yet.
                    if (!turned) undrawn++;
                    continue;
                }
                // The game moves the real one as it likes, when the server lags: only the copy is the mod's.
                if (!copy && !turned) continue;
                if (moved > PACE_MAX) {
                    fast++;
                    Scene.log(String.format(Locale.ROOT, "shortview %s moved %.2f blocks in a tick, %s%s, %s", id.toString().substring(0, 8),
                            moved, turned ? "now " : "", copy ? "a copy" : "the real one", ticks == null ? "in view all along" : "back after " + ticks + " ticks"));
                }
                fastest = Math.max(fastest, moved);
            }
        }
    }
}
