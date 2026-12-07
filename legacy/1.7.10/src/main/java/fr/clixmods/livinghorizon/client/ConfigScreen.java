package fr.clixmods.livinghorizon.client;

import cpw.mods.fml.client.config.GuiConfig;
import cpw.mods.fml.client.config.IConfigElement;
import fr.clixmods.livinghorizon.LivingHorizon;
import fr.clixmods.livinghorizon.Settings;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.common.config.ConfigElement;

import java.util.List;

/**
 * The mod's settings screen, Forge's own, opened from the mod list: the settings of
 * {@link Settings}, named and explained by the lang files' {@code livinghorizon.options.*} keys.
 */
public final class ConfigScreen extends GuiConfig {
    @SuppressWarnings({"rawtypes", "unchecked"})
    public ConfigScreen(GuiScreen parent) {
        super(parent, (List<IConfigElement>) (List) new ConfigElement(Settings.config().getCategory(Settings.MOBS))
                        .getChildElements(),
                LivingHorizon.MOD_ID, false, false, I18n.format("livinghorizon.options.title"),
                I18n.format("livinghorizon.options.mobs.creatures"));
    }
}
