package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.compat.Links;
import fr.clixmods.livinghorizon.compat.terrain.world.DrawnGround;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import fr.clixmods.livinghorizon.gametest.Scene;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * {@link HillScenario} with Voxy (`--sodium --with voxy`, Mesa told to say 4.6: the {@code game-test}
 * skill), then what the mod reads of its world: the hill along a line and down a column, and <i>Only Over
 * Terrain</i>, which draws the mobs before the hill and knows there is nothing under a hole in the
 * ground. A Voxy whose world is not read (0.1 to 0.2.6 were not) has every distant mob hidden there.
 */
public final class VoxyHillScenario extends HillScenario {
    /** A chunk with no block at all, past the render distance. */
    private static final int HOLE_X = -64, HOLE_Z = 80;
    private static final int ANSWERED_WITHIN = 600;

    public VoxyHillScenario() {
        super("voxyhill", "voxy", "Voxy", false);
    }

    @Override
    void prepare(ClientGameTestContext context, TestSingleplayerContext world) {
        Scene.command(world, "fill " + HOLE_X + " -64 " + HOLE_Z + " " + (HOLE_X + 15) + " " + (GROUND - 1) + " " + (HOLE_Z + 15) + " air");
    }

    /**
     * Voxy takes a chunk in as the player leaves it behind: they go away and come back. Lowering the render
     * distance alone does nothing up to 0.2.6, which looks for the chunk once the game has thrown it away.
     */
    @Override
    void handOver(ClientGameTestContext context, TestSingleplayerContext world) {
        Scene.command(world, "tp @a 0.5 " + (GROUND + 6) + " -400 0 1");
        context.waitTicks(200);
        Scene.command(world, "tp @a 0.5 " + (GROUND + 6) + " 0.5 0 1");
    }

    @Override
    void check(ClientGameTestContext context, List<BufferedImage> bare) {
        BufferedImage over = shot(context, "over-terrain", config -> config.onlyOverTerrain = true);
        for (int waited = 0; waited < ANSWERED_WITHIN && changed(List.of(over), bare, true) < ENOUGH; waited += 40) {
            over = shot(context, "over-terrain", config -> { });
        }
        Scene.configure(context, config -> config.onlyOverTerrain = false);
        int drawn = changed(List.of(over), bare, true);
        Scene.log("voxyhill: " + drawn + " pixels of mobs before the hill with Only Over Terrain; "
                + context.computeOnClient(minecraft -> DrawnGround.status()));
        if (drawn < ENOUGH) throw new AssertionError("voxyhill: Only Over Terrain hides the mobs over Voxy's terrain (" + drawn + " pixels)");

        String link = "none";
        for (Links.Report report : context.computeOnClient(minecraft -> Links.report())) {
            if (report.mod().equals("Voxy")) link = report.status();
        }
        Scene.log("voxyhill link: " + link + "; " + context.computeOnClient(minecraft -> FarWorld.status() + ", drawn to "
                + (int) FarWorld.drawnDistance() + ", clear to " + (int) FarWorld.clearDistance()));
        if (!link.startsWith("linked")) throw new AssertionError("voxyhill: Voxy's link is off: " + link);

        Vec3 eye = context.computeOnClient(minecraft -> minecraft.player.getEyePosition());
        double hit = wait(context, FarWorld.probe(eye, new Vec3(0, 0, 1), 300));
        Optional<FarWorld.Surface> top = wait(context, FarWorld.surface(0, HILL + 2));
        Scene.log("voxyhill world: the hill is " + hit + " blocks away, its top " + top);
        if (Math.abs(hit - (HILL - eye.z)) > 2) throw new AssertionError("voxyhill: the hill read " + hit + " blocks away, not " + (HILL - eye.z));
        if (top.isEmpty() || top.get().y() != HILL_TOP || top.get().block() == null || !top.get().block().is(Blocks.STONE)) {
            throw new AssertionError("voxyhill: the hill's top read as " + top);
        }

        expect(context, "before the hill", 8, 96, "TERRAIN");
        expect(context, "over the hole", HOLE_X + 8, HOLE_Z + 8, "VOID");
    }

    private static void expect(ClientGameTestContext context, String where, int x, int z, String expected) {
        String answer = "";
        for (int waited = 0; waited < ANSWERED_WITHIN && !answer.equals(expected); waited++) {
            answer = context.computeOnClient(minecraft -> {
                String now = GuessedGroundScenario.answer(minecraft, x, z);
                DrawnGround.ask();
                return now;
            });
            context.waitTick();
        }
        Scene.log("voxyhill ground " + where + ": " + answer);
        if (!answer.equals(expected)) throw new AssertionError("voxyhill: ground " + where + " is " + answer + ", not " + expected);
    }

    private static <T> T wait(ClientGameTestContext context, CompletableFuture<T> answer) {
        for (int waited = 0; waited < ANSWERED_WITHIN && !answer.isDone(); waited++) context.waitTick();
        if (!answer.isDone()) throw new AssertionError("voxyhill: Voxy's world did not answer");
        return answer.join();
    }
}
