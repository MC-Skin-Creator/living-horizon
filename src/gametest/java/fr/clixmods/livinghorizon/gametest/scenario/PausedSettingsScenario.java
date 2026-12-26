package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.livinghorizon.ui.FarConfigScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.Entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Max Mobs and Mob Render Distance changed in the settings, which pause a single player game: more mobs are
 * found, chosen and built behind the screen, farther off too, those there before stay where they stand, and
 * fewer are drawn again once the settings come back down. Screenshots {@code pausedsettings-<step>}.
 */
public final class PausedSettingsScenario implements Scenario {
    @Override
    public String name() {
        return "pausedsettings";
    }

    @Override
    public void run(ClientGameTestContext context) {
        FarConfig before = new FarConfig();
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(4));
        set(context, 10, 200);
        Scene.configure(context, config -> {
            config.seedMobs = true;
            config.onlyOverTerrain = config.hideOccludedMobs = false;
            config.debugBoxes = true;
        });
        // Not the consistent settings: a flat world has no first animals to guess.
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("living horizon")).create()) {
            context.waitTicks(200);
            // The server shares those within 32 chunks by itself: farther ones are found by the client, paused.
            context.setScreen(() -> new FarConfigScreen(null));
            context.waitTicks(20);
            if (!context.computeOnClient(minecraft -> minecraft.isPaused())) throw new AssertionError("pausedsettings: not paused");
            Count few = count(context, "few");
            Scene.screenshot(context, this, "few");
            Map<UUID, double[]> stood = context.computeOnClient(minecraft -> places());

            set(context, 1000, 200);
            Count more = grown(context, "Max Mobs up", few.built, 0);
            set(context, 1000, 1200);
            Count farther = grown(context, "Mob Render Distance up", more.built, 600);
            Scene.screenshot(context, this, "farther");
            context.runOnClient(minecraft -> places().forEach((id, at) -> {
                double[] was = stood.get(id);
                if (was != null && (was[0] != at[0] || was[1] != at[1])) throw new AssertionError("pausedsettings: a mob moved while paused");
            }));

            set(context, 10, 200);
            context.waitTicks(40);
            Count again = count(context, "back down");
            if (again.shown > 10) throw new AssertionError("pausedsettings: " + again.shown + " mobs for 10");
            context.setScreen(() -> null);
            context.waitTicks(40);
            count(context, "resumed");
        } finally {
            context.setScreen(() -> null);
            set(context, before.maxDistantMobs, before.mobMaxDistance);
            Scene.configure(context, config -> {
                config.onlyOverTerrain = before.onlyOverTerrain;
                config.hideOccludedMobs = before.hideOccludedMobs;
                config.debugBoxes = false;
            });
        }
    }

    private record Count(int shown, int built, int farthest) {
    }

    private static void set(ClientGameTestContext context, int mobs, int distance) {
        Scene.configure(context, config -> {
            config.maxDistantMobs = mobs;
            config.mobMaxDistance = distance;
        });
    }

    /** Waits for more copies than {@code than}, one of them {@code beyond} blocks away at least. */
    private static Count grown(ClientGameTestContext context, String what, int than, int beyond) {
        for (int i = 0; i < 40; i++) {
            context.waitTicks(10);
            Count now = count(context, what);
            if (now.built > than && now.farthest > beyond && now.built == now.shown && i >= 6) return now;
        }
        throw new AssertionError("pausedsettings: " + what + " shows nothing more while paused");
    }

    private static Count count(ClientGameTestContext context, String what) {
        Count count = context.computeOnClient(minecraft -> {
            int shown = 0, built = 0;
            double farthest = 0;
            for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) {
                shown++;
                if (mob.puppet() == null) continue;
                built++;
                farthest = Math.max(farthest, Math.hypot(mob.x() - minecraft.player.getX(), mob.z() - minecraft.player.getZ()));
            }
            return new Count(shown, built, (int) farthest);
        });
        Scene.log("pausedsettings " + what + ": " + count);
        return count;
    }

    private static Map<UUID, double[]> places() {
        Map<UUID, double[]> places = new HashMap<>();
        for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) {
            Entity copy = mob.puppet();
            if (copy != null) places.put(mob.id(), new double[]{copy.getX(), copy.getZ()});
        }
        return places;
    }
}
