package fr.clixmods.livinghorizon.ui;

import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorDisk;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * A bar at the top of the screen while the simplified images are being made: baking them costs
 * frames, and without it a player took the stutter for a problem. A wave starts when pictures
 * wait to be made and ends a second after none does; the bar shows how many of the wave are
 * ready. It only shows for a wave of a few pictures, or one that lasts. The first wave of a game
 * whose pictures were never made (nothing saved on disk) also says so once in the chat.
 */
public final class BakeProgress {
    /** Pictures waiting, or milliseconds a wave lasts, before the bar shows: a lone picture is made unseen. */
    private static final int SHOW_FROM = 3;
    private static final long SHOW_AFTER = 1000, HIDE_AFTER = 1000;
    private static final int WIDTH = 182, HEIGHT = 5;

    /** Pictures ready when the wave started, and the most it held. */
    private static int startFinished, total;
    private static long startedAt, emptySince;
    private static boolean active, told;

    private BakeProgress() {
    }

    public static void draw(GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || hidden(minecraft)) return;
        long now = System.currentTimeMillis();
        int waiting = ImpostorAtlas.waiting(), finished = ImpostorAtlas.finished();
        if (waiting > 0) {
            if (!active) {
                active = true;
                startFinished = finished;
                startedAt = now;
                total = 0;
                // Never made before: the first stutter of the game is said once in the chat.
                if (!told && ImpostorDisk.saved() == 0 && ImpostorAtlas.sheets() == 0) {
                    told = true;
                    say(minecraft, Component.translatable("livinghorizon.bake.first"));
                }
            }
            emptySince = 0;
        } else if (active) {
            if (emptySince == 0) emptySince = now;
            if (now - emptySince > HIDE_AFTER) active = false;
        }
        // The bar itself only on demand (Debug Options): the chat line above says it once.
        if (!active || !fr.clixmods.livinghorizon.FarConfig.get().debugBakeProgress) return;
        int done = Math.max(0, finished - startFinished);
        total = Math.max(total, done + waiting);
        if (total < SHOW_FROM && now - startedAt < SHOW_AFTER) return;

        int x = (graphics.guiWidth() - WIDTH) / 2, y = 12;
        Component text = Component.translatable("livinghorizon.bake.progress", Math.min(done, total), total);
        graphics.drawCenteredString(minecraft.font, text, graphics.guiWidth() / 2, 2, 0xFFFFFFFF);
        graphics.fill(x, y, x + WIDTH, y + HEIGHT, 0xA0000000);
        int filled = total == 0 ? WIDTH : Math.round(WIDTH * Math.min(1f, done / (float) total));
        graphics.fill(x, y, x + filled, y + HEIGHT, 0xFF70C8FF);
    }

    /** The GUI hidden (F1). From 26.2 the overlay says so itself. */
    private static boolean hidden(Minecraft minecraft) {
        //? if >=26.2 {
        /*return minecraft.gui.hud.isHidden();
        *///?} else
        return minecraft.options.hideGui;
    }

    private static void say(Minecraft minecraft, Component message) {
        //? if >=26.1 {
        /*minecraft.gui.getChat().addClientSystemMessage(message);
        *///?} else {
        minecraft.gui.getChat().addMessage(message);
        //?}
    }
}
