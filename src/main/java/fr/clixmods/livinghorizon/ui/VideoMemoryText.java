package fr.clixmods.livinghorizon.ui;

import fr.clixmods.livinghorizon.debug.DebugPages.Lang;
import fr.clixmods.livinghorizon.render.CardMemory;
import net.minecraft.ChatFormatting;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/** The video memory in words: the same on the settings screens, Sodium's page, the debug panel and the F3 screen. */
public final class VideoMemoryText {
    private static final String KEY = "livinghorizon.videoMemory.";
    /** Error, warning and plain text. */
    public static final int RED = 0xFFFF5555, YELLOW = 0xFFFFFF55, GREY = 0xFFAAAAAA;

    private VideoMemoryText() {
    }

    /** Bytes as megabytes, a decimal below ten and none for nothing: "0", "4.7", "512". */
    public static String megabytes(long bytes) {
        if (bytes == 0) return "0";
        double value = bytes / (1024.0 * 1024.0);
        return value < 10 ? String.format(Locale.ROOT, "%.1f", value) : String.valueOf(Math.round(value));
    }

    /** What the card has free, out of what it has: as much of it as the card says. */
    public static String card(Lang lang, CardMemory card) {
        if (card.freeKnown()) {
            return card.totalKnown() ? lang.get(KEY + "card", megabytes(card.free()), megabytes(card.total()))
                    : lang.get(KEY + "cardFree", megabytes(card.free()));
        }
        return card.totalKnown() ? lang.get(KEY + "cardTotal", megabytes(card.total())) : lang.get(KEY + "cardUnknown");
    }

    /** What the simplified images take now, would take with these settings once that can be told, and the most they may. */
    public static String usage(Lang lang, CardMemory.Forecast forecast) {
        if (forecast.expectedKnown()) {
            return lang.get(KEY + "usageExpected", megabytes(forecast.now()), megabytes(forecast.expected()), megabytes(forecast.most()));
        }
        return lang.get(KEY + "usage", megabytes(forecast.now()), megabytes(forecast.most()));
    }

    /** The error when the card's memory is used up or may be, the warning when most of it may be; null for nothing to say. */
    public static @Nullable String warning(Lang lang, CardMemory.Forecast forecast) {
        // No slider to lower while the mod chooses: what else there is to do.
        if (forecast.automatic() && forecast.state().error()) return lang.get(KEY + "fullAuto");
        return switch (forecast.state()) {
            case FULL -> lang.get(KEY + "full");
            case TOO_MUCH -> lang.get(KEY + "tooMuch", megabytes(forecast.missing()));
            case TIGHT -> lang.get(KEY + "tight");
            case ROOM, UNKNOWN -> null;
        };
    }

    /**
     * {@code tooltip}, then what the setting does to the card's memory: what is free, what the
     * simplified images take and may take, and the warning or the error there is to give.
     */
    public static Component after(Component tooltip, CardMemory card, CardMemory.Forecast forecast) {
        MutableComponent text = tooltip.copy().append("\n\n").append(grey(card(I18n::get, card)))
                .append("\n").append(grey(usage(I18n::get, forecast)));
        String warning = warning(I18n::get, forecast);
        return warning == null ? text : text.append("\n\n").append(Component.literal(warning)
                .withStyle(style -> style.withColor(colorOf(forecast.state()) & 0xFFFFFF)));
    }

    private static Component grey(String text) {
        return Component.literal(text).withStyle(ChatFormatting.GRAY);
    }

    /** The colour of what is said of a forecast: red for an error, yellow for a warning. */
    public static int colorOf(CardMemory.State state) {
        return state.error() ? RED : state == CardMemory.State.TIGHT ? YELLOW : GREY;
    }
}
