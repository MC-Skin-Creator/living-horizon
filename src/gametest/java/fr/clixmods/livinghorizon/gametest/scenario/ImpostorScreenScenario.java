package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorKey;
import fr.clixmods.livinghorizon.ui.ImpostorScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The impostor screen with two figures of one name: villagers in two outfits. The atlas hands
 * its figures out in order of last use, which the world changes every frame; the screen must
 * keep its rows in place whatever that order. The villagers stand close, drawn by the game
 * itself, so that only this scenario uses their pictures: once in one order, once in the other,
 * a screenshot after each, which must be the same.
 */
public final class ImpostorScreenScenario implements Scenario {
    private static final String[] PROFESSIONS = {"farmer", "librarian"};

    @Override
    public String name() {
        return "impostorscreen";
    }

    @Override
    public void run(ClientGameTestContext context) {
        Scene.configure(context, config -> config.impostors = Simplification.OCTAHEDRAL);
        // The "Saving world" notice in a corner, after a new world is made, would tell the two
        // screenshots apart.
        context.runOnClient(minecraft -> minecraft.options.showAutosaveIndicator().set(false));
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            for (int i = 0; i < PROFESSIONS.length; i++) {
                Scene.command(world, "execute at @p run summon villager ~" + (i * 3 - 1.5) + " ~ ~6 {NoAI:1b,"
                        + "VillagerData:{profession:\"minecraft:" + PROFESSIONS[i] + "\",type:\"minecraft:plains\",level:1}}");
            }
            context.waitTicks(40);
            List<ImpostorKey> keys = context.computeOnClient(minecraft -> {
                List<ImpostorKey> found = new ArrayList<>();
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (!(entity instanceof LivingEntity) || entity == minecraft.player) continue;
                    ImpostorKey key = ImpostorKey.of(entity);
                    ImpostorAtlas.request(key, entity);
                    if (!found.contains(key)) found.add(key);
                }
                return found;
            });
            context.waitTicks(80);
            // The sheets of earlier scenarios stay: the mobs keep theirs from one world to the next.
            int baked = context.computeOnClient(minecraft ->
                    (int) keys.stream().filter(key -> ImpostorAtlas.sheet(key) != null).count());
            Scene.log("impostorscreen keys=" + keys.size() + " baked=" + baked);
            if (keys.size() != 2 || baked != 2) {
                throw new AssertionError("Expected two villager pictures, got " + keys.size() + " keys, " + baked + " baked");
            }

            // Figures turning and walking on their cards would tell the two screenshots apart.
            ImpostorScreen.still(true);
            context.setScreen(() -> new ImpostorScreen(null));
            context.runOnClient(minecraft -> keys.forEach(ImpostorAtlas::sheet));
            Path first = Scene.screenshot(context, this, "first");
            context.runOnClient(minecraft -> {
                for (int i = keys.size() - 1; i >= 0; i--) ImpostorAtlas.sheet(keys.get(i));
            });
            Path second = Scene.screenshot(context, this, "second");
            // More figures than the screen holds at GUI scale 2, for the scroll bar.
            for (String kind : new String[]{"cow", "sheep", "pig", "chicken", "horse", "wolf"}) {
                Scene.command(world, "execute at @p run summon " + kind + " ~ ~ ~8 {NoAI:1b}");
            }
            context.waitTicks(10);
            context.runOnClient(minecraft -> {
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (entity instanceof LivingEntity && entity != minecraft.player) ImpostorAtlas.request(ImpostorKey.of(entity), entity);
                }
            });
            context.waitTicks(60);
            // A click on the first card opens its whole sheet, a second click goes back.
            context.getInput().setCursorPos(62, 110);
            context.getInput().pressMouse(0);
            context.waitTicks(2);
            boolean openedAtOne = context.computeOnClient(minecraft -> ((ImpostorScreen) minecraft.screen).opened() != null);
            context.getInput().pressMouse(0);
            context.waitTicks(2);
            // At GUI scale 2, as most players have it: the window's pixels are twice the screen's.
            context.runOnClient(minecraft -> minecraft.options.guiScale().set(2));
            // A new size makes the game work its GUI scale out again.
            context.getInput().resizeWindow(856, 480);
            context.setScreen(() -> new ImpostorScreen(null));
            context.waitTicks(5);
            context.getInput().setCursorPos(124, 220);
            context.getInput().pressMouse(0);
            context.waitTicks(2);
            boolean opened = context.computeOnClient(minecraft -> ((ImpostorScreen) minecraft.screen).opened() != null);
            Scene.screenshot(context, this, "sheet");
            context.getInput().pressMouse(0);
            context.waitTicks(2);
            boolean closed = context.computeOnClient(minecraft -> ((ImpostorScreen) minecraft.screen).opened() == null);
            // The scroll bar under the cards, dragged from its left end to the right.
            double barY = context.computeOnClient(minecraft -> (double) ((ImpostorScreen) minecraft.screen).barY());
            double before = context.computeOnClient(minecraft -> ((ImpostorScreen) minecraft.screen).scrolled());
            context.getInput().setCursorPos(30, barY * 2 + 6);
            context.getInput().holdMouse(0);
            context.waitTicks(2);
            context.getInput().moveCursor(500, 0);
            context.waitTicks(2);
            context.getInput().releaseMouse(0);
            context.waitTicks(2);
            double after = context.computeOnClient(minecraft -> ((ImpostorScreen) minecraft.screen).scrolled());
            Scene.screenshot(context, this, "scrolled");
            context.runOnClient(minecraft -> minecraft.options.guiScale().set(1));
            context.getInput().resizeWindow(854, 480);
            Scene.log("impostorscreen click at scale 1 opened=" + openedAtOne + ", at scale 2 opened=" + opened
                    + " closed=" + closed + ", scroll bar dragged " + before + " -> " + after);
            if (!openedAtOne || !opened || !closed) {
                throw new AssertionError("A click on a card did not open its sheet, or a second did not close it");
            }
            if (after <= before) throw new AssertionError("Dragging the scroll bar did not scroll the cards");
            ImpostorScreen.still(false);

            // The same villagers octahedral: tagged so on their cards, their sheets taller.
            Scene.configure(context, config -> config.picturesIn(Simplification.OCTAHEDRAL));
            context.setScreen(() -> null);
            context.waitTicks(10);
            context.runOnClient(minecraft -> {
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (entity instanceof LivingEntity && entity != minecraft.player) ImpostorAtlas.request(ImpostorKey.of(entity), entity);
                }
            });
            context.waitTicks(120);
            context.setScreen(() -> new ImpostorScreen(null));
            Scene.screenshot(context, this, "octahedral");
            context.runOnClient(minecraft -> ((ImpostorScreen) minecraft.screen).open(ImpostorAtlas.shown(keys.get(0))));
            Scene.screenshot(context, this, "octahedral-sheet");
            context.setScreen(() -> null);
            Scene.configure(context, config -> config.picturesIn(Simplification.CLASSIC));

            context.runOnClient(minecraft -> minecraft.options.showAutosaveIndicator().set(true));
            long changed = changedPixels(first, second);
            Scene.log("impostorscreen changed=" + changed);
            if (changed > 0) throw new AssertionError("The impostor screen's rows moved: " + changed + " pixels changed");
        }
    }

    private static long changedPixels(Path first, Path second) {
        try {
            BufferedImage a = ImageIO.read(first.toFile()), b = ImageIO.read(second.toFile());
            long changed = 0;
            for (int y = 0; y < Math.min(a.getHeight(), b.getHeight()); y++) {
                for (int x = 0; x < Math.min(a.getWidth(), b.getWidth()); x++) {
                    if (a.getRGB(x, y) != b.getRGB(x, y)) changed++;
                }
            }
            return changed;
        } catch (IOException e) {
            throw new AssertionError("Could not read the screenshots", e);
        }
    }
}
