package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.compat.Links;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.platform.Platform;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Iris without Distant Horizons ({@code --shaders <pack>}): Iris 1.12's {@code DHCompatInternal}
 * names Distant Horizons' classes in its methods, and looking one of them up without Distant
 * Horizons threw out of the link, which crashed the game on its first frame. The game must draw a
 * world under the pack, with distant mobs pictured, and the Iris link be on, saying that it has no
 * Distant Horizons depth when Distant Horizons is not there. Without Iris it says so and stops.
 */
public final class IrisLinkScenario implements Scenario {
    private static final String[] MOBS = {"cow", "sheep"};
    private static final String NO_DH_DEPTH = "no Distant Horizons depth under a pack";

    @Override
    public String name() {
        return "irislink";
    }

    @Override
    public void run(ClientGameTestContext context) {
        if (!Platform.isModLoaded("iris")) {
            Scene.log("irislink skipped: Iris is not installed (run.sh irislink --shaders <pack zip>)");
            return;
        }
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            // Mobs past the entity distance: their pictures are baked under the pack.
            Scene.row(world, MOBS, 6, 70, 5.0);
            context.waitTicks(200);
            Scene.screenshot(context, this, "world");
            String iris = "missing";
            for (Links.Report link : context.computeOnClient(minecraft -> Links.report())) {
                Scene.log("irislink link " + link.mod() + ": " + link.status());
                if (link.mod().equals("Iris")) iris = link.status();
            }
            if (!iris.startsWith("linked")) throw new AssertionError("Iris's link is off: " + iris);
            if (!Platform.isModLoaded("distanthorizons") && !iris.contains(NO_DH_DEPTH)) {
                throw new AssertionError("Without Distant Horizons, Iris's link does not say it has no depth of it: " + iris);
            }
            Scene.log("irislink done");
        }
    }
}
