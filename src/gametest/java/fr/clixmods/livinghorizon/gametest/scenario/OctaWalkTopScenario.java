package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.Locale;

/**
 * Walking mobs as octahedral pictures seen from above: a mob walks east, moved a step a tick by
 * the server, and the camera flies with it, looking down on it from a few heights. Models first,
 * then the pictures walking, then the pictures standing (*Animated Pictures* off), a screenshot every
 * {@link #EVERY} ticks, so that a step of the walk can be told from the resting picture. It asserts
 * nothing: its screenshots are compared from one build to another.
 */
public final class OctaWalkTopScenario implements Scenario {
    /** Mobs to walk, their data, and the height of their middle above their feet. */
    private static final String[][] MOBS = {
            {"villager", ",VillagerData:{profession:\"minecraft:farmer\",level:2,type:\"minecraft:plains\"}", "0.95"},
            {"cow", "", "0.7"},
    };
    /** Degrees the camera looks down on the mob from. */
    private static final int[] ELEVATIONS = {30, 60, 85};
    /** Blocks from the camera to the mob's middle. */
    private static final int DISTANCE = 20;
    /** Degrees round from the mob's front the camera stands. */
    private static final int SIDE = 70;
    /** Screenshots of each walk, and ticks between two. */
    private static final int SHOTS = 10, EVERY = 2;
    /** Blocks a mob walks a tick: about a strolling mob. */
    private static final double PACE = 0.1;
    /** What the mob is drawn as. */
    private static final String[] MODES = {"models", "walking", "still"};

    /** How far east the mobs have walked, in blocks. */
    private double walked;
    private double ground, middle;
    private int elevation;

    @Override
    public String name() {
        return "octawalktop";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.getInput().resizeWindow(1280, 720);
        context.waitTicks(20);
        context.runOnClient(minecraft -> {
            minecraft.options.fov().set(30);
            minecraft.options.entityDistanceScaling().set(5.0);
            Scene.hideGui(minecraft, true);
        });
        Scene.configure(context, config -> mode(config, "walking"));
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.command(world, "gamemode creative @a");
            Scene.command(world, "time set noon");
            Scene.command(world, "weather clear");
            ground = context.computeOnClient(minecraft -> minecraft.player.getY());
            context.runOnClient(minecraft -> {
                minecraft.player.getAbilities().flying = true;
                minecraft.player.onUpdateAbilities();
            });
            for (String[] mob : MOBS) {
                clear(world);
                context.waitTicks(10);
                walked = 0;
                middle = Double.parseDouble(mob[2]);
                Scene.command(world, String.format(Locale.ROOT, "summon %s 0.5 %.2f 0.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b,"
                        + "Rotation:[-90f,0f]%s}", mob[0], ground, mob[1]));
                for (String mode : MODES) {
                    Scene.configure(context, config -> mode(config, mode));
                    elevation = 30;
                    // Walked long enough for its resting picture, then the pictures of its walk, to be baked.
                    walk(context, world, mode.equals("models") ? 40 : 300);
                    for (int e : ELEVATIONS) {
                        elevation = e;
                        walk(context, world, 4);
                        for (int shot = 0; shot < SHOTS; shot++) {
                            walk(context, world, EVERY);
                            Scene.screenshot(context, this, String.format(Locale.ROOT, "%s-%02d-%02d-%s", mob[0], e, shot, mode));
                        }
                    }
                }
            }
            context.runOnClient(minecraft -> Scene.hideGui(minecraft, false));
        }
    }

    /** The camera {@link #DISTANCE} blocks from the walking mob's middle, {@link #elevation} degrees above it. */
    private void camera(TestSingleplayerContext world) {
        double a = Math.toRadians(SIDE), e = Math.toRadians(elevation), mobX = 0.5 + walked, mobZ = 0.5;
        double across = DISTANCE * Math.cos(e), up = DISTANCE * Math.sin(e);
        double x = mobX + across * Math.cos(a), z = mobZ + across * Math.sin(a);
        float yaw = (float) Math.toDegrees(Math.atan2(-(mobX - x), mobZ - z));
        Scene.command(world, String.format(Locale.ROOT, "tp @p %.3f %.3f %.3f %.2f %.2f", x, ground + middle + up - 1.62, z, yaw,
                (float) elevation));
    }

    /** {@code ticks} ticks of the server walking every mob east, the camera flying with them. */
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
            camera(world);
            context.waitTick();
        }
    }

    private static void clear(TestSingleplayerContext world) {
        Scene.command(world, "tp @e[type=!player] 0 -200 0");
        Scene.command(world, "kill @e[type=!player]");
    }

    private static void mode(FarConfig config, String mode) {
        config.impostorDistance = 0;
        config.impostorPixels = 0;
        config.hideOccludedMobs = false;
        config.impostorAnimation = mode.equals("walking");
        config.impostorAnimationDistance = 256;
        config.optStillTiny = false;
        boolean pictured = !mode.equals("models");
        config.impostors = pictured ? Simplification.OCTAHEDRAL : Simplification.OFF;
        if (pictured) config.picturesIn(Simplification.OCTAHEDRAL);
        config.debugAllPictured = pictured;
    }
}
