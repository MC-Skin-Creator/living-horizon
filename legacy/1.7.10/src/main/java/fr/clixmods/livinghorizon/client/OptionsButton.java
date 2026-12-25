package fr.clixmods.livinghorizon.client;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiOptions;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.client.event.GuiScreenEvent;

import java.util.List;

/**
 * The *Living Horizon...* button on the game's Options screen, as on the newer versions: it opens
 * the mod's settings ({@link ConfigScreen}), and *Done* there comes back to the Options screen.
 * It takes the empty place of the grid left of *Super Secret Settings...*, or, when another mod
 * filled it, the band under *FOV*; never beside *Done*.
 */
public final class OptionsButton {
    /** A button id the game's Options screen does not use (100 to 200, and 8675309). */
    static final int ID = 0x4C48;
    private static final int WIDTH = 150, HEIGHT = 20;
    /** The last button added, and the list it is in, for a test. */
    static GuiButton last;
    static List<GuiButton> lastList;

    @SubscribeEvent
    @SuppressWarnings("unchecked")
    public void onInit(GuiScreenEvent.InitGuiEvent.Post event) {
        if (!(event.gui instanceof GuiOptions)) return;
        List<GuiButton> buttons = event.buttonList;
        int[] place = place(event.gui.width, event.gui.height, buttons);
        last = new GuiButton(ID, place[0], place[1], WIDTH, HEIGHT, I18n.format("livinghorizon.options.open"));
        lastList = buttons;
        buttons.add(last);
    }

    @SubscribeEvent
    public void onAction(GuiScreenEvent.ActionPerformedEvent.Post event) {
        if (event.gui instanceof GuiOptions && event.button.id == ID) {
            Minecraft.getMinecraft().displayGuiScreen(new ConfigScreen(event.gui));
        }
    }

    /** Where the button goes: the first of its places that no other button covers. */
    static int[] place(int width, int height, List<GuiButton> buttons) {
        int[][] places = {
                {width / 2 - 155, height / 6 + 42},
                {width / 2 - 75, height / 6 + 15},
        };
        for (int[] place : places) {
            if (free(place[0], place[1], buttons)) return place;
        }
        return places[1];
    }

    private static boolean free(int x, int y, List<GuiButton> buttons) {
        for (GuiButton button : buttons) {
            if (x < button.xPosition + button.width && button.xPosition < x + WIDTH
                    && y < button.yPosition + button.height && button.yPosition < y + HEIGHT) return false;
        }
        return true;
    }
}
