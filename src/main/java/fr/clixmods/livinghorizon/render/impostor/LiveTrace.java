package fr.clixmods.livinghorizon.render.impostor;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * What became of each figure pictured under a shader pack, frame by frame: drawn from its live tile
 * ({@link LiveTiles}), as its model because its tile was not ready (and why), as nothing, or another
 * way; and the blinks that follow, a figure whose look changes for a frame or a few and comes back.
 * For the {@code liveflicker} game test: off unless a test turns it on, and nothing it counts changes
 * what is drawn. Asks the game nothing: the callers hand it what they know.
 */
public final class LiveTrace {
    /** Whether figures are traced: set by a game test. */
    public static volatile boolean on;

    /** Who is drawing the figures being traced now: set by {@code GhostRenderer} before each kind. */
    public static int caller;
    public static final int OTHER = 0, PLAYER = 1, RESTING = 2, COPY = 3, UNSEEN = 4, FORCED = 5;
    private static final String[] CALLERS = {"other", "player", "resting", "copy", "unseen", "forced"};

    /** Frames a blink lasts at most: longer, the figure changed look. */
    public static final int MAX_GAP = 10;
    /** The same, as the test running now counts them. */
    public static int maxGap = MAX_GAP;

    /** What a figure was drawn as in a frame. */
    public enum Outcome {
        /** From its live tile. */
        LIVE,
        /** Its model, drawn by the code that asked for its picture. */
        MODEL,
        /** Nothing at all. */
        NOTHING,
        /** The octahedral frame nearest the camera, as a classic picture: the way of a pack without live tiles. */
        NEAREST,
        /** The mod's octahedral shader on screen: the way without a pack. */
        SHADED,
        /** A classic picture. */
        CLASSIC,
        /** Not looked at this frame: out of view, hidden, over the void, or not reached. */
        ABSENT;

        boolean pictured() {
            return this == LIVE || this == NEAREST || this == SHADED || this == CLASSIC;
        }
    }

    /** Why. */
    public enum Cause {
        NONE,
        /** A first tile, the figure new to its tiles. */
        NEW,
        /** A first tile, the figure's entity another: a copy and its real mob handing over, a copy made again. */
        ENTITY_CHANGED,
        /** A first tile, the same entity whose picture state was made again (back past a threshold, forgotten). */
        SHOWN_REMADE,
        /** A first tile, the texture full for it the frame before. */
        AFTER_FULL,
        /** A new tile of another size. */
        RESIZED,
        /** Its tile given back while it still held it: to make room for another. */
        TAKEN,
        /** Its tile kept, not drawn last frame. */
        STALE,
        /** No tile free. */
        FULL,
        /** Inside the thresholds: its model, as without live tiles. */
        THRESHOLD,
        /** Its picture on its way: nothing meanwhile, as without live tiles. */
        AWAITED,
        /** No picture can show it: its model. */
        UNBAKED,
        /** A sheet baked for the other shader, left out by the submission. */
        OTHER_SHEET,
        /** Left to the mod by the game, but no picture was looked for. */
        NOT_PICTURED,
        /** Not looked at: out of view or too small. */
        OUTSIDE,
        /** Not looked at: behind terrain. */
        HIDDEN,
        /** Not looked at: over the void. */
        VOID,
        /** Not looked at, no reason given. */
        UNREACHED,
        /** Drawn by the game itself this frame: not left to the mod, or left only by another pass (a shader pack's shadows). */
        GAME
    }

    /** One figure's look changing for a frame or a few, and back. */
    public record Blink(long frame, UUID id, String kind, String caller, Outcome steady, Outcome shown, Cause cause,
                        int length, String sequence, double distance, double pixels, double x, double y, boolean onScreen) {
        public String describe() {
            return String.format(Locale.ROOT, "frame %d %s %s %s (%s) %s for %d: %s; %.0f blocks, %.0f px, at %.0f,%.0f%s",
                    frame, kind, id.toString().substring(0, 8), caller, steady, shown, length, sequence, distance, pixels,
                    x, y, onScreen ? "" : " off screen");
        }
    }

    /** A figure on screen whose look changed this frame, from its steady one: maybe the start of a blink. */
    public record Change(long frame, UUID id, String kind, String caller, Outcome shown, Cause cause, double x, double y,
                         double pixels) {
    }

    private static final class Track {
        final UUID id;
        String kind = "?";
        int caller;
        @Nullable Object entity, owner;
        /** This frame's outcome and cause, null until traced this frame; why it was not looked at. */
        @Nullable Outcome outcome;
        Cause cause = Cause.NONE;
        @Nullable Cause absent;
        /** Where it was last traced: blocks, pixels across, on screen. */
        double distance, pixels, x, y;
        boolean onScreen;
        boolean lastFull;
        long lastSeen;
        /** The look it keeps, the frames it has not shown it, and what it showed instead. */
        @Nullable Outcome steady;
        int gap;
        @Nullable Outcome gapOutcome;
        Cause gapCause = Cause.NONE;
        double gapDistance, gapPixels, gapX, gapY;
        boolean gapOnScreen;
        int gapCaller;
        long gapStart;
        /** Why it was first not looked at, for a gap of such frames alone. */
        Cause gapAbsent = Cause.UNREACHED;
        /** Frames in a row drawn as a model or nothing for a reason of the trace's, and the first of them. */
        int run;
        Outcome runOutcome = Outcome.MODEL;
        Cause runCause = Cause.NONE;
        boolean runOnScreen;
        final StringBuilder sequence = new StringBuilder();

        Track(UUID id) {
            this.id = id;
        }
    }

    private static final Map<UUID, Track> TRACKS = new HashMap<>();
    /** Whether the world is being extracted now; the mobs the game left to the mod while it was. */
    private static boolean extracting;
    private static final java.util.Set<UUID> LEFT = new java.util.HashSet<>();
    /** Figure frames drawn twice, as the game's model and as a picture. */
    private static long drawnTwice;
    private static long frame;

    /** The view, for where a figure is on screen. */
    private static double lookX, lookY = 0, lookZ = 1, focal = 1, width = 1, height = 1;

    /** Figure frames by outcome and cause; blinks by what they showed, cause and whether on screen. */
    private static final long[][] FRAMES = new long[Outcome.values().length][Cause.values().length];
    /** Figure frames by who drew them and outcome. */
    private static final long[][] BY_CALLER = new long[CALLERS.length][Outcome.values().length];
    private static final long[][][] BLINKS = new long[Outcome.values().length][Cause.values().length][2];
    private static final long[] LONG_GAPS = new long[Cause.values().length];
    /** Figure frames on screen by outcome and cause. */
    private static final long[][] FRAMES_SEEN = new long[Outcome.values().length][Cause.values().length];
    /**
     * Spells of a few frames (up to {@link #maxGap}) drawn as a model or nothing, whatever came before
     * and after (the game's model, a picture, nothing): by what they showed, their first cause and
     * whether on screen. A blink is one of them between two frames of the same look.
     */
    private static final long[][][] SPELLS = new long[Outcome.values().length][Cause.values().length][2];
    private static final List<Blink> EVENTS = new ArrayList<>();
    private static final List<Change> CHANGES = new ArrayList<>();
    private static final List<Change> CHANGES_SEEN = new ArrayList<>();
    private static long frames, liveClaimsOnScreen, liveClaimsOffScreen, maxUsed, fullFrames, changedLooks;
    /** Tiles claimed this frame; tiles held by nobody who claimed this frame, most and in all. */
    private static int claimsThisFrame;
    private static long idleMost, idleSum;
    /** The spells on screen, a few, for the log. */
    private static final List<String> SPELL_EVENTS = new ArrayList<>();
    /** Tiles shown with another sheet than they were drawn with, those of another size, and the largest ratio. */
    private static long sheetSwapped, sheetRescaled;
    private static double worstRescale = 1;
    /** Tiles drawn from a sheet whose rows were written over since the world was extracted, or cleared. */
    private static long rowsOverwritten, rowsCleared;
    /** GUI passes since the last extraction; extractions by the GUI passes before them (0, 1, 2, 3 or more). */
    private static int guiSinceExtraction;
    private static final long[] GUI_PASSES = new long[4];
    /** GUI passes drawing tiles with no extraction since the last one: the boards of a world left. */
    private static long staleGuiDraws, staleGuiPasses;
    /** Frames the live tiles were off, and how often they turned on or off. */
    private static long liveOffFrames, liveSwitches;
    private static boolean liveWas = true;
    private static long freedIdle0, freedUnclaimed0;

    /** The rows written since the world was extracted: index, run, sheet. */
    private static final List<Object[]> WRITES = new ArrayList<>();
    private static boolean cleared;
    /** The sheet each slot was last drawn from. */
    private static final Map<Integer, ImpostorAtlas.Sheet> SLOT_SHEETS = new HashMap<>();

    private LiveTrace() {
    }

    /** The view this frame: where the camera looks, its focal length and the screen, in pixels. */
    public static void view(double x, double y, double z, double pixelsPerRadian, int screenWidth, int screenHeight) {
        lookX = x;
        lookY = y;
        lookZ = z;
        focal = pixelsPerRadian;
        width = screenWidth;
        height = screenHeight;
    }

    private static Track track(UUID id) {
        return TRACKS.computeIfAbsent(id, Track::new);
    }

    /**
     * A figure pictured this frame ({@code GhostRenderer.picture}): its tile {@code live} (-1 for none),
     * the tile it is drawn from ({@code from}: its own or the one it took over from, -1 for none), and
     * whether it took the live tiles' way ({@code claimed}); {@code model}, its model drawn until its tile is.
     */
    public static void figure(UUID id, String kind, Object entity, Object owner, boolean claimed, boolean model, int live, int from,
                              ImpostorAtlas.Sheet sheet, boolean shaderSheets, double ax, double ay, double az,
                              double distance, double pixels) {
        Track t = track(id);
        locate(t, kind, ax, ay, az, distance, pixels);
        if (claimed) {
            if (live >= 0) claimsThisFrame++;
            if (t.onScreen) liveClaimsOnScreen++;
            else liveClaimsOffScreen++;
            if (live < 0) {
                set(t, Outcome.NOTHING, Cause.FULL);
            } else if (from >= 0) {
                set(t, Outcome.LIVE, Cause.NONE);
                ImpostorAtlas.Sheet drawnWith = SLOT_SHEETS.get(from);
                if (drawnWith != null && drawnWith != sheet) {
                    sheetSwapped++;
                    double ratio = sheet.worldSize() / drawnWith.worldSize();
                    if (Math.abs(ratio - 1) > 0.01) {
                        sheetRescaled++;
                        if (Math.abs(Math.log(ratio)) > Math.abs(Math.log(worstRescale))) worstRescale = ratio;
                    }
                }
            } else {
                set(t, model ? Outcome.MODEL : Outcome.NOTHING, notReady(t, entity, owner));
            }
        } else if (sheet.octahedral() && sheet.forShader() != shaderSheets) {
            set(t, Outcome.NOTHING, Cause.OTHER_SHEET);
        } else if (sheet.octahedral()) {
            set(t, sheet.forShader() ? Outcome.SHADED : Outcome.NEAREST, Cause.NONE);
        } else {
            set(t, Outcome.CLASSIC, Cause.NONE);
        }
        t.lastFull = claimed && live < 0;
        t.entity = entity;
        t.owner = owner;
    }

    private static Cause notReady(Track t, Object entity, Object owner) {
        LiveSlots slots = LiveTiles.slots();
        switch (slots.lastClaim) {
            case LiveSlots.KEPT:
            case LiveSlots.CROWDED:
                return Cause.STALE;
            case LiveSlots.RESIZED:
                return Cause.RESIZED;
            case LiveSlots.TAKEN:
                return Cause.TAKEN;
            default:
                break;
        }
        boolean recent = frame - t.lastSeen <= maxGap;
        if (recent && t.owner != null && t.owner != owner) return t.entity != entity ? Cause.ENTITY_CHANGED : Cause.SHOWN_REMADE;
        if (recent && t.lastFull) return Cause.AFTER_FULL;
        return Cause.NEW;
    }

    /** A figure not pictured this frame though its picture was asked for: a model, or nothing. */
    public static void unpictured(UUID id, String kind, Object entity, Cause cause, Outcome outcome, double ax, double ay,
                                  double az, double distance, double pixels) {
        Track t = track(id);
        locate(t, kind, ax, ay, az, distance, pixels);
        set(t, outcome, cause);
        t.lastFull = false;
        t.entity = entity;
    }

    /** The world's extraction starts: the mobs the game leaves to the mod from now on are this frame's. */
    public static void beginExtraction() {
        extracting = true;
        LEFT.clear();
    }

    /** The game leaves a mob to the mod ({@code GhostRenderer.leftToMod}). */
    public static void leftToMod(UUID id) {
        if (extracting) LEFT.add(id);
    }

    /**
     * A mob left to the mod, pictured or not ({@code GhostRenderer.forced}): not pictured, its model is
     * drawn by the mod. Unless the game drew it itself this frame: it was left to the mod by another pass only.
     */
    public static void forced(UUID id, String kind, boolean pictured) {
        Track t = track(id);
        t.caller = FORCED;
        t.kind = kind;
        if (!LEFT.contains(id)) {
            if (t.outcome == Outcome.LIVE || t.outcome == Outcome.NEAREST || t.outcome == Outcome.SHADED
                    || t.outcome == Outcome.CLASSIC) {
                drawnTwice++;
            } else {
                t.outcome = null;
                t.absent = Cause.GAME;
            }
            return;
        }
        if (pictured) return;
        if (t.outcome == null) set(t, Outcome.MODEL, Cause.NOT_PICTURED);
    }

    /**
     * Why the game did not leave a mob to the mod while the world was extracted: drawn by the game
     * itself ({@link Cause#GAME}).
     */
    public static void notLeft(UUID id, Cause why) {
        if (!extracting) return;
        Track t = TRACKS.get(id);
        if (t != null && t.outcome == null) t.absent = why;
    }

    /** A figure known to the trace, not looked at this frame, and why. */
    public static void absent(UUID id, Cause why) {
        Track t = TRACKS.get(id);
        if (t != null && t.outcome == null) t.absent = why;
    }

    private static void set(Track t, Outcome outcome, Cause cause) {
        t.outcome = outcome;
        t.cause = cause;
        t.caller = caller;
    }

    private static void locate(Track t, String kind, double ax, double ay, double az, double distance, double pixels) {
        t.kind = kind;
        t.distance = distance;
        t.pixels = pixels;
        double ahead = ax * lookX + ay * lookY + az * lookZ;
        // Right along the ground, square to the look; up square to both.
        double rx = -lookZ, rz = lookX, r = Math.sqrt(rx * rx + rz * rz);
        if (r < 1e-6) {
            rx = 1;
            rz = 0;
        } else {
            rx /= r;
            rz /= r;
        }
        double ux = -rz * lookY, uy = rz * lookX - rx * lookZ, uz = rx * lookY;
        if (ahead > 1e-3) {
            t.x = width / 2 + (ax * rx + az * rz) / ahead * focal;
            t.y = height / 2 - (ax * ux + ay * uy + az * uz) / ahead * focal;
        } else {
            t.x = t.y = -1;
        }
        double half = pixels / 2;
        t.onScreen = ahead > 1e-3 && t.x + half >= 0 && t.x - half <= width && t.y + half >= 0 && t.y - half <= height;
    }

    /** The tile of {@code slot} drawn this frame from {@code sheet}, in the GUI pass. */
    static void tileDrawn(int slot, ImpostorAtlas.Sheet sheet) {
        SLOT_SHEETS.put(slot, sheet);
        if (cleared) {
            rowsCleared++;
            return;
        }
        int from = sheet.index(), to = from + sheet.tall();
        for (Object[] write : WRITES) {
            int start = (int) write[0], end = start + (int) write[1];
            if (write[2] != sheet && start < to && from < end) {
                rowsOverwritten++;
                return;
            }
        }
    }

    /** A sheet written into its rows ({@code SheetAllocator.put}). */
    static void rowsWritten(ImpostorAtlas.Sheet sheet) {
        WRITES.add(new Object[]{sheet.index(), sheet.tall(), sheet});
    }

    /** Every page given back ({@code SheetAllocator.clear}). */
    static void rowsCleared() {
        cleared = true;
    }

    /** A GUI pass, and how many tiles it drew. */
    static void guiPass(int drawn) {
        guiSinceExtraction++;
        if (guiSinceExtraction > 1 && drawn > 0) {
            staleGuiDraws += drawn;
            staleGuiPasses++;
        }
    }

    /** The world is extracted: this frame's figures are all traced. */
    public static void endFrame(boolean live, int used) {
        extracting = false;
        GUI_PASSES[Math.min(guiSinceExtraction, GUI_PASSES.length - 1)]++;
        guiSinceExtraction = 0;
        WRITES.clear();
        cleared = false;
        frames++;
        if (!live) liveOffFrames++;
        if (live != liveWas) liveSwitches++;
        liveWas = live;
        maxUsed = Math.max(maxUsed, used);
        int idle = Math.max(0, used - claimsThisFrame);
        idleMost = Math.max(idleMost, idle);
        idleSum += idle;
        claimsThisFrame = 0;
        CHANGES.clear();
        boolean full = false;
        for (Iterator<Track> all = TRACKS.values().iterator(); all.hasNext(); ) {
            Track t = all.next();
            Outcome outcome = t.outcome;
            Cause cause = t.cause;
            if (outcome == null) {
                outcome = Outcome.ABSENT;
                cause = t.absent != null ? t.absent : Cause.UNREACHED;
            } else {
                t.lastSeen = frame;
            }
            if (cause == Cause.FULL) full = true;
            if (frame - t.lastSeen <= maxGap) {
                FRAMES[outcome.ordinal()][cause.ordinal()]++;
                if (t.onScreen && outcome != Outcome.ABSENT) FRAMES_SEEN[outcome.ordinal()][cause.ordinal()]++;
                BY_CALLER[t.caller][outcome.ordinal()]++;
            }
            spell(t, outcome, cause);
            step(t, outcome, cause);
            t.outcome = null;
            t.absent = null;
            if (frame - t.lastSeen > 1200) all.remove();
        }
        if (full) fullFrames++;
        CHANGES_SEEN.addAll(CHANGES);
        frame++;
    }

    private static void spell(Track t, Outcome outcome, Cause cause) {
        boolean drawnOtherwise = (outcome == Outcome.MODEL || outcome == Outcome.NOTHING) && cause != Cause.THRESHOLD
                || outcome == Outcome.NOTHING;
        if (drawnOtherwise) {
            if (t.run == 0) {
                t.runOutcome = outcome;
                t.runCause = cause;
                t.runOnScreen = t.onScreen;
            }
            t.run++;
            return;
        }
        if (t.run > 0 && t.run <= maxGap && t.runOnScreen && SPELL_EVENTS.size() < 400) {
            SPELL_EVENTS.add(String.format(Locale.ROOT, "frame %d %s %s %s %s/%s for %d, then %s; %.1f blocks, %.0f px",
                    frame - t.run, t.kind, t.id.toString().substring(0, 8), CALLERS[t.caller],
                    t.runOutcome.name().toLowerCase(Locale.ROOT), t.runCause.name().toLowerCase(Locale.ROOT), t.run,
                    outcome.name().toLowerCase(Locale.ROOT), t.distance, t.pixels));
        }
        if (t.run > 0 && t.run <= maxGap) SPELLS[t.runOutcome.ordinal()][t.runCause.ordinal()][t.runOnScreen ? 1 : 0]++;
        t.run = 0;
    }

    private static void step(Track t, Outcome outcome, Cause cause) {
        if (t.steady == null) {
            if (outcome.pictured()) t.steady = outcome;
            return;
        }
        if (outcome == t.steady) {
            if (t.gap > 0) {
                if (t.gap <= maxGap) blink(t);
                else LONG_GAPS[t.gapCause.ordinal()]++;
            }
            t.gap = 0;
            t.gapOutcome = null;
            t.gapCause = Cause.NONE;
            t.sequence.setLength(0);
            return;
        }
        if (t.gap == 0) {
            t.gapStart = frame;
            t.gapAbsent = outcome == Outcome.ABSENT ? cause : Cause.UNREACHED;
        }
        t.gap++;
        if (t.gap <= maxGap + 1) {
            if (t.sequence.length() > 0) t.sequence.append(' ');
            t.sequence.append(outcome.name().toLowerCase(Locale.ROOT));
            if (cause != Cause.NONE) t.sequence.append('/').append(cause.name().toLowerCase(Locale.ROOT));
        }
        if (t.gapOutcome == null && outcome != Outcome.ABSENT) {
            t.gapOutcome = outcome;
            t.gapCause = cause;
            t.gapDistance = t.distance;
            t.gapPixels = t.pixels;
            t.gapX = t.x;
            t.gapY = t.y;
            t.gapOnScreen = t.onScreen;
            t.gapCaller = t.caller;
            if (t.onScreen) CHANGES.add(new Change(frame, t.id, t.kind, CALLERS[t.caller], outcome, cause, t.x, t.y, t.pixels));
        }
        if (t.gap > maxGap && outcome.pictured()) {
            // Another look for good: not a blink.
            changedLooks++;
            LONG_GAPS[t.gapCause.ordinal()]++;
            t.steady = outcome;
            t.gap = 0;
            t.gapOutcome = null;
            t.gapCause = Cause.NONE;
            t.sequence.setLength(0);
        } else if (t.gap > 1200) {
            t.steady = null;
            t.gap = 0;
            t.sequence.setLength(0);
        }
    }

    private static void blink(Track t) {
        Outcome shown = t.gapOutcome != null ? t.gapOutcome : Outcome.ABSENT;
        Cause cause = t.gapOutcome != null ? t.gapCause : t.gapAbsent;
        BLINKS[shown.ordinal()][cause.ordinal()][t.gapOnScreen || t.gapOutcome == null && t.onScreen ? 1 : 0]++;
        if (EVENTS.size() < 5000) {
            boolean seen = t.gapOutcome != null ? t.gapOnScreen : t.onScreen;
            EVENTS.add(new Blink(t.gapStart, t.id, t.kind, CALLERS[t.gapOutcome != null ? t.gapCaller : t.caller], t.steady,
                    shown, cause, t.gap, t.sequence.toString(), t.gapOutcome != null ? t.gapDistance : t.distance,
                    t.gapOutcome != null ? t.gapPixels : t.pixels, t.gapOutcome != null ? t.gapX : t.x,
                    t.gapOutcome != null ? t.gapY : t.y, seen));
        }
    }

    /** Extractions traced so far: the number of the next frame. */
    public static long frame() {
        return frame;
    }

    /**
     * The figures on screen whose look changed from their steady one since the last call, frame by frame:
     * the first frame of what may be a blink, for the test to take screenshots around.
     */
    public static List<Change> changes() {
        List<Change> all = new ArrayList<>(CHANGES_SEEN);
        CHANGES_SEEN.clear();
        return all;
    }

    /** A few of the spells on screen since the last {@link #resetCounts}, a line each. */
    public static List<String> spells() {
        return new ArrayList<>(SPELL_EVENTS);
    }

    /** The blinks counted since the last {@link #resetCounts}. */
    public static List<Blink> blinks() {
        return new ArrayList<>(EVENTS);
    }

    /** Counts back to 0 for a new part of a test; the figures and their steady looks stay. */
    public static void resetCounts() {
        for (long[] row : FRAMES) java.util.Arrays.fill(row, 0);
        for (long[] row : FRAMES_SEEN) java.util.Arrays.fill(row, 0);
        for (long[][] plane : SPELLS) for (long[] row : plane) java.util.Arrays.fill(row, 0);
        for (long[] row : BY_CALLER) java.util.Arrays.fill(row, 0);
        for (long[][] plane : BLINKS) for (long[] row : plane) java.util.Arrays.fill(row, 0);
        java.util.Arrays.fill(LONG_GAPS, 0);
        java.util.Arrays.fill(GUI_PASSES, 0);
        EVENTS.clear();
        SPELL_EVENTS.clear();
        CHANGES_SEEN.clear();
        idleMost = idleSum = 0;
        frames = liveClaimsOnScreen = liveClaimsOffScreen = maxUsed = fullFrames = changedLooks = 0;
        sheetSwapped = sheetRescaled = rowsOverwritten = rowsCleared = drawnTwice = 0;
        staleGuiDraws = staleGuiPasses = liveOffFrames = liveSwitches = 0;
        worstRescale = 1;
        LiveSlots slots = LiveTiles.slots();
        freedIdle0 = slots.freedIdle;
        freedUnclaimed0 = slots.freedUnclaimed;
    }

    /** Everything forgotten: the figures too. */
    public static void clear() {
        TRACKS.clear();
        SLOT_SHEETS.clear();
        resetCounts();
    }

    /** The counts since the last {@link #resetCounts}, a line each. */
    public static List<String> report() {
        List<String> lines = new ArrayList<>();
        LiveSlots slots = LiveTiles.slots();
        lines.add(String.format(Locale.ROOT, "frames %d, tiles in use at most %d, frames with the texture full %d, "
                        + "claims on screen %d, off screen %d; tiles held by no figure of the frame at most %d, %.1f a frame",
                frames, maxUsed, fullFrames, liveClaimsOnScreen, liveClaimsOffScreen, idleMost,
                frames == 0 ? 0.0 : idleSum / (double) frames));
        lines.add(String.format(Locale.ROOT, "tiles given back: to make room, unclaimed last frame %d; unclaimed for %d frames %d",
                slots.freedIdle - freedIdle0, LiveSlots.KEEP, slots.freedUnclaimed - freedUnclaimed0));
        lines.add(String.format(Locale.ROOT, "GUI passes before each extraction: 0:%d 1:%d 2:%d 3+:%d; GUI passes drawing "
                        + "tiles of no new extraction %d (%d tiles); live off %d frames, switched %d times; figures drawn "
                        + "both by the game and as a picture %d",
                GUI_PASSES[0], GUI_PASSES[1], GUI_PASSES[2], GUI_PASSES[3], staleGuiPasses, staleGuiDraws, liveOffFrames,
                liveSwitches, drawnTwice));
        lines.add(String.format(Locale.ROOT, "ready tiles shown with another sheet than drawn %d, of another size %d "
                        + "(worst x%.3f, the quad sized back to it); tiles drawn from rows written over since extraction %d, "
                        + "after a clear %d",
                sheetSwapped, sheetRescaled, worstRescale, rowsOverwritten, rowsCleared));
        StringBuilder frameLine = new StringBuilder("figure frames:");
        for (Outcome outcome : Outcome.values()) {
            for (Cause cause : Cause.values()) {
                long count = FRAMES[outcome.ordinal()][cause.ordinal()];
                if (count == 0) continue;
                frameLine.append(' ').append(outcome.name().toLowerCase(Locale.ROOT));
                if (cause != Cause.NONE) frameLine.append('/').append(cause.name().toLowerCase(Locale.ROOT));
                frameLine.append('=').append(count);
                long seen = FRAMES_SEEN[outcome.ordinal()][cause.ordinal()];
                if (outcome != Outcome.ABSENT && seen != count) frameLine.append(" (").append(seen).append(" on screen)");
            }
        }
        lines.add(frameLine.toString());
        StringBuilder callerLine = new StringBuilder("figure frames by who draws them:");
        for (int who = 0; who < CALLERS.length; who++) {
            StringBuilder part = new StringBuilder();
            for (Outcome outcome : Outcome.values()) {
                long count = BY_CALLER[who][outcome.ordinal()];
                if (count > 0) part.append(part.length() == 0 ? "" : ",").append(outcome.name().toLowerCase(Locale.ROOT)).append('=').append(count);
            }
            if (part.length() > 0) callerLine.append(' ').append(CALLERS[who]).append(" (").append(part).append(')');
        }
        lines.add(callerLine.toString());
        StringBuilder blinkLine = new StringBuilder("blinks (on screen + off):");
        long total = 0, seen = 0;
        for (Outcome outcome : Outcome.values()) {
            for (Cause cause : Cause.values()) {
                long[] count = BLINKS[outcome.ordinal()][cause.ordinal()];
                if (count[0] + count[1] == 0) continue;
                total += count[0] + count[1];
                seen += count[1];
                blinkLine.append(' ').append(outcome.name().toLowerCase(Locale.ROOT)).append('/')
                        .append(cause.name().toLowerCase(Locale.ROOT)).append('=').append(count[1]).append('+').append(count[0]);
            }
        }
        lines.add(blinkLine.append(String.format(Locale.ROOT, "; in all %d, %d on screen", total, seen)).toString());
        StringBuilder spellLine = new StringBuilder("spells of up to " + maxGap + " frames as a model or nothing, "
                + "whatever before and after (on screen + off):");
        for (Outcome outcome : Outcome.values()) {
            for (Cause cause : Cause.values()) {
                long[] count = SPELLS[outcome.ordinal()][cause.ordinal()];
                if (count[0] + count[1] == 0) continue;
                spellLine.append(' ').append(outcome.name().toLowerCase(Locale.ROOT)).append('/')
                        .append(cause.name().toLowerCase(Locale.ROOT)).append('=').append(count[1]).append('+').append(count[0]);
            }
        }
        lines.add(spellLine.toString());
        StringBuilder longLine = new StringBuilder("looks lost for longer than " + maxGap + " frames, by cause:");
        for (Cause cause : Cause.values()) {
            if (LONG_GAPS[cause.ordinal()] > 0) {
                longLine.append(' ').append(cause.name().toLowerCase(Locale.ROOT)).append('=').append(LONG_GAPS[cause.ordinal()]);
            }
        }
        lines.add(longLine.append("; looks changed for good ").append(changedLooks).toString());
        return lines;
    }
}
