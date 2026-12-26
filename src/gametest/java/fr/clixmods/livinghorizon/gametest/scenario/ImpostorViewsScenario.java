package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorKey;
import fr.clixmods.livinghorizon.render.impostor.LiveTiles;
import fr.clixmods.livinghorizon.ui.ImpostorScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import javax.imageio.ImageIO;

/**
 * Each view of the impostor screen in a large window, with octahedral pictures of mobs in the
 * distance behind it: {@code run.sh impostorviews --shaders <pack>}. Under a shader pack those are
 * drawn from the live texture, which the Shaders view must show upright, its first tiles at the top;
 * without one it says it is not used.
 */
public final class ImpostorViewsScenario implements Scenario {
    private static final String[] KINDS = {"villager", "cow", "pig", "sheep", "chicken", "horse", "wolf"};
    /** Colours a drawn figure brings at least; the empty view has the background's and the text's. */
    private static final int COLOURS = 60;

    @Override
    public String name() {
        return "impostorviews";
    }

    @Override
    public void run(ClientGameTestContext context) {
        Scene.configure(context, config -> {
            config.picturesIn(Simplification.OCTAHEDRAL);
            config.impostorDistance = 24;
            config.mobMaxDistance = 256;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.row(world, KINDS, 2, 40, 3);
            // The chat's lines are gone from the pictures by then.
            context.waitTicks(240);
            for (int i = 0; i < 60 && context.computeOnClient(minecraft -> ImpostorAtlas.waiting()) > 0; i++) context.waitTicks(10);
            context.runOnClient(minecraft -> minecraft.options.guiScale().set(2));
            context.getInput().resizeWindow(1920, 1080);
            context.waitTicks(20);
            boolean live = context.computeOnClient(minecraft -> ImpostorAtlas.octahedralLive() && !LiveTiles.failed());
            int tiles = context.computeOnClient(minecraft -> LiveTiles.used());
            Scene.log("impostorviews: live " + live + ", " + tiles + " tiles in use");

            context.setScreen(() -> new ImpostorScreen(null));
            ImpostorKey cow = context.computeOnClient(minecraft -> {
                List<ImpostorAtlas.Baked> baked = ImpostorAtlas.baked();
                return baked.stream().map(ImpostorAtlas.Baked::key).filter(key -> key.toString().contains("cow")).findFirst().orElseThrow();
            });
            for (ImpostorScreen.View view : ImpostorScreen.View.values()) {
                context.runOnClient(minecraft -> ((ImpostorScreen) minecraft.screen).open(cow, view));
                context.waitTicks(20);
                Path shot = Scene.screenshot(context, this, view.name().toLowerCase(Locale.ROOT));
                if (view != ImpostorScreen.View.LIVE || !live) continue;
                int[] middle = context.computeOnClient(minecraft -> ((ImpostorScreen) minecraft.screen).pictureAt());
                int scale = context.computeOnClient(minecraft -> (int) minecraft.getWindow().getGuiScale());
                int colours = colours(shot, middle[0] * scale, middle[1] * scale);
                Scene.log("impostorviews: " + colours + " colours in the live view");
                if (tiles == 0) throw new AssertionError("impostorviews: a pack is on and no figure has a live tile");
                if (colours < COLOURS) throw new AssertionError("impostorviews: no figure at the top of the live view, " + colours + " colours");
            }
            context.setScreen(() -> null);
            context.runOnClient(minecraft -> minecraft.options.guiScale().set(1));
            context.getInput().resizeWindow(854, 480);
        }
    }

    /** How many colours the upper half of the picture's pane holds, right of {@code x} and above {@code y}, its middle. */
    private static int colours(Path shot, int x, int y) {
        try {
            BufferedImage image = ImageIO.read(shot.toFile());
            Set<Integer> found = new HashSet<>();
            for (int row = y / 2; row < y; row++) {
                for (int column = x; column < image.getWidth(); column++) found.add(image.getRGB(column, row) & 0xFFFFFF);
            }
            return found.size();
        } catch (IOException e) {
            throw new AssertionError("Could not read the screenshot", e);
        }
    }
}
