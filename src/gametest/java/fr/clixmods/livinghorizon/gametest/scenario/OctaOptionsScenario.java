package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.PolygonStats;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * The options of the octahedral impostors side by side: a cow, a villager and a horse, seen from
 * 15 degrees above at the distances where a cow is 100, 30 and 10 pixels tall, as models, as
 * classic pictures, and as octahedral ones with every option on, then each one changed alone.
 * Always Simplify keeps them pictures however close. Screenshots {@code octaoptions-<px>-<case>}.
 */
public final class OctaOptionsScenario implements Scenario {
    private record Case(String name, Consumer<FarConfig> set) {
    }

    private static final Case[] ALL = {
            new Case("models", c -> c.impostors = Simplification.OFF),
            new Case("classic", c -> c.picturesIn(Simplification.CLASSIC)),
            new Case("octa-all", c -> {
            }),
            new Case("octa-noblend", c -> c.impostorOctaBlend = false),
            new Case("octa-noparallax", c -> c.impostorOctaParallax = false),
            new Case("octa-nonormals", c -> c.impostorOctaNormals = false),
            new Case("octa-bands", c -> c.impostorOctaBands = true),
            new Case("octa-grid16", c -> c.impostorOctaGrid = 16),
    };

    private final String name;
    private final Case[] cases;
    /** Pixels a cow (1.4 blocks) is tall at each distance, the window 480 pixels high, 70 degrees. */
    private final int[] pixelsTall;

    /** Every option, at 100, 30 and 10 pixels. */
    public OctaOptionsScenario() {
        this("octaoptions", ALL, new int[]{100, 30, 10});
    }

    private OctaOptionsScenario(String name, Case[] cases, int[] pixelsTall) {
        this.name = name;
        this.cases = cases;
        this.pixelsTall = pixelsTall;
    }

    /**
     * Under a shader pack ({@code run.sh octashaders --shaders <pack>}): models, classic pictures and
     * octahedral ones, which the pack draws as the frame nearest the camera, at 100 and 30 pixels.
     */
    public static OctaOptionsScenario underShaders() {
        return new OctaOptionsScenario("octashaders", new Case[]{ALL[0], ALL[1], ALL[2]}, new int[]{100, 30});
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            minecraft.options.entityDistanceScaling().set(0.5);
            minecraft.options.fov().set(70);
            // No crosshair or hand over the figures.
            hideGui(minecraft, true);
        });
        Scene.configure(context, OctaOptionsScenario::defaults);
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            double ground = context.computeOnClient(minecraft -> minecraft.player.getY());
            Scene.command(world, String.format(Locale.ROOT, "summon cow -2.5 %.2f 60 {NoAI:1b,Rotation:[150f,0f]}", ground));
            Scene.command(world, String.format(Locale.ROOT, "summon villager 0 %.2f 60 {NoAI:1b,Rotation:[200f,0f]}", ground));
            Scene.command(world, String.format(Locale.ROOT, "summon horse 2.5 %.2f 60 {NoAI:1b,Rotation:[250f,0f]}", ground));
            context.waitTicks(40);
            double perRadian = 480 / (2 * Math.tan(Math.toRadians(35)));
            for (int pixels : pixelsTall) {
                double distance = 1.4 * perRadian / pixels;
                double up = distance * Math.tan(Math.toRadians(15));
                double z = 60 - distance;
                Scene.command(world, String.format(Locale.ROOT, "setblock 0 %d %d glass",
                        (int) Math.floor(ground + up) - 1, (int) Math.floor(z)));
                Scene.command(world, String.format(Locale.ROOT, "tp @p 0.5 %.2f %.2f 0 15",
                        Math.floor(ground + up), Math.floor(z) + 0.5));
                context.waitTicks(30);
                for (Case shot : cases) {
                    Scene.configure(context, config -> {
                        defaults(config);
                        shot.set.accept(config);
                    });
                    // A change of grid or normal maps bakes every picture again.
                    context.waitTicks(10);
                    context.runOnClient(minecraft -> ImpostorAtlas.sheets());
                    context.waitTicks(name.equals("octashaders") ? 200 : 90);
                    context.runOnClient(minecraft -> Scene.log(name + " " + pixels + "px " + shot.name
                            + " octahedral=" + ImpostorAtlas.octahedral() + " grid=" + ImpostorAtlas.grid()
                            + " baked=" + ImpostorAtlas.sheets() + " failed=" + ImpostorAtlas.failed()
                            + " impostors=" + PolygonStats.impostors() + " models=" + PolygonStats.models()));
                    Scene.screenshot(context, this, pixels + "-" + shot.name);
                }
            }
            context.runOnClient(minecraft -> hideGui(minecraft, false));
        }
    }

    private static void hideGui(net.minecraft.client.Minecraft minecraft, boolean hide) {
        //? if >=26.2 {
        /*if (minecraft.gui.hud.isHidden() != hide) minecraft.gui.hud.toggle();
        *///?} else
        minecraft.options.hideGui = hide;
    }

    private static void defaults(FarConfig config) {
        config.impostors = Simplification.OCTAHEDRAL;
        config.picturesIn(Simplification.OCTAHEDRAL);
        config.impostorOctaGrid = 8;
        config.impostorOctaBlend = true;
        config.impostorOctaParallax = true;
        config.impostorOctaNormals = true;
        config.impostorOctaBands = false;
        config.debugAllPictured = true;
        config.impostorDistance = 0;
        config.impostorPixels = 0;
        config.hideOccludedMobs = false;
    }
}
