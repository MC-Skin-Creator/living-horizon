package fr.clixmods.livinghorizon.render.impostor;

/**
 * A camera on the half sphere round a figure, for the impostor screen: which picture of a sheet it
 * sees, as the world picks them ({@link ImpostorViews}). Asks the game nothing.
 *
 * @param around degrees round the figure's front, as {@link ImpostorViews#view} counts them, 0 to 360
 * @param above  degrees the camera looks down on the figure from, 0 to 90
 */
public record OrbitCamera(double around, double above) {
    public OrbitCamera {
        around = ((around % 360) + 360) % 360;
        above = Math.clamp(above, 0, 90);
    }

    /**
     * What the camera sees of an octahedral sheet: the frame nearest to it, the three the shader
     * blends with their weights, and where it is on the grid of frames ({@code column}, {@code row},
     * whole numbers on a frame).
     */
    public record Pick(int nearest, int[] blended, double[] weights, double column, double row) {
    }

    /** The camera a picture was taken from: a frame of an octahedral grid, or, on a grid of 0, a classic view. */
    public static OrbitCamera of(int picture, int grid) {
        return grid == 0 ? new OrbitCamera(picture * (360.0 / ImpostorViews.VIEWS), 0)
                : new OrbitCamera(ImpostorViews.frameAround(picture, grid), ImpostorViews.frameElevation(picture, grid));
    }

    /** Turned as a drag of the mouse over the figure turns it, a degree a pixel. */
    public OrbitCamera dragged(double right, double down) {
        return new OrbitCamera(around - right, above + down);
    }

    /** From the figure, which faces south, to the camera. */
    private double[] direction() {
        double turn = Math.toRadians(around), up = Math.toRadians(above);
        return new double[]{-Math.sin(turn) * Math.cos(up), Math.sin(up), Math.cos(turn) * Math.cos(up)};
    }

    /** The classic view it sees. */
    public int view() {
        double[] d = direction();
        // Straight above, no side is nearer than another: the front.
        return above > 89.9 ? 0 : ImpostorViews.view(0, d[0], d[2]);
    }

    /** What it sees of an octahedral sheet of {@code grid} frames a side. */
    public Pick pick(int grid) {
        double[] d = direction(), weights = new double[3];
        int[] frames = ImpostorViews.pick(grid, 0, d[0], d[1], d[2], weights);
        int[] blended = {frames[1], frames[2], frames[3]};
        double column = 0, row = 0;
        for (int i = 0; i < 3; i++) {
            column += weights[i] * (blended[i] % grid);
            row += weights[i] * (blended[i] / grid);
        }
        return new Pick(frames[0], blended, weights, column, row);
    }
}
