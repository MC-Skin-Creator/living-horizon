package fr.clixmods.livinghorizon.ui;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Map;

/**
 * How much a setting weighs on the frame rate, as Sodium rates its own: said at the end of the
 * setting's tooltip on the mod's screens, and handed to Sodium for its page, which says it in its
 * own words. The same levels and colours as Sodium's ({@code OptionImpact}). A setting not listed
 * here says nothing.
 */
public enum Impact {
    LOW(ChatFormatting.GREEN), MEDIUM(ChatFormatting.YELLOW), HIGH(ChatFormatting.GOLD), VARIES(ChatFormatting.WHITE);

    /** By the {@code FarConfig} field each setting sets. */
    private static final Map<String, Impact> SETTINGS = Map.ofEntries(
            Map.entry("impostors", HIGH),
            Map.entry("impostorEntities", MEDIUM),
            Map.entry("impostorPlayers", MEDIUM),
            Map.entry("impostorBirds", MEDIUM),
            Map.entry("impostorAnimation", LOW),
            Map.entry("impostorPlayerPostures", LOW),
            Map.entry("dissolveMobs", LOW),
            Map.entry("impostorDistance", HIGH),
            Map.entry("impostorPixels", MEDIUM),
            Map.entry("impostorAnimationDistance", LOW),
            Map.entry("scopedModels", VARIES),
            Map.entry("maxScopedModels", VARIES),
            Map.entry("impostorMemoryAuto", VARIES),
            Map.entry("impostorMobMemory", VARIES),
            Map.entry("impostorPlayerMemory", VARIES));

    private final ChatFormatting colour;

    Impact(ChatFormatting colour) {
        this.colour = colour;
    }

    /** The impact of the setting of that field, or null when it says none. */
    public static @Nullable Impact of(String name) {
        return SETTINGS.get(name);
    }

    /** "Performance impact: High", the level in its colour. */
    public Component line() {
        return Component.translatable("livinghorizon.options.impact",
                        Component.translatable("livinghorizon.options.impact." + name().toLowerCase(Locale.ROOT))
                                .withStyle(colour))
                .withStyle(ChatFormatting.GRAY);
    }

    /** {@code tooltip}, then the impact of the setting {@code name} after a blank line, if it has one. */
    public static Component after(Component tooltip, String name) {
        Impact impact = of(name);
        return impact == null ? tooltip : tooltip.copy().append("\n\n").append(impact.line());
    }
}
