package fr.clixmods.livinghorizon.render;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.compat.shader.ShaderPacks;
import fr.clixmods.livinghorizon.compat.terrain.depth.OcclusionQueries;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import fr.clixmods.livinghorizon.track.ByDistance;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

/**
 * Items on the ground, kept in view past the distance the game stops drawing them at, which is
 * short for something so small: 16 blocks at a render distance of 8 chunks, 8 with the game's
 * Entity Distance at 50 %.
 *
 * <p>The game draws them itself: it is only told not to leave these out ({@code EntityMixin}). So no
 * item is ever drawn twice, and its stack, its turn, its bobbing, its light and its shadow are the
 * game's own at any distance. Only items the server sends are there, never a copy: one picked up,
 * merged or despawned is gone from the level, and from the screen with it.
 *
 * <p>Past <i>Simplification Distance</i> or under <i>Simplification Size</i>, the game leaves one to the mod
 * instead, which draws its picture as it does a boat's ({@code impostor/ItemFigure}, <i>Simplified Entities</i>).
 *
 * <p>Which ones is chosen once a tick, the nearest first ({@link #choose}); a frame only looks an
 * item up. One behind terrain is left out, as the distant mobs are ({@link Occlusion}).
 */
public final class GroundItems {
    /** Items drawn at once past the game's distance, at most: a mob farm leaves hundreds in one
     * place, and a full stack is drawn as several models. */
    public static final int MOST = 64;
    /** Blocks inside the game's distance an item is chosen from, so that it is before the player has backed away. */
    private static final double AHEAD = 4;
    /** A chosen item counts that much nearer, squared: two about as far never take each other's place in turn. */
    private static final double KEPT = 0.81;

    /** The items to draw past the game's distance, by their id in the level. */
    private static IntOpenHashSet chosen = new IntOpenHashSet(), former = new IntOpenHashSet();
    private static int[] ids = new int[64];
    private static double[] ranks = new double[64];

    private GroundItems() {
    }

    /** Once a tick, and while the game is paused for the settings: which items are drawn past the game's distance. */
    public static void tick(@Nullable ClientLevel level, Vec3 eye, FarConfig config) {
        int count = 0;
        if (level != null && config.groundItems) {
            double reach = square(config.itemMaxDistance);
            for (Entity entity : level.entitiesForRendering()) {
                if (!(entity instanceof ItemEntity)) continue;
                double distance = entity.distanceToSqr(eye);
                if (distance > reach || entity.shouldRenderAtSqrDistance(square(Math.sqrt(distance) + AHEAD))) continue;
                if (count == ids.length) {
                    ids = Arrays.copyOf(ids, count * 2);
                    ranks = Arrays.copyOf(ranks, count * 2);
                }
                ids[count] = entity.getId();
                ranks[count++] = distance;
            }
        }
        IntOpenHashSet last = chosen;
        chosen = former;
        former = last;
        choose(ids, ranks, count, MOST, former, chosen);
    }

    /**
     * The {@code most} nearest of {@code count} items into {@code chosen}, those of {@code former}
     * before others about as far.
     *
     * @param distances their distances squared, written over
     */
    static void choose(int[] ids, double[] distances, int count, int most, IntOpenHashSet former, IntOpenHashSet chosen) {
        chosen.clear();
        if (count > most) {
            for (int i = 0; i < count; i++) if (former.contains(ids[i])) distances[i] *= KEPT;
        }
        for (int place : ByDistance.nearest(distances, count, most)) chosen.add(ids[place]);
    }

    private static double square(double value) {
        return value * value;
    }

    /**
     * Whether an entity the game finds too far is an item to draw all the same. Not into a shader
     * pack's shadow map, where no figure the mod keeps in view is.
     */
    public static boolean keeps(Entity entity) {
        return entity instanceof ItemEntity && chosen.contains(entity.getId()) && !ShaderPacks.shadowPass();
    }

    /**
     * An item the game is about to draw: whether it is one of those kept in view and stands behind
     * terrain. One within the game's own distance is never touched.
     */
    public static boolean hidden(Entity entity, double eyeX, double eyeY, double eyeZ) {
        if (!(entity instanceof ItemEntity) || !chosen.contains(entity.getId())) return false;
        double distance = entity.distanceToSqr(eyeX, eyeY, eyeZ);
        if (entity.shouldRenderAtSqrDistance(distance)) {
            // An old answer would hide it for a few frames as the player backs away from it.
            OcclusionQueries.forget(entity.getUUID());
            return false;
        }
        distance = Math.sqrt(distance);
        if (GhostRenderer.pastDrawn(distance)) {
            // The far terrain may stand before it: its depth must reach there.
            GhostRenderer.noteDistance(distance, entity.getX() - eyeX, entity.getY() - eyeY, entity.getZ() - eyeZ, 1);
        } else if (FarWorld.present()) {
            // Nearer, only the game's terrain does, yet the test would have the far terrain's depth merged for
            // it, and Distant Horizons' fade worked on round it: more than an item costs, and it shows at its edges.
            return false;
        }
        if (!FarConfig.get().hideOccludedMobs) return false;
        // Its model floats above its box, and a stack spreads past its sides.
        AABB box = entity.getBoundingBox().inflate(0.15, 0, 0.15).expandTowards(0, 0.5, 0);
        return Occlusion.hidden(entity.getUUID(), box, eyeX, eyeY, eyeZ, 1, false);
    }
}
