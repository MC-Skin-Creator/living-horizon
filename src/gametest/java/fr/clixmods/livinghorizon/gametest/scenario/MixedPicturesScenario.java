package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.DepthFar;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import org.lwjgl.opengl.GL11C;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;

/**
 * Every octahedral picture shows its own mob: the pictures of five mobs are thrown away and made again
 * many times over, and each mob must look the same every time. A page whose upload read memory already
 * freed showed pieces of another mob: one time in fifteen on 1.21.5, and on AMD's driver only, so a
 * pass on another graphics card says nothing.
 */
public final class MixedPicturesScenario implements Scenario {
    private static final String[] MOBS = {"blaze", "allay", "spider", "enderman", "cow"};
    private static final double AWAY = 40, APART = 4;
    private static final int ROUNDS = 40;
    /** Pixels of a mob that may change from one round to the next; a wrong picture changes a hundred or more. */
    private static final int ALLOWED = 20;

    @Override
    public String name() {
        return "mixedpictures";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.entityDistanceScaling().set(0.5));
        Scene.configure(context, config -> {
            config.impostors = Simplification.OCTAHEDRAL;
            config.impostorDistance = 24;
            config.impostorPixels = 0;
            config.hideOccludedMobs = false;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.command(world, "difficulty easy");
            for (int i = 0; i < MOBS.length; i++) {
                Scene.command(world, "summon minecraft:" + MOBS[i] + " " + (i - (MOBS.length - 1) / 2.0) * APART + " -60 " + AWAY
                        + " {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f]}");
            }
            context.waitTicks(40);
            context.runOnClient(minecraft -> minecraft.options.fov().set(30));
            context.waitTicks(5);
            // The farthest chunks, drawn late, move the horizon behind the mobs by a pixel or two.
            Scene.waitForTerrain(context, world);
            String card = context.computeOnClient(minecraft -> DepthFar.openGl() ? GL11C.glGetString(GL11C.GL_RENDERER) : "Vulkan");
            BufferedImage[] rounds = new BufferedImage[ROUNDS];
            for (int round = 0; round < ROUNDS; round++) {
                context.runOnClient(minecraft -> ImpostorAtlas.regenerate());
                context.waitTicks(40);
                for (int i = 0; i < 20 && context.computeOnClient(minecraft -> ImpostorAtlas.waiting()) > 0; i++) context.waitTicks(20);
                context.waitTicks(10);
                rounds[round] = read(Scene.screenshot(context, this, "round-" + round));
            }
            StringBuilder wrong = new StringBuilder();
            for (int mob = 0; mob < MOBS.length; mob++) {
                int usual = usual(rounds, mob);
                for (int round = 0; round < ROUNDS; round++) {
                    int unlike = unlike(rounds[round], rounds[usual], mob);
                    if (unlike > ALLOWED) wrong.append(MOBS[mob]).append(" in round ").append(round).append(" (").append(unlike).append(" pixels); ");
                }
            }
            Scene.log("mixedpictures " + ROUNDS + " rounds on " + card + ", wrong: " + (wrong.isEmpty() ? "none" : wrong));
            if (!wrong.isEmpty()) throw new AssertionError("mixedpictures: not the usual picture: " + wrong);
        }
    }

    /** The round in which a mob looks as it does in the most others: any one round may be the wrong one. */
    private static int usual(BufferedImage[] rounds, int mob) {
        int best = 0, most = -1;
        for (int round = 0; round < rounds.length; round++) {
            int alike = 0;
            for (BufferedImage other : rounds) if (unlike(rounds[round], other, mob) <= ALLOWED) alike++;
            if (alike > most) {
                most = alike;
                best = round;
            }
        }
        return best;
    }

    /** The pixels that differ between two screenshots, in the strip a mob stands in. */
    private static int unlike(BufferedImage a, BufferedImage b, int mob) {
        double perBlock = a.getHeight() / (2 * AWAY * Math.tan(Math.toRadians(15)));
        // Looking south, east (+x) is on the left.
        int middle = (int) (a.getWidth() / 2.0 - (mob - (MOBS.length - 1) / 2.0) * APART * perBlock), half = (int) (APART / 2 * perBlock);
        int count = 0;
        for (int y = a.getHeight() / 4; y < a.getHeight() * 3 / 4; y++) {
            for (int x = Math.max(0, middle - half); x < Math.min(a.getWidth(), middle + half); x++) {
                int p = a.getRGB(x, y), q = b.getRGB(x, y);
                if (Math.abs((p >> 16 & 0xFF) - (q >> 16 & 0xFF)) + Math.abs((p >> 8 & 0xFF) - (q >> 8 & 0xFF))
                        + Math.abs((p & 0xFF) - (q & 0xFF)) > 90) count++;
            }
        }
        return count;
    }

    private static BufferedImage read(Path path) {
        try {
            return ImageIO.read(path.toFile());
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
