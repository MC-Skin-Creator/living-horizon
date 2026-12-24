package fr.clixmods.livinghorizon.render;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorFigure;
import fr.clixmods.livinghorizon.render.impostor.ImpostorRenderer;
import fr.clixmods.livinghorizon.render.impostor.ImpostorThreshold;
import fr.clixmods.livinghorizon.render.impostor.ImpostorViews;
import fr.clixmods.livinghorizon.render.impostor.LiveTiles;
import fr.clixmods.livinghorizon.track.BlockMemory;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.TheEndPortalBlockEntity;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
//? if >=1.21.9 {
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
//?} else {
/*import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
*///?}

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Draws the blocks the game draws as entities, chests above all, where the game does not: past
 * the 64 blocks its own drawing stops at, and past the chunks it holds ({@link BlockMemory}).
 * Each is drawn by the game's own renderer for it, with the world's entities, at the same place
 * and in the same way as a distant mob: hidden by the terrain, brought inside the far plane, and
 * drawn as a simplified image ({@link BlockPicture}) under <i>Simplified Entities</i>.
 */
public final class BlockFigures {
    /** One block to draw this frame, from the eye. */
    private record Figure(
            //? if >=1.21.9 {
            BlockEntityRenderState state,
            //?} else
            /*BlockEntity state,*/
            BlockEntityType<?> type, double x, double y, double z, double pull, int light) {
    }

    private static final List<Figure> FRAME = new ArrayList<>();
    /** Kinds whose renderer failed: left to the game from then on. */
    private static final Set<BlockEntityType<?>> LEFT_OUT = Collections.newSetFromMap(new IdentityHashMap<>());

    /** Whether a block's model holds no face, and the model that was asked: another resource pack brings others. */
    private record Asked(Object model, boolean empty) {
    }

    private static final Map<BlockState, Asked> MODELS = new IdentityHashMap<>();
    private static float partialTick;
    /** Simplified images among those drawn in the last frame. */
    private static int pictures;

    private BlockFigures() {
    }

    /** How many were drawn in the last frame: for the game tests. */
    public static int drawn() {
        return FRAME.size() + pictures;
    }

    /** How many of them as simplified images. */
    public static int pictures() {
        return pictures;
    }

    /**
     * Whether a block is drawn by its renderer and nothing else: its model, which the terrain is
     * made of, holds no face. A chest, a banner, a head, a shulker box, and a bed or a sign on the
     * versions that draw them so; not a furnace, nor an enchanting table, whose book alone is
     * missing far away. A bell is one too: its model is the bar it hangs from.
     */
    public static boolean drawnWhole(BlockEntity entity) {
        // The portals of the End are a hole in the far terrain rather than a figure; a moving piston never stays.
        if (entity instanceof TheEndPortalBlockEntity || entity instanceof PistonMovingBlockEntity) return false;
        if (LEFT_OUT.contains(entity.getType())) return false;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getBlockEntityRenderDispatcher().getRenderer(entity) == null) return false;
        return entity instanceof BellBlockEntity || unmodelled(minecraft, entity.getBlockState());
    }

    private static boolean unmodelled(Minecraft minecraft, BlockState state) {
        //? if >=26.1 {
        /*var model = minecraft.getModelManager().getBlockStateModelSet().get(state);
        *///?} else
        var model = minecraft.getBlockRenderer().getBlockModel(state);
        Asked asked = MODELS.get(state);
        if (asked == null || asked.model != model) {
            RandomSource random = RandomSource.create(42);
            boolean empty = true;
            //? if >=26.1 {
            /*List<net.minecraft.client.renderer.block.dispatch.BlockStateModelPart> parts = new ArrayList<>();
            model.collectParts(random, parts);
            for (var part : parts) empty &= empty(part::getQuads);
            *///?} elif >=1.21.5 {
            for (var part : model.collectParts(random)) empty &= empty(part::getQuads);
            //?} else
            /*empty = empty(side -> model.getQuads(state, side, random));*/
            MODELS.put(state, asked = new Asked(model, empty));
        }
        return asked.empty;
    }

    /** Whether there is no face on any side, nor among those of no side (null). */
    private static boolean empty(Function<@Nullable Direction, List<?>> faces) {
        if (!faces.apply(null).isEmpty()) return false;
        for (Direction side : Direction.values()) {
            if (!faces.apply(side).isEmpty()) return false;
        }
        return true;
    }

    /** The blocks of this frame: those in view, not hidden by the terrain, that the game leaves out. */
    static void extract(Minecraft minecraft, Vec3 eye, float partial, FarConfig config) {
        FRAME.clear();
        pictures = 0;
        partialTick = partial;
        ClientLevel level = minecraft.level;
        if (!config.distantBlocks || level == null) return;
        for (BlockMemory.Placed block : FarPlayerTracker.get().mobs().blocks().shown(level)) {
            BlockPos pos = block.pos();
            double dx = pos.getX() + 0.5 - eye.x, dy = pos.getY() + 0.5 - eye.y, dz = pos.getZ() + 0.5 - eye.z;
            // Two blocks across: a banner is as tall, a bell's bar and a hanging sign's chains stay inside.
            if (GhostRenderer.outOfSight(dx, dy, dz, 2)) continue;
            BlockEntity entity = block.entity(level);
            if (entity == null || LEFT_OUT.contains(entity.getType())) continue;
            add(minecraft, level, eye, block, entity, dx, dy, dz, config);
        }
    }

    private static <T extends BlockEntity> void add(Minecraft minecraft, ClientLevel level, Vec3 eye, BlockMemory.Placed block,
                                                    T entity, double dx, double dy, double dz, FarConfig config) {
        BlockPos pos = block.pos();
        try {
            var renderer = renderer(minecraft, entity);
            if (renderer == null) return;
            // Near enough for the game, whose chunk it is in: drawn by the game, or behind terrain.
            if (renderer.shouldRender(entity, eye) && BlockMemory.held(level, pos)) return;
            if (GhostRenderer.overVoid(minecraft, eye, block, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, config)) return;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            GhostRenderer.reaches(distance);
            if (config.hideOccludedMobs && Occlusion.hidden(block, new AABB(pos), eye.x, eye.y, eye.z, 1, true)) return;
            if (picture(minecraft, level, block, dx, dy - 0.5, dz, distance, config)) {
                pictures++;
                return;
            }
            double pull = GhostRenderer.placed(minecraft, dx, dy, dz, 1.5);
            int light = GhostRenderer.light(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
            //? if >=1.21.9 {
            BlockEntityRenderState state = state(renderer, entity, partialTick, eye, light);
            //?} else
            /*BlockEntity state = entity;*/
            FRAME.add(new Figure(state, entity.getType(), dx - 0.5, dy - 0.5, dz - 0.5, pull, light));
        } catch (RuntimeException | LinkageError e) {
            leaveOut(entity.getType(), e);
        }
    }

    /**
     * Draws a block as its simplified image, past the thresholds of every figure's. False, and its
     * model is drawn, when it has none or it is not baked yet: a base must not vanish meanwhile.
     *
     * @param dy the bottom of the block from the eye, {@code dx} and {@code dz} its middle
     */
    private static boolean picture(Minecraft minecraft, ClientLevel level, BlockMemory.Placed block, double dx, double dy, double dz,
                                   double distance, FarConfig config) {
        BlockLook look = block.look;
        if (!config.impostorEntities.on() || !ImpostorAtlas.usable() || !config.debugAllPictured
                && !ImpostorThreshold.pictured(distance, GhostRenderer.pixelsPerRadian() / distance, look.pictured,
                GhostRenderer.simplifyDistance(config), GhostRenderer.simplifySize(config))) {
            return look.pictured = false;
        }
        BlockPicture picture = look.picture(block, level, BlockMemory.held(level, block.pos()));
        ImpostorAtlas.Sheet sheet = picture == null ? null : ImpostorAtlas.sheet(picture.key());
        if (sheet == null) {
            if (picture != null) ImpostorAtlas.request(picture.key(), picture);
            return look.pictured = false;
        }
        boolean octahedral = sheet.octahedral();
        dy += picture.base() + (octahedral ? picture.height() / 2 : 0);
        double size = sheet.worldSize();
        // Under a shader pack, drawn from its live tile, its model until there is one: see GhostRenderer.picture.
        int live = -1, from = -1;
        boolean claimed = octahedral && sheet.forShader() && ImpostorAtlas.octahedralLive();
        if (claimed) {
            live = look.live = LiveTiles.claim(block.pos(), look.live, size / distance * GhostRenderer.pixelsPerRadian());
            if (live < 0) return look.pictured = false;
            from = LiveTiles.showing(live);
        }
        double pull = GhostRenderer.placed(minecraft, dx, dy, dz, size * 0.75);
        // Turned to the camera round its middle: in front of the ground it stands on, as an entity's.
        if (octahedral) pull *= Math.max(0.1, 1 - size * 0.5 / distance);
        look.view = ImpostorViews.view(picture.yaw(), -dx, -dz, look.view);
        BlockPos pos = block.pos();
        int light = GhostRenderer.light(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        ImpostorRenderer.add(dx * pull, dy * pull, dz * pull, size * pull, sheet, look.view, light, 0, octahedral, picture.yaw(),
                null, live, from);
        look.pictured = true;
        return !claimed || from >= 0;
    }

    /** Draws a block at the pose, still and at full light, for its simplified image; false when its renderer failed. */
    static boolean drawStill(BlockEntity entity, PoseStack pose, Sink sink) {
        try {
            var renderer = renderer(Minecraft.getInstance(), entity);
            if (renderer == null) return false;
            //? if >=1.21.9 {
            renderer.submit(state(renderer, entity, 0f, Vec3.atCenterOf(entity.getBlockPos()), ImpostorFigure.FULL_BRIGHT), pose,
                    sink.collector(), new CameraRenderState());
            //?} else {
            /*renderer.render(entity, 0f, pose, sink.buffers(), ImpostorFigure.FULL_BRIGHT, OverlayTexture.NO_OVERLAY
                    //? if >=1.21.5
                    , Vec3.atCenterOf(entity.getBlockPos())
            );
            *///?}
            return true;
        } catch (RuntimeException | LinkageError e) {
            leaveOut(entity.getType(), e);
            return false;
        }
    }

    //? if >=1.21.9 {
    private static <T extends BlockEntity> BlockEntityRenderState state(BlockEntityRenderer<T, BlockEntityRenderState> renderer,
                                                                        T entity, float partial, Vec3 eye, int light) {
        BlockEntityRenderState state = renderer.createRenderState();
        renderer.extractRenderState(entity, state, partial, eye, null);
        state.lightCoords = light;
        return state;
    }

    private static <T extends BlockEntity> @Nullable BlockEntityRenderer<T, BlockEntityRenderState> renderer(
            Minecraft minecraft, T entity) {
        return minecraft.getBlockEntityRenderDispatcher().getRenderer(entity);
    }

    /** Hands the blocks of this frame to the game, with the world's entities. */
    public static void submit(PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        var dispatcher = Minecraft.getInstance().getBlockEntityRenderDispatcher();
        for (Figure figure : FRAME) {
            draw(pose, figure, () -> {
                BlockEntityRenderer<?, BlockEntityRenderState> renderer = dispatcher.getRenderer(figure.state);
                if (renderer != null) renderer.submit(figure.state, pose, collector, camera);
            });
        }
    }
    //?} else {
    /*private static <T extends BlockEntity> @Nullable BlockEntityRenderer<T> renderer(Minecraft minecraft, T entity) {
        return minecraft.getBlockEntityRenderDispatcher().getRenderer(entity);
    }

    /^* Draws the blocks of this frame into the world's buffers, with the entities. ^/
    public static void draw(PoseStack pose, MultiBufferSource buffers, Vec3 camera) {
        Minecraft minecraft = Minecraft.getInstance();
        for (Figure figure : FRAME) {
            draw(pose, figure, () -> {
                BlockEntityRenderer<BlockEntity> renderer = renderer(minecraft, figure.state);
                if (renderer != null) renderer.render(figure.state, partialTick, pose, buffers, figure.light, OverlayTexture.NO_OVERLAY
                        //? if >=1.21.5
                        , camera
                );
            });
        }
    }
    *///?}

    private static void draw(PoseStack pose, Figure figure, Runnable renderer) {
        pose.pushPose();
        PoseStack.Pose top = pose.last();
        try {
            pose.translate(figure.x * figure.pull, figure.y * figure.pull, figure.z * figure.pull);
            pose.scale((float) figure.pull, (float) figure.pull, (float) figure.pull);
            renderer.run();
        } catch (RuntimeException | LinkageError e) {
            leaveOut(figure.type, e);
            // Failed halfway through, with poses of its own still pushed.
            while (pose.last() != top) pose.popPose();
        } finally {
            pose.popPose();
        }
    }

    private static void leaveOut(BlockEntityType<?> type, Throwable error) {
        if (!LEFT_OUT.add(type)) return;
        LivingHorizonClient.LOGGER.warn("{} is not drawn far away: its renderer failed",
                BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type), error);
    }
}
