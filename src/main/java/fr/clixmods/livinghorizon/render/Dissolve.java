package fr.clixmods.livinghorizon.render;

import fr.clixmods.livinghorizon.FarConfig;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Distant mobs coming in and going out little by little, dithered by the mod's shader
 * ({@code octaDissolved}; a classic picture under a shader pack is cut into squares instead),
 * where they appeared and vanished between two frames: reaching the distance they are drawn to,
 * given a place among the most shown at once or losing it, met, pictured, or found gone.
 *
 * <p>Only what appears or vanishes by itself: a mob coming into view, out from behind a hill, or
 * passing from the game to its copy and back was there all along, and is drawn whole
 * ({@link Presence#whole}). Its simplified image alone can be dithered: a model shows at once.
 * With <i>Gradual Appearance</i> off ({@link FarConfig#dissolveMobs}) they all come and go at once.
 */
public final class Dissolve {
    /** What the shader reads for a figure drawn whole; under it, the share of its pixels drawn. */
    public static final int WHOLE = 255;
    /** The most figures going at once: past it (a teleport, a setting changed), the rest go at once. */
    private static final int MOST_LEAVING = 256;
    /**
     * How long ago a figure may have been drawn and still be seen going, in nanoseconds. A copy standing
     * still is noted as drawn every two to four ticks only ({@code Glance}), later when the game lags: at
     * a quarter of a second some went at once.
     */
    static final long LATELY = 500_000_000L;

    /** How long a figure takes to come or to go, in nanoseconds. */
    public static long lasts = 1_000_000_000L;
    /** The time figures come and go by, for the game tests to hold it at an instant; -1 for the clock. */
    public static long held = -1;

    /** How much of a figure is there. New, nothing is: it comes in as it is first drawn. */
    public static class Presence {
        private boolean in;
        /** How much was there as it last turned to come or to go, and when that was. */
        private float from;
        private long since;

        /** The share of the figure drawn, 0 to 1. */
        float part(long now) {
            if (from == (in ? 1f : 0f)) return from;
            float moved = Math.max(0, now - since) / (float) lasts;
            return in ? Math.min(1f, from + moved) : Math.max(0f, from - moved);
        }

        /** Drawn from now on: it comes in from however much of it is there. */
        void enter(long now) {
            if (in) return;
            turn(now);
        }

        /**
         * Not to be drawn any more: whether it is still on its way out.
         *
         * @param lately whether it was drawn a moment ago; one the player was not looking at goes at once
         */
        boolean leave(long now, boolean lately) {
            if (in) {
                if (lately) turn(now);
                else none();
            }
            return part(now) > 0f;
        }

        private void turn(long now) {
            from = part(now);
            since = now;
            in = !in;
        }

        /** There already, whether drawn or not: out of view, behind a hill, or drawn by the game. */
        public void whole() {
            in = true;
            from = 1f;
        }

        /** Not there at all. */
        void none() {
            in = false;
            from = 0f;
        }

        /** Takes over from another figure of the same mob, however much of it is there. */
        public void follow(Presence other) {
            in = other.in;
            from = other.from;
            since = other.since;
        }
    }

    /** That of a mob the server sends, with when it was last drawn, by the game or the mod. */
    static final class Sent extends Presence {
        private long drawnAt;

        void drawn() {
            drawnAt = System.nanoTime();
        }

        boolean lately() {
            return Dissolve.lately(drawnAt);
        }
    }

    /** A figure nothing else holds any more, drawn until it is gone. */
    record Leaving(Entity figure, Presence presence) {
    }

    private static final Map<Entity, Sent> SENT = new IdentityHashMap<>();
    private static final Map<UUID, Leaving> LEAVING = new LinkedHashMap<>();

    private Dissolve() {
    }

    static long now() {
        return held >= 0 ? held : System.nanoTime();
    }

    /** Whether a figure last drawn at {@code drawnAt} ({@code System.nanoTime}, 0 for never) was on screen a moment ago. */
    public static boolean lately(long drawnAt) {
        return drawnAt != 0 && System.nanoTime() - drawnAt <= LATELY;
    }

    /** What the shader is told of a figure of which this much is there. */
    static int code(float part) {
        return part >= 1f ? WHOLE : Math.round(part * (WHOLE - 1));
    }

    // --- Mobs the server sends --------------------------------------------------------------------

    static Sent sent(Entity entity) {
        return SENT.computeIfAbsent(entity, added -> new Sent());
    }

    /** A mob the server sends takes over from its copy, on screen until now: it is there as much as the copy was. */
    public static void takesOver(Entity entity, Presence copy) {
        sent(entity).follow(copy);
    }

    /** The copy of a mob no longer sent takes over from it. */
    public static void copies(Entity entity, Presence copy) {
        Sent real = SENT.get(entity);
        if (real == null) copy.whole();
        else copy.follow(real);
    }

    /** Lets go of the mobs no longer sent. */
    static void forgetRemoved() {
        SENT.keySet().removeIf(Entity::isRemoved);
    }

    // --- Figures nothing holds any more -----------------------------------------------------------

    /** A figure drawn until now that nothing will draw from this frame on: it goes little by little. */
    public static void leave(UUID id, Entity figure, Presence presence) {
        if (!FarConfig.get().dissolveMobs || LEAVING.size() >= MOST_LEAVING || !presence.leave(now(), true)) return;
        // Nothing moves it any more: where it stands now, not between its last two ticks over and over.
        figure.xOld = figure.getX();
        figure.yOld = figure.getY();
        figure.zOld = figure.getZ();
        figure.yRotO = figure.getYRot();
        if (figure instanceof LivingEntity living) living.yBodyRotO = living.yBodyRot;
        LEAVING.put(id, new Leaving(figure, presence));
    }

    /** The same for a mob the server sent, last drawn by the mod. */
    public static void leave(Entity entity) {
        Sent presence = SENT.get(entity);
        if (presence != null && presence.lately()) leave(entity.getUUID(), entity, presence);
    }

    /** The figures going, those gone or of another level let go. */
    static Collection<Leaving> leaving(ClientLevel level) {
        if (!LEAVING.isEmpty()) {
            long now = now();
            LEAVING.values().removeIf(left -> left.figure.level() != level || left.presence.part(now) <= 0f);
        }
        return LEAVING.values();
    }

    /** A mob is drawn again while an older copy of it was going: it comes back from there. */
    static void back(UUID id, @Nullable Presence presence) {
        if (LEAVING.isEmpty()) return;
        Leaving left = LEAVING.remove(id);
        if (left != null && presence != null && left.presence != presence) presence.follow(left.presence);
    }

    /** Nothing left on its way out: the mobs are turned off. */
    static void clear() {
        LEAVING.clear();
    }

    /** How many figures nothing holds any more are on their way out: for the game tests. */
    public static int leaving() {
        return LEAVING.size();
    }

    /** Whether this mob is one of them: for the game tests. */
    public static boolean leaving(UUID id) {
        return LEAVING.containsKey(id);
    }
}
