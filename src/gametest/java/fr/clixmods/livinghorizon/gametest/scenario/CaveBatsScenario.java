package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.ambient.Ambience;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * The mod's bats round a player in a flooded cave at night (issue #591): none may fly in its
 * water nor in the rock round it. Then the cave dry, where the bats stay in its air, and on the
 * ground above it, a lake and a hill round the player, where bats must still come at night and
 * keep out of both, the player walking up to them too. Flocks and birds of prey called from the
 * flooded cave by day must fly above the rock.
 */
public final class CaveBatsScenario implements Scenario {
    /** Half the side of the block of stone, and of the cave within it. */
    private static final int ROCK = 64, CAVE = 30;
    /** Bats called, a group at a time, in each place. */
    private static final int GROUPS = 12;

    private TestSingleplayerContext world;
    private final StringBuilder wrong = new StringBuilder();

    /** What a while of watching saw: bats in the air, in water, in a block, one sight a bat a tick. */
    private record Seen(int air, int water, int rock) {
    }

    @Override
    public String name() {
        return "cavebats";
    }

    @Override
    public void run(ClientGameTestContext context) {
        Scene.configure(context, config -> {
            config.skyBirds = true;
            config.birdDensity = 0;
            config.hideOccludedMobs = false;
        });
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(8));
        try (TestSingleplayerContext flat = Scene.flatWorld(context)) {
            world = flat;
            int ground = context.computeOnClient(minecraft -> minecraft.player.getBlockY());
            int floor = ground + 4, roof = floor + 26, top = roof + 16;
            Scene.command(world, "gamemode spectator @a");
            Scene.command(world, "effect give @a night_vision infinite 0 true");
            fill(ROCK, ground, top, "stone");
            fill(CAVE, floor, roof, "water");
            Scene.command(world, "time set midnight");
            go(context, 0, floor + 3, 0);
            context.waitTicks(200);

            call(context, Ambience.Type.BATS);
            // The same view whether there are bats or not, to compare with one of before the fix.
            Scene.command(world, "tp @a 0 " + (floor + 3) + " 0 45 -25");
            picture(context, "flooded");
            Seen flooded = watch(context, 200);
            check("flooded cave", flooded, false);
            clear(context);

            // From under the water by day: these fly above the player and the sea.
            Scene.command(world, "time set noon");
            context.waitTicks(20);
            call(context, Ambience.Type.FLOCKS);
            call(context, Ambience.Type.RAPTORS);
            check("flocks and birds of prey over the flooded cave", watch(context, 100), true);
            clear(context);

            Scene.command(world, "time set midnight");
            fill(CAVE, floor, roof, "air");
            context.waitTicks(60);
            call(context, Ambience.Type.BATS);
            look(context, "dry");
            check("dry cave", watch(context, 300), true);
            // Water let in round them.
            fill(CAVE, floor, roof, "water");
            context.waitTicks(60);
            check("cave flooded round them", watch(context, 100), false);
            clear(context);

            // On the ground above: a lake on one side, a hill on the other.
            Scene.command(world, "fill -50 " + (top - 5) + " 8 50 " + top + " 50 water");
            for (int y = top + 1; y <= top + 24; y += 8) {
                Scene.command(world, "fill -50 " + y + " -45 50 " + (y + 7) + " -18 stone");
            }
            go(context, 0, top + 1, 0);
            context.waitTicks(100);
            call(context, Ambience.Type.BATS);
            look(context, "surface");
            check("surface", watch(context, 100), true);
            call(context, Ambience.Type.BATS);
            for (int i = 0; i < 15; i++) {
                double[] bat = nearest(context);
                if (bat != null) go(context, bat[0], top + 1, bat[2]);
                check("walked up to", watch(context, 20), false);
            }
            clear(context);

            // No command: bats come by themselves at night.
            go(context, 0, top + 1, 0);
            Scene.configure(context, config -> {
                config.birdDensity = 500;
                config.hiddenBirds = new ArrayList<>(List.of("flocks", "geese", "raptors", "gulls", "pigeons", "robins",
                        "tits", "ducks", "parrots"));
            });
            // The first group comes within 450 ticks.
            for (int waited = 0; waited < 600 && nearest(context) == null; waited += 10) context.waitTicks(10);
            check("by themselves at night", watch(context, 100), true);
            if (!wrong.isEmpty()) throw new AssertionError("Bats where they should not be:" + wrong);
        }
    }

    /** A square of blocks round 0, 0, in pieces the command takes. */
    private void fill(int half, int from, int to, String block) {
        for (int x = -half; x < half; x += 32) {
            for (int z = -half; z < half; z += 32) {
                for (int y = from; y <= to; y += 32) {
                    Scene.command(world, "fill " + x + " " + y + " " + z + " " + Math.min(x + 31, half - 1) + " "
                            + Math.min(y + 31, to) + " " + Math.min(z + 31, half - 1) + " " + block);
                }
            }
        }
    }

    private void go(ClientGameTestContext context, double x, double y, double z) {
        Scene.command(world, "tp @a " + x + " " + y + " " + z + " 0 0");
        context.waitTicks(3);
    }

    /** Groups of that kind asked for, as the command does; the surface gives every one, a flooded cave none. */
    private static void call(ClientGameTestContext context, Ambience.Type type) {
        String answers = context.computeOnClient(minecraft -> {
            int made = 0;
            for (int i = 0; i < GROUPS; i++) {
                if (FarPlayerTracker.get().ambience().summon(type, minecraft.level, minecraft.player,
                        FarConfig.get(), null) == Ambience.Summon.DONE) made++;
            }
            return made + " of " + GROUPS;
        });
        Scene.log("cavebats " + type.id + " groups made: " + answers);
        context.waitTicks(2);
    }

    /** The birds let go of at once. */
    private static void clear(ClientGameTestContext context) {
        Scene.configure(context, config -> config.skyBirds = false);
        context.waitTicks(2);
        Scene.configure(context, config -> config.skyBirds = true);
    }

    private static double[] nearest(ClientGameTestContext context) {
        return context.computeOnClient(minecraft -> {
            double[] best = null;
            double least = Double.MAX_VALUE;
            for (Ambience.Flyer flyer : FarPlayerTracker.get().ambience().flyers()) {
                double distance = minecraft.player.distanceToSqr(flyer.x, flyer.y, flyer.z);
                if (flyer.kind != Ambience.Kind.BAT || distance >= least) continue;
                least = distance;
                best = new double[]{flyer.x, flyer.y, flyer.z};
            }
            return best;
        });
    }

    /** A picture towards the nearest bat, or straight ahead with none. */
    private void look(ClientGameTestContext context, String name) {
        double[] bat = nearest(context);
        if (bat != null) {
            Scene.command(world, "execute as @a at @s run tp @s ~ ~ ~ facing " + bat[0] + " " + bat[1] + " " + bat[2]);
        }
        picture(context, name);
    }

    private void picture(ClientGameTestContext context, String name) {
        context.runOnClient(minecraft -> Scene.hideGui(minecraft, true));
        context.waitTicks(2);
        Scene.screenshot(context, this, name);
    }

    private static Seen watch(ClientGameTestContext context, int ticks) {
        int air = 0, water = 0, rock = 0;
        for (int tick = 0; tick < ticks; tick++) {
            context.waitTick();
            int[] now = context.computeOnClient(minecraft -> {
                int[] n = new int[3];
                ClientLevel level = minecraft.level;
                for (Ambience.Flyer flyer : FarPlayerTracker.get().ambience().flyers()) {
                    BlockPos at = BlockPos.containing(flyer.x, flyer.y, flyer.z);
                    BlockState block = level.getBlockState(at);
                    n[!block.getFluidState().isEmpty() ? 1 : block.getCollisionShape(level, at).isEmpty() ? 0 : 2]++;
                }
                return n;
            });
            air += now[0];
            water += now[1];
            rock += now[2];
        }
        return new Seen(air, water, rock);
    }

    private void check(String place, Seen seen, boolean expected) {
        Scene.log("cavebats " + place + ": " + seen);
        if (seen.water > 0 || seen.rock > 0) wrong.append(' ').append(place).append(' ').append(seen).append(';');
        if (expected && seen.air == 0) wrong.append(" none ").append(place).append(';');
    }
}
