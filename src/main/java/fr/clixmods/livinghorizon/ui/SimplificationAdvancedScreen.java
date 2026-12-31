package fr.clixmods.livinghorizon.ui;

import fr.clixmods.livinghorizon.FarConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static fr.clixmods.livinghorizon.ui.FarConfigScreen.bool;
import static fr.clixmods.livinghorizon.ui.FarConfigScreen.integer;
import static fr.clixmods.livinghorizon.ui.FarConfigScreen.opens;
import static fr.clixmods.livinghorizon.ui.FarConfigScreen.unit;

/**
 * The settings of the simplified images that are rarely changed, behind <i>Advanced...</i> under
 * <i>Simplification</i>: kept off the main screen, and off Sodium's page, which opens this one.
 */
public final class SimplificationAdvancedScreen extends SideOptionsScreen {
    private static final String KEY = "livinghorizon.options.";

    public SimplificationAdvancedScreen(@Nullable Screen parent) {
        super(parent, Minecraft.getInstance().options, Component.translatable(KEY + "simplificationAdvanced.title"));
    }

    @Override
    protected void addOptions() {
        if (list == null) return;
        FarConfig c = FarConfig.get();
        list.addSmall(
                bool("impostorShading", c.impostorShading, v -> c.impostorShading = v),
                bool("impostorTurn", c.impostorTurn, v -> c.impostorTurn = v));
        // A whole row: its name is long in most languages.
        list.addBig(unit("impostorTurnDistance", "blocks", FarConfig.MIN_TURN_DISTANCE, FarConfig.MAX_TURN_DISTANCE,
                c.impostorTurnDistance, v -> c.impostorTurnDistance = v));
        // How many, under it, greyed out while there are none.
        List<OptionInstance<Integer>> most = List.of(integer("maxScopedModels", FarConfig.MIN_SCOPED_MODELS,
                FarConfig.MAX_SCOPED_MODELS, c.maxScopedModels, v -> c.maxScopedModels = v, 0));
        list.addBig(bool("scopedModels", c.scopedModels, v -> {
            c.scopedModels = v;
            enable(most, v);
        }));
        most.forEach(list::addBig);
        enable(most, c.scopedModels);
        list.addSmall(opens(this, "impostorPreview", ImpostorScreen::new), null);
    }

    @Override
    protected boolean showsVideoMemory() {
        return true;
    }

    @Override
    public void removed() {
        FarConfig.save();
    }
}
