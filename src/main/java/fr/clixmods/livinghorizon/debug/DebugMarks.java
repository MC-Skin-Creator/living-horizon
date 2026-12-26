package fr.clixmods.livinghorizon.debug;

import fr.clixmods.livinghorizon.FarConfig;
//? if >=1.21.11 {
import fr.clixmods.livinghorizon.render.GhostRenderer;
import fr.clixmods.livinghorizon.track.ByDistance;
//?}
import net.minecraft.client.resources.language.I18n;
//? if >=1.21.11 {
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
//?}
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jspecify.annotations.Nullable;

//? if >=1.21.11 {
import java.util.ArrayList;
import java.util.List;
//?}
import java.util.Locale;

/**
 * What became of every distant mob and player this frame, for the debug view: a box of
 * its colour around it, seen through terrain, a label over it, and a count for the panel.
 * The boxes are the game's own debug gizmos, drawn at the end of the world.
 *
 * <p>The outlines use the same colours ({@code outline*} in {@link FarConfig}): each figure
 * drawn gets the colour of what draws it, set where it is drawn, impostors {@link #IMPOSTOR},
 * and a mob left out of the frame gets a cross where it stands, in the colour of why.
 */
public final class DebugMarks {
    /** An impostor, the flat picture standing in for a model, whatever it stands for. */
    public static final int IMPOSTOR = 0xFFFF55FF;
    /** Pixels from the centre of a cross to the end of an arm. */
    private static final double CROSS_PIXELS = 5;

    /** Why a mob is drawn, or not. */
    public enum Mark {
        /** A copy, drawn by the mod. */
        FAKE(0xFF55FF55),
        /** A copy of an animal foreseen from the seed, in land nobody explored: supposed, not seen. */
        FORESEEN(0xFFFF77AA),
        /** A real mob the server sends but the game does not draw, drawn by the mod. */
        LIVE(0xFF55FFFF),
        /** A distant player, drawn by the mod. */
        PLAYER(0xFF5599FF),
        /** A real mob the game draws itself. */
        GAME(0xFFFFFFFF),
        /** Not drawn: smaller than about half a pixel. */
        TINY(0xFFFFFF55, true),
        /** Not drawn: behind terrain. */
        HIDDEN(0xFFFFAA00, true),
        /** Not drawn: no terrain is drawn under it, neither the game's nor the far terrain. */
        VOID(0xFF5522AA, true),
        /** Not drawn: outside the view. */
        OUTSIDE(0xFFFF5555, true),
        /** Not drawn yet: its copy is being built, or a real mob's picture baked. */
        WAITING(0xFFAA55FF, true),
        /** Not drawn: remembered, but past the most mobs shown at once. */
        SPARE(0xFF888888, true),
        /** Not drawn: underground, with {@code hideUndergroundMobs}. */
        UNDERGROUND(0xFF337777, true),
        /** A bird drawn as a 3D model (or a sprite). */
        BIRD(0xFFFFCC66),
        /** A bird drawn as a picture of itself (Simplified Birds), the impostors' colour. */
        BIRD_PICTURE(IMPOSTOR);

        public final int color;
        /** A mob the mod leaves out of the frame, marked by a cross; the real one is not near. */
        public final boolean leftOut;

        Mark(int color) {
            this(color, false);
        }

        Mark(int color, boolean leftOut) {
            this.color = color;
            this.leftOut = leftOut;
        }

        public String label() {
            return I18n.get("livinghorizon.debug.mark." + name().toLowerCase(Locale.ROOT));
        }
    }

    private static final int[] COUNTS = new int[Mark.values().length];
    private static final int[] LAST = new int[Mark.values().length];
    private static double eyeX, eyeY, eyeZ, pixelsPerRadian;
    private static boolean boxes, labels, crosses;
    /** Which kinds get a box and a label, read at the start of each frame. */
    private static final boolean[] BOXED = new boolean[Mark.values().length];

    private DebugMarks() {
    }

    /** Whether anything of the debug view is on: marks cost nothing otherwise. */
    public static boolean active() {
        FarConfig config = FarConfig.get();
        return config.debugBoxes || config.debugLabels || config.outlineLeftOut || config.debugHud
                || DebugHud.entryEnabled();
    }

    public static boolean gameMobs() {
        FarConfig config = FarConfig.get();
        return config.debugGameMobs && (config.debugBoxes || config.debugLabels);
    }

    /** Whether a kind of mark gets its box and label, as chosen in the Boxes screen. */
    static boolean boxed(FarConfig config, Mark mark) {
        return switch (mark) {
            case GAME -> config.debugGameMobs;
            case LIVE -> config.boxLiveMobs;
            case FAKE -> config.boxCopies;
            case FORESEEN -> config.boxForeseen;
            case PLAYER -> config.boxPlayers;
            case BIRD, BIRD_PICTURE -> config.boxBirds;
            default -> config.boxLeftOut;
        };
    }

    /** Wants the mobs left out of the frame altogether, like the spare ones: only for boxes, labels and crosses. */
    public static boolean drawing() {
        return boxes || labels || crosses;
    }

    /**
     * The outline colour (RGB) of a figure drawn as a model, from what draws it, or 0 when
     * that kind's outline is off.
     *
     * @param kind {@link Mark#GAME}, {@link Mark#LIVE}, {@link Mark#FAKE} or {@link Mark#PLAYER}
     */
    public static int outline(FarConfig config, Mark kind) {
        boolean on = switch (kind) {
            case GAME -> config.outlineGameMobs;
            case LIVE -> config.outlineLiveMobs;
            case FAKE -> config.outlineCopies;
            case FORESEEN -> config.outlineForeseen;
            case PLAYER -> config.outlinePlayers;
            default -> false;
        };
        return on ? kind.color & 0xFFFFFF : 0;
    }

    /** The outline colour (RGB) of an impostor, or 0 when off. */
    public static int impostorOutline(FarConfig config) {
        return config.outlineImpostors ? IMPOSTOR & 0xFFFFFF : 0;
    }

    public static void begin(Vec3 eye, double pixels) {
        FarConfig config = FarConfig.get();
        eyeX = eye.x;
        eyeY = eye.y;
        eyeZ = eye.z;
        pixelsPerRadian = pixels;
        boxes = config.debugBoxes;
        labels = config.debugLabels;
        for (Mark mark : Mark.values()) BOXED[mark.ordinal()] = boxed(config, mark);
        crosses = config.outlineLeftOut;
        java.util.Arrays.fill(COUNTS, 0);
    }

    public static void end() {
        System.arraycopy(COUNTS, 0, LAST, 0, COUNTS.length);
        //? if >=1.21.11 {
        draw();
        //?}
    }

    /** Last frame's count of one mark, for the panel. */
    public static int count(Mark mark) {
        return LAST[mark.ordinal()];
    }

    /** Counted for the panel, with nothing drawn round it. */
    public static void tally(Mark mark) {
        COUNTS[mark.ordinal()]++;
    }

    public static void mark(Entity entity, Mark mark) {
        mark(entity.getX(), entity.getY(), entity.getZ(), entity.getBbWidth(), entity.getBbHeight(), entity.getType(), mark);
    }

    /** {@code type} names the figure in its label; null for one that is no entity (a bird). */
    public static void mark(double x, double y, double z, double width, double height, @Nullable EntityType<?> type,
                            Mark mark) {
        COUNTS[mark.ordinal()]++;
        //? if >=1.21.11 {
        boolean cross = crosses && mark.leftOut, shown = (boxes || labels) && BOXED[mark.ordinal()];
        // One behind the player is counted, with nothing to draw.
        if (!cross && !shown || !GhostRenderer.inView(x, y, z, height)) return;
        TO_DRAW.add(new Marked(x, y, z, width, height, type, mark, cross, shown));
        //?}
    }

    //? if >=1.21.11 {
    /**
     * The most mobs with a box or a cross, and with a label, in one frame: the nearest in view. A box
     * is twelve lines and a label some fifty letters: on each of 37 000 mobs, one
     * frame took seconds, and the game stopped.
     */
    public static final int MOST_BOXES = 1500, MOST_LABELS = 300;

    private record Marked(double x, double y, double z, double width, double height, @Nullable EntityType<?> type,
                          Mark mark, boolean cross, boolean shown) {
    }

    /** What this frame marked in view, until {@link #end} draws the nearest. */
    private static final List<Marked> TO_DRAW = new ArrayList<>();
    private static int boxed, labelled;

    /** Mobs with a box or a cross, and with a label, in the last frame: for the game tests. */
    public static int boxed() {
        return boxed;
    }

    public static int labelled() {
        return labelled;
    }

    private static void draw() {
        double[] distance = new double[TO_DRAW.size()];
        for (int i = 0; i < distance.length; i++) {
            Marked mob = TO_DRAW.get(i);
            double dx = mob.x - eyeX, dy = mob.y + mob.height / 2 - eyeY, dz = mob.z - eyeZ;
            distance[i] = Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
        boxed = labelled = 0;
        try {
            for (int i : ByDistance.nearest(distance, distance.length, MOST_BOXES)) {
                box(TO_DRAW.get(i), distance[i]);
                boxed++;
            }
            if (labels) {
                for (int i : ByDistance.nearest(distance, distance.length, MOST_LABELS)) {
                    if (!TO_DRAW.get(i).shown) continue;
                    label(TO_DRAW.get(i), distance[i]);
                    labelled++;
                }
            }
        } catch (IllegalStateException ignored) {
            // No gizmo collector outside the frame: nothing to draw into.
        }
        TO_DRAW.clear();
    }

    private static void box(Marked mob, double distance) {
        double x = mob.x, y = mob.y, z = mob.z, half = mob.width / 2;
        Vec3 middle = new Vec3(x, y + mob.height / 2, z);
        if (mob.cross) cross(x, middle.y, z, distance, mob.mark.color);
        if (!boxes || !mob.shown) return;
        Gizmos.cuboid(new AABB(x - half, y, z - half, x + half, y + mob.height, z + half),
                GizmoStyle.stroke(mob.mark.color, 2f)).setAlwaysOnTop();
        // A dot as well: past a few hundred blocks the box is smaller than its lines.
        Gizmos.point(middle, mob.mark.color, 5f).setAlwaysOnTop();
    }

    private static void label(Marked mob, double distance) {
        double pixels = Math.max(mob.height, mob.width) / Math.max(distance, 1e-3) * pixelsPerRadian;
        String text = mob.type == null
                ? String.format(Locale.ROOT, "%s · %d m · %.1f px", mob.mark.label(), Math.round(distance), pixels)
                : String.format(Locale.ROOT, "%s · %s · %d m · %.1f px", mob.mark.label(),
                I18n.get(mob.type.getDescriptionId()), Math.round(distance), pixels);
        // A size in the world that grows with the distance: the same few pixels on screen.
        float scale = (float) (16.0 * distance / pixelsPerRadian * 1.4);
        Gizmos.billboardText(text, new Vec3(mob.x, mob.y + mob.height + distance / pixelsPerRadian * 12, mob.z),
                TextGizmo.Style.forColorAndCentered(mob.mark.color).withScale(scale)).setAlwaysOnTop();
    }

    /**
     * An X facing the camera, the same few pixels across at any distance, seen through
     * terrain. Only where the mob is: not what it is.
     */
    private static void cross(double x, double y, double z, double distance, int color) {
        double dx = x - eyeX, dy = y - eyeY, dz = z - eyeZ;
        double length = Math.max(distance, 1e-3);
        dx /= length;
        dy /= length;
        dz /= length;
        // Right is the line of sight across the vertical; straight up or down, any horizontal.
        double rx = -dz, rz = dx;
        double across = Math.sqrt(rx * rx + rz * rz);
        if (across < 1e-3) {
            rx = 1;
            rz = 0;
            across = 1;
        }
        rx /= across;
        rz /= across;
        // Up is right across the line of sight.
        double ux = -rz * dy, uy = rz * dx - rx * dz, uz = rx * dy;
        double arm = CROSS_PIXELS * length / pixelsPerRadian;
        double ax = (rx + ux) * arm, ay = uy * arm, az = (rz + uz) * arm;
        double bx = (rx - ux) * arm, by = -uy * arm, bz = (rz - uz) * arm;
        Gizmos.line(new Vec3(x - ax, y - ay, z - az), new Vec3(x + ax, y + ay, z + az), color, 2f).setAlwaysOnTop();
        Gizmos.line(new Vec3(x - bx, y - by, z - bz), new Vec3(x + bx, y + by, z + bz), color, 2f).setAlwaysOnTop();
    }
    //?}
}
