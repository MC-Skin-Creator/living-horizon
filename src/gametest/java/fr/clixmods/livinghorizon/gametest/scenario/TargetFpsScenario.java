package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.QualityPreset;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.FrameTarget;
import fr.clixmods.livinghorizon.render.TargetFps;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.ui.FarConfigScreen;
import fr.clixmods.livinghorizon.ui.FpsSettingsScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.util.function.BooleanSupplier;
import java.util.function.IntUnaryOperator;

/**
 * Target FPS over a herd the server no longer sends: with the frame rate of a slow computer, fewer of them are
 * drawn until the target is held; with a fast one they all come back and the settings go past the player's, their
 * sliders following in the screen that pauses the game; where the mod costs nothing, none is taken. The
 * player's settings never change, and are used again as soon as it is off. The frame rates are made up, since those of this machine say
 * nothing of a player's. Then FPS Settings, with the mouse and the keyboard: at most 25 mobs, whatever the frame rate, and
 * the birds left out. Screenshots {@code targetfps-<step>}.
 */
public final class TargetFpsScenario implements Scenario {
    private static final int HERD = 400;

    @Override
    public String name() {
        return "targetfps";
    }

    @Override
    public void run(ClientGameTestContext context) {
        FarConfig before = new FarConfig();
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.configure(context, config -> {
                QualityPreset.ULTRA.apply(config);
                // As many as there are, so that the first step down shows.
                config.maxDistantMobs = HERD;
                config.seedMobs = false;
                config.debugHud = true;
            });
            String mine = settings(context);
            for (int i = 0; i < HERD; i++) {
                Scene.command(world, "summon " + (i % 2 == 0 ? "cow" : "sheep") + " " + (i % 20 * 6 - 60) + " -60 " + (i / 20 * 6 - 60)
                        + " {NoAI:1b,Silent:1b}");
            }
            context.waitTicks(100);
            Scene.command(world, "tp @a 0 -50 -290 0 8");
            waitFor(context, "the herd", () -> shown() >= HERD * 17 / 20);
            context.waitTicks(40);
            int all = context.computeOnClient(minecraft -> shown());
            Scene.screenshot(context, this, "full");

            // 40 frames a second at Ultra, 75 at the least: 60 is held somewhere between.
            play(context, 60, step -> 40 + step * 35 / FrameTarget.STEPS);
            waitFor(context, "the target held", () -> TargetFps.fps() >= 57 && TargetFps.step() > 0);
            context.waitTicks(60);
            int fewer = context.computeOnClient(minecraft -> shown());
            log(context, "slow", all);
            Scene.screenshot(context, this, "lowered");
            if (fewer >= all) throw new AssertionError("targetfps: " + fewer + " mobs of " + all + " with the settings lowered");
            screen(context, "screen-lowered", FrameTarget.State.LOWERED);

            // A fast computer: they come back, then go past the player's settings, as the paused screen shows.
            context.setScreen(() -> new FarConfigScreen(null));
            context.waitTicks(5);
            play(context, 60, step -> 200);
            java.util.Set<String> seen = new java.util.LinkedHashSet<>();
            for (int i = 0; i < 600 && context.computeOnClient(minecraft -> TargetFps.step()) > -FrameTarget.RISES; i++) {
                context.waitTicks(1);
                seen.add(context.computeOnClient(minecraft -> text("mobMaxDistance")));
            }
            Scene.log("targetfps paused " + context.computeOnClient(minecraft -> minecraft.isPaused()) + ", the slider: " + seen);
            if (!context.computeOnClient(minecraft -> minecraft.isPaused())) throw new AssertionError("targetfps: the settings do not pause the game");
            if (seen.size() < 8) throw new AssertionError("targetfps: the slider does not follow: " + seen);
            // One of them greyed out, its value green, the player's own in its tooltip.
            context.runOnClient(minecraft -> FarConfig.get().debugHud = false);
            DistancePreviewScenario.hover(context, "mobMaxDistance");
            Scene.screenshot(context, this, "row-raised");
            context.setScreen(() -> null);
            waitFor(context, "the settings past the player's", () -> TargetFps.step() == -FrameTarget.RISES && shown() >= all);
            log(context, "fast", all);
            screen(context, "screen-raised", FrameTarget.State.RAISED);

            // A shader pack too heavy for this computer: nothing the mod could do.
            play(context, 60, step -> 25);
            waitFor(context, "the mod left alone", () -> TargetFps.state() == FrameTarget.State.ELSEWHERE);
            waitFor(context, "every mob left", () -> TargetFps.step() == 0 && shown() >= all);
            log(context, "elsewhere", all);
            screen(context, "screen-elsewhere", FrameTarget.State.ELSEWHERE);

            // This machine's own frames, whatever they are: not counted while the game slows itself down for a
            // player who is away, counted once they are back.
            play(context, FarConfig.MAX_TARGET_FPS, null);
            context.waitTicks(150);
            log(context, "away", all);
            waitFor(context, "this machine's frames", () -> {
                Scene.minecraft().getFramerateLimitTracker().onInputReceived();
                return TargetFps.fps() > 0;
            });
            log(context, "own", all);
            double cost = context.computeOnClient(minecraft -> TargetFps.costMillis()), frame = context.computeOnClient(minecraft -> TargetFps.frameMillis());
            if (cost <= 0 || cost >= frame) throw new AssertionError("targetfps: the mod takes " + cost + " ms of a frame of " + frame);
            // Far under the target: all the way down, or, had that gained nothing, back to the player's settings.
            waitFor(context, "all the way down", () -> {
                Scene.minecraft().getFramerateLimitTracker().onInputReceived();
                return TargetFps.step() == FrameTarget.STEPS || TargetFps.state() == FrameTarget.State.ELSEWHERE;
            });
            // Then what gains nothing here comes back, step by step.
            for (int i = 0; i < 6; i++) {
                for (int j = 0; j < 6; j++) {
                    context.waitTicks(20);
                    context.runOnClient(minecraft -> minecraft.getFramerateLimitTracker().onInputReceived());
                }
                log(context, "own, feeling its way", all);
            }
            log(context, "own, later", all);
            play(context, 0, null);
            // The player's own at once.
            context.runOnClient(minecraft -> {
                FarConfig c = FarConfig.get();
                if (TargetFps.mobDistance(c) != c.mobMaxDistance || TargetFps.now("birdDensity") != null) throw new AssertionError("targetfps: still adjusted once off");
            });
            waitFor(context, "off", () -> TargetFps.state() == FrameTarget.State.OFF && shown() >= all);
            clicks(context);
            if (!settings(context).equals(mine)) throw new AssertionError("targetfps: the player's settings changed: " + mine + " to " + settings(context));
            limits(context);
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(minecraft -> TargetFps.pretend(null));
            Scene.configure(context, config -> {
                QualityPreset.NORMAL.apply(config);
                config.impostors = before.impostors;
                config.seedMobs = before.seedMobs;
                config.debugHud = false;
                config.targetFpsOn = false;
                config.targetFps = before.targetFps;
                config.targetBirds = before.targetBirds;
                config.targetLeastMobs = before.targetLeastMobs;
                config.targetMostMobs = before.targetMostMobs;
            });
        }
    }

    private static int shown() {
        return FarPlayerTracker.get().mobs().shown().size();
    }

    private static String settings(ClientGameTestContext context) {
        return context.computeOnClient(minecraft -> {
            FarConfig c = FarConfig.get();
            return c.maxDistantMobs + " " + c.mobMaxDistance + " " + c.entityMaxDistance + " " + c.playerMaxDistance + " "
                    + c.maxOfflinePlayers + " " + c.birdDensity + " " + c.birdMaxDistance;
        });
    }

    private static void play(ClientGameTestContext context, int target, IntUnaryOperator framesAtStep) {
        context.runOnClient(minecraft -> {
            TargetFps.pretend(framesAtStep);
            FarConfig.get().targetFpsOn = target > 0;
            if (target > 0) FarConfig.get().targetFps = target;
        });
    }

    private void screen(ClientGameTestContext context, String name, FrameTarget.State state) {
        context.runOnClient(minecraft -> FarConfig.get().debugHud = false);
        context.setScreen(() -> new FarConfigScreen(null));
        context.waitTicks(2);
        // Over the switch, for its tooltip.
        context.runOnClient(minecraft -> {
            if (TargetFps.state() != state) throw new AssertionError("targetfps: " + TargetFps.state() + ", not " + state);
            // The rows greyed out say what the mod uses right now.
            FarConfig c = FarConfig.get();
            minecraft.screen.tick();
            says("mobMaxDistance", TargetFps.mobDistance(c));
            says("playerMaxDistance", TargetFps.playerDistance(c));
            says("impostorDistance", c.impostorDistance);
            says("birdDensity", TargetFps.birdDensity(c));
        });
        hover(context, "Target FPS");
        context.waitTicks(15);
        Scene.screenshot(context, this, name);
        context.setScreen(() -> null);
        context.runOnClient(minecraft -> FarConfig.get().debugHud = true);
    }

    private static String text(String name) {
        return row(net.minecraft.network.chat.Component.translatable("livinghorizon.options." + name).getString()).getMessage().getString();
    }

    private static void says(String name, int value) {
        String text = text(name);
        if (!text.replaceAll("[^0-9]", "").equals(String.valueOf(value))) throw new AssertionError("targetfps: \"" + text + "\", not " + value);
    }

    /** The switch clicked on and off: the slider beside it comes and goes, its frame rate kept. */
    private void clicks(ClientGameTestContext context) {
        context.runOnClient(minecraft -> FarConfig.get().debugHud = false);
        context.setScreen(() -> new FarConfigScreen(null));
        context.waitTicks(2);
        int rate = context.computeOnClient(minecraft -> FarConfig.get().targetFps);
        for (boolean on : new boolean[]{false, true, false}) {
            boolean shown = context.computeOnClient(minecraft -> visible(row("Target:"))), kept = context.computeOnClient(minecraft -> FarConfig.get().targetFpsOn);
            if (shown != on || kept != on) throw new AssertionError("targetfps: slider shown " + shown + ", target on " + kept + ", not " + on);
            context.runOnClient(minecraft -> {
                for (String name : new String[]{"maxDistantMobs", "mobMaxDistance", "entityMaxDistance", "playerMaxDistance", "maxOfflinePlayers", "birdDensity", "birdMaxDistance"}) {
                    String label = net.minecraft.network.chat.Component.translatable("livinghorizon.options." + name).getString();
                    if (row(label).active == on) throw new AssertionError("targetfps: " + label + (on ? " can be changed" : " greyed out") + ", target on " + on);
                }
                for (String name : new String[]{"impostorDistance", "maxDistantEntities", "animationMaxDistance"}) {
                    if (!row(net.minecraft.network.chat.Component.translatable("livinghorizon.options." + name).getString()).active) {
                        throw new AssertionError("targetfps: " + name + " greyed out, though the target leaves it alone");
                    }
                }
            });
            Scene.screenshot(context, this, on ? "switch-on" : "switch-off");
            hover(context, "Target FPS");
            context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(2);
        }
        if (context.computeOnClient(minecraft -> FarConfig.get().targetFps) != rate) throw new AssertionError("targetfps: the frame rate was not kept");
        context.setScreen(() -> null);
    }

    private static boolean visible(net.minecraft.client.gui.components.AbstractWidget widget) {
        //? if >=26.4 {
        /*return widget.isVisible();
        *///?} else
        return widget.visible;
    }

    /** FPS Settings as a player uses them, opened from the main screen and closed back to it. */
    private void limits(ClientGameTestContext context) {
        play(context, 60, step -> 200);
        context.setScreen(() -> new FarConfigScreen(null));
        context.waitTicks(2);
        hover(context, "FPS Settings");
        context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        if (!context.computeOnClient(minecraft -> minecraft.screen instanceof FpsSettingsScreen)) throw new AssertionError("targetfps: FPS Settings does not open");
        Scene.screenshot(context, this, "settings");
        // The most typed under the least takes it along, and the least dragged past the most too.
        TypedValuesScenario.type(context, "targetMostMobs", "25");
        context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);
        context.waitTicks(2);
        limited(context, 25, 25);
        TypedValuesScenario.drag(context, "targetLeastMobs", 0.5);
        int dragged = context.computeOnClient(minecraft -> FarConfig.get().targetLeastMobs);
        if (dragged <= 25) throw new AssertionError("targetfps: the least did not move: " + dragged);
        limited(context, dragged, dragged);
        // No limit asks first, and no keeps what there was.
        TypedValuesScenario.drag(context, "targetMostMobs", 1.2);
        if (!TypedValuesScenario.answer(context, false)) throw new AssertionError("targetfps: no limit for the most is not asked about");
        int kept = context.computeOnClient(minecraft -> FarConfig.get().targetMostMobs);
        if (kept == FarConfig.UNLIMITED_MOBS) throw new AssertionError("targetfps: no limit kept after no");
        TypedValuesScenario.type(context, "targetMostMobs", "25");
        context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);
        context.waitTicks(2);
        limited(context, 25, 25);
        double[] most = TypedValuesScenario.middle(context, "targetMostMobs");
        context.getInput().setCursorPos(most[0], most[1]);
        context.waitTicks(15);
        Scene.screenshot(context, this, "settings-most");
        context.runOnClient(minecraft -> DistancePreviewScenario.list(minecraft).setScrollAmount(0));
        context.waitTicks(2);
        hover(context, "Birds");
        context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
        context.waitTicks(3);
        context.runOnClient(minecraft -> {
            if (!(minecraft.screen instanceof FarConfigScreen)) throw new AssertionError("targetfps: FPS Settings closes to " + minecraft.screen);
            FarConfig c = FarConfig.get();
            if (c.targetBirds) throw new AssertionError("targetfps: the birds are not left out");
            minecraft.screen.tick();
            for (String name : new String[]{"birdDensity", "birdMaxDistance"}) {
                if (!row(net.minecraft.network.chat.Component.translatable("livinghorizon.options." + name).getString()).active) {
                    throw new AssertionError("targetfps: " + name + " greyed out, though left out");
                }
            }
            says("birdDensity", c.birdDensity);
            if (row("Max Mobs").active) throw new AssertionError("targetfps: Max Mobs can be changed");
        });
        // Max Mobs is at 400: 25 with a fast game, then a slow one, the rest going up and down.
        waitFor(context, "the most with a fast game", () -> TargetFps.step() == -FrameTarget.RISES && shown() == 25);
        context.runOnClient(minecraft -> {
            minecraft.screen.tick();
            says("maxDistantMobs", 25);
            says("birdDensity", FarConfig.get().birdDensity);
        });
        DistancePreviewScenario.hover(context, "maxDistantMobs");
        context.waitTicks(15);
        Scene.screenshot(context, this, "capped");
        context.setScreen(() -> null);
        log(context, "fast, 25 at most", HERD);
        play(context, 60, step -> 40 + step * 35 / FrameTarget.STEPS);
        for (int i = 0; i < 40; i++) {
            context.waitTicks(5);
            int now = context.computeOnClient(minecraft -> shown());
            if (now > 25) throw new AssertionError("targetfps: " + now + " mobs, 25 at most");
        }
        waitFor(context, "the target held with 25 at most", () -> TargetFps.step() > 0 && shown() == 25);
        log(context, "slow, 25 at most", HERD);
        play(context, 0, null);
    }

    private static void limited(ClientGameTestContext context, int least, int most) {
        context.runOnClient(minecraft -> {
            FarConfig c = FarConfig.get();
            if (c.targetLeastMobs != least || c.targetMostMobs != most) {
                throw new AssertionError("targetfps: from " + c.targetLeastMobs + " to " + c.targetMostMobs + " mobs, not " + least + " to " + most);
            }
            says("targetLeastMobs", least);
            says("targetMostMobs", most);
        });
    }

    static void hover(ClientGameTestContext context, String label) {
        int[] at = context.computeOnClient(minecraft -> {
            net.minecraft.client.gui.components.AbstractWidget w = row(label);
            double scale = minecraft.getWindow().getGuiScale();
            return new int[]{(int) ((w.getX() + w.getWidth() / 2) * scale), (int) ((w.getY() + 10) * scale)};
        });
        context.getInput().setCursorPos(at[0], at[1]);
    }

    /** The widget of the settings screen whose text starts so, hidden ones included. */
    private static net.minecraft.client.gui.components.AbstractWidget row(String label) {
        var minecraft = Scene.minecraft();
        for (var child : minecraft.screen.children()) {
            if (!(child instanceof net.minecraft.client.gui.components.ContainerObjectSelectionList<?> list)) continue;
            for (var entry : list.children()) {
                for (var part : entry.children()) {
                    if (part instanceof net.minecraft.client.gui.components.AbstractWidget w && w.getMessage().getString().startsWith(label)) return w;
                }
            }
        }
        throw new AssertionError("targetfps: no " + label + " on the settings screen");
    }

    private static void log(ClientGameTestContext context, String game, int all) {
        Scene.log("targetfps " + game + ": " + context.computeOnClient(minecraft -> TargetFps.state() + ", " + TargetFps.fps()
                + " FPS, step " + TargetFps.step() + ", " + shown() + " of " + all + " mobs, "
                + String.format("%.2f of %.2f ms, ", TargetFps.costMillis(), TargetFps.frameMillis())
                + TargetFps.mobDistance(FarConfig.get()) + " blocks"));
    }

    private static void waitFor(ClientGameTestContext context, String what, BooleanSupplier done) {
        for (int i = 0; i < 120; i++) {
            if (context.computeOnClient(minecraft -> done.getAsBoolean())) return;
            context.waitTicks(10);
        }
        throw new AssertionError("targetfps: no sign of " + what + ": " + context.computeOnClient(minecraft -> TargetFps.state() + ", step "
                + TargetFps.step() + ", " + TargetFps.fps() + " FPS, " + shown() + " mobs"));
    }
}
