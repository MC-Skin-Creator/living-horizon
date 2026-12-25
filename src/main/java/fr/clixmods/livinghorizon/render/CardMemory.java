package fr.clixmods.livinghorizon.render;

import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * The graphics card's video memory, in bytes, as far as the driver says ({@link GraphicsMemory}
 * asks it): {@link #UNKNOWN_BYTES} where it does not. Nothing here asks the game, so that what is
 * told to the player can be tested with made-up cards.
 *
 * @param total all the card has, or what the driver lets the game have
 * @param free  what is not taken by anyone now: the game, its mods, other programs
 */
public record CardMemory(long total, long free) {
    public static final long UNKNOWN_BYTES = -1;
    public static final CardMemory UNKNOWN = new CardMemory(UNKNOWN_BYTES, UNKNOWN_BYTES);
    /** Less than this left is as good as nothing: the driver starts moving textures out of the card. */
    static final long NOTHING_LEFT = 64L << 20;

    /**
     * Whether what OpenGL draws with, by its name, is no card but the processor: Mesa's llvmpipe says
     * it tells its memory and answers whatever was there, another number at each start.
     */
    static boolean drawsOnProcessor(@Nullable String renderer) {
        if (renderer == null) return false;
        String name = renderer.toLowerCase(Locale.ROOT);
        return name.contains("llvmpipe") || name.contains("softpipe") || name.contains("swiftshader") || name.contains("gdi generic");
    }

    /** What a driver answered, 0 and less being no answer; more free than there is, only what there is. */
    public static CardMemory of(long total, long free) {
        long all = total > 0 ? total : UNKNOWN_BYTES;
        // A card with no memory of its own says nothing is free either: no answer, not a full card.
        long left = free < 0 || free == 0 && all < 0 ? UNKNOWN_BYTES : all < 0 ? free : Math.min(free, all);
        return new CardMemory(all, left);
    }

    public boolean totalKnown() {
        return total >= 0;
    }

    public boolean freeKnown() {
        return free >= 0;
    }

    /** How what the settings allow the simplified images compares with what the card has left. */
    public enum State {
        /** The card does not say what is free: nothing to compare with. */
        UNKNOWN,
        /** There is room for all the settings allow. */
        ROOM,
        /** There is room, but the simplified images may take most of it. */
        TIGHT,
        /** The settings allow more than the card has left. */
        TOO_MUCH,
        /** The card has nothing left already. */
        FULL;

        /** Whether the player is told as an error: the memory is, or may be, used up. */
        public boolean error() {
            return this == TOO_MUCH || this == FULL;
        }
    }

    /**
     * What the simplified images take of the card.
     *
     * @param now      what they take now
     * @param expected what they would take with these settings for the looks met so far
     *                 ({@link fr.clixmods.livinghorizon.render.impostor.PictureNeed}), {@link #UNKNOWN_BYTES} before any was met
     * @param more     what the settings let them take on top of {@code now}
     * @param missing  how much of {@code more} the card has no room for, 0 when it has or does not say
     */
    public record Forecast(State state, long now, long expected, long more, long missing) {
        /** The same, expecting the images to take {@code bytes} with these settings: never more than {@link #most}. */
        public Forecast expecting(long bytes) {
            return new Forecast(state, now, Math.min(bytes, most()), more, missing);
        }

        public boolean expectedKnown() {
            return expected >= 0;
        }

        /** What they are expected to take, or take now when nothing can be expected yet. */
        public long likely() {
            return expectedKnown() ? expected : now;
        }

        /** The most they may take with these settings. */
        public long most() {
            return now + more;
        }
    }

    /**
     * What the simplified images take now ({@code memory}), and what is left once their pages have
     * grown to what the settings allow: {@code mobLimit} for the mobs, {@code playerLimit} for the players,
     * and the live texture of a shader pack by {@code live}.
     */
    public Forecast forecast(ImpostorAtlas.VideoMemory memory, long mobLimit, long playerLimit, long live) {
        long more = Math.max(0, mobLimit - memory.mobs()) + Math.max(0, playerLimit - memory.players()) + live;
        if (!freeKnown()) return new Forecast(State.UNKNOWN, memory.total(), UNKNOWN_BYTES, more, 0);
        long missing = Math.max(0, more - free);
        State state = free < NOTHING_LEFT ? State.FULL
                : missing > 0 ? State.TOO_MUCH
                : more > free / 4 * 3 ? State.TIGHT
                : State.ROOM;
        return new Forecast(state, memory.total(), UNKNOWN_BYTES, more, missing);
    }

    /**
     * The parts of a bar of {@code width} pixels that stands for the whole card: what the rest of the
     * machine takes, what the simplified images are expected to take with these settings, and the most
     * they may take past it; what is left is free. Never more than the bar in all, and a pixel at least for what is not nothing. Null when the
     * card does not say enough.
     */
    public int[] bar(Forecast forecast, int width) {
        if (!totalKnown() || !freeKnown()) return null;
        long used = total - free, own = Math.min(used, forecast.now());
        int others = pixels(used - own, width), likely = pixels(forecast.likely(), width);
        int more = pixels(forecast.most() - forecast.likely(), width);
        likely = Math.min(likely, width);
        others = Math.min(others, width - likely);
        more = Math.min(more, width - likely - others);
        return new int[]{others, likely, more};
    }

    private int pixels(long bytes, int width) {
        return bytes <= 0 ? 0 : (int) Math.max(1, Math.round((double) bytes / total * width));
    }
}
