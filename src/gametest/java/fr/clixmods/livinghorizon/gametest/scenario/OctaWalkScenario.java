package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.Locale;
import java.util.Map;

/**
 * Walking mobs as octahedral pictures against their models ({@code impostorAnimation}), to compare
 * two builds side by side: a mob walks east, moved a step a tick by the server, and the camera walks
 * with it, so that it is seen from one side while its legs move; a screenshot every
 * {@link #EVERY} ticks, at a few distances and from a few sides, models first, then pictures. Then
 * the video memory a dozen walking mobs' pictures take (their walks included), and the frame rate
 * with a walking crowd of pictures and of models. It asserts nothing: its screenshots and log lines
 * are compared from one build to another.
 */
public final class OctaWalkScenario implements Scenario {
    /** Mobs to walk, their data, and the height of their middle above their feet. */
    private static final String[][] MOBS = {
            {"villager", ",VillagerData:{profession:\"minecraft:farmer\",level:2,type:\"minecraft:plains\"}", "0.95"},
            {"cow", "", "0.7"},
            {"pig", "", "0.45"},
    };
    /** Blocks from the camera to the mob. */
    private static final int[] DISTANCES = {8, 24, 64};
    /** Degrees round from the mob's front the camera stands: its side, and between its side and its front. */
    private static final int[] SIDES = {90, 45};
    /** Screenshots of each walk, and ticks between two. */
    private static final int SHOTS = 16, EVERY = 2;
    /** Blocks a mob walks a tick: about a strolling mob. */
    private static final double PACE = 0.1;
    /** A dozen mobs of fixed looks, for the video memory. */
    private static final String[][] SET = {
            {"villager", ",VillagerData:{profession:\"minecraft:farmer\",level:2,type:\"minecraft:plains\"}"},
            {"cow", ""}, {"pig", ""}, {"sheep", ",Color:0b"}, {"chicken", ""}, {"horse", ",Variant:513"},
            {"zombie", ""}, {"skeleton", ""}, {"creeper", ""}, {"spider", ""}, {"iron_golem", ""}, {"fox", ""},
    };

    /** How far east the mobs have walked, in blocks. */
    private double walked;

    @Override
    public String name() {
        return "octawalk";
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
        Scene.configure(context, OctaWalkScenario::pictures);
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.command(world, "time set noon");
            Scene.command(world, "weather clear");
            double ground = context.computeOnClient(minecraft -> minecraft.player.getY());
            for (String[] mob : MOBS) {
                clear(world);
                context.waitTicks(10);
                walked = 0;
                Scene.command(world, String.format(Locale.ROOT, "tp @p 0.5 %.2f 0.5", ground));
                Scene.command(world, String.format(Locale.ROOT, "summon %s 0.5 %.2f 0.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,"
                        + "Rotation:[-90f,0f]%s}", mob[0], ground, mob[1]));
                double middle = Double.parseDouble(mob[2]);
                for (boolean pictured : new boolean[]{false, true}) {
                    Scene.configure(context, pictured ? OctaWalkScenario::pictures : OctaWalkScenario::models);
                    // Walked long enough for its resting picture, then the pictures of its walk, to be baked.
                    camera(world, 24, 90, ground, middle);
                    walk(context, world, pictured ? 300 : 40);
                    for (int distance : DISTANCES) {
                        for (int side : SIDES) {
                            camera(world, distance, side, ground, middle);
                            walk(context, world, 4);
                            for (int shot = 0; shot < SHOTS; shot++) {
                                walk(context, world, EVERY);
                                Scene.screenshot(context, this, String.format(Locale.ROOT, "%s-%d-%03d-%02d-%s", mob[0], distance, side,
                                        shot, pictured ? "pictures" : "models"));
                            }
                        }
                    }
                }
            }
            memory(context, world, ground);
            frameRate(context, world, ground);
            context.runOnClient(minecraft -> hideGui(minecraft, false));
        }
    }

    /**
     * The camera {@code distance} blocks from the mob walking at {@link #walked}, {@code side}
     * degrees round from its front (east) towards the south, looking at its middle.
     */
    private void camera(TestSingleplayerContext world, int distance, int side, double ground, double middle) {
        double a = Math.toRadians(side), mobX = 0.5 + walked, mobZ = 0.5;
        double x = mobX + distance * Math.cos(a), z = mobZ + distance * Math.sin(a);
        float yaw = (float) Math.toDegrees(Math.atan2(-(mobX - x), mobZ - z));
        float pitch = (float) Math.toDegrees(Math.atan2(1.62 - middle, distance));
        Scene.command(world, String.format(Locale.ROOT, "tp @p %.3f %.2f %.3f %.2f %.2f", x, ground, z, yaw, pitch));
    }

    /** {@code ticks} ticks of the server walking every mob east, the camera walking with them. */
    private void walk(ClientGameTestContext context, TestSingleplayerContext world, int ticks) {
        for (int i = 0; i < ticks; i++) {
            walked += PACE;
            world.getServer().runOnServer(server -> {
                for (Entity entity : server.overworld().getAllEntities()) {
                    if (!(entity instanceof LivingEntity mob) || entity instanceof Player) continue;
                    mob.setPos(mob.getX() + PACE, mob.getY(), mob.getZ());
                    mob.setYRot(-90f);
                    mob.setYBodyRot(-90f);
                    mob.setYHeadRot(-90f);
                }
            });
            // From the player's own place: a bare ~ is the server's, at the world's spawn.
            Scene.command(world, String.format(Locale.ROOT, "execute as @p at @s run tp @s ~%.2f ~ ~", PACE));
            context.waitTick();
        }
    }

    /**
     * The video memory the pictures of a dozen walking mobs take, their walks included, counted from
     * the textures made, and as the build counts it.
     */
    private void memory(ClientGameTestContext context, TestSingleplayerContext world, double ground) {
        clear(world);
        context.waitTicks(10);
        walked = 0;
        Scene.command(world, String.format(Locale.ROOT, "tp @p 0.5 %.2f 0.5 -90 5", ground));
        for (int i = 0; i < SET.length; i++) {
            Scene.command(world, String.format(Locale.ROOT, "summon %s 30.5 %.2f %.2f {NoAI:1b,Silent:1b,PersistenceRequired:1b,"
                    + "Rotation:[-90f,0f]%s}", SET[i][0], ground, 0.5 + (i - (SET.length - 1) / 2.0) * 2.5, SET[i][1]));
        }
        Scene.configure(context, OctaWalkScenario::pictures);
        for (int wait = 0; wait < 40; wait++) {
            walk(context, world, 20);
            if (context.computeOnClient(minecraft -> ImpostorAtlas.waiting() == 0 && ImpostorAtlas.sheets() >= 3 * SET.length)) break;
        }
        walk(context, world, 40);
        Scene.screenshot(context, this, "set-pictures");
        context.runOnClient(minecraft -> Scene.log(String.format(Locale.ROOT,
                "octawalk memory: %d sheets, textures %.1f MB, as counted %.1f MB, %d pages, bake costs %s",
                ImpostorAtlas.sheets(), textures() / 1048576.0, ImpostorAtlas.memory(false) / 1048576.0, ImpostorAtlas.pages(),
                java.util.Arrays.toString(ImpostorAtlas.costs()))));
    }

    /** Frames a second with 64 cows walking on screen, as pictures and as models: averaged over ten seconds each. */
    private void frameRate(ClientGameTestContext context, TestSingleplayerContext world, double ground) {
        clear(world);
        context.waitTicks(10);
        walked = 0;
        for (int i = 0; i < 64; i++) {
            Scene.command(world, String.format(Locale.ROOT, "summon cow %.2f %.2f %.2f {NoAI:1b,Silent:1b,PersistenceRequired:1b,"
                    + "Rotation:[-90f,0f]}", 0.5 + (i % 8 - 3.5) * 3, ground, 30.5 + i / 8 * 3));
        }
        Scene.command(world, String.format(Locale.ROOT, "tp @p 0.5 %.2f 0.5 0 8", ground));
        for (boolean pictured : new boolean[]{true, false}) {
            Scene.configure(context, pictured ? OctaWalkScenario::pictures : OctaWalkScenario::models);
            walk(context, world, 200);
            Scene.screenshot(context, this, "crowd-" + (pictured ? "pictures" : "models"));
            int sum = 0;
            for (int i = 0; i < 10; i++) {
                walk(context, world, 20);
                sum += context.computeOnClient(minecraft -> minecraft.getFps());
            }
            int fps = sum;
            context.runOnClient(minecraft -> Scene.log(String.format(Locale.ROOT, "octawalk frame rate, 64 walking cows as %s: %.1f fps",
                    pictured ? "pictures" : "models", fps / 10.0)));
        }
    }

    /**
     * Bytes of video memory the pictures' textures take: every page with its mip levels, every
     * normal map beside one, every table beside a page (read by reflection, so that a build without
     * them counts nothing for them).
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
        config.impostorAnimation = true;
        config.impostorAnimationDistance = 256;
        config.optStillTiny = false;
    }

    /** Every mob drawn as its octahedral pictures, walking, whatever its distance. */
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
