package fr.clixmods.livinghorizon.render.impostor;

/**
 * How an impostor sheet is laid out, and which picture of it is shown.
 *
 * <p>A sheet holds {@link #VIEWS} pictures of one figure, turned a {@code 360 / VIEWS}
 * degrees step further each, side by side in one row of tiles. Picture 0 is the figure
 * seen from in front, picture 1 from its left-front, and so on round to its right-front.
 */
public final class ImpostorViews {
    /** Pictures per sheet: the figure seen from every 45 degrees round it. */
    public static final int VIEWS = 8;

    /**
     * Heights a flying mob (a phantom, a ghast) is pictured from, in degrees the camera looks
     * down on it from: well below, below, level, above. One sheet for each, as for a bird.
     */
    public static final float[] HEIGHTS = {-60f, -30f, 0f, 30f};

    /** Pixels along one side of a tile. */
    public static final int TILE = 64;

    /**
     * Degrees past the edge of its picture a figure must turn before the next one is shown:
     * a figure whose yaw wavers round an edge would otherwise flick between two pictures.
     */
    static final double STICK = 8.0;

    private ImpostorViews() {
    }

    /**
     * Which picture shows a figure to a camera.
     *
     * @param figureYaw the way the figure faces, in the game's yaw degrees (0 south, 90 west)
     * @param dx        from the figure to the camera, east-west
     * @param dz        from the figure to the camera, north-south
     */
    public static int view(double figureYaw, double dx, double dz) {
        return view(figureYaw, dx, dz, -1);
    }

    /**
     * The same, keeping {@code previous} (the picture shown last frame, or -1) until the
     * figure is clearly closer to another one.
     */
    public static int view(double figureYaw, double dx, double dz, int previous) {
        double relative = relative(figureYaw, dx, dz);
        if (previous >= 0 && previous < VIEWS) {
            // relative is in [0, 360) and the previous picture's middle in [0, 315]: folding the gap
            // once gives Math.IEEEremainder's value exactly, without its slow StrictMath path.
            double off = Math.abs(relative - previous * (360.0 / VIEWS));
            if (off > 180.0) off = 360.0 - off;
            if (off <= 180.0 / VIEWS + STICK) return previous;
        }
        return (int) Math.floor((relative + 180.0 / VIEWS) / (360.0 / VIEWS)) % VIEWS;
    }

    /** Degrees round the figure's front where the camera stands, 0 to 360. */
    private static double relative(double figureYaw, double dx, double dz) {
        // The yaw of the line from the figure to the camera, in the same convention.
        double toCamera = Math.toDegrees(Math.atan2(-dx, dz));
        return Math.floorMod(Math.round((toCamera - figureYaw) * 1000), 360_000L) / 1000.0;
    }

    /**
     * Blocks along one side of a tile: wide enough for the whole figure seen side-on, and
     * tall enough for what stands out of its bounding box, with a margin. A cow is longer
     * than its box is wide, a chicken's head is above its box.
     */
    public static double worldSize(double height, double width) {
        return Math.max(height * 1.5, width * 1.9);
    }

    /** Pixels along a side of an octahedral frame: four of them fill one tile, two by two. */
    public static final int FRAME = TILE / 2;

    /** Frames of an octahedral sheet of {@code grid} frames a side. */
    public static int frames(int grid) {
        return grid * grid;
    }

    /** Rows of tiles an octahedral sheet of {@code grid} frames a side takes: eight tiles a row, four frames a tile. */
    public static int tall(int grid) {
        return Math.max(1, (frames(grid) + 4 * VIEWS - 1) / (4 * VIEWS));
    }

    /** Where frame {@code frame} starts in its sheet at level 0, in pixels from its left. */
    public static int frameX(int frame) {
        return (frame / 4 % VIEWS) * TILE + frame % 2 * FRAME;
    }

    /** Where frame {@code frame} starts in its sheet at level 0, in pixels from its top. */
    public static int frameY(int frame) {
        return frame / 4 / VIEWS * TILE + frame / 2 % 2 * FRAME;
    }

    /**
     * The way to the camera of octahedral frame {@code frame}, in the figure's own frame: x to
     * its right as the game's yaw counts it, y up, z ahead. The grid point (i, j) is unfolded from
     * the hemi-octahedron: its middle straight above, its edge the horizon. The shader
     * ({@code octahedral_impostor.glsl}) and {@link #pick} fold the camera's way back onto it.
     */
    public static double[] frameDirection(int frame, int grid) {
        double gx = (frame % grid) * 2.0 / (grid - 1) - 1, gy = (frame / grid) * 2.0 / (grid - 1) - 1;
        double x = (gx + gy) / 2, z = (gx - gy) / 2, y = 1 - Math.abs(x) - Math.abs(z);
        double length = Math.sqrt(x * x + y * y + z * z);
        return new double[]{x / length, y / length, z / length};
    }

    /** Degrees round the figure's front the camera of octahedral frame {@code frame} stands, as {@link #view} counts them. */
    public static float frameAround(int frame, int grid) {
        double[] d = frameDirection(frame, grid);
        return (float) Math.toDegrees(Math.atan2(-d[0], d[2]));
    }

    /** Degrees the camera of octahedral frame {@code frame} looks down on the figure from. */
    public static float frameElevation(int frame, int grid) {
        return (float) Math.toDegrees(Math.asin(frameDirection(frame, grid)[1]));
    }

    /**
     * The frames round a camera, as the shader picks them: the three of the half cell it falls
     * in with their weights, the nearest of the cell's four corners first ({@code out[0]}, the
     * one shown when the frames are not blended, and under a shader pack), then the three.
     *
     * @param figureYaw the way the figure faces, in the game's yaw degrees
     * @param dx        from the figure to the camera, east-west, with {@code dy} and {@code dz}
     * @param weights   the three weights, written
     * @return {@code {nearest, a, b, c}}
     */
    public static int[] pick(int grid, double figureYaw, double dx, double dy, double dz, double[] weights) {
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1e-9) length = 1;
        double tx = dx / length, ty = dy / length, tz = dz / length;
        double across = Math.sqrt(tx * tx + tz * tz);
        double around = Math.atan2(-tx, tz) - Math.toRadians(figureYaw);
        double lx = -Math.sin(around) * across, ly = Math.max(ty, 0), lz = Math.cos(around) * across;
        double l1 = Math.abs(lx) + Math.abs(ly) + Math.abs(lz);
        double gx = (lx + lz) / l1, gy = (lx - lz) / l1;
        double px = (gx * 0.5 + 0.5) * (grid - 1), py = (gy * 0.5 + 0.5) * (grid - 1);
        int cx = Math.clamp((int) Math.floor(px), 0, grid - 2), cy = Math.clamp((int) Math.floor(py), 0, grid - 2);
        double fx = Math.clamp(px - cx, 0, 1), fy = Math.clamp(py - cy, 0, 1);
        int a;
        if (fx + fy <= 1) {
            a = cx + grid * cy;
            weights[0] = 1 - fx - fy;
            weights[1] = fx;
            weights[2] = fy;
        } else {
            a = cx + 1 + grid * (cy + 1);
            weights[0] = fx + fy - 1;
            weights[1] = 1 - fy;
            weights[2] = 1 - fx;
        }
        int b = cx + 1 + grid * cy, c = cx + grid * (cy + 1);
        return new int[]{nearestCorner(grid, cx, cy, lx, ly, lz), a, b, c};
    }

    /**
     * {@code pick(...)[0]}, the frame shown when the frames are not blended and under a shader
     * pack, without the weights, an array or an arc tangent: the direction is turned back by the
     * figure's yaw instead, and left unnormalised, which neither the folding nor the nearest
     * corner depends on. Asked for every picture of every frame under a pack.
     */
    public static int nearest(int grid, double figureYaw, double dx, double dy, double dz) {
        double yaw = Math.toRadians(figureYaw), sin = Math.sin(yaw), cos = Math.cos(yaw);
        double lx = dx * cos + dz * sin, ly = Math.max(dy, 0), lz = dz * cos - dx * sin;
        double l1 = Math.abs(lx) + Math.abs(ly) + Math.abs(lz);
        double gx = (lx + lz) / l1, gy = (lx - lz) / l1;
        double px = (gx * 0.5 + 0.5) * (grid - 1), py = (gy * 0.5 + 0.5) * (grid - 1);
        int cx = Math.clamp((int) Math.floor(px), 0, grid - 2), cy = Math.clamp((int) Math.floor(py), 0, grid - 2);
        return nearestCorner(grid, cx, cy, lx, ly, lz);
    }

    /** The nearest of a cell's four corners by angle: on the unfolded grid a lighter one can be nearer. */
    private static int nearestCorner(int grid, int cx, int cy, double lx, double ly, double lz) {
        double[] d = directions(grid);
        int nearest = cx + grid * cy;
        double best = Double.NEGATIVE_INFINITY;
        for (int corner = 0; corner < 4; corner++) {
            int frame = cx + corner % 2 + grid * (cy + corner / 2);
            int i = frame * 3;
            double dot = d[i] * lx + d[i + 1] * ly + d[i + 2] * lz;
            if (dot > best) {
                best = dot;
                nearest = frame;
            }
        }
        return nearest;
    }

    /** Every frame's {@link #frameDirection} of a grid, x, y, z each, worked out once. */
    private record Directions(double[] xyz) {
    }

    private static final Directions[] DIRECTIONS = new Directions[33];

    private static double[] directions(int grid) {
        Directions cached = grid >= 0 && grid < DIRECTIONS.length ? DIRECTIONS[grid] : null;
        if (cached != null) return cached.xyz();
        int frames = frames(grid);
        double[] xyz = new double[frames * 3];
        for (int frame = 0; frame < frames; frame++) System.arraycopy(frameDirection(frame, grid), 0, xyz, frame * 3, 3);
        if (grid >= 0 && grid < DIRECTIONS.length) DIRECTIONS[grid] = new Directions(xyz);
        return xyz;
    }

    /** Which of {@link #HEIGHTS} is nearest to a camera looking down on a figure from {@code elevation} degrees. */
    public static int height(double elevation) {
        int best = 0;
        for (int i = 1; i < HEIGHTS.length; i++) {
            if (Math.abs(HEIGHTS[i] - elevation) < Math.abs(HEIGHTS[best] - elevation)) best = i;
        }
        return best;
    }

    /**
     * The yaw a figure's body is turned to for picture {@code view}, in the game's degrees: 180
     * for picture 0, seen from in front by a camera looking along +z, then a step less for each.
     */
    public static float facing(int view) {
        return 180f - view * (360f / VIEWS);
    }

    /**
     * The way picture {@code view} shows a figure to a camera, in the game's yaw degrees: the yaw
     * its model turns to before the picture takes over ({@link ImpostorThreshold#approach}).
     *
     * @param dx from the figure to the camera, east-west
     * @param dz from the figure to the camera, north-south
     */
    public static float yaw(int view, double dx, double dz) {
        double toCamera = Math.toDegrees(Math.atan2(-dx, dz));
        return (float) Math.IEEEremainder(toCamera - view * (360.0 / VIEWS), 360.0);
    }
}
