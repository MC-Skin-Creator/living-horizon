package fr.clixmods.livinghorizon.client;

/**
 * Where a flock crossing the sky starts and which way it flies, with no class of the game: from
 * the edge of how far birds fly, across, passing a random part of that distance beside the player.
 */
final class FlockPath {
    /** Start x, z (from the player) and the direction it flies, a unit vector. */
    final double x, z, dx, dz;

    private FlockPath(double x, double z, double dx, double dz) {
        this.x = x;
        this.z = z;
        this.dx = dx;
        this.dz = dz;
    }

    /**
     * @param reach  how far from the player birds fly, in blocks
     * @param angle  where round the player it comes from, in radians
     * @param aside  how far beside the player it passes, as a part of {@code reach}, -1 to 1
     */
    static FlockPath across(double reach, double angle, double aside) {
        double start = reach * 0.95;
        double x = Math.cos(angle) * start, z = Math.sin(angle) * start;
        // Towards a point beside the player, on the line across its path.
        double tx = -Math.sin(angle) * aside * reach * 0.5, tz = Math.cos(angle) * aside * reach * 0.5;
        double dx = tx - x, dz = tz - z, length = Math.hypot(dx, dz);
        return new FlockPath(x, z, dx / length, dz / length);
    }

    /** The closest it comes to the player, in blocks across. */
    double closest() {
        return Math.abs(x * dz - z * dx);
    }
}
