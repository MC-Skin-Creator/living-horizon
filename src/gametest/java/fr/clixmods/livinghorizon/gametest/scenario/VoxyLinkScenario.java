package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.compat.terrain.depth.FarDepth;
import fr.clixmods.livinghorizon.compat.Links;
import fr.clixmods.livinghorizon.compat.terrain.depth.OcclusionQueries;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Voxy without Iris ({@code --with voxy}; issue #467): its shader pipeline's data refers to Iris's
 * classes, and looking it up without Iris turned the whole link off. The link must be on, and say
 * Iris is missing only when it is. Then a stone wall and a row of cows behind it; the player walks
 * away until the wall is Voxy's, past the render distance, and the cows the mod's copies: every cow
 * is hidden behind it. Without a pack Voxy writes its depth into the game's itself, so that part
 * passed with the link off too (the same pictures): it guards the case, the link check is the fix's.
 *
 * <p>Voxy draws here only with Mesa told to say 4.6 ({@code MESA_GL_VERSION_OVERRIDE=4.6
 * MESA_GLSL_VERSION_OVERRIDE=460}) and Fabric Loader 0.19.5 (Voxy 0.2.21's mixin plugin). Without
 * Voxy it says so.
 */
public final class VoxyLinkScenario implements Scenario {
    private static final String[] MOBS = {"cow"};
    private static final int COUNT = 12;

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
        context.runOnClient(minecraft -> {
            minecraft.options.entityDistanceScaling().set(0.5);
            minecraft.options.renderDistance().set(8);
        });
        Scene.configure(context, config -> {
            config.impostors = Simplification.OFF;
            config.onlyOverTerrain = false;
            config.depthOcclusion = true;
            config.hideOccludedMobs = true;
            config.optOcclusionQueries = true;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            context.waitTicks(100);
            String voxy = "missing";
            for (Links.Report link : context.computeOnClient(minecraft -> Links.report())) {
                Scene.log("voxylink link " + link.mod() + ": " + link.status());
                if (link.mod().equals("Voxy")) voxy = link.status();
            }
            if (!voxy.startsWith("linked") || voxy.contains("its depth not used")) throw new AssertionError("Voxy's link is off: " + voxy);
            boolean iris = Platform.isModLoaded("iris");
            if (iris == voxy.contains("no Iris")) {
                throw new AssertionError("Voxy's link " + (iris ? "says Iris is missing" : "does not say Iris is missing") + ": " + voxy);
            }

            // The wall 60 blocks ahead, the cows 20 blocks behind it; Voxy takes the chunks in as
            // the client receives them.
            Scene.command(world, "execute at @p run fill ~-40 ~-1 ~60 ~40 ~24 ~62 stone");
            Scene.row(world, MOBS, COUNT, 80, 5.0);
            context.waitTicks(200);
            // Walk away: the wall is Voxy's past the render distance, the cows the mod's copies.
            Scene.command(world, "tp @a 0 ~ -200 0 0");
            context.waitTicks(600);
            String depth = context.computeOnClient(minecraft -> FarDepth.state());
            int shown = context.computeOnClient(minecraft -> FarPlayerTracker.get().mobs().shown().size());
            Scene.log("voxylink far terrain depth: " + depth);
            Scene.log("voxylink remembered shown=" + shown);
            Scene.screenshot(context, this, "far");
            Scene.configure(context, config -> config.debugDepthView = 1);
            Scene.screenshot(context, this, "far-depth");
            Scene.configure(context, config -> config.debugDepthView = 0);
            context.waitTicks(40);
            int hidden = context.computeOnClient(minecraft -> OcclusionQueries.culled());
            Scene.log("voxylink hidden behind Voxy's wall: " + hidden + " of " + shown);
            Scene.configure(context, config -> config.hideOccludedMobs = false);
            context.waitTicks(20);
            Scene.screenshot(context, this, "far-drawn");
            if (shown < COUNT) throw new AssertionError("Only " + shown + " of " + COUNT + " cows remembered");
            if (hidden != COUNT) throw new AssertionError("Behind Voxy's wall " + hidden + " cows hidden, not " + COUNT);
            Scene.log("voxylink done");
        } finally {
            Scene.configure(context, config -> {
                config.hideOccludedMobs = true;
                config.debugDepthView = 0;
            });
            context.runOnClient(minecraft -> {
                minecraft.options.entityDistanceScaling().set(1.0);
                minecraft.options.renderDistance().set(12);
            });
        }
    }
}
