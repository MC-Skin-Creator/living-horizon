package fr.clixmods.livinghorizon.ambient;

/**
 * How far easter egg 31's rock still has to go before its fall starts, tick after tick: from very
 * far, fast at first, slowing as it nears, down to the speed its fall goes on at ({@link Fireball}),
 * so that it reaches the start of its fall at that speed, with no jump. Its speed is that speed
 * plus a share of what is left, {@code ds/dt = -(speed + k s)}, so its distance shrinks by about
 * the same share each tick, as something coming straight at the eye seems to grow:
 * {@code s(t) = (far + speed / k) e^(-k t) - speed / k}. {@code k} is found so that it gets there in
 * the ticks it has. Asks the game nothing.
 */
final class MeteorFlight {
    private final double far, speed, ticks, k;

    /**
     * From {@code far} blocks off to 0 in {@code ticks} ticks, ending at {@code speed} blocks a tick.
     * At least that speed all the way, it could not take longer than {@code far / speed}: a longer
     * time takes a farther start ({@link #farFor}).
     */
    MeteorFlight(double far, double speed, double ticks) {
        this.far = far;
        this.speed = speed;
        this.ticks = ticks;
        this.k = solve(far, speed, ticks);
    }

    /** Blocks off to start from, at least {@code far}, for a flight of {@code ticks} ending at {@code speed}. */
    static double farFor(double far, double speed, double ticks) {
        return Math.max(far, speed * ticks * 1.25);
    }

    /** Blocks left before its fall starts, {@code t} ticks in; 0 from {@link #ticks} on. */
    double left(double t) {
        if (t >= ticks) return 0;
        if (t <= 0) return far;
        return Math.max(0, (far + speed / k) * Math.exp(-k * t) - speed / k);
    }

    /** Blocks a tick it goes, {@code t} ticks in. */
    double speed(double t) {
        return speed + k * left(t);
    }

    double ticks() {
        return ticks;
    }

    double far() {
        return far;
    }

    /** The share {@code k} that brings it from {@code far} to 0 in {@code ticks}: the time falls as {@code k} grows. */
    private static double solve(double far, double speed, double ticks) {
        double low = 1e-12, high = 10;
        for (int i = 0; i < 200; i++) {
            double mid = Math.sqrt(low * high);
            if (time(far, speed, mid) > ticks) low = mid;
            else high = mid;
        }
        return Math.sqrt(low * high);
    }

    /** Ticks from {@code far} to 0 with that share. */
    private static double time(double far, double speed, double k) {
        return Math.log1p(k * far / speed) / k;
    }
}
