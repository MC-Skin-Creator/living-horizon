package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.LiveTrace;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Distant mobs vanishing for a moment and coming back, over and over: what the regression bench's
 * still pictures ({@link RegressionScenario}) cannot show, two of them seconds apart being the same.
 * Played by the bench right after that scene.
 *
 * <p>A world with more mobs than the memory keeps of those met, all of them shared by the server, at
 * a render distance of two chunks; a few rabbits go in and out of where the server sends mobs, as
 * mobs walking about do. Nothing hides a mob: the ground is flat. The player stands still and looks
 * each way, flies over the crowd and back, then to and fro over a few blocks, which brings mobs under
 * <i>Max Mobs</i> and out of it again. Two counts: every frame, the mobs on screen
 * drawn, then not, then drawn again ({@link LiveTrace}); and every tick, those seen before and gone
 * though they stand well inside <i>Max Mobs</i>, where each has to be there, as the real mob or its
 * copy. Without the fix hundreds went at once, most of them too long to count as a blink.
 */
public final class BlinksScenario implements Scenario {
    /**
     * The crowd, a square of so many mobs each side, so many blocks apart: far more than the 2000
     * remembered, fewer than the 4000 the server shares. With a few hundred too many, those let go
     * were seldom the ones on screen, and the scenario passed without the fix.
     */
    private static final int SIDE = 60, SPACING = 5;
    private static final String[] MOBS = {"cow", "sheep", "pig", "cow"};
    /**
     * Goes in and out of the server's reach; its own jumps are not counted. Out from where a mob no
     * longer sent is remembered: from closer it would be taken for a dead one.
     */
    private static final String WALKER = "rabbit";
    private static final int WALKERS = 6, INSIDE = 28, OUTSIDE = 44;
    /** Frames a mob may be gone and still have blinked: until the server's next word on it, five seconds or so. */
    private static final int GAP = 200;
    /** Ticks watched each way, and of each flight; blocks a tick flown. */
    private static final int WATCHED = 200, FLIGHT = 160;
    private static final double PACE = 0.3;
    /** To and fro over three blocks: how many times, ticks each way, blocks a tick. */
    private static final int SWAYS = 5, SWAY = 30;
    private static final double SWAY_PACE = 0.1;
    /** Blocks within which every mob of the crowd is drawn: the 512 nearest reach 70. */
    private static final double SURE = 55;
    /** Mobs let blink or go in one part, standing still and flying. */
    private static final int STILL = 0, FLYING = 3;

    /** Where each mob of the crowd seen so far stands, and those gone as of the last tick. */
    private final Map<UUID, Vec3> seen = new HashMap<>();
    private final Set<UUID> gone = new HashSet<>();
    /** How many went, and the most gone at once, since {@link #watch}. */
    private int went, most;

    @Override
    public String name() {
        return "blinks";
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
        Scene.configure(context, config -> {
            config.impostors = Simplification.OCTAHEDRAL;
            // Every copy a picture: the trace follows pictures only.
            config.debugAllPictured = true;
            // The same with and without a far terrain mod, whose ground takes its time to be there.
            config.onlyOverTerrain = false;
        });
        int still = 0, flying = 0;
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            crowd(context, world);
            Scene.command(world, "gamemode creative @a");
            context.runOnClient(minecraft -> {
                minecraft.player.getAbilities().flying = true;
                minecraft.player.setPos(0, -54, 0);
            });
            // The server reads eighty mobs a second before it shares them.
            context.waitTicks(SIDE * SIDE / 80 * 20 + 200);
            Scene.log("blinks " + context.computeOnClient(minecraft -> FarPlayerTracker.get().mobs().size() + " mobs remembered, "
                    + FarPlayerTracker.get().mobs().shown().size() + " shown"));
            Scene.screenshotFrame(context, this, "crowd");
            for (int yaw = 0; yaw < 360; yaw += 180) {
                turn(context, yaw);
                // Pictures baked, the first answers of the hidden-mob test read.
                context.waitTicks(60);
                watch(context);
                for (int tick = 0; tick < WATCHED; tick++) tick(context, world, tick);
                still = Math.max(still, blinks(context, "still, yaw " + yaw));
            }
            turn(context, 90);
            for (int flight = 0; flight < 2; flight++) {
                context.waitTicks(40);
                watch(context);
                for (int tick = 0; tick < FLIGHT; tick++) {
                    double x = -PACE * (flight == 0 ? tick : FLIGHT - tick);
                    context.runOnClient(minecraft -> minecraft.player.setPos(x, -54, 0));
                    tick(context, world, tick);
                }
                flying = Math.max(flying, blinks(context, flight == 0 ? "flying forwards" : "flying backwards"));
            }
            // The mobs about as far as the last one Max Mobs allows, nearer and farther by turns.
            context.waitTicks(40);
            watch(context);
            for (int tick = 0; tick < SWAYS * SWAY * 2; tick++) {
                int along = tick % (SWAY * 2);
                double x = -SWAY_PACE * Math.min(along, SWAY * 2 - along);
                context.runOnClient(minecraft -> minecraft.player.setPos(x, -54, 0));
                tick(context, world, tick);
            }
            int standing = still, moving = Math.max(flying, blinks(context, "to and fro"));
            Scene.verdict(this, () -> judge(standing, moving));
        } finally {
            context.runOnClient(minecraft -> {
                LiveTrace.on = false;
                LiveTrace.maxGap = LiveTrace.MAX_GAP;
                LiveTrace.clear();
                minecraft.options.renderDistance().set(before[0]);
                minecraft.options.simulationDistance().set(before[1]);
                minecraft.options.entityDistanceScaling().set(entities);
            });
        }
    }

    private static void judge(int still, int flying) {
        // Read by the regression bench, which calls any number that differs a change: the count only past the limit.
        Scene.log("regression stat blinks.still=" + (still <= STILL ? "ok" : still));
        Scene.log("regression stat blinks.flying=" + (flying <= FLYING ? "ok" : flying));
        if (still > STILL) throw new AssertionError("distant mobs blinked or went " + still + " times, the player standing still");
        if (flying > FLYING) throw new AssertionError("distant mobs blinked or went " + flying + " times, the player flying");
    }

    /** The mobs, standing still in chunks kept loaded, and the rabbits. */
    private static void crowd(ClientGameTestContext context, TestSingleplayerContext world) {
        int half = SIDE * SPACING / 2 + 8;
        // A command loads 256 chunks at most.
        for (int x = -half; x <= 0; x += half) {
            for (int z = -half; z <= 0; z += half) {
                Scene.command(world, "forceload add " + x + " " + z + " " + (x + half) + " " + (z + half));
            }
        }
        context.waitTicks(100);
        world.getServer().runOnServer(server -> {
            var source = server.createCommandSourceStack().withSuppressedOutput();
            for (int i = 0; i < SIDE * SIDE; i++) {
                int x = (i % SIDE - SIDE / 2) * SPACING + 3, z = (i / SIDE - SIDE / 2) * SPACING + 3;
                server.getCommands().performPrefixedCommand(source, "summon " + MOBS[i % MOBS.length] + " " + x + " -60 " + z
                        + " {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[" + i * 45 % 360 + "f,0f]}");
            }
            for (int i = 0; i < WALKERS; i++) {
                server.getCommands().performPrefixedCommand(source, "summon " + WALKER + " " + (i * 2 - WALKERS) + " -60 " + INSIDE
                        + " {NoAI:1b,Silent:1b,PersistenceRequired:1b,Tags:[\"walker\"]}");
            }
        });
    }

    /** One tick; twice a second the rabbits cross where the server stops sending mobs, 32 blocks off. */
    private void tick(ClientGameTestContext context, TestSingleplayerContext world, int tick) {
        if (tick % 10 == 0) {
            Scene.command(world, "execute at @p as @e[tag=walker] run tp @s ~ -60 ~" + (tick % 20 == 0 ? OUTSIDE : INSIDE));
        }
        context.waitTick();
        context.runOnClient(this::look);
    }

    private static void turn(ClientGameTestContext context, float yaw) {
        context.runOnClient(minecraft -> {
            minecraft.player.setYRot(yaw);
            minecraft.player.setYHeadRot(yaw);
            minecraft.player.setXRot(10);
        });
    }

    private void watch(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            LiveTrace.clear();
            LiveTrace.maxGap = GAP;
            LiveTrace.on = true;
            seen.clear();
            gone.clear();
            went = most = 0;
        });
    }

    /** Every mob of the crowd seen before and near enough is there, as the real one or as its copy. */
    private void look(Minecraft minecraft) {
        Map<UUID, Vec3> now = new HashMap<>();
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof Mob && !entity.getType().toString().contains(WALKER)) now.put(entity.getUUID(), entity.position());
        }
        for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) {
            if (mob.puppet() != null && !mob.type().contains(WALKER)) now.put(mob.id(), new Vec3(mob.x(), mob.y(), mob.z()));
        }
        seen.putAll(now);
        seen.forEach((id, at) -> {
            if (now.containsKey(id) || at.distanceTo(minecraft.player.position()) > SURE) gone.remove(id);
            else if (gone.add(id)) went++;
        });
        most = Math.max(most, gone.size());
    }

    /** The mobs that blinked or went since {@link #watch}, the first ones in the log. */
    private int blinks(ClientGameTestContext context, String part) {
        return context.computeOnClient(minecraft -> {
            LiveTrace.on = false;
            // One coming in at the edge of the screen is rightly taken for hidden until some of it shows:
            // its middle on screen, it is all but there.
            int width = minecraft.getWindow().getWidth(), height = minecraft.getWindow().getHeight();
            List<LiveTrace.Blink> blinks = LiveTrace.blinks().stream()
                    .filter(blink -> !blink.kind().contains(WALKER) && blink.x() >= 0 && blink.x() <= width
                            && blink.y() >= 0 && blink.y() <= height).toList();
            Scene.log("blinks " + part + ": " + blinks.size() + " blinks; " + went + " mobs gone, " + most + " at once");
            for (LiveTrace.Blink blink : blinks.subList(0, Math.min(8, blinks.size()))) {
                Scene.log(String.format(Locale.ROOT, "blinks   %s %s, frame %d, for %d frames, %s; %.0f blocks, %.0f px, at %.0f, %.0f",
                        blink.kind(), blink.id().toString().substring(0, 8), blink.frame(), blink.length(), blink.cause(),
                        blink.distance(), blink.pixels(), blink.x(), blink.y()));
            }
            return blinks.size() + went;
        });
    }
}
