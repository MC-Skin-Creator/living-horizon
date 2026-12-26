package fr.clixmods.livinghorizon.gametest.scenario;

import com.mojang.blaze3d.platform.InputConstants;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.CardMemory;
import fr.clixmods.livinghorizon.render.GraphicsMemory;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorKey;
import fr.clixmods.livinghorizon.render.impostor.OrbitCamera;
import fr.clixmods.livinghorizon.render.impostor.SheetLayer;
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
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;

/**
 * The impostor screen with two figures of one name: villagers in two outfits. The atlas hands
 * its figures out in order of last use, which the world changes every frame; the screen must
 * keep its rows in place whatever that order. The villagers stand close, drawn by the game
 * itself, so that only this scenario uses their pictures: once in one order, once in the other,
 * a screenshot after each, which must be the same. Then, at GUI scale 2, the mouse: a row chosen,
 * the list's bar dragged, the figure turned round; and each view and layer of an octahedral figure,
 * a screenshot each, which must show something of its own.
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

            // So would the card's free memory, which other programs change.
            context.runOnClient(minecraft -> GraphicsMemory.pretend(CardMemory.of(8L << 30, 5L << 30)));
            // Figures turning and walking would tell the two screenshots apart.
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
            // At GUI scale 2, as most players have it: the window's pixels are twice the screen's.
            context.runOnClient(minecraft -> minecraft.options.guiScale().set(2));
            // A new size makes the game work its GUI scale out again.
            context.getInput().resizeWindow(856, 480);
            context.setScreen(() -> new ImpostorScreen(null));
            context.waitTicks(5);
            // A click on a row shows its figure: two rows, since the screen may open on either.
            click(context, ask(context, screen -> screen.rowAt(0)));
            ImpostorKey chosen = ask(context, ImpostorScreen::selected);
            click(context, ask(context, screen -> screen.rowAt(1)));
            ImpostorKey clicked = ask(context, ImpostorScreen::selected);
            // The figure turns with the mouse, in height too.
            OrbitCamera from = ask(context, ImpostorScreen::camera);
            drag(context, ask(context, ImpostorScreen::pictureAt), 60, 40);
            OrbitCamera to = ask(context, ImpostorScreen::camera);
            Scene.screenshot(context, this, "turned");
            // The list's bar, dragged down.
            double before = ask(context, ImpostorScreen::scrolled);
            drag(context, ask(context, ImpostorScreen::barAt), 0, 200);
            double after = ask(context, ImpostorScreen::scrolled);
            Scene.screenshot(context, this, "scrolled");
            Scene.log("impostorscreen chosen " + chosen + " -> " + clicked + ", camera " + from + " -> " + to
                    + ", scroll bar dragged " + before + " -> " + after);
            if (clicked == null || clicked.equals(chosen)) throw new AssertionError("A click on a row did not choose its figure");
            if (from.equals(to) || to.above() <= from.above()) throw new AssertionError("Dragging the figure did not turn it");
            if (after <= before) throw new AssertionError("Dragging the scroll bar did not scroll the list");

            // The same villagers octahedral: every view of one of them, then every layer.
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
            List<Path> shots = new ArrayList<>();
            for (ImpostorScreen.View view : ImpostorScreen.View.values()) {
                context.runOnClient(minecraft -> ((ImpostorScreen) minecraft.screen).open(ImpostorAtlas.shown(keys.get(0)), view));
                context.waitTicks(20);
                shots.add(Scene.screenshot(context, this, "octahedral-" + view.name().toLowerCase(Locale.ROOT)));
            }
            Set<SheetLayer> layers = context.computeOnClient(minecraft -> ImpostorAtlas.layers(ImpostorAtlas.sheet(keys.get(0))));
            Scene.log("impostorscreen layers " + layers);
            if (!layers.containsAll(Set.of(SheetLayer.ALPHA, SheetLayer.NORMALS, SheetLayer.DEPTH))) {
                throw new AssertionError("An octahedral villager has the layers " + layers + " only");
            }
            context.runOnClient(minecraft -> ((ImpostorScreen) minecraft.screen).open(ImpostorAtlas.shown(keys.get(0)), ImpostorScreen.View.SHEET));
            for (SheetLayer layer : layers) {
                context.runOnClient(minecraft -> ((ImpostorScreen) minecraft.screen).show(layer));
                context.waitTicks(20);
                Path shot = Scene.screenshot(context, this, "octahedral-layer-" + layer.name().toLowerCase(Locale.ROOT));
                if (layer != SheetLayer.COLOURS) shots.add(shot);
            }
            for (int i = 0; i < shots.size(); i++) {
                for (int j = 0; j < i; j++) {
                    if (changedPixels(shots.get(i), shots.get(j)) < 500) {
                        throw new AssertionError(shots.get(i).getFileName() + " shows the same as " + shots.get(j).getFileName());
                    }
                }
            }
            context.runOnClient(minecraft -> ((ImpostorScreen) minecraft.screen).show(SheetLayer.COLOURS));
            ImpostorScreen.still(false);
            context.runOnClient(minecraft -> {
                GraphicsMemory.pretend(null);
                minecraft.options.guiScale().set(1);
            });
            context.getInput().resizeWindow(854, 480);
            context.setScreen(() -> null);
            Scene.configure(context, config -> config.picturesIn(Simplification.CLASSIC));

            context.runOnClient(minecraft -> minecraft.options.showAutosaveIndicator().set(true));
            long changed = changedPixels(first, second);
            Scene.log("impostorscreen changed=" + changed);
            if (changed > 0) throw new AssertionError("The impostor screen's rows moved: " + changed + " pixels changed");
        }
    }

    private static <T> T ask(ClientGameTestContext context, Function<ImpostorScreen, T> question) {
        return context.computeOnClient(minecraft -> question.apply((ImpostorScreen) minecraft.screen));
    }

    /** A click, at GUI scale 2. */
    private static void click(ClientGameTestContext context, int[] at) {
        context.getInput().setCursorPos(at[0] * 2, at[1] * 2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
    }

    /** The mouse pressed at a place, moved and let go, at GUI scale 2. */
    private static void drag(ClientGameTestContext context, int[] from, int right, int down) {
        context.getInput().setCursorPos(from[0] * 2, from[1] * 2);
        context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        context.getInput().moveCursor(right, down);
        context.waitTicks(2);
        context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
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
