package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.util.Locale;
import java.util.Map;

/**
 * A turntable of octahedral pictures against their models, to compare two builds side by side: the
 * camera goes round a mob at a few distances, a screenshot every {@link #STEP} degrees, models first,
 * then pictures. Then the video memory the pictures of a dozen mobs take, counted from the textures
 * made (pages, normal maps, palettes), and the frame rate with a crowd of pictures and of models. It
 * asserts nothing: its screenshots and log lines are compared from one build to another.
 */
public final class OctaOrbitScenario implements Scenario {
    /** Mobs to go round, their data, and the height of their middle above their feet. */
    private static final String[][] MOBS = {
            {"villager", ",VillagerData:{profession:\"minecraft:farmer\",level:2,type:\"minecraft:plains\"}", "0.95"},
            {"cow", "", "0.7"},
            {"pig", "", "0.45"},
    };
    /** Blocks from the camera to the mob. */
    private static final int[] DISTANCES = {8, 24, 64};
    /** Degrees between two screenshots round a mob. */
    private static final int STEP = 15;
    /**
     * A shorter round with {@code -Dlh.orbit=quick}, for a slow run (a shader pack on llvmpipe): two
     * mobs, one distance, every 45 degrees, and no frame rate.
     */
    private static final boolean QUICK = "quick".equals(System.getProperty("lh.orbit"));
    /** A dozen mobs of fixed looks, for the video memory. */
    private static final String[][] SET = {
            {"villager", ",VillagerData:{profession:\"minecraft:farmer\",level:2,type:\"minecraft:plains\"}"},
            {"cow", ""}, {"pig", ""}, {"sheep", ",Color:0b"}, {"chicken", ""}, {"horse", ",Variant:513"},
            {"zombie", ""}, {"skeleton", ""}, {"creeper", ""}, {"spider", ""}, {"iron_golem", ""}, {"fox", ""},
    };

    @Override
    public String name() {
        return "octaorbit";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.getInput().resizeWindow(1280, 720);
        context.waitTicks(20);
        context.runOnClient(minecraft -> {
            minecraft.options.fov().set(70);
            minecraft.options.entityDistanceScaling().set(5.0);
            hideGui(minecraft, true);
        });
        Scene.configure(context, OctaOrbitScenario::pictures);
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.command(world, "time set noon");
            Scene.command(world, "weather clear");
            double ground = context.computeOnClient(minecraft -> minecraft.player.getY());
            for (String[] mob : QUICK ? java.util.Arrays.copyOf(MOBS, 2) : MOBS) {
                clear(world);
                context.waitTicks(10);
                Scene.command(world, String.format(Locale.ROOT, "summon %s 0.5 %.2f 0.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,"
                        + "Rotation:[0f,0f]%s}", mob[0], ground, mob[1]));
                double middle = ground + Double.parseDouble(mob[2]);
                for (boolean pictured : new boolean[]{false, true}) {
                    Scene.configure(context, pictured ? OctaOrbitScenario::pictures : OctaOrbitScenario::models);
                    Scene.command(world, "time set noon");
                    // The pictures baked before the first one is taken, from the front.
                    orbit(world, 0, 0, ground, middle);
                    context.waitTicks(pictured ? 200 : 40);
                    for (int distance : QUICK ? new int[]{24} : DISTANCES) {
                        for (int angle = 0; angle < 360; angle += QUICK ? 45 : STEP) {
                            orbit(world, distance, angle, ground, middle);
                            context.waitTicks(3);
                            Scene.screenshot(context, this, String.format(Locale.ROOT, "%s-%d-%03d-%s", mob[0], distance, angle,
                                    pictured ? "pictures" : "models"));
                        }
                    }
                }
            }
            memory(context, world, ground);
            if (!QUICK) frameRate(context, world, ground);
            context.runOnClient(minecraft -> hideGui(minecraft, false));
        }
    }

    /** The camera {@code distance} blocks from the mob, {@code angle} degrees round from its front, looking at its middle. */
    private static void orbit(TestSingleplayerContext world, int distance, int angle, double ground, double middle) {
        double d = Math.max(distance, 8), a = Math.toRadians(angle);
        // The mob faces south (+z): its front is seen from the south, then round by the west.
        double x = 0.5 - d * Math.sin(a), z = 0.5 + d * Math.cos(a);
        float yaw = (float) Math.toDegrees(Math.atan2(-(0.5 - x), 0.5 - z));
        float pitch = (float) Math.toDegrees(Math.atan2(ground + 1.62 - middle, d));
        Scene.command(world, String.format(Locale.ROOT, "tp @p %.3f %.2f %.3f %.2f %.2f", x, ground, z, yaw, pitch));
    }

    /** The video memory the pictures of a dozen mobs take, counted from the textures made, and as the build counts it. */
    private void memory(ClientGameTestContext context, TestSingleplayerContext world, double ground) {
        clear(world);
        context.waitTicks(10);
        for (int i = 0; i < SET.length; i++) {
            Scene.command(world, String.format(Locale.ROOT, "summon %s %.2f %.2f 30.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,"
                    + "Rotation:[180f,0f]%s}", SET[i][0], 0.5 + (i - (SET.length - 1) / 2.0) * 2.5, ground, SET[i][1]));
        }
        Scene.configure(context, OctaOrbitScenario::pictures);
        Scene.command(world, String.format(Locale.ROOT, "tp @p 0.5 %.2f 0.5 0 5", ground));
        for (int wait = 0; wait < 30; wait++) {
            context.waitTicks(20);
            if (context.computeOnClient(minecraft -> ImpostorAtlas.waiting() == 0 && ImpostorAtlas.sheets() >= SET.length)) break;
        }
        context.waitTicks(40);
        Scene.screenshot(context, this, "set-pictures");
        context.runOnClient(minecraft -> Scene.log(String.format(Locale.ROOT,
                "octaorbit memory: %d sheets, textures %.1f MB, as counted %.1f MB, %d pages, bake costs %s",
                ImpostorAtlas.sheets(), textures() / 1048576.0, ImpostorAtlas.memory(false) / 1048576.0, ImpostorAtlas.pages(),
                java.util.Arrays.toString(ImpostorAtlas.costs()))));
    }

    /** Frames a second with 64 cows on screen, as pictures and as models: averaged over ten seconds each. */
    private void frameRate(ClientGameTestContext context, TestSingleplayerContext world, double ground) {
        clear(world);
        context.waitTicks(10);
        for (int i = 0; i < 64; i++) {
            Scene.command(world, String.format(Locale.ROOT, "summon cow %.2f %.2f %.2f {NoAI:1b,Silent:1b,PersistenceRequired:1b,"
                    + "Rotation:[%df,0f]}", 0.5 + (i % 8 - 3.5) * 3, ground, 30.5 + i / 8 * 3, i * 45 % 360));
        }
        Scene.command(world, String.format(Locale.ROOT, "tp @p 0.5 %.2f 0.5 0 8", ground));
        for (boolean pictured : new boolean[]{true, false}) {
            Scene.configure(context, pictured ? OctaOrbitScenario::pictures : OctaOrbitScenario::models);
            context.waitTicks(200);
            Scene.screenshot(context, this, "crowd-" + (pictured ? "pictures" : "models"));
            int sum = 0;
            for (int i = 0; i < 10; i++) {
                context.waitTicks(20);
                sum += context.computeOnClient(minecraft -> minecraft.getFps());
            }
            int fps = sum;
            context.runOnClient(minecraft -> Scene.log(String.format(Locale.ROOT, "octaorbit frame rate, 64 cows as %s: %.1f fps",
                    pictured ? "pictures" : "models", fps / 10.0)));
        }
    }

    /**
     * Bytes of video memory the pictures' textures take: every page with its mip levels, every
     * normal map beside one, every palette texture beside a packed one (read by reflection, so that
     * a build without them counts nothing for them).
     */
    private static long textures() {
        long bytes = 0;
        for (int number = 0; number < ImpostorAtlas.pages(); number++) bytes += levels(ImpostorAtlas.pageWidth(number), ImpostorAtlas.pageHeight(number));
        for (int number : pagesOf("NORMALS")) bytes += levels(ImpostorAtlas.pageWidth(number), ImpostorAtlas.pageHeight(number));
        int row;
        try {
            row = Class.forName("fr.clixmods.livinghorizon.render.impostor.TrimmedFrames").getField("ROW").getInt(null);
        } catch (ReflectiveOperationException e) {
            row = 256;
        }
        for (String tables : new String[]{"TABLES", "PALETTES"}) {
            for (int number : pagesOf(tables)) bytes += 4L * row * (ImpostorAtlas.pageHeight(number) / 64);
        }
        return bytes;
    }

    private static long levels(int width, int height) {
        long bytes = 0;
        for (int level = 0; level < ImpostorAtlas.MIPS; level++) bytes += 4L * (width >> level) * (height >> level);
        return bytes;
    }

    @SuppressWarnings("unchecked")
    private static java.util.Set<Integer> pagesOf(String field) {
        try {
            java.lang.reflect.Field f = ImpostorAtlas.class.getDeclaredField(field);
            f.setAccessible(true);
            return ((Map<Integer, ?>) f.get(null)).keySet();
        } catch (ReflectiveOperationException e) {
            return java.util.Set.of();
        }
    }

    private static void clear(TestSingleplayerContext world) {
        Scene.command(world, "tp @e[type=!player] 0 -200 0");
        Scene.command(world, "kill @e[type=!player]");
    }

    private static void hideGui(net.minecraft.client.Minecraft minecraft, boolean hide) {
        //? if >=26.2 {
        /*if (minecraft.gui.hud.isHidden() != hide) minecraft.gui.hud.toggle();
        *///?} else
        minecraft.options.hideGui = hide;
    }

    private static void common(FarConfig config) {
        config.impostorDistance = 0;
        config.impostorPixels = 0;
        config.hideOccludedMobs = false;
    }

    /** Every mob drawn as its octahedral picture, whatever its distance. */
    private static void pictures(FarConfig config) {
        common(config);
        config.impostors = Simplification.OCTAHEDRAL;
        config.picturesIn(Simplification.OCTAHEDRAL);
        config.debugAllPictured = true;
    }

    /** Every mob drawn as its model. */
    private static void models(FarConfig config) {
        common(config);
        config.impostors = Simplification.OFF;
        config.debugAllPictured = false;
    }
}
