package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.util.Locale;

/**
 * A villager's octahedral picture seen from 3 degrees to the next round a quarter turn, as models
 * and as pictures, to see where the picture changes from one frame to the next (under a shader
 * pack: run.sh octaswitch --shaders <pack>). Screenshots {@code octaswitch-<angle>-<mode>}.
 */
public final class OctaSwitchScenario implements Scenario {
    @Override
    public String name() {
        return "octaswitch";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.getInput().resizeWindow(854, 480);
        context.waitTicks(20);
        context.runOnClient(minecraft -> {
            minecraft.options.fov().set(70);
            minecraft.options.entityDistanceScaling().set(5.0);
            Scene.hideGui(minecraft, true);
        });
        Scene.configure(context, c -> pictures(c, true));
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.command(world, "time set noon");
            Scene.command(world, "weather clear");
            double ground = context.computeOnClient(minecraft -> minecraft.player.getY());
            Scene.command(world, String.format(Locale.ROOT, "summon villager 0.5 %.2f 0.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,"
                    + "Rotation:[0f,0f],VillagerData:{profession:\"minecraft:farmer\",level:2,type:\"minecraft:plains\"}}", ground));
            double middle = ground + 0.95;
            for (boolean pictured : new boolean[]{true, false}) {
                Scene.configure(context, c -> pictures(c, pictured));
                Scene.command(world, "time set noon");
                orbit(world, 16, 0, ground, middle);
                context.waitTicks(pictured ? 300 : 40);
                for (int angle = 0; angle <= 90; angle += 3) {
                    orbit(world, 16, angle, ground, middle);
                    context.waitTicks(3);
                    Scene.screenshot(context, this, String.format(Locale.ROOT, "%03d-%s", angle, pictured ? "pictures" : "models"));
                }
            }
            context.runOnClient(minecraft -> Scene.hideGui(minecraft, false));
        }
    }

    private static void orbit(TestSingleplayerContext world, int distance, int angle, double ground, double middle) {
        double a = Math.toRadians(angle);
        double x = 0.5 - distance * Math.sin(a), z = 0.5 + distance * Math.cos(a);
        float yaw = (float) Math.toDegrees(Math.atan2(-(0.5 - x), 0.5 - z));
        float pitch = (float) Math.toDegrees(Math.atan2(ground + 1.62 - middle, distance));
        Scene.command(world, String.format(Locale.ROOT, "tp @p %.3f %.2f %.3f %.2f %.2f", x, ground, z, yaw, pitch));
    }

    private static void pictures(FarConfig config, boolean pictured) {
        if (pictured) config.picturesIn(Simplification.OCTAHEDRAL);
        else config.impostors = Simplification.OFF;
        config.impostorOctaGrid = 8;
        config.debugAllPictured = pictured;
        config.impostorDistance = 0;
        config.impostorPixels = 0;
        config.hideOccludedMobs = false;
    }
}
