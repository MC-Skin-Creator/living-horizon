package fr.clixmods.livinghorizon.ui;

import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorViews;
import fr.clixmods.livinghorizon.render.impostor.SheetLayer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
//? if <1.21.2
//import com.mojang.blaze3d.systems.RenderSystem;
//? if >=1.21.2 && <1.21.6
//import net.minecraft.client.renderer.rendertype.RenderTypes;

/** The simplified images on a screen: a picture of a sheet, a part of it, or of any texture. */
final class SheetDrawing {
    private SheetDrawing() {
    }

    /** One view of a classic sheet, or one frame of an octahedral one, {@code size} pixels square; false while it is read back. */
    static boolean picture(GuiGraphics graphics, ImpostorAtlas.Sheet sheet, SheetLayer layer, int picture, int x, int y, int size) {
        int tile = ImpostorViews.TILE;
        return region(graphics, sheet, layer, picture % ImpostorViews.VIEWS * tile, picture / ImpostorViews.VIEWS * tile, tile, tile, x, y, size, size);
    }

    /**
     * Part of a sheet, from ({@code px}, {@code py}) in its own pixels, its pictures a tile each,
     * {@code pw} by {@code ph} of them, drawn {@code w} by {@code h}; false while it is read back.
     */
    static boolean region(GuiGraphics graphics, ImpostorAtlas.Sheet sheet, SheetLayer layer, int px, int py, int pw, int ph,
                          int x, int y, int w, int h) {
        ImpostorAtlas.Shown shown = ImpostorAtlas.shown(sheet, layer);
        if (shown == null) return false;
        texture(graphics, shown.id(), shown.width(), shown.height(), px, shown.top() + py, pw, ph, x, y, w, h);
        return true;
    }

    /** Part of a texture of {@code wide} by {@code tall} pixels, drawn {@code w} by {@code h}; upside down from {@code py} up where {@code ph} is negative. */
    static void texture(GuiGraphics graphics, Identifier id, int wide, int tall, int px, int py, int pw, int ph,
                        int x, int y, int w, int h) {
        //? if >=1.21.6 {
        graphics.blit(id, x, y, x + w, y + h, px / (float) wide, (px + pw) / (float) wide, py / (float) tall, (py + ph) / (float) tall);
        //?} elif >=1.21.2 {
        /*graphics.blit(RenderTypes::guiTextured, id, x, y, (float) px, (float) py, w, h, pw, ph, wide, tall);
        *///?} else {
        /*// Blended, as the newer versions draw it: the pictures' edges are see-through.
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.blit(id, x, y, w, h, px, py, pw, ph, wide, tall);
        RenderSystem.disableBlend();
        *///?}
    }

    /** A box's outline, a pixel thick, inside it. */
    static void outline(GuiGraphics graphics, int x, int y, int w, int h, int argb) {
        graphics.fill(x, y, x + w, y + 1, argb);
        graphics.fill(x, y + h - 1, x + w, y + h, argb);
        graphics.fill(x, y + 1, x + 1, y + h - 1, argb);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, argb);
    }
}
