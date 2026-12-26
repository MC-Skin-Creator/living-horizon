package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
//? if >=1.21.6 {
import com.mojang.authlib.GameProfile;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.SharedPositions;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.waypoints.TrackedWaypoint;

import java.util.ArrayList;
import java.util.List;
//?}

/**
 * Players who logged off on the game's locator bar, next to players online: a ring to the right for
 * each, a dot of the game's to the left, at the same three distances. The game's dots come from
 * mannequins (villagers before 1.21.9) given a player's transmit range, since nobody else plays here:
 * the server sends them as it sends a player's. Checked too: the bar opens for offline players alone,
 * and shows none with the setting off or the server's locator bar game rule off.
 */
public final class LocatorBarScenario implements Scenario {
    /** Blocks away, and degrees to the side: the nearer, the nearer the middle of the bar. */
    private static final int[][] PLACES = {{12, 15}, {200, 30}, {420, 45}};

    @Override
    public String name() {
        return "locatorbar";
    }

    @Override
    public void run(ClientGameTestContext context) {
        //? if >=1.21.6 {
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            context.runOnClient(minecraft -> minecraft.options.guiScale().set(2));
            Scene.command(world, "gamemode survival @a");
            check(context, "nobody", 0, 0);
            for (int i = 0; i < PLACES.length; i++) {
                String name = "Offline" + (i + 1);
                double x = -away(i, true), z = away(i, false);
                context.runOnClient(minecraft -> FarPlayerTracker.get().resting().fake(name,
                        new GameProfile(UUIDUtil.createOfflinePlayerUUID(name), name),
                        SharedPositions.dimensionId(minecraft.level.dimension()), x, minecraft.player.getY(), z, 180f,
                        60, null, null));
            }
            // The server says every five seconds whether they may be on the bar.
            context.waitTicks(140);
            check(context, "offline alone", 0, PLACES.length);
            Scene.screenshot(context, this, "offline-alone");

            for (int i = 0; i < PLACES.length; i++) {
                long x = Math.round(away(i, true)), z = Math.round(away(i, false));
                Scene.command(world, "forceload add " + x + " " + z);
                context.waitTicks(20);
                online(world, "Online" + (i + 1), x, z);
            }
            context.waitTicks(60);
            check(context, "online and offline", PLACES.length, PLACES.length);
            Scene.screenshot(context, this, "both");
            context.runOnClient(minecraft -> minecraft.options.guiScale().set(4));
            Scene.screenshot(context, this, "both-large");
            context.runOnClient(minecraft -> minecraft.options.guiScale().set(2));

            Scene.configure(context, config -> config.offlineLocatorBar = false);
            check(context, "setting off", PLACES.length, 0);
            Scene.screenshot(context, this, "setting-off");
            Scene.configure(context, config -> config.offlineLocatorBar = true);

            // The server's own rule: turned off, the game takes its waypoints away, and so does the mod.
            Scene.command(world, "gamerule " + RULE + " false");
            context.waitTicks(140);
            check(context, "game rule off", 0, 0);
            Scene.command(world, "gamerule " + RULE + " true");
        }
        //?} else
        /*Scene.log("locatorbar: no locator bar before 1.21.6");*/
    }

    //? if >=1.21.6 {
    //? if >=1.21.11 {
    private static final String RULE = "locator_bar";
    //?} else
    /*private static final String RULE = "locatorBar";*/

    /** Blocks to the side, or ahead (south), of a place of {@link #PLACES}. */
    private static double away(int place, boolean side) {
        double angle = Math.toRadians(PLACES[place][1]);
        return PLACES[place][0] * (side ? Math.sin(angle) : Math.cos(angle));
    }

    /** Someone the game points at as it does at a player online: with a player's transmit range. */
    private static void online(TestSingleplayerContext world, String name, long x, long z) {
        //? if >=1.21.9 {
        String type = "minecraft:mannequin";
        //?} else
        /*String type = "minecraft:villager";*/
        Scene.command(world, "execute at @p run summon " + type + " " + x + " ~ " + z + " {NoAI:1b,Rotation:[180f,0f],"
                + "CustomName:\"" + name + "\",CustomNameVisible:1b,"
                + "attributes:[{id:\"minecraft:waypoint_transmit_range\",base:60000000.0d}]}");
    }

    /** How many of the game's waypoints and of the mod's the bar is given, and that it shows only when there are any. */
    private static void check(ClientGameTestContext context, String when, int online, int offline) {
        int[] found = context.computeOnClient(minecraft -> {
            List<TrackedWaypoint> all = new ArrayList<>();
            manager(minecraft).forEachWaypoint(minecraft.getCameraEntity(), all::add);
            int mod = (int) all.stream().filter(LocatorBarScenario::ofTheMod).count();
            return new int[]{all.size() - mod, mod, manager(minecraft).hasWaypoints() ? 1 : 0};
        });
        Scene.log("locatorbar: " + when + ": " + found[0] + " online, " + found[1] + " offline, bar "
                + (found[2] == 1 ? "shown" : "hidden"));
        if (found[0] != online || found[1] != offline || found[2] == 1 != (online + offline > 0)) {
            throw new AssertionError("locatorbar: " + when + ": expected " + online + " online and " + offline + " offline");
        }
    }

    private static net.minecraft.client.waypoints.ClientWaypointManager manager(Minecraft minecraft) {
        return minecraft.player.connection.getWaypointManager();
    }

    private static boolean ofTheMod(TrackedWaypoint waypoint) {
        return waypoint.icon().style.toString().contains("livinghorizon");
    }
    //?}
}
