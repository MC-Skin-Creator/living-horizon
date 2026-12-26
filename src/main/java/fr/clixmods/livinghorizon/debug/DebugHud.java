package fr.clixmods.livinghorizon.debug;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.ModVersion;
import fr.clixmods.livinghorizon.Stats;
import fr.clixmods.livinghorizon.ambient.AmbientRenderer;
import fr.clixmods.livinghorizon.compat.terrain.depth.FarDepth;
import fr.clixmods.livinghorizon.compat.terrain.depth.OcclusionQueries;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.debug.DebugMarks.Mark;
import fr.clixmods.livinghorizon.debug.panel.Panel;
import fr.clixmods.livinghorizon.debug.panel.PanelCanvas;
import fr.clixmods.livinghorizon.debug.panel.PanelLayout;
import fr.clixmods.livinghorizon.render.FrameTarget;
import fr.clixmods.livinghorizon.render.GraphicsMemory;
import fr.clixmods.livinghorizon.render.Occlusion;
import fr.clixmods.livinghorizon.render.TargetFps;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.LiveTiles;
import fr.clixmods.livinghorizon.render.impostor.PolygonStats;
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
import java.util.Set;

import org.jspecify.annotations.Nullable;

/**
 * The debug panel, top left, and its lines in the F3 screen through the mod's debug options
 * ({@link DebugHudEntry}). The panel has a page for each {@link DebugTopic}, as F3 has an entry for
 * each, under a header every page shares: the frame rate, the frame time and a graph of the last
 * frames. It is read and laid out once a tick, the page shown alone, and {@link PanelLayout} fits it
 * on the screen at any size and GUI scale, under the lines the player keeps on without F3. Keys turn
 * the pages, freeze it, to read a spike at leisure, and reset what it measured. Like the rest of the
 * interface it goes with F1, and it gives its place to F3. Before 1.21.9 it also draws the depth view.
 */
public final class DebugHud {
    private static final FrameHistory HISTORY = new FrameHistory();
    private static final long[] SECTIONS = new long[Profile.Section.values().length];
    /** How many parts each page took when last laid out, to step back into the last one. */
    private static final int[] PARTS = new int[DebugTopic.values().length];
    private static long lastFrame;
    private static DebugTopic topic = DebugTopic.MOBS;
    private static int part;
    private static boolean frozen;
    private static long frozenAt;
    private static PanelLayout.@Nullable Laid laid;
    /** Read and laid out again once a tick, at most: drawn every frame from what was laid out. */
    private static boolean stale = true;
    private static int laidWidth, laidHeight, laidTop;
    /** How far down the lines kept on without F3 go, in GUI pixels, as they were last drawn: DebugOverlayMixin says. */
    private static int linesBottom;
    private static @Nullable KeyMapping next, previous, freeze, reset;

    private DebugHud() {
    }

    /** The keys that turn the pages back and forth, freeze the panel and reset what it measured. */
    public static void keys(KeyMapping nextPage, KeyMapping previousPage, KeyMapping freezePanel, KeyMapping resetPanel) {
        next = nextPage;
        previous = previousPage;
        freeze = freezePanel;
        reset = resetPanel;
    }

    /** Every tick: the panel's keys, which do nothing while it is off. */
    public static void tick() {
        if (next == null || previous == null || freeze == null || reset == null) return;
        boolean on = FarConfig.get().debugHud;
        while (next.consumeClick()) if (on) turn(1);
        while (previous.consumeClick()) if (on) turn(-1);
        while (freeze.consumeClick()) if (on) freeze(!frozen);
        while (reset.consumeClick()) if (on) reset();
        stale = true;
    }

    /** The next part of the page, or the next page; back, the last part of the page before. */
    private static void turn(int by) {
        int parts = Math.max(1, PARTS[topic.ordinal()]);
        if (by > 0) {
            if (part + 1 < parts) {
                part++;
            } else {
                topic = topic.turn(1);
                part = 0;
            }
        } else if (part > 0) {
            part--;
        } else {
            topic = topic.turn(-1);
            part = Math.max(1, PARTS[topic.ordinal()]) - 1;
        }
        laid = null;
    }

    /** Freezes the panel as it is now, frame graph and spikes included, or lets it go on. */
    public static void freeze(boolean on) {
        frozen = on;
        frozenAt = System.nanoTime();
        laid = null;
    }

    public static boolean frozen() {
        return frozen;
    }

    /**
     * Forgets what was measured so far: the frames, the spikes, and every section's times, for
     * the panel, the F3 screen and the command alike. A frozen panel goes on.
     */
    public static void reset() {
        HISTORY.clear();
        for (Profile.Section section : Profile.Section.values()) {
            section.cpu().reset();
            section.gpuTime().reset();
        }
        frozen = false;
        laid = null;
    }

    /** Whether something shows the frames measured: the panel, the spikes in F3, the performance log. */
    private static boolean measuring() {
        return FarConfig.get().debugHud || PerfLog.ON || entryShown(DebugTopic.SPIKES);
    }

    /** A frame is over: its time and what each section cost in it go into the history, while something shows them. */
    public static void frame() {
        long now = System.nanoTime();
        long since = now - lastFrame;
        lastFrame = now;
        if (frozen || !measuring()) return;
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
        if (!config.debugHud || minecraft.player == null || hidden(minecraft) || f3Open(minecraft)) return;

        long started = Profile.begin(Profile.Section.DEBUG_PANEL);
        try {
            drawPanel(graphics, config, minecraft);
        } finally {
            Profile.end(Profile.Section.DEBUG_PANEL, started);
        }
    }

    /** Whether the player hid the interface (F1). */
    private static boolean hidden(Minecraft minecraft) {
        //? if >=26.2 {
        /*return minecraft.gui.hud.isHidden();
        *///?} else
        return minecraft.options.hideGui;
    }

    /**
     * Whether the F3 screen itself is open. From 1.21.9 the game's {@code showDebugScreen} is no answer:
     * it says yes as soon as one line is kept on without F3 (F3 + F6), and the panel was then hidden for
     * good, seen with the interface hidden alone.
     */
    private static boolean f3Open(Minecraft minecraft) {
        //? if >=1.21.11 {
        return minecraft.debugEntries.isOverlayVisible();
        //?} elif >=1.21.9 {
        /*return minecraft.debugEntries.isF3Visible();
        *///?} elif >=1.20.2 {
        /*return minecraft.getDebugOverlay().showDebugScreen();
        *///?} else
        /*return minecraft.options.renderDebug;*/
    }

    /** The game wrote debug lines down to {@code bottom}, in GUI pixels; 0 as it starts a frame's. */
    public static void debugLines(int bottom) {
        linesBottom = bottom == 0 ? 0 : Math.max(linesBottom, bottom);
    }

    /** Where the panel starts: under the lines the player keeps on without F3, but on half the screen at least. */
    private static int top(Minecraft minecraft, int height) {
        //? if >=1.21.9 {
        // None on: the game does not draw them at all, and does not say so.
        if (minecraft.debugEntries.getCurrentlyEnabled().isEmpty()) return 0;
        //?}
        return Math.min(linesBottom, height / 2);
    }

    /**
     * Read and laid out once a tick, the page shown alone, and drawn every frame from that; at a
     * hundred frames a second and more, reading and laying it out every frame cost more than
     * drawing it. Frozen, it is drawn as it was until it is let go or another page is asked for.
     */
    private static void drawPanel(GuiGraphics graphics, FarConfig config, Minecraft minecraft) {
        PanelCanvas canvas = new GuiCanvas(graphics, minecraft.font);
        int width = minecraft.getWindow().getGuiScaledWidth(), height = minecraft.getWindow().getGuiScaledHeight();
        int top = top(minecraft, height);
        if (laid == null || !frozen && stale || width != laidWidth || height != laidHeight || top != laidTop) {
            long now = frozen ? frozenAt : System.nanoTime();
            String[] keys = {name(previous), name(next), name(freeze), name(reset)};
            Panel panel = DebugPages.panel(I18n::get, facts(config, topic, now), HISTORY.graph(), keys, frozen, topic);
            laid = PanelLayout.lay(canvas, panel, width, height, top, topic.ordinal(), part);
            part = laid.part();
            PARTS[topic.ordinal()] = laid.parts();
            laidWidth = width;
            laidHeight = height;
            laidTop = top;
            stale = false;
        }
        laid.paint(canvas);
    }

    private static String name(@Nullable KeyMapping key) {
        return key == null ? "?" : key.getTranslatedKeyMessage().getString();
    }

    /** Text widths already measured: the labels come back every frame, and the game's font measures glyph by glyph. */
    private static final java.util.HashMap<String, Integer> WIDTHS = new java.util.HashMap<>();
    private static @Nullable Font widthsFont;
    private static long widthsAt;

    /** What the game says the panel draws on. */
    private record GuiCanvas(GuiGraphics graphics, Font font) implements PanelCanvas {
        @Override
        public int lineHeight() {
            return font.lineHeight;
        }

        @Override
        public int width(String text) {
            // Forgotten once a second, or with another font: a language or a resource pack changes the widths.
            long now = System.nanoTime();
            if (font != widthsFont || now - widthsAt > 1_000_000_000L || WIDTHS.size() > 4096) {
                WIDTHS.clear();
                widthsFont = font;
                widthsAt = now;
            }
            Integer known = WIDTHS.get(text);
            if (known != null) return known;
            int width = font.width(text);
            WIDTHS.put(text, width);
            return width;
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

    /** A subject in plain lines, in legacy colour codes, for its F3 entry: F3 lines are plain strings. */
    static List<String> lines(DebugTopic topic) {
        List<String> out = new ArrayList<>();
        DebugPages.Facts facts = facts(FarConfig.get(), topic, System.nanoTime());
        for (Panel.Row row : topic.lines(I18n::get, facts)) out.add(f3(row));
        return out;
    }

    /** Every subject in plain lines, for the performance log. */
    static List<String> lines() {
        List<String> out = new ArrayList<>();
        for (DebugTopic topic : DebugTopic.values()) out.addAll(lines(topic));
        return out;
    }

    /** A row's cells side by side, each in its colour. */
    private static String f3(Panel.Row row) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < row.cells().length; i++) {
            if (row.cells()[i].isEmpty()) continue;
            // A label and its count close together, two of them apart.
            if (!line.isEmpty()) line.append(row.cells().length == 4 && i % 2 == 1 ? " " : "    ");
            line.append(nearest(row.colors()[Math.min(i, row.colors().length - 1)])).append(row.cells()[i]);
        }
        return line.toString();
    }

    /** Whether a subject's entry shows in the F3 screen now: never before 1.21.9, whose F3 a mod cannot add to. */
    public static boolean entryShown(DebugTopic topic) {
        //? if >=1.21.9 {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft != null && minecraft.debugEntries.isCurrentlyEnabled(DebugHudEntry.of(topic).id);
        //?} else
        /*return false;*/
    }

    /**
     * Turns the mod's F3 entries on, all of them, as the player would in the debug options, or back to
     * how they are before the player chooses.
     */
    public static void setEntries(boolean on) {
        //? if >=1.21.9 {
        for (DebugHudEntry entry : DebugHudEntry.ALL) {
            Minecraft.getInstance().debugEntries.setStatus(entry.id, on || entry.topic.shownFromTheStart()
                    ? DebugScreenEntryStatus.IN_OVERLAY : DebugScreenEntryStatus.NEVER);
        }
        //?}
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

    /** What a subject shows, read from the game: nothing it does not ask for ({@link DebugTopic#reads}). */
    private static DebugPages.Facts facts(FarConfig config, DebugTopic topic, long now) {
        return new DebugPages.Facts(readings(config, topic.reads()), HISTORY.summary(now),
                topic.reads().contains(DebugTopic.Reads.SPIKES) ? HISTORY.worst(now, DebugPages.SPIKES_SHOWN) : List.of(), now);
    }

    private static DebugPages.Readings readings(FarConfig config, Set<DebugTopic.Reads> reads) {
        boolean[] options = {config.optViewCulling, config.optTinyCulling, config.depthOcclusion, config.optLazyDepth,
                config.optDepthRegion, config.optParallelRead, config.optColumnCache, config.hideOccludedMobs, config.optOcclusionQueries,
                config.optDhFade, config.optVoxyShadows, config.optVoxyFog, config.optDhFog, config.optBackgroundBuild, config.optStillTiny, config.optFreezeHidden};
        int[] marks = new int[Mark.values().length];
        boolean costs = reads.contains(DebugTopic.Reads.COSTS);
        List<ProfileLines.Cost> sections = costs ? ProfileLines.costs() : List.of();
        double allocated = costs ? Allocation.kilobytesPerTick() : -1;
        DebugPages.Pictures pictures = reads.contains(DebugTopic.Reads.PICTURES) ? pictures(config) : DebugPages.Pictures.NONE;
        if (!reads.contains(DebugTopic.Reads.STATE)) {
            return new DebugPages.Readings(ModVersion.get(), "", "", 0, 0, 0, 0, 0, 0, 0, marks, "", false, 0, 0, 0,
                    false, 0, "", "", config.debugDepthView, options, sections, allocated, pictures,
                    DebugPages.Target.OFF);
        }
        MobMemory mobs = FarPlayerTracker.get().mobs();
        int waiting = 0, built = 0;
        for (MobMemory.Remembered mob : mobs.shown()) {
            if (mob.puppet() != null) built++;
            else if (mob.waiting()) waiting++;
        }
        for (Mark mark : Mark.values()) marks[mark.ordinal()] = DebugMarks.count(mark);
        StringBuilder reach = new StringBuilder();
        for (Map.Entry<MobCategory, Double> entry : mobs.reach().entrySet()) {
            if (!reach.isEmpty()) reach.append(", ");
            reach.append(entry.getKey().getName()).append(' ').append(Math.round(entry.getValue())).append(" m");
        }
        return new DebugPages.Readings(ModVersion.get(), Stats.tickMillis(), Stats.extractMillis(), Stats.drawn(), Stats.skipped(),
                mobs.size(), mobs.shown().size(), built, waiting, mobs.live().size(), marks,
                FarDepth.state(), FarDepth.mergedLastFrame(), FarWorld.threads(), FarWorld.pending(), FarWorld.columnsKnown(),
                config.hideOccludedMobs, Occlusion.hiddenCount(), OcclusionQueries.state(),
                reach.isEmpty() ? "?" : reach.toString(), config.debugDepthView, options, sections, allocated,
                pictures, target(config));
    }

    private static DebugPages.Target target(FarConfig config) {
        if (!config.targetFpsOn) return DebugPages.Target.OFF;
        int mobs = TargetFps.most(config, true, FarConfig.UNLIMITED_MOBS);
        return new DebugPages.Target(config.targetFps, TargetFps.fps(), TargetFps.step(),
                TargetFps.state() == FrameTarget.State.ELSEWHERE, mobs, TargetFps.mobDistance(config),
                TargetFps.pictureDistance(config), TargetFps.birdDensity(config), TargetFps.costMillis(), TargetFps.frameMillis());
    }

    /** What is drawn in place of the mobs, and the video memory it takes. On the render thread. */
    private static DebugPages.Pictures pictures(FarConfig config) {
        return new DebugPages.Pictures(PolygonStats.polygons(), PolygonStats.triangles(), PolygonStats.models(),
                PolygonStats.modelPolygons(), PolygonStats.impostors(), config.skyBirds, AmbientRenderer.drawn(),
                AmbientRenderer.asModels(), AmbientRenderer.asPictures(),
                config.anyDistant() && config.anyImpostors() || config.birdImpostors(), ImpostorAtlas.failed(),
                ImpostorAtlas.sheets(), ImpostorAtlas.waiting(), ImpostorAtlas.videoMemory(), ImpostorAtlas.memoryLimit(false),
                ImpostorAtlas.memoryLimit(true), LiveTiles.size(), LiveTiles.used(), GraphicsMemory.read(),
                GraphicsMemory.forecast());
    }
}
