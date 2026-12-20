package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.Stats;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.GhostRenderer;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * A player's settings, measured in their log: a few thousand mobs drawn at most (3762) out of the
 * tens of thousands guessed within 3531 blocks, while they travel a chunk a second, then turn
 * round on the spot, then stand boxed in stone. What the guessed mobs, choosing and the frame's
 * extraction cost the game's thread, every ten seconds; the guessed mobs must stay cheap there,
 * and the copies out of view or behind blocks must be left out of the frame from their rows.
 */
public final class SeedTravelScenario implements Scenario {
    private static final int MOST = 3762, REACH = 3531;
    /** Milliseconds: the guessed mobs took 6 to 7 a second on the game's thread before they left it. */
    private static final double GUESSED_AT_MOST = 3.0;

    @Override
    public String name() {
        return "seedtravel";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(4));
        Scene.configure(context, config -> {
            config.seedMobs = true;
            config.onlyOverTerrain = false;
            config.mobMaxDistance = REACH;
            config.maxDistantMobs = MOST;
        });
        try (TestSingleplayerContext world = context.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("living horizon"))
                .create()) {
            Scene.command(world, "gamemode spectator @p");
            for (int second = 10; second <= 40; second += 10) {
                context.waitTicks(200);
                Scene.log("seedtravel still, " + second + " s: " + costs(context));
            }
            double worst = 0;
            for (int second = 1; second <= 40; second++) {
                Scene.command(world, "execute as @p at @s run tp @s ~16 ~ ~");
                context.waitTicks(20);
                if (second % 10 != 0) continue;
                Scene.log("seedtravel travelling, " + second + " s: " + costs(context));
                worst = Math.max(worst, context.computeOnClient(minecraft ->
                        Profile.Section.TICK_MOBS_FORESEE.cpu().average() / 1e6));
            }
            int shown = context.computeOnClient(minecraft -> FarPlayerTracker.get().mobs().shown().size());
            if (shown < MOST * 9 / 10) throw new AssertionError("Only " + shown + " of " + MOST + " mobs chosen while travelling");
            if (worst > GUESSED_AT_MOST) {
                throw new AssertionError("The guessed mobs took " + worst + " ms of the game's thread while travelling");
            }
            int glanced = 0, left = 0;
            for (int step = 1; step <= 200; step++) {
                turn(context);
                context.waitTicks(2);
                int[] frame = context.computeOnClient(minecraft -> new int[]{GhostRenderer.glanced(), Stats.skipped()});
                glanced += frame[0];
                left += frame[1];
                if (step % 100 == 0) Scene.log("seedtravel turning, " + step / 10 + " s: " + costs(context));
            }
            Scene.log("seedtravel turning: " + glanced + " of " + left + " copies left out from their row");
            if (glanced < left / 2) {
                throw new AssertionError("Turning round, only " + glanced + " of " + left + " copies left out from their row");
            }

            // No copy too small to count nor hidden: every copy in view is drawn, a picture for most.
            // Each copy read, then at a glance.
            Scene.configure(context, config -> {
                config.optTinyCulling = false;
                config.hideOccludedMobs = false;
            });
            context.runOnClient(minecraft -> minecraft.options.fov().set(110));
            for (boolean glance : new boolean[]{false, true}) {
                Scene.configure(context, config -> config.optGlance = glance);
                int again = 0, drawn = 0;
                for (int step = 1; step <= 150; step++) {
                    turn(context);
                    context.waitTicks(2);
                    int[] frame = context.computeOnClient(minecraft -> new int[]{GhostRenderer.repictured(), Stats.drawn()});
                    again += frame[0];
                    drawn += frame[1];
                }
                Scene.log("seedtravel all drawn, " + (glance ? "at a glance" : "each copy read") + ": " + costs(context)
                        + "; " + again + " of " + drawn + " drawn from their row");
                if (glance && again < drawn / 2) {
                    throw new AssertionError("Every copy drawn, only " + again + " of " + drawn + " drawn from their row");
                }
            }

            // Boxed in stone: every copy in view is behind blocks, as a crowd behind hills is.
            Scene.configure(context, config -> config.hideOccludedMobs = true);
            Scene.command(world, "execute as @p at @s run fill ~-3 ~-2 ~-3 ~3 ~4 ~3 stone hollow");
            context.runOnClient(minecraft -> minecraft.options.fov().set(110));
            context.waitTicks(100);
            for (boolean glance : new boolean[]{false, true}) {
                Scene.configure(context, config -> config.optGlance = glance);
                glanced = 0;
                left = 0;
                for (int step = 1; step <= 150; step++) {
                    turn(context);
                    context.waitTicks(2);
                    int[] frame = context.computeOnClient(minecraft -> new int[]{GhostRenderer.glanced(), Stats.skipped()});
                    glanced += frame[0];
                    left += frame[1];
                }
                Scene.log("seedtravel boxed, " + (glance ? "at a glance" : "each copy read") + ": " + costs(context)
                        + "; " + glanced + " of " + left + " left out from their row");
                if (glance && glanced < left / 2) {
                    throw new AssertionError("Boxed in, only " + glanced + " of " + left + " copies left out from their row");
                }
            }
        } finally {
            Scene.configure(context, config -> {
                FarConfig defaults = new FarConfig();
                config.mobMaxDistance = defaults.mobMaxDistance;
                config.maxDistantMobs = defaults.maxDistantMobs;
                config.optTinyCulling = defaults.optTinyCulling;
                config.hideOccludedMobs = defaults.hideOccludedMobs;
                config.optGlance = defaults.optGlance;
            });
        }
    }

    /**
     * Six degrees round, on the client: a command to the server every other tick, on top of the
     * chunks it generates as the player travels, left it seconds behind and ended the run.
     */
    private static void turn(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            if (minecraft.player != null) minecraft.player.setYRot(minecraft.player.getYRot() + 6);
        });
    }

    private static String costs(ClientGameTestContext context) {
        return context.computeOnClient(minecraft -> {
            MobMemory memory = FarPlayerTracker.get().mobs();
            return "guessed " + memory.foresight().size() + ", remembered " + memory.size() + ", chosen " + memory.shown().size()
                    + "; on the game's thread: guessed mobs " + cost(Profile.Section.TICK_MOBS_FORESEE) + ", choosing "
                    + cost(Profile.Section.TICK_MOBS_CHOOSE) + ", moving " + cost(Profile.Section.TICK_MOBS_MOTION)
                    + ", extraction " + cost(Profile.Section.EXTRACT) + " (" + Stats.drawn() + " drawn, " + Stats.skipped()
                    + " left out, " + GhostRenderer.glanced() + " from their row)";
        });
    }

    private static String cost(Profile.Section section) {
        Profile.Stat stat = section.cpu();
        return Profile.millis(stat.average()) + " ms (worst " + Profile.millis(stat.worst(System.nanoTime())) + ")";
    }
}
