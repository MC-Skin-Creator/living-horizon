package fr.clixmods.livinghorizon.ui;

import fr.clixmods.livinghorizon.FarConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import static fr.clixmods.livinghorizon.ui.FarConfigScreen.bool;
import static fr.clixmods.livinghorizon.ui.FarConfigScreen.chunks;

/**
 * The options of the octahedral simplified images ({@code impostorOctahedral}): how many frames
 * they are baked from, and what their shader does with them. The same rows are on Sodium's page.
 */
public final class OctahedralScreen extends SideOptionsScreen {
    private static final String KEY = "livinghorizon.options.";

    public OctahedralScreen(@Nullable Screen parent) {
        super(parent, Minecraft.getInstance().options, Component.translatable(KEY + "impostorOctaSettings"));
    }

    @Override
    protected void addOptions() {
        if (list == null) return;
        FarConfig c = FarConfig.get();
        list.addSmall(bool("impostorOctahedral", c.impostorOctahedral, v -> c.impostorOctahedral = v), null);
        list.addBig(chunks("impostorOctaGrid", FarConfig.MIN_OCTA_GRID, FarConfig.MAX_OCTA_GRID, c.impostorOctaGrid,
                v -> c.impostorOctaGrid = v));
        list.addSmall(
                bool("impostorOctaBlend", c.impostorOctaBlend, v -> c.impostorOctaBlend = v),
                bool("impostorOctaParallax", c.impostorOctaParallax, v -> c.impostorOctaParallax = v),
                bool("impostorOctaNormals", c.impostorOctaNormals, v -> c.impostorOctaNormals = v),
                bool("impostorOctaBands", c.impostorOctaBands, v -> c.impostorOctaBands = v));
    }

    @Override
    public void removed() {
        FarConfig.save();
    }
}
