package fr.clixmods.livinghorizon.client;

import cpw.mods.fml.client.config.GuiConfig;
import cpw.mods.fml.client.config.IConfigElement;
import fr.clixmods.livinghorizon.LivingHorizon;
import fr.clixmods.livinghorizon.Settings;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.common.config.ConfigElement;

import java.util.ArrayList;
import java.util.List;

/**
 * The mod's settings screen, Forge's own, opened from the mod list: the settings of
 * {@link Settings}, named and explained by the lang files' {@code livinghorizon.options.*} keys.
 */
public final class ConfigScreen extends GuiConfig {
    public ConfigScreen(GuiScreen parent) {
        super(parent, elements(), LivingHorizon.MOD_ID, false, false, I18n.format("livinghorizon.options.title"));
    }

    /** Every setting in one list: the players' first, then the mobs', the birds', the simplification's, as on the newer versions' screen. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static List<IConfigElement> elements() {
        List<IConfigElement> all = new ArrayList<IConfigElement>();
        for (String category : new String[]{Settings.PLAYERS, Settings.MOBS, Settings.BIRDS, Settings.SIMPLIFICATION}) {
            all.addAll((List<IConfigElement>) (List) new ConfigElement(Settings.config().getCategory(category))
                    .getChildElements());
        }
        return all;
    }
}
