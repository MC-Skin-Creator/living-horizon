package fr.clixmods.livinghorizon.render;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;

/**
 * The box the game culls an entity by, which may be far larger than its hitbox: a modded giant
 * whose model reaches past it says so through its renderer's {@code getBoundingBoxForCulling}
 * (the entity's before 1.21.2), and one never to be culled through {@code affectedByCulling}
 * (the entity's {@code noCulling} before 1.21.2). Taken by the view, size and terrain tests of
 * the figures drawn far away, which read the hitbox alone and left such giants out (issue #351).
 */
public final class CullBox {
    private CullBox() {
    }

    /**
     * Its culling box this frame; null when the game never culls it, so that its true size is
     * unknown and it is never left out for its place or size. The hitbox when its renderer fails.
     */
    public static @Nullable AABB of(Entity entity, float partialTick) {
        return of(entity, partialTick, null);
    }

    /**
     * The same, kept in {@code holder} when one is given (a remembered mob's own), rather than in a
     * table of entities: one memory read fewer for each of thousands of copies a frame.
     */
    public static @Nullable AABB of(Entity entity, float partialTick, @Nullable Kept holder) {
        if (!fr.clixmods.livinghorizon.FarConfig.get().optCullBoxCache) return asked(entity, partialTick);
        Kept kept = holder != null ? (holder.known ? holder : null) : KEPT.get(entity);
        double x = entity.getX(), y = entity.getY(), z = entity.getZ();
        kept = keep(entity, partialTick, holder, kept, x, y, z);
        return kept.none ? null : new AABB(x + kept.minX, y + kept.minY, z + kept.minZ, x + kept.maxX, y + kept.maxY, z + kept.maxZ);
    }

    /**
     * The box kept in {@code holder}, a remembered mob's own, asked again when it is time, read
     * from its offsets ({@link Kept#minX} and so on) with no box made: false when the game never
     * culls it. Only with the boxes kept ({@code optCullBoxCache}); the view test of each of a
     * thousand copies a frame made a box for nothing.
     */
    static boolean keep(Entity entity, float partialTick, Kept holder) {
        Kept kept = keep(entity, partialTick, holder, holder.known ? holder : null, entity.getX(), entity.getY(), entity.getZ());
        return !kept.none;
    }

    private static Kept keep(Entity entity, float partialTick, @Nullable Kept holder, @Nullable Kept kept,
                             double x, double y, double z) {
        // Asked again now and then, each at a moment of its own: a box changes as the mob grows or
        // changes its gear, rarely. Asked every frame, for thousands of copies, it was most of the
        // extraction (the head item read for each, on 26.3).
        if (kept == null || frame - kept.asked > AGAIN + (System.identityHashCode(entity) & SPREAD)) {
            AABB box = asked(entity, partialTick);
            if (kept == null) {
                if (holder != null) kept = holder;
                else KEPT.put(entity, kept = new Kept());
            }
            kept.known = true;
            kept.asked = frame;
            kept.none = box == null;
            if (box != null) {
                kept.minX = box.minX - x;
                kept.minY = box.minY - y;
                kept.minZ = box.minZ - z;
                kept.maxX = box.maxX - x;
                kept.maxY = box.maxY - y;
                kept.maxZ = box.maxZ - z;
            }
        }
        kept.used = frame;
        return kept;
    }

    /** Frames a kept box is used before it is asked again, and the spread round that. */
    private static final int AGAIN = 32, SPREAD = 31;
    /** Frames a kept box of an entity no longer asked about is held. */
    private static final int FORGET = 600;

    /** An entity's culling box as offsets from its position, and the frames it was asked and used in. */
    public static final class Kept {
        long asked, used;
        boolean known, none;

        /** Whether a box was ever asked for it, and is kept: none at all for an entity the game never culls. */
        public boolean known() {
            return known;
        }
        double minX, minY, minZ, maxX, maxY, maxZ;
        /** Found outside the view: stays so until the view's drift passes this, for a few frames from then. */
        double outsideUntil = Double.NEGATIVE_INFINITY;
        long outsideFrame;
        /**
         * The GPU's last answer about a remembered copy, kept with its box ({@code OcclusionQueries},
         * which takes this box as the copy's key): a pixel of it showed, asked in that frame;
         * {@link Long#MIN_VALUE} before any. Read with the box, never looked up by id.
         */
        public boolean occlusionVisible;
        public long occlusionFrame = Long.MIN_VALUE;
        /**
         * The copy's last decision written into {@code DrawnGround}'s table, the turn of the table
         * then, and its count of other mobs' changes then: the same decision frame after frame is
         * not written again.
         */
        public boolean groundShown;
        public int groundTurn = Integer.MIN_VALUE, groundForeign;
    }

    /** The kept boxes, on the render thread only, as the figures are extracted. */
    private static final java.util.Map<Entity, Kept> KEPT = new java.util.IdentityHashMap<>();
    private static long frame;

    /** A frame starts: the boxes of entities no longer asked about are let go now and then. */
    public static void frame() {
        frame++;
        if (frame % FORGET == 0) KEPT.values().removeIf(kept -> frame - kept.used > FORGET);
    }

    /** What the game says of it now. */
    private static @Nullable AABB asked(Entity entity, float partialTick) {
        AABB box;
        try {
            //? if >=26.3 {
            /*var renderer = renderer(entity);
            if (!renderer.affectedByCulling(entity)) return null;
            box = renderer.getBoundingBoxForCulling(entity, partialTick);
            *///?} elif >=1.21.2 {
            var renderer = renderer(entity);
            if (!renderer.affectedByCulling(entity)) return null;
            box = renderer.getBoundingBoxForCulling(entity);
            //?} else {
            /*if (entity.noCulling) return null;
            box = entity.getBoundingBoxForCulling();
            *///?}
        } catch (RuntimeException | LinkageError error) {
            // Another mod's renderer, asked about an entity it never draws itself: the hitbox.
            return entity.getBoundingBox();
        }
        // As the game does with a box it cannot use: two blocks round the entity.
        if (box == null || box.hasNaN() || box.getSize() == 0) {
            double x = entity.getX(), y = entity.getY(), z = entity.getZ();
            return new AABB(x - 2, y - 2, z - 2, x + 2, y + 2, z + 2);
        }
        return box;
    }

    //? if >=1.21.2 {
    @SuppressWarnings("unchecked")
    private static net.minecraft.client.renderer.entity.EntityRenderer<Entity, ?> renderer(Entity entity) {
        return (net.minecraft.client.renderer.entity.EntityRenderer<Entity, ?>)
                Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
    }
    //?}
}
