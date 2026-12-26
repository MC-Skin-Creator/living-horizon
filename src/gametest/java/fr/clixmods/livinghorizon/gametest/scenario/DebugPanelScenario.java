package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.debug.DebugHud;
import fr.clixmods.livinghorizon.debug.DebugTopic;
import fr.clixmods.livinghorizon.debug.panel.PanelLayout;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.resources.language.I18n;
import com.mojang.blaze3d.platform.InputConstants;

/**
 * The debug panel at the window sizes and GUI scales players use: 1280x720, 1920x1080 and
 * 2560x1440, at GUI scales 1, 2, 3 and auto. It must stay inside the screen at each. Then a
 * spike is made (a frame held for 1.5 s, of which 1.2 s are put on one of the mod's sections:
 * the software renderer's own frames take up to half a second),
 * the pages are turned with the panel's own key to the spikes, which must list it with that
 * section, and the panel is frozen with its key. Larger windows than the virtual display's
 * are clipped by it: run with {@code LH_XVFB_SCREEN=2560x1440x24}.
 */
public final class DebugPanelScenario implements Scenario {
    private static final int[][] WINDOWS = {{1280, 720}, {1920, 1080}, {2560, 1440}};
    private static final int[] SCALES = {1, 2, 3, 0};

    @Override
    public String name() {
        return "debugpanel";
    }

    @Override
    public void run(ClientGameTestContext context) {
        Scene.configure(context, config -> {
            config.debugHud = true;
            config.hideOccludedMobs = true;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.row(world, new String[]{"cow", "sheep", "pig", "villager"}, 3, 80, 4);
            context.waitTicks(60);
            for (int[] window : WINDOWS) {
                context.getInput().resizeWindow(window[0], window[1]);
                for (int scale : SCALES) {
                    context.runOnClient(minecraft -> minecraft.options.guiScale().set(scale));
                    context.waitTicks(20);
                    String name = window[0] + "x" + window[1] + "-gui" + (scale == 0 ? "auto" : scale);
                    Scene.screenshotFrame(context, this, name);
                    checkInside(context, name);
                }
            }
            context.getInput().resizeWindow(1280, 720);
            context.runOnClient(minecraft -> minecraft.options.guiScale().set(2));
            context.waitTicks(20);
            // What the panel itself costs a frame, page by page, now that it is drawn anew every frame.
            for (int i = 0; i < DebugTopic.values().length; i++) {
                context.runOnClient(minecraft -> Profile.Section.DEBUG_PANEL.cpu().reset());
                context.waitTicks(100);
                String name = laid(context).name();
                context.runOnClient(minecraft -> {
                    Profile.Stat panel = Profile.Section.DEBUG_PANEL.cpu();
                    Scene.log("the panel's own cost on " + name + " at 1280x720, GUI scale 2: average "
                            + Profile.millis(panel.average()) + " ms a frame, worst of 5 s "
                            + Profile.millis(panel.worst(System.nanoTime())) + " ms");
                });
                page(context);
            }
            withTheInterface(context);
            spike(context);
            reset(context);
            for (int i = 0; i < DebugTopic.values().length; i++) {
                page(context);
                Scene.screenshotFrame(context, this, "page-" + laid(context).name() + "-" + laid(context).part());
            }
            context.runOnClient(minecraft -> minecraft.options.guiScale().set(1));
            context.getInput().resizeWindow(854, 480);
        }
    }

    /**
     * The panel goes with the interface (F1) and gives its place to the F3 screen, and to nothing else:
     * a line the player keeps on without F3 (F3 + F6, from 1.21.9) only moves it down.
     */
    private void withTheInterface(ClientGameTestContext context) {
        if (!drawn(context)) throw new AssertionError("The panel is not drawn with the interface shown");
        //? if >=1.21.9 {
        int top = boxTop(context);
        context.runOnClient(minecraft -> minecraft.debugEntries.setStatus(net.minecraft.client.gui.components.debug.DebugScreenEntries.FPS,
                net.minecraft.client.gui.components.debug.DebugScreenEntryStatus.ALWAYS_ON));
        boolean beside = drawn(context);
        Scene.screenshotFrame(context, this, "beside-an-f3-line");
        if (!beside) throw new AssertionError("The panel is hidden by a line kept on without F3");
        int moved = boxTop(context);
        Scene.log("the panel starts at " + top + ", and at " + moved + " under an F3 line");
        if (moved <= top) throw new AssertionError("The panel covers the line kept on without F3");
        context.runOnClient(minecraft -> minecraft.debugEntries.setStatus(net.minecraft.client.gui.components.debug.DebugScreenEntries.FPS,
                net.minecraft.client.gui.components.debug.DebugScreenEntryStatus.NEVER));
        //?}
        context.runOnClient(minecraft -> hideInterface(minecraft, true));
        boolean hidden = !drawn(context);
        context.runOnClient(minecraft -> hideInterface(minecraft, false));
        if (!hidden) throw new AssertionError("The panel stays once the interface is hidden");
        if (!drawn(context)) throw new AssertionError("The panel did not come back with the interface");
    }

    /** Whether the panel is drawn now: whether drawing it costs anything. */
    private static boolean drawn(ClientGameTestContext context) {
        context.waitTicks(5);
        context.runOnClient(minecraft -> Profile.Section.DEBUG_PANEL.cpu().reset());
        context.waitTicks(5);
        return context.computeOnClient(minecraft -> Profile.Section.DEBUG_PANEL.cpu().average()) > 0;
    }

    private static int boxTop(ClientGameTestContext context) {
        return laid(context).ops().stream().mapToInt(PanelLayout.Op::y).min().orElseThrow();
    }

    /** As F1 does. */
    private static void hideInterface(net.minecraft.client.Minecraft minecraft, boolean hide) {
        //? if >=26.2 {
        /*if (minecraft.gui.hud.isHidden() != hide) minecraft.gui.hud.toggle();
        *///?} else
        minecraft.options.hideGui = hide;
    }

    /** A frame held 1.5 s, 1.2 s of them on a section of the mod; found on the spikes page, then frozen there. */
    private void spike(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            Profile.record(Profile.Section.TICK_MOBS_CHOOSE, 1_200_000_000L);
            try {
                Thread.sleep(1500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        context.waitTicks(5);
        String spikes = context.computeOnClient(minecraft -> I18n.get("livinghorizon.debug.panel.page.spikes"));
        for (int i = 0; i < 12 && !laid(context).name().equals(spikes); i++) page(context);
        PanelLayout.Laid laid = laid(context);
        if (!laid.name().equals(spikes)) throw new AssertionError("The keys never reached the spikes, at " + laid.name());
        String section = context.computeOnClient(minecraft -> I18n.get(Profile.Section.TICK_MOBS_CHOOSE.langKey()));
        Scene.log("spikes page: " + texts(laid));
        // The worst spike, listed first: its costliest section, and that section's time in it.
        if (!texts(laid).contains("| " + section + " | 1200.00 |")) {
            throw new AssertionError("The spike and its section are not on the spikes page");
        }
        context.getInput().pressKey(InputConstants.KEY_END);
        context.waitTicks(5);
        if (!context.computeOnClient(minecraft -> DebugHud.frozen())) throw new AssertionError("The freeze key did nothing");
        Scene.screenshotFrame(context, this, "spike-frozen");
        String before = texts(laid(context));
        // Frozen, the panel is drawn from what was laid out, as between two ticks: what drawing alone costs.
        context.runOnClient(minecraft -> Profile.Section.DEBUG_PANEL.cpu().reset());
        context.waitTicks(40);
        context.runOnClient(minecraft -> Scene.log("the panel's cost drawing alone (frozen): average "
                + Profile.millis(Profile.Section.DEBUG_PANEL.cpu().average()) + " ms a frame"));
        String after = texts(laid(context));
        if (!before.equals(after)) throw new AssertionError("The frozen panel changed:\n" + before + "\n" + after);
        context.getInput().pressKey(InputConstants.KEY_END);
        context.waitTicks(5);
        if (context.computeOnClient(minecraft -> DebugHud.frozen())) throw new AssertionError("The panel stayed frozen");
    }

    /** The reset key forgets the spikes, the frames and the sections' times. */
    private void reset(ClientGameTestContext context) {
        context.getInput().pressKey(InputConstants.KEY_HOME);
        context.waitTicks(3);
        String section = context.computeOnClient(minecraft -> I18n.get(Profile.Section.TICK_MOBS_CHOOSE.langKey()));
        String texts = texts(laid(context));
        Scene.log("after the reset: " + texts);
        if (texts.contains("1200.00")) throw new AssertionError("The reset key kept the spike: " + texts);
        long worst = context.computeOnClient(minecraft -> Profile.Section.TICK_MOBS_CHOOSE.cpu().worst(System.nanoTime()));
        if (worst >= 1_000_000_000L) throw new AssertionError("The reset key kept " + section + "'s worst time");
        Scene.screenshotFrame(context, this, "after-reset");
    }

    private static void page(ClientGameTestContext context) {
        context.getInput().pressKey(InputConstants.KEY_PAGEDOWN);
        context.waitTicks(3);
    }

    private static PanelLayout.Laid laid(ClientGameTestContext context) {
        PanelLayout.Laid laid = context.computeOnClient(minecraft -> DebugHud.lastLaid());
        if (laid == null) throw new AssertionError("The panel was never drawn");
        return laid;
    }

    private static String texts(PanelLayout.Laid laid) {
        StringBuilder out = new StringBuilder();
        for (PanelLayout.Op op : laid.ops()) if (!op.fill()) out.append(op.words()).append(" | ");
        return out.toString();
    }

    /** The panel's box and every text in it inside the GUI's size. */
    private static void checkInside(ClientGameTestContext context, String name) {
        context.runOnClient(minecraft -> {
            PanelLayout.Laid laid = DebugHud.lastLaid();
            int width = minecraft.getWindow().getGuiScaledWidth(), height = minecraft.getWindow().getGuiScaledHeight();
            if (laid == null) throw new AssertionError(name + ": the panel was never drawn");
            Scene.log(name + ": GUI " + width + "x" + height + ", panel to " + laid.right() + "x" + laid.bottom()
                    + ", " + laid.parts() + " parts on " + laid.name());
            for (PanelLayout.Op op : laid.ops()) {
                int right = op.fill() ? op.x() + op.width() : op.x() + minecraft.font.width(op.words());
                int bottom = op.fill() ? op.y() + op.height() : op.y() + minecraft.font.lineHeight;
                if (right > width || bottom > height) {
                    throw new AssertionError(name + ": " + (op.fill() ? "a fill" : op.words()) + " ends at " + right + "x" + bottom
                            + ", past the screen's " + width + "x" + height);
                }
            }
        });
    }
}
