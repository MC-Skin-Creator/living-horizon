package fr.clixmods.livinghorizon.client;

/** How a puppet's legs and body follow its moves, as the game's own entity tick does, with no class of the game. */
final class Walk {
    private Walk() {
    }

    /** The legs' swing for a step of this many blocks in a tick: 0 standing, 1 at a run. */
    static float legs(double moved) {
        return (float) Math.min(moved * 4, 1);
    }

    /** The shortest turn, in degrees, from one yaw to another. */
    static float turn(float from, float to) {
        float turn = (to - from) % 360;
        if (turn >= 180) turn -= 360;
        if (turn < -180) turn += 360;
        return turn;
    }
}
