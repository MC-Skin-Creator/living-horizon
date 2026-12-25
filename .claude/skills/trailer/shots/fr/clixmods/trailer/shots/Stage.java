package fr.clixmods.trailer.shots;

import fr.clixmods.trailer.Director;
import fr.clixmods.trailer.Pose;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;

/** What every shot needs: getting there, and knowing when everything is drawn. */
final class Stage {
    private Stage() {
    }

    /** The player there, in spectator mode, and the camera with them. */
    static void go(Pose pose, String dimension) throws Exception {
        Director.command("gamemode spectator");
        String where = String.format(java.util.Locale.ROOT, "tp @s %.3f %.3f %.3f %.2f %.2f",
                pose.x(), pose.y() - 1.62, pose.z(), pose.yaw(), pose.pitch());
        Director.hold(null);
        Director.command(dimension == null ? where : "execute in minecraft:" + dimension + " run " + where);
        Thread.sleep(300);
        Director.hold(pose);
    }

    /** What Sodium has built of the game's own terrain. */
    static String terrain() {
        SodiumWorldRenderer renderer = SodiumWorldRenderer.instanceNullable();
        return renderer == null ? "none" : (renderer.isTerrainRenderComplete() ? "built" : "building") + ", " + renderer.getVisibleChunkCount();
    }
}
