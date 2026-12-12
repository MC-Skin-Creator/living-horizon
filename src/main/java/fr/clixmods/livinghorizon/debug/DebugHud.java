package fr.clixmods.livinghorizon.debug;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.ModVersion;
import fr.clixmods.livinghorizon.Stats;
import fr.clixmods.livinghorizon.compat.FarDepth;
import fr.clixmods.livinghorizon.compat.OcclusionQueries;
import fr.clixmods.livinghorizon.compat.LodWorld;
import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.debug.DebugMarks.Mark;
import fr.clixmods.livinghorizon.debug.panel.Panel;
import fr.clixmods.livinghorizon.debug.panel.PanelCanvas;
import fr.clixmods.livinghorizon.debug.panel.PanelLayout;
import fr.clixmods.livinghorizon.render.Occlusion;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
//? if >=1.21.9
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.world.entity.MobCategory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * The debug panel, top left, and the same lines in the F3 screen through the "Living Horizon"
 * debug option. The panel has pages (an overview of what became of every distant mob in the
 * last frame, in the colours of their boxes; the cost of each section; the spikes of the last
 * half minute; the optimisations) under a header every page shares: the frame rate, the frame
 * time and a graph of the last frames. {@link PanelLayout} fits it on the screen at any size
 * and GUI scale. Keys turn the pages and freeze it, to read a spike at leisure. Before 1.21.9
 * it also draws the depth view.
 */
public final class DebugHud {
    private static final int WHITE = DebugPages.WHITE, GREY = DebugPages.GREY, SLOW = DebugPages.SLOW, OFF = DebugPages.OFF;
    /** The numbers are read again this often: more often, they are a blur nobody can read. */
    private static final long REFRESH_NANOS = 100_000_000L;
    private static final FrameHistory HISTORY = new FrameHistory();
    private static final long[] SECTIONS = new long[Profile.Section.values().length];
    private static long lastFrame;
    private static int screen;
    private static boolean frozen;
    private static long frozenAt;
    private static @Nullable Panel panel;
    private static long builtAt;
    private static PanelLayout.@Nullable Laid laid;
    private static int laidWidth, laidHeight, laidScreen;
    private static @Nullable KeyMapping next, previous, freeze;

    private DebugHud() {
    }

    /** The keys that turn the pages back and forth and freeze the panel. */
    public static void keys(KeyMapping nextPage, KeyMapping previousPage, KeyMapping freezePanel) {
        next = nextPage;
        previous = previousPage;
        freeze = freezePanel;
    }

    /** Every tick: the panel's keys, which do nothing while it is off. */
    public static void tick() {
        if (next == null || previous == null || freeze == null) return;
        boolean on = FarConfig.get().debugHud;
        while (next.consumeClick()) if (on) turn(1);
        while (previous.consumeClick()) if (on) turn(-1);
        while (freeze.consumeClick()) if (on) freeze(!frozen);
    }

    private static void turn(int by) {
        screen += by;
        laid = null;
    }

    /** Freezes the panel as it is now, frame graph and spikes included, or lets it go on. */
    public static void freeze(boolean on) {
        frozen = on;
        frozenAt = System.nanoTime();
        panel = null;
    }

    public static boolean frozen() {
        return frozen;
    }

    /** A frame is over: its time and what each section cost in it go into the history, while the panel is on. */
    public static void frame() {
        long now = System.nanoTime();
        long since = now - lastFrame;
        lastFrame = now;
        if (frozen || !FarConfig.get().debugHud) return;
        Profile.Section[] sections = Profile.Section.values();
        for (int i = 0; i < sections.length; i++) SECTIONS[i] = sections[i].inFrame() ? sections[i].cpu().frameNanos() : 0;
        HISTORY.record(since, SECTIONS, now);
    }

    /** Where the panel was drawn last, for the game tests; null before it ever was. */
    public static PanelLayout.@Nullable Laid lastLaid() {
        return laid;
    }

    public static void draw(GuiGraphics graphics) {
        FarConfig config = FarConfig.get();
        Minecraft minecraft = Minecraft.getInstance();
        // From 1.21.9 the depth view is drawn when the GUI is (GuiRendererMixin): from 26.1 this
        // runs before the world is drawn, which would paint over it.
        //? if <1.21.9
        /*if (config.debugDepthView != 0) FarDepth.drawDebugView(config.debugDepthView);*/
        //? if >=1.20.2 {
        if (!config.debugHud || minecraft.player == null || minecraft.getDebugOverlay().showDebugScreen()) return;
        //?} else
        /*if (!config.debugHud || minecraft.player == null || minecraft.options.renderDebug) return;*/

        long started = Profile.begin(Profile.Section.DEBUG_PANEL);
        try {
            drawPanel(graphics, config, minecraft);
        } finally {
            Profile.end(Profile.Section.DEBUG_PANEL, started);
        }
    }

    private static void drawPanel(GuiGraphics graphics, FarConfig config, Minecraft minecraft) {
        PanelCanvas canvas = new GuiCanvas(graphics, minecraft.font);
        long now = System.nanoTime();
        if (panel == null || !frozen && now - builtAt > REFRESH_NANOS) {
            panel = build(config, minecraft, frozen ? frozenAt : now);
            builtAt = now;
            laid = null;
        }
        int width = minecraft.getWindow().getGuiScaledWidth(), height = minecraft.getWindow().getGuiScaledHeight();
        if (laid == null || laidWidth != width || laidHeight != height || laidScreen != screen) {
            laid = PanelLayout.lay(canvas, panel, width, height, screen);
            screen = laid.screen();
            laidWidth = width;
            laidHeight = height;
            laidScreen = screen;
        }
        laid.paint(canvas);
    }

    private static Panel build(FarConfig config, Minecraft minecraft, long now) {
        String[] keys = {name(previous), name(next), name(freeze)};
        return DebugPages.panel(I18n::get, readings(config, minecraft), HISTORY.summary(now),
                HISTORY.worst(now, DebugPages.SPIKES_SHOWN), HISTORY.graph(), keys, now, frozen);
    }

    private static String name(@Nullable KeyMapping key) {
        return key == null ? "?" : key.getTranslatedKeyMessage().getString();
    }

    /** What the game says the panel draws on. */
    private record GuiCanvas(GuiGraphics graphics, Font font) implements PanelCanvas {
        @Override
        public int lineHeight() {
            return font.lineHeight;
        }

        @Override
        public int width(String text) {
            return font.width(text);
        }

        @Override
        public void fill(int x, int y, int width, int height, int argb) {
            graphics.fill(x, y, x + width, y + height, argb);
        }

        @Override
        public void write(String text, int x, int y, int argb) {
            graphics.drawString(font, text, x, y, argb, true);
        }
    }

    /** The panel's lines for the F3 screen, where the "Living Horizon" debug option shows them. */
    static List<String> f3Lines() {
        List<String> out = new ArrayList<>();
        for (Panel.Row row : DebugPages.f3(I18n::get, readings(FarConfig.get(), Minecraft.getInstance()))) {
            out.add(nearest(row.colors()[0]) + row.cells()[0]);
        }
        out.add(nearest(WHITE) + I18n.get("livinghorizon.debug.hud.profile"));
        for (ProfileLines.Line line : ProfileLines.lines()) {
            out.add(nearest(line.severity() == 2 ? OFF : line.severity() == 1 ? SLOW : GREY) + line.content());
        }
        return out;
    }

    //? if <1.21.9 {
    /*/^* Before 1.21.9 the F3 screen has no options a mod can add: the switch is kept here. ^/
    private static boolean entry;
    *///?}

    /** Whether the "Living Horizon" option is on in the F3 debug options (F3 + F6). */
    public static boolean entryEnabled() {
        Minecraft minecraft = Minecraft.getInstance();
        //? if >=1.21.9 {
        return minecraft != null && minecraft.debugEntries.isCurrentlyEnabled(DebugHudEntry.ID);
        //?} else {
        /*return entry;
        *///?}
    }

    /** Turns the F3 debug option on or off, as the player would in the debug options. */
    public static void setEntry(boolean on) {
        //? if >=1.21.9 {
        Minecraft.getInstance().debugEntries.setStatus(DebugHudEntry.ID,
                on ? DebugScreenEntryStatus.IN_OVERLAY : DebugScreenEntryStatus.NEVER);
        //?} else {
        /*entry = on;
        *///?}
    }

    /**
     * The sixteen legacy colours, in code order. Written out: ChatFormatting stopped carrying
     * them in 26.2, and they have not changed since the codes were introduced.
     */
    private static final int[] LEGACY = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00,
            0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};

    /** The legacy colour code closest to an ARGB colour: F3 lines are plain strings. */
    private static String nearest(int argb) {
        int best = 15;
        long bestDistance = Long.MAX_VALUE;
        for (int code = 0; code < LEGACY.length; code++) {
            int rgb = LEGACY[code];
            long dr = ((argb >> 16) & 0xFF) - ((rgb >> 16) & 0xFF);
            long dg = ((argb >> 8) & 0xFF) - ((rgb >> 8) & 0xFF);
            long db = (argb & 0xFF) - (rgb & 0xFF);
            long distance = dr * dr + dg * dg + db * db;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = code;
            }
        }
        return "\u00a7" + Integer.toHexString(best);
    }

    /** What the panel shows besides the frames, read from the game. */
    private static DebugPages.Readings readings(FarConfig config, Minecraft minecraft) {
        MobMemory mobs = FarPlayerTracker.get().mobs();
        int waiting = 0, built = 0;
        for (MobMemory.Remembered mob : mobs.shown()) {
            if (mob.puppet() != null) built++;
            else if (mob.waiting()) waiting++;
        }
        int[] marks = new int[Mark.values().length];
        for (Mark mark : Mark.values()) marks[mark.ordinal()] = DebugMarks.count(mark);
        StringBuilder reach = new StringBuilder();
        for (Map.Entry<MobCategory, Double> entry : mobs.reach().entrySet()) {
            if (!reach.isEmpty()) reach.append(", ");
            reach.append(entry.getKey().getName()).append(' ').append(Math.round(entry.getValue())).append(" m");
        }
        boolean[] options = {config.optViewCulling, config.optTinyCulling, config.depthOcclusion, config.optLazyDepth,
                config.optDepthRegion, config.optParallelRead, config.optColumnCache, config.hideOccludedMobs, config.optOcclusionQueries,
                config.optDhFade, config.optVoxyShadows, config.optVoxyFog, config.optDhFog, config.optBackgroundBuild, config.optStillTiny, config.optFreezeHidden};
        return new DebugPages.Readings(ModVersion.get(), Stats.tickMillis(), Stats.extractMillis(), Stats.drawn(), Stats.skipped(),
                mobs.size(), mobs.shown().size(), built, waiting, mobs.live().size(), marks,
                FarDepth.state(), FarDepth.mergedLastFrame(), LodWorld.threads(), LodWorld.pending(), LodWorld.columnsKnown(),
                config.hideOccludedMobs, Occlusion.hiddenCount(), OcclusionQueries.state(),
                reach.isEmpty() ? "?" : reach.toString(), config.debugDepthView, options, ProfileLines.costs(),
                Allocation.kilobytesPerTick());
    }
}
