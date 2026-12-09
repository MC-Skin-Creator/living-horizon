package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.compat.FarDepth;
import fr.clixmods.livinghorizon.compat.Links;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.platform.Platform;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * The link to Voxy's renderer, with Voxy and without Iris ({@code --with voxy}; issue #467): its
 * shader pipeline's data refers to Iris's classes, and looking it up without Iris turned the whole
 * link off. The link is looked at, not the depth: Voxy draws here only with Mesa told to say 4.6
 * ({@code MESA_GL_VERSION_OVERRIDE=4.6 MESA_GLSL_VERSION_OVERRIDE=460}) and Fabric Loader 0.19.5.
 * With Iris it must say nothing of a missing Iris. Without Voxy it says so.
 */
public final class VoxyLinkScenario implements Scenario {
    @Override
    public String name() {
        return "voxylink";
    }

    @Override
    public void run(ClientGameTestContext context) {
        if (!Platform.isModLoaded("voxy")) {
            Scene.log("voxylink skipped: Voxy is not installed (--with voxy)");
            return;
        }
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            context.waitTicks(100);
            String voxy = "missing";
            for (Links.Report link : context.computeOnClient(minecraft -> Links.report())) {
                Scene.log("voxylink link " + link.mod() + ": " + link.status());
                if (link.mod().equals("Voxy")) voxy = link.status();
            }
            Scene.log("voxylink far terrain depth: " + context.computeOnClient(minecraft -> FarDepth.state()));
            if (!voxy.startsWith("linked")) throw new AssertionError("Voxy's link is off: " + voxy);
            boolean iris = Platform.isModLoaded("iris");
            if (iris == voxy.contains("no Iris")) {
                throw new AssertionError("Voxy's link " + (iris ? "says Iris is missing" : "does not say Iris is missing") + ": " + voxy);
            }
            Scene.log("voxylink done");
        }
    }
}
