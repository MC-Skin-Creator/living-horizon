package fr.clixmods.trailer.shots;

import fr.clixmods.trailer.Director;
import fr.clixmods.trailer.Pose;
import net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.world.attribute.EnvironmentAttributeSystem;
import net.minecraft.world.attribute.EnvironmentAttributes;

import java.lang.reflect.Field;
import java.util.Map;

/** What every shot needs: getting there, and knowing when everything is drawn. */
final class Stage {
    /** The whole film is shot at the lowest settings of the game, which its opening shows. */
    static final int CHUNKS = 2, SIMULATED = 5;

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

    /** The hour of a dimension: each has a clock of its own, and the player may still stand in another. */
    static void hour(String dimension, int time) throws Exception {
        Director.command("execute in minecraft:" + dimension + " run time set " + time);
    }

    /**
     * The game's thread: its video settings for a take. {@code entities}, the entity distance: 0 has the
     * game draw none of its own, however near.
     */
    static void distances(Minecraft minecraft, int chunks, double entities) {
        minecraft.options.renderDistance().set(chunks);
        minecraft.options.simulationDistance().set(SIMULATED);
        try {
            // Its slider stops at half.
            Field value = OptionInstance.class.getDeclaredField("value");
            value.setAccessible(true);
            value.set(minecraft.options.entityDistanceScaling(), entities);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("the game's options changed", e);
        }
        // The server sends a player's mobs no farther than their client last said it draws.
        minecraft.options.broadcastOptions();
    }

    /** The game's thread: its own clouds, that high; NaN, none. A shader pack draws its own, whatever this says. */
    static void clouds(Minecraft minecraft, float height) {
        minecraft.options.cloudStatus().set(Float.isNaN(height) ? CloudStatus.OFF : CloudStatus.FANCY);
        if (Float.isNaN(height)) return;
        try {
            Field samplers = EnvironmentAttributeSystem.class.getDeclaredField("attributeSamplers");
            samplers.setAccessible(true);
            Object sampler = ((Map<?, ?>) samplers.get(minecraft.level.environmentAttributes())).get(EnvironmentAttributes.CLOUD_HEIGHT);
            Field base = sampler.getClass().getDeclaredField("baseValue");
            base.setAccessible(true);
            base.set(sampler, height);
            minecraft.level.environmentAttributes().invalidateTickCache();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("the game's clouds changed", e);
        }
    }

    /** What Sodium has built of the game's own terrain. */
    static String terrain() {
        SodiumWorldRenderer renderer = SodiumWorldRenderer.instanceNullable();
        return renderer == null ? "none" : (renderer.isTerrainRenderComplete() ? "built" : "building") + ", " + renderer.getVisibleChunkCount();
    }
}
