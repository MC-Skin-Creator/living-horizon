package fr.clixmods.livinghorizon.render;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.List;

/**
 * Distant mobs on their way out: a copy found gone (it died, wandered off) is drawn a moment
 * longer as its simplified image, taken apart by the octahedral shader, rather than blinking out.
 *
 * <p>Being tried: which {@link Effect} looks best in the game. Set by {@code -Dlh.vanish=pixels}
 * and so on; without it nothing is kept and a mob goes at once, as before.
 */
public final class Vanishing {
    /** How a mob goes. The shader's effects are told apart by their place here ({@code octaVanish}). */
    public enum Effect {
        NONE, FADE, DITHER, PIXELS, RISE, EMBERS, SHRINK
    }

    /** What the octahedral shader reads for a figure drawn whole. */
    public static final int WHOLE = 255;
    /** Steps of the shader's effects: five bits of the vertex's alpha, the effect in the three above. */
    private static final int STEPS = 32;

    private record Going(Entity figure, long since) {
    }

    private static final List<Going> GOING = new ArrayList<>();

    public static Effect effect = of(System.getProperty("lh.vanish"));
    /** How long a mob takes to go, in nanoseconds. */
    public static long lasts = 600_000_000L;
    /** The time the mobs go by, for the game tests to hold it at an instant; -1 for the clock. */
    public static long held = -1;

    private Vanishing() {
    }

    private static Effect of(String name) {
        for (Effect effect : Effect.values()) {
            if (effect.name().equalsIgnoreCase(name)) return effect;
        }
        return Effect.NONE;
    }

    private static long now() {
        return held >= 0 ? held : System.nanoTime();
    }

    /** A figure drawn until now, no longer there from this frame on. */
    public static void start(Entity figure) {
        if (effect == Effect.NONE) return;
        GOING.add(new Going(figure, now()));
    }

    /** The figures going, those of another level or gone already let go. */
    static List<Entity> going(ClientLevel level) {
        if (GOING.isEmpty()) return List.of();
        long now = now();
        GOING.removeIf(going -> going.figure.level() != level || now - going.since >= lasts);
        List<Entity> figures = new ArrayList<>(GOING.size());
        for (Going going : GOING) figures.add(going.figure);
        return figures;
    }

    /** How many figures are on their way out: for the game tests. */
    public static int count() {
        return GOING.size();
    }

    /** How far gone a figure is, 0 to 1. */
    static float progress(Entity figure) {
        for (Going going : GOING) {
            if (going.figure == figure) return Mth.clamp((now() - going.since) / (float) lasts, 0f, 1f);
        }
        return 0f;
    }

    /** What the shader is told of a figure this far gone. */
    static int code(float progress) {
        if (effect == Effect.NONE || effect == Effect.SHRINK) return WHOLE;
        return effect.ordinal() << 5 | Math.min(STEPS - 1, (int) (progress * STEPS));
    }

    /** The share of its size a figure this far gone is drawn at. */
    static double size(float progress) {
        return effect == Effect.SHRINK ? 1 - progress * progress : 1;
    }
}
