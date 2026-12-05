package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.Foresight;
import fr.clixmods.livinghorizon.track.MobScan;
import fr.clixmods.livinghorizon.ui.MobsAdvancedScreen;
import fr.clixmods.livinghorizon.ui.ProgressMapScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * The progress of <i>Guess Nearby Mobs</i> and <i>Scan Nearby Mobs</i>: started from their screen,
 * which stays open, the chunks drawn over the player turning green as they go; the guess stopped half way, and its button greyed once
 * every chunk within the radius is guessed; the scan run to its end, every chunk read.
 */
public final class ScanProgressScenario implements Scenario {
    @Override
    public String name() {
        return "scanprogress";
    }

    @Override
    public void run(ClientGameTestContext context) {
        Scene.configure(context, config -> {
            config.seedMobs = true;
            config.foreseeRadius = 160;
            config.scanRadius = 24;
        });
        // Not the consistent settings: a flat world has nothing to guess.
        try (TestSingleplayerContext world = context.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("living horizon"))
                .create()) {
            context.waitTicks(100);
            // A little up in the air, looking out at the fences drawn round the player.
            Scene.command(world, "tp @p ~ ~20 ~ 0 -8");
            context.waitTicks(5);
            context.setScreen(() -> new ProgressMapScreen(new MobsAdvancedScreen(null), ProgressMapScreen.Kind.GUESS));
            context.waitTicks(25);
            Scene.screenshot(context, this, "guess-before");
            boolean startable = context.computeOnClient(minecraft -> screen(minecraft).canStart());
            if (!startable) throw new AssertionError("Start is greyed with chunks left to guess");

            // Started from the screen: it stays open, and the map fills in.
            context.runOnClient(minecraft -> screen(minecraft).startJob());
            int[] seen = new int[2];
            for (int i = 0; i < 40 && seen[0] == 0; i++) {
                context.waitTicks(5);
                context.runOnClient(minecraft -> {
                    Foresight.ScanView view = FarPlayerTracker.get().mobs().foresight().scanView();
                    if (view != null && view.running() && view.done() * 3 > view.chunks()) seen[0] = 1;
                });
            }
            Scene.screenshot(context, this, "guess-running");
            context.runOnClient(minecraft -> {
                if (!(minecraft.screen instanceof ProgressMapScreen)) throw new AssertionError("the screen closed as the guess started");
                Foresight.ScanView view = FarPlayerTracker.get().mobs().foresight().scanView();
                if (view == null) throw new AssertionError("no guess under way");
                Scene.log("scanprogress guess running: " + view.done() + " of " + view.chunks() + " chunks, " + view.mobs() + " mobs");
                screen(minecraft).stopJob();
            });
            // Stopped within a part or two.
            for (int i = 0; i < 60 && context.computeOnClient(minecraft -> screen(minecraft).running()); i++) context.waitTicks(5);
            context.waitTicks(10);
            Scene.screenshot(context, this, "guess-stopped");
            context.runOnClient(minecraft -> {
                Foresight.ScanView view = FarPlayerTracker.get().mobs().foresight().scanView();
                if (view == null || view.running() || !view.stopped()) throw new AssertionError("the guess did not stop: " + view);
                if (view.done() >= view.chunks()) throw new AssertionError("the guess ended before it was stopped: " + view);
                Scene.log("scanprogress guess stopped: " + view.done() + " of " + view.chunks() + " chunks");
            });

            // A radius whose chunks were all asked for: its button greyed.
            Scene.configure(context, config -> config.foreseeRadius = 8);
            context.setScreen(() -> new ProgressMapScreen(new MobsAdvancedScreen(null), ProgressMapScreen.Kind.GUESS));
            context.waitTicks(30);
            Scene.screenshot(context, this, "guess-complete");
            boolean greyed = context.computeOnClient(minecraft -> !screen(minecraft).canStart());
            if (!greyed) throw new AssertionError("Start is not greyed with every chunk within 8 chunks guessed");

            // The scan, to its end: every chunk read.
            context.setScreen(() -> new ProgressMapScreen(new MobsAdvancedScreen(null), ProgressMapScreen.Kind.SCAN));
            context.waitTicks(5);
            context.runOnClient(minecraft -> screen(minecraft).startJob());
            for (int i = 0; i < 120; i++) {
                context.waitTicks(5);
                MobScan.Progress progress = MobScan.progress();
                if (progress != null && !progress.running()) break;
            }
            context.waitTicks(10);
            Scene.screenshot(context, this, "scan-done");
            context.runOnClient(minecraft -> {
                MobScan.Progress progress = MobScan.progress();
                if (!(minecraft.screen instanceof ProgressMapScreen)) throw new AssertionError("the screen closed as the scan ran");
                if (progress == null || progress.running() || progress.done() != progress.chunks()) {
                    throw new AssertionError("the scan did not read every chunk: "
                            + (progress == null ? "none" : progress.done() + " of " + progress.chunks()));
                }
                Scene.log("scanprogress scan done: " + progress.done() + " chunks, " + progress.found() + " mobs");
            });
            context.setScreen(() -> null);
        }
    }

    private static ProgressMapScreen screen(net.minecraft.client.Minecraft minecraft) {
        if (minecraft.screen instanceof ProgressMapScreen screen) return screen;
        throw new AssertionError("not on the map's screen: " + minecraft.screen);
    }
}
