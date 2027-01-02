package fr.clixmods.livinghorizon.render;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.Stats;
import fr.clixmods.livinghorizon.ambient.AmbientRenderer;
import fr.clixmods.livinghorizon.ambient.Ambience;
import fr.clixmods.livinghorizon.ambient.Herd;
import fr.clixmods.livinghorizon.compat.mob.MobCompats;
import fr.clixmods.livinghorizon.compat.terrain.world.DrawnGround;
import fr.clixmods.livinghorizon.compat.terrain.mod.EcstaticLink;
import fr.clixmods.livinghorizon.compat.terrain.depth.FarDepth;
import fr.clixmods.livinghorizon.compat.terrain.mod.FarViewLink;
import fr.clixmods.livinghorizon.compat.terrain.depth.OcclusionQueries;
import fr.clixmods.livinghorizon.debug.DebugMarks;
import fr.clixmods.livinghorizon.debug.DebugMarks.Mark;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorKey;
import fr.clixmods.livinghorizon.render.impostor.ImpostorRenderer;
import fr.clixmods.livinghorizon.render.impostor.LargestModels;
import fr.clixmods.livinghorizon.render.impostor.LiveTiles;
import fr.clixmods.livinghorizon.render.impostor.LiveTrace;
import fr.clixmods.livinghorizon.render.impostor.ImpostorThreshold;
import fr.clixmods.livinghorizon.render.impostor.ImpostorViews;
import fr.clixmods.livinghorizon.render.impostor.ImpostorWalk;
import fr.clixmods.livinghorizon.render.impostor.PolygonStats;
import fr.clixmods.livinghorizon.track.FarPlayer;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobFlight;
import fr.clixmods.livinghorizon.track.CreatureTypes;
import fr.clixmods.livinghorizon.track.Glance;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.livinghorizon.track.Puppets;
import fr.clixmods.livinghorizon.track.RestingPlayers;
import fr.clixmods.livinghorizon.track.RestingPuppet;
import fr.clixmods.livinghorizon.track.SeedDraws;
import fr.clixmods.livinghorizon.track.SharedPositions;
import fr.clixmods.livinghorizon.track.Underground;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.BoatRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
//? if <1.21.9 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import fr.clixmods.livinghorizon.render.impostor.PolygonStats;
import net.minecraft.client.renderer.MultiBufferSource;
import java.util.ArrayList;
*///?}
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Adds the distant players to the frame, next to the entities the game draws itself.
 *
 * <p>The game draws the world in two passes: extraction copies what each entity looks
 * like into a render state, submission turns those states into geometry. A puppet's
 * state is extracted by the game's own renderer, exactly like a real player's, and
 * added to the same list - so skins, armour, capes, elytras, mounts and shader packs
 * all come for free.
 *
 * <p>They are drawn where they really are, so that the terrain in front of them hides
 * them: Voxy writes its depth into the game's, and removes the distance fog. The one
 * limit is the far clipping plane, which {@code GameRendererMixin} pushes out to the
 * farthest of them. Past it (or with {@link FarConfig#extendFarPlane} off), a player is
 * drawn closer along the same line of sight and smaller by the same ratio: the same
 * picture, but in front of the terrain between.
 */
public final class GhostRenderer {
    /**
     * How one state is moved and scaled at submission. Positions relative to the camera.
     * Kept and filled again from one frame to the next: read it during the frame it is given.
     */
    public static final class Transform {
        private double anchorX, anchorY, anchorZ, pull, scale;

        public double anchorX() {
            return anchorX;
        }

        public double anchorY() {
            return anchorY;
        }

        public double anchorZ() {
            return anchorZ;
        }

        public double pull() {
            return pull;
        }

        public double scale() {
            return scale;
        }
    }

    private static final Map<EntityRenderState, Transform> TRANSFORMS = new IdentityHashMap<>();
    private static final Set<Entity> EXTRACTED = Collections.newSetFromMap(new IdentityHashMap<>());
    /** The transforms handed out, the first {@link #transforms} of them this frame. */
    private static Transform[] transformPool = new Transform[64];
    private static int transforms;

    /** A transform for this frame, one of last frame's written over. */
    private static Transform nextTransform() {
        if (transforms == transformPool.length) transformPool = Arrays.copyOf(transformPool, transforms * 2);
        Transform transform = transformPool[transforms];
        if (transform == null) transformPool[transforms] = transform = new Transform();
        transforms++;
        return transform;
    }

    private GhostRenderer() {
    }

    /** Blocks. Past this the depth buffer is too coarse to be worth extending to. */
    private static final float MAX_FAR = 65536f;

    /** The farthest distant player drawn last frame, which this frame's far plane covers. */
    private static double farthest;
    private static float neededFar;
    /**
     * Something drawn this far away this frame, somewhere on screen: the next far plane covers it,
     * and past the render distance the far terrain's depth is merged over the whole screen.
     */
    public static void noteDistance(double distance) {
        farthest = Math.max(farthest, distance);
        if (distance > drawnRange) FarDepth.neededAnywhere();
    }

    /**
     * Something drawn this far away this frame, within {@code radius} blocks of {@code (x, y, z)}
     * from the camera: the next far plane covers it, and the far terrain's depth covers that place.
     */
    public static void noteDistance(double distance, double x, double y, double z, double radius) {
        farthest = Math.max(farthest, distance);
        FarDepth.around(x, y, z, radius);
        if (distance > drawnRange) FarDepth.needed();
    }

    /**
     * Something drawn this far away this frame that no far terrain can hide (a bird in open
     * sky, {@code ambient/OpenSky}): the next far plane covers it, and the far terrain's depth
     * is left alone for it.
     */
    public static void noteFarthest(double distance) {
        farthest = Math.max(farthest, distance);
    }

    // --- What is worth drawing ----------------------------------------------------------

    /** Nanoseconds a frame may spend making the puppets of players who logged off; one is made at least. */
    private static final long MAKE_BUDGET = 1_000_000L;

    /** The view this frame: where the camera looks, how wide, how many pixels a radian is. */
    private static double eyeX, eyeY, eyeZ, lookX, lookY, lookZ, viewCos, viewSin, pixelsPerRadian, drawnRange;
    /**
     * Through a spyglass, the picture's own sides as well as the circle round its corners: how far up and
     * across it reaches, as tangents, and its two directions; 0 without one. That circle holds twice the
     * picture, and the whole horizon just above it. Not without a spyglass: a mod may roll the camera.
     */
    private static double scopeHigh, scopeWide, upX, upY, upZ, leftX, leftY, leftZ;
    /** Whether the player looks through a spyglass this frame. */
    private static boolean scoping;
    /** The figures a spyglass shows that are their models past the thresholds, with {@link FarConfig#scopedModels}. */
    private static final LargestModels MODELS = new LargestModels();
    /** Whether there may be any this frame: the setting on, and the spyglass up and zoomed in. */
    private static boolean scopedModels;
    /**
     * The share of the usual view under which a spyglass is zoomed in. The view narrows over a few ticks
     * as it goes up: mobs all round were models meanwhile.
     */
    private static final double ZOOMED = 0.5;
    /** Figures drawn this frame, models or pictures, and those left out: for the debug panel. */
    private static int drawn, skipped;
    /** Pictures drawn this frame at a step of their walk, and the frame before: for the game tests. */
    private static int striding, strode;

    /** Pictures drawn at a step of their walk in the last whole frame. */
    public static int striding() {
        return strode;
    }

    private static void view(Camera camera, Minecraft minecraft) {
        Vec3 eye = camera.position();
        eyeX = eye.x;
        eyeY = eye.y;
        eyeZ = eye.z;
        Vector3fc look = camera.forwardVector();
        lookX = look.x();
        lookY = look.y();
        lookZ = look.z();
        int width = Math.max(1, minecraft.getWindow().getWidth()), height = Math.max(1, minecraft.getWindow().getHeight());
        // As this frame is zoomed: with the options' field of view, a spyglass drew every mob round what it shows.
        double tan = DepthFar.tanHalfFov(minecraft), usual = DepthFar.tanHalfFovOption(minecraft), aspect = width / (double) height;
        double viewAngle = Apparent.viewAngle(tan, usual, aspect);
        scoping = minecraft.player != null && minecraft.player.isScoping();
        scopeHigh = scoping ? Apparent.viewSide(tan, tan, usual) : 0;
        scopeWide = scoping ? Apparent.viewSide(tan * aspect, tan, usual) : 0;
        Vector3fc up = camera.upVector(), left = camera.leftVector();
        upX = up.x();
        upY = up.y();
        upZ = up.z();
        leftX = left.x();
        leftY = left.y();
        leftZ = left.z();
        viewCos = Math.cos(viewAngle);
        viewSin = Math.sin(viewAngle);
        pixelsPerRadian = DepthFar.pixelsPerRadian(minecraft);
        FarConfig config = FarConfig.get();
        scopedModels = scoping && config.scopedModels && !config.debugAllPictured && tan <= usual * ZOOMED;
        MODELS.turn(scopedModels ? config.maxScopedModels : 0);
        if (LiveTrace.on) LiveTrace.view(lookX, lookY, lookZ, pixelsPerRadian, width, height);
        drawnRange = minecraft.options.getEffectiveRenderDistance() * 16 - 16;
        debug = DebugMarks.active();
        if (debug) DebugMarks.begin(eye, pixelsPerRadian);
    }

    /** The debug view is on this frame: every puppet says what became of it. */
    private static boolean debug;

    /**
     * Why a puppet is not worth extracting at all, or null when it is: outside the view,
     * or - for {@code mayVanish} - smaller than about half a pixel at its true size.
     * Extraction is the costly part of drawing a puppet, and most remembered mobs are
     * behind the camera or specks. Each test can be switched off to measure it.
     */
    static @Nullable Mark skip(Entity entity, boolean mayVanish) {
        return skip(entity, mayVanish, null);
    }

    /** The same, its culling box kept in {@code kept} (a remembered mob's own) when given. */
    static @Nullable Mark skip(Entity entity, boolean mayVanish, CullBox.@Nullable Kept kept) {
        // Its culling box already kept: one test, the box the game culls it by, which holds its
        // hitbox. Thousands of copies out of view were tested twice, the hitbox then that box.
        if (kept != null && kept.known()) {
            // From the numbers kept, no box made: one for each copy read, each frame, was half of what the extraction allocated.
            CullBox.Kept numbers = CullBox.keptOrNull(entity, frameTick, kept);
            if (numbers != null) {
                if (numbers.none) return count(null);
                double size = Math.max(0.5, Math.max(numbers.maxY - numbers.minY,
                        Math.max(numbers.maxX - numbers.minX, numbers.maxZ - numbers.minZ)));
                return count(why(entity.getX() + (numbers.minX + numbers.maxX) * 0.5 - eyeX,
                        entity.getY() + (numbers.minY + numbers.maxY) * 0.5 - eyeY,
                        entity.getZ() + (numbers.minZ + numbers.maxZ) * 0.5 - eyeZ, size, mayVanish));
            }
            AABB box = CullBox.of(entity, frameTick, kept);
            return count(box == null ? null : why(box, mayVanish));
        }
        double size = Math.max(0.5, Math.max(entity.getBbHeight(), entity.getBbWidth()));
        Mark why = why(entity.getX() - eyeX, entity.getY() + size * 0.5 - eyeY, entity.getZ() - eyeZ, size, mayVanish);
        // Its model may reach far past its hitbox (a modded giant): the box the game culls it by
        // decides, asked only of what the hitbox would leave out.
        if (why != null) {
            AABB box = CullBox.of(entity, frameTick, kept);
            why = box == null ? null : why(box, mayVanish);
        }
        return count(why);
    }

    private static @Nullable Mark why(AABB box, boolean mayVanish) {
        double size = Math.max(0.5, Math.max(box.getYsize(), Math.max(box.getXsize(), box.getZsize())));
        return why((box.minX + box.maxX) * 0.5 - eyeX, (box.minY + box.maxY) * 0.5 - eyeY,
                (box.minZ + box.maxZ) * 0.5 - eyeZ, size, mayVanish);
    }

    /** The part of a tick of the frame being extracted, which the culling boxes are asked at. */
    private static float frameTick;

    /**
     * Whether something of the mod's own, {@code size} blocks across around a point this far
     * from the camera, is outside the view or smaller than about half a pixel: the tests
     * {@link #skip} makes for a puppet. For the birds, not counted among the puppets.
     */
    public static boolean outOfSight(double dx, double dy, double dz, double size) {
        return why(dx, dy, dz, Math.max(0.5, size), true) != null;
    }

    private static @Nullable Mark why(double dx, double dy, double dz, double size, boolean mayVanish) {
        FarConfig config = FarConfig.get();
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance < size * 2 + 4) return null;
        if (config.optViewCulling && outsideView(dx, dy, dz, distance, size)) return Mark.OUTSIDE;
        if (mayVanish && config.optTinyCulling && config.minApparentPixels <= 0
                && size / distance * pixelsPerRadian < 0.6) {
            return Mark.TINY;
        }
        return null;
    }

    /** Whether something {@code size} blocks tall standing at {@code x, y, z} is in the view this frame, or right by the camera. */
    public static boolean inView(double x, double y, double z, double size) {
        double dx = x - eyeX, dy = y + size * 0.5 - eyeY, dz = z - eyeZ;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance < size * 2 + 4) return true;
        return !outsideView(dx, dy, dz, distance, size);
    }

    /** Whether something {@code size} blocks across, its middle this far from the camera, is outside what this frame shows. */
    private static boolean outsideView(double dx, double dy, double dz, double distance, double size) {
        double ahead = dx * lookX + dy * lookY + dz * lookZ;
        if (Apparent.outsideView(ahead / distance, size / distance, viewCos, viewSin)) return true;
        return scoping && (Apparent.pastSide(ahead, dx * upX + dy * upY + dz * upZ, size, scopeHigh)
                || Apparent.pastSide(ahead, dx * leftX + dy * leftY + dz * leftZ, size, scopeWide));
    }

    /**
     * Whether a figure past the thresholds is its model all the same: through a spyglass, one of the
     * largest it shows ({@link LargestModels}). Only one in the zoomed view: the game draws its own mobs
     * all over the view of the options, whatever the zoom.
     *
     * @param figure whose id counts, the same for a copy and its real mob
     * @param dx     its feet from the eye, with {@code dy} and {@code dz}
     * @param size   its height or width, the larger
     */
    private static boolean scopedModel(@Nullable Entity figure, double dx, double dy, double dz, double size, FarConfig config) {
        if (!scopedModels || figure == null) return false;
        double middle = dy + size * 0.5, distance = Math.sqrt(dx * dx + middle * middle + dz * dz);
        if (distance < 1e-3 || outsideView(dx, middle, dz, distance, size)) return false;
        UUID id = figure.getUUID();
        double apparent = size / distance * pixelsPerRadian;
        return ImpostorThreshold.worthModel(distance, apparent, MODELS.has(id), config.impostorPixels)
                && MODELS.offer(id, size, distance);
    }

    private static @Nullable Mark count(@Nullable Mark why) {
        if (why != null) skipped++;
        return why;
    }

    /** Not drawn this frame; the debug view is told why. */
    private static boolean skipped(Entity entity, boolean mayVanish) {
        return skipped(entity, mayVanish, null);
    }

    private static boolean skipped(Entity entity, boolean mayVanish, CullBox.@Nullable Kept kept) {
        Mark why = skip(entity, mayVanish, kept);
        if (why == null) return false;
        if (debug) DebugMarks.mark(entity, why);
        return true;
    }

    public static void beginFrame() {
        if (LiveTrace.on) LiveTrace.beginExtraction();
        // The mobs left to the mod are this frame's alone: a shader pack's shadow pass asks the game
        // again after the extraction, from its own view, of mobs the game may draw itself next frame.
        FORCED.clear();
        OcclusionQueries.beginFrame();
        FarDepth.beginFigures();
        EXTRACTED.clear();
        TRANSFORMS.clear();
        transforms = 0;
        glowing = false;
        //? if <1.21.9 {
        /*LIGHTS.clear();
        CLASSIC.clear();
        *///?}
        //? if >=1.21.2 && <1.21.9 {
        /*RENDERERS.clear();
        ReusedStates.clear();
        *///?}
        ImpostorRenderer.beginFrame();
        PolygonStats.beginFrame();
        forgetShown();
        neededFar = farthest > 0 ? (float) Math.min(MAX_FAR, farthest * 1.1 + 64) : 0f;
        farthest = 0;
    }

    /**
     * The far plane this frame needs: the projection is built before the entities are
     * extracted, so it covers the players of the frame before, with room to spare. While
     * Ecstatic draws its terrain, its own far plane: it tests its terrain against the game's
     * depth with that plane, and the two depths only agree with the same one.
     */
    public static float farPlane(float vanilla) {
        FarConfig config = FarConfig.get();
        if (!config.anyFar() || !config.extendFarPlane) return vanilla;
        float ecstatic = EcstaticLink.farPlane();
        if (ecstatic > 0f) return ecstatic;
        return Math.max(vanilla, neededFar);
    }

    /** The game extracted this entity itself this frame. */
    public static void extracted(Entity entity) {
        EXTRACTED.add(entity);
    }

    //? if >=1.21.9 {
    /** The state the game made of an entity it draws itself: its outline, when asked for. */
    public static void extracted(Entity entity, EntityRenderState state) {
        if (!(entity instanceof LivingEntity) || entity instanceof LocalPlayer) return;
        int outline = DebugMarks.outline(FarConfig.get(), Mark.GAME);
        if (outline == 0) return;
        state.outlineColor = outline;
        glowing = true;
    }
    //?}

    /** Whether a figure added this frame wants the glowing outline. */
    private static boolean glowing;

    public static boolean glowing() {
        return glowing;
    }

    /**
     * The state of an entity as its renderer sees it this frame; the impostors are baked from
     * it too. Null when its renderer cannot give one: that entity is not drawn far away.
     */
    /**
     * Where a figure was at the last tick, for the frame to go from there: a mob the server just
     * sent has not ticked yet, and its last position is still 0, 0, 0. The game sets it to where it
     * is before drawing one; drawn far away without it, the mob flashed up in the air, between the
     * world's origin and its place, for a frame.
     */
    static void sinceLastTick(Entity entity) {
        if (entity.tickCount != 0) return;
        entity.xOld = entity.getX();
        entity.yOld = entity.getY();
        entity.zOld = entity.getZ();
    }

    public static @Nullable EntityRenderState extract(EntityRenderDispatcher dispatcher, Entity entity, float partialTick) {
        return extract(dispatcher, entity, partialTick,
                light(Minecraft.getInstance().level, entity.getX(), entity.getY(), entity.getZ()));
    }

    /**
     * The state of a figure, extracted with {@code light} (packed): the renderer reads the light
     * as it extracts, and some keep that copy whatever the state says later
     * ({@code EntityRendererLightMixin}).
     */
    public static @Nullable EntityRenderState extract(EntityRenderDispatcher dispatcher, Entity entity, float partialTick,
                                                      int light) {
        if (!drawable(dispatcher, entity)) return null;
        sinceLastTick(entity);
        Puppets.skin(entity);
        Puppets.cape(entity);
        int before = extractLight;
        extractLight = light;
        try {
            //? if >=1.21.9 {
            return dispatcher.extractEntity(entity, partialTick);
            //?} elif >=1.21.2 {
            /*EntityRenderState state = state(renderer(dispatcher, entity), entity, partialTick);
            if (OwnLight.has(entity)) LIGHTS.put(state, ownLight(dispatcher, entity, partialTick, light));
            return state;
            *///?} else {
            /*EntityRenderState state = EntityRenderState.of(entity, partialTick);
            if (OwnLight.has(entity)) LIGHTS.put(state, ownLight(dispatcher, entity, partialTick, light));
            return state;
            *///?}
        } catch (RuntimeException | LinkageError error) {
            // Another mod's renderer, called for an entity in no world: never worth a crash.
            leaveOut(entity.getType(), error);
            return null;
        } finally {
            extractLight = before;
        }
    }

    /** The light of the figure being extracted, packed; -1 outside {@link #extract}. On the render thread. */
    private static int extractLight = -1;

    /** The sky light the figure being extracted is lit with, -1 when none is extracted. */
    public static int extractedSky() {
        return extractLight < 0 ? -1 : extractLight >> 20 & 15;
    }

    /** The light of a figure whose renderer gives it some ({@link OwnLight}), standing in {@code light}, packed. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static int ownLight(EntityRenderDispatcher dispatcher, Entity entity, float partialTick, int light) {
        int before = extractLight;
        extractLight = light;
        try {
            return ((net.minecraft.client.renderer.entity.EntityRenderer) dispatcher.getRenderer(entity)).getPackedLightCoords(entity, partialTick);
        } catch (RuntimeException | LinkageError error) {
            // Another mod's renderer, asked of a copy in no world: lit as any other.
            return light;
        } finally {
            extractLight = before;
        }
    }

    /** The block light the figure being extracted is lit with, -1 when none is extracted. */
    public static int extractedBlock() {
        return extractLight < 0 ? -1 : extractLight >> 4 & 15;
    }

    /** Entity types whose renderer failed: never drawn far away again. */
    private static final Set<EntityType<?>> LEFT_OUT = Collections.newSetFromMap(new IdentityHashMap<>());

    /**
     * Whether the mod may draw this entity far away: not when its renderer failed once, nor
     * when another mod places it itself (Valkyrien Skies, on a ship).
     */
    public static boolean drawable(EntityRenderDispatcher dispatcher, Entity entity) {
        return !LEFT_OUT.contains(entity.getType()) && !MobCompats.leftToGame(entity);
    }

    private static void leaveOut(EntityType<?> type, Throwable error) {
        if (!LEFT_OUT.add(type)) return;
        LivingHorizonClient.LOGGER.warn("{} is not drawn far away: its renderer failed", EntityType.getKey(type), error);
    }

    //? if >=1.21.2 && <1.21.9 {
    /*@SuppressWarnings("unchecked")
    private static <E extends Entity> net.minecraft.client.renderer.entity.EntityRenderer<? super E, EntityRenderState> renderer(
            EntityRenderDispatcher dispatcher, E entity) {
        return (net.minecraft.client.renderer.entity.EntityRenderer<? super E, EntityRenderState>) dispatcher.getRenderer(entity);
    }

    /^*
     * A state of its own: the renderer's createRenderState(entity, tick) hands back one it reuses.
     * A renderer that makes none (GeckoLib's) is given one of the class it fills ({@link ReusedStates}).
     ^/
    private static <E extends Entity, S extends EntityRenderState> EntityRenderState state(
            net.minecraft.client.renderer.entity.EntityRenderer<? super E, S> renderer, E entity, float partialTick) {
        S state = renderer.createRenderState();
        if (state == null) {
            state = ReusedStates.own(renderer, entity, partialTick);
        } else {
            renderer.extractRenderState(entity, state, partialTick);
        }
        RENDERERS.put(state, renderer);
        return state;
    }

    /^*
     * Which renderer made each state, the one that draws it: the game can only draw an
     * entity, not a state, before 1.21.9.
     ^/
    private static final Map<EntityRenderState, net.minecraft.client.renderer.entity.EntityRenderer<?, ?>> RENDERERS =
            new IdentityHashMap<>();

    @SuppressWarnings("unchecked")
    public static <S extends EntityRenderState> void drawState(S state, double x, double y, double z, PoseStack pose,
                                                              MultiBufferSource buffers, int light) {
        var renderer = (net.minecraft.client.renderer.entity.EntityRenderer<?, S>) RENDERERS.get(state);
        if (renderer == null) return;
        Vec3 offset = renderer.getRenderOffset(state);
        pose.pushPose();
        pose.translate(x + offset.x, y + offset.y, z + offset.z);
        Runnable told = MobCompats.drawing(state, light);
        Runnable back = null;
        PoseStack.Pose top = pose.last();
        try {
            // A renderer that draws the entity it was last handed: handed this one again.
            back = ReusedStates.hand(renderer, state);
            renderer.render(state, pose, buffers, light);
        } catch (RuntimeException | LinkageError error) {
            Entity entity = ReusedStates.entity(state);
            if (entity == null) throw error;
            leaveOut(entity.getType(), error);
            // Failed halfway through, with poses of its own still pushed.
            while (pose.last() != top) pose.popPose();
        } finally {
            if (back != null) back.run();
            told.run();
            pose.popPose();
        }
    }
    *///?} elif <1.21.2 {
    /*/^*
     * Draws a figure through its entity's renderer, the only way before 1.21.2, with what
     * the mod changed in its state given to the entity for that time.
     ^/
    @SuppressWarnings("unchecked")
    public static void drawState(EntityRenderState state, double x, double y, double z, PoseStack pose,
                                 MultiBufferSource buffers, int light) {
        Entity entity = state.entity;
        var renderer = (net.minecraft.client.renderer.entity.EntityRenderer<Entity>)
                Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
        float tick = state.partialTick;
        Vec3 offset = renderer.getRenderOffset(entity, tick);
        pose.pushPose();
        pose.translate(x + offset.x, y + offset.y, z + offset.z);
        state.apply();
        Runnable told = MobCompats.drawing(state, light);
        try {
            renderer.render(entity, Mth.lerp(tick, entity.yRotO, entity.getYRot()), tick, pose, buffers, light);
        } finally {
            told.run();
            state.restore();
            pose.popPose();
        }
    }
    *///?}

    //? if <1.21.9 {
    /*/^* The light each figure is drawn in, which the states do not carry before 1.21.9. ^/
    private static final Map<EntityRenderState, Integer> LIGHTS = new IdentityHashMap<>();
    /^* This frame's figures, drawn by {@link #draw} rather than by the game. ^/
    private static final List<EntityRenderState> CLASSIC = new ArrayList<>();

    /^* The figures of this frame, gathered once the game has chosen the entities it draws. ^/
    public static void extract(Camera camera, float partialTick) {
        extract(camera, partialTick, CLASSIC);
    }

    /^*
     * Draws this frame's figures into the world's buffers, right after the game's own
     * entities: moved and scaled as {@link #transform} says, in the light worked out for them.
     ^/
    public static void draw(PoseStack pose, MultiBufferSource buffers, Vec3 camera) {
        for (EntityRenderState state : CLASSIC) {
            double x = state.x - camera.x, y = state.y - camera.y, z = state.z - camera.z;
            int light = LIGHTS.getOrDefault(state, LightTexture.pack(0, 15));
            Transform t = TRANSFORMS.get(state);
            PolygonStats.enter(state);
            try {
                if (t == null) {
                    drawState(state, x, y, z, pose, buffers, light);
                    continue;
                }
                pose.pushPose();
                pose.translate(
                        (float) (t.anchorX() * t.pull() + (x - t.anchorX()) * t.scale()),
                        (float) (t.anchorY() * t.pull() + (y - t.anchorY()) * t.scale()),
                        (float) (t.anchorZ() * t.pull() + (z - t.anchorZ()) * t.scale()));
                pose.scale((float) t.scale(), (float) t.scale(), (float) t.scale());
                drawState(state, 0.0, 0.0, 0.0, pose, buffers, light);
                pose.popPose();
            } finally {
                PolygonStats.leave();
            }
        }
    }
    *///?}

    public static @Nullable Transform transform(EntityRenderState state) {
        return TRANSFORMS.isEmpty() ? null : TRANSFORMS.get(state);
    }

    public static void extract(Camera camera, float partialTick, List<EntityRenderState> frame) {
        FarConfig config = FarConfig.get();
        Minecraft minecraft = Minecraft.getInstance();
        EntityRenderDispatcher dispatcher = minecraft.getEntityRenderDispatcher();
        Vec3 eye = camera.position();
        frameTick = partialTick;
        CullBox.frame();
        view(camera, minecraft);
        prewarm(config);
        long started = System.nanoTime();
        long allocated = fr.clixmods.livinghorizon.debug.Allocation.begin();
        drawn = 0;
        skipped = 0;
        strode = striding;
        striding = 0;

        LiveTrace.caller = LiveTrace.PLAYER;
        for (FarPlayer player : config.enabled ? FarPlayerTracker.get().players() : List.<FarPlayer>of()) {
            AbstractClientPlayer live = player.live();
            if (live != null) {
                // Sent by the server, yet not drawn: outside the sections the client
                // draws, when its render distance is shorter than the server's.
                if (EXTRACTED.contains(live) || live.isInvisible()) continue;
                Entity mount = live.getRootVehicle();
                // Out of view, with what it rides: a picture nobody sees would take a live tile under a pack.
                // A mount the mod draws may reach into view while its rider does not (a happy ghast).
                if (skipped(live, false) && (mount == live || EXTRACTED.contains(mount) || skipped(mount, false))) continue;
                MobCompats.drawn(live);
                if (debug) DebugMarks.mark(live, Mark.PLAYER);
                if (config.impostorPlayers.on() && (mount == live ? impostor(minecraft, eye, live, partialTick, config)
                        : !EXTRACTED.contains(mount) && impostorRiding(minecraft, eye, live, mount, partialTick, config))) {
                    continue;
                }
                EntityRenderState body = extract(dispatcher, live, partialTick);
                if (mount == live) turned(live, body, partialTick);
                EntityRenderState mountState = mount != live && !EXTRACTED.contains(mount)
                        ? extract(dispatcher, mount, partialTick) : null;
                add(frame, minecraft, eye, body, mountState, false, Mark.PLAYER, config, live.getUUID());
            } else if (player.showsPuppet(config)) {
                Entity puppet = player.puppet();
                if (tooFar(puppet, eye, TargetFps.playerDistance(config))) continue;
                if (skipped(puppet, false)) continue;
                if (debug) DebugMarks.mark(puppet, Mark.PLAYER);
                Entity mount = config.showVehicles ? player.mountPuppet() : null;
                // On a ship drawn under another player: seated, and a model like anyone on a vehicle with several.
                boolean aboard = config.showVehicles && player.aboard();
                if (config.impostorPlayers.on() && !aboard && (mount == null ? impostor(minecraft, eye, puppet, partialTick, config)
                        : impostorRiding(minecraft, eye, puppet, mount, partialTick, config))) {
                    continue;
                }
                EntityRenderState body = extract(dispatcher, puppet, partialTick);
                if (mount == null && !aboard) turned(puppet, body, partialTick);
                EntityRenderState mountState = mount == null ? null : extract(dispatcher, mount, partialTick);
                if (mountState != null || aboard) Posture.seat(body);
                add(frame, minecraft, eye, body, mountState, true, Mark.PLAYER, config, player.id());
            }
        }

        LiveTrace.caller = LiveTrace.RESTING;
        if (config.enabled) rest(frame, minecraft, dispatcher, eye, partialTick, config);
        LiveTrace.caller = LiveTrace.COPY;
        mobs(frame, minecraft, dispatcher, eye, partialTick, config);
        LiveTrace.caller = LiveTrace.UNSEEN;
        unseen(frame, minecraft, dispatcher, eye, partialTick, config);
        LiveTrace.caller = LiveTrace.FORCED;
        forced(frame, minecraft, dispatcher, eye, partialTick, config);
        LiveTrace.caller = LiveTrace.OTHER;
        leaving(minecraft, eye, partialTick, config);
        if (config.easterEggs) eggs(frame, minecraft, dispatcher, eye, partialTick, config);
        if (config.skyBirds && debug) AmbientRenderer.markBirds();
        if (config.skyBirds) {
            // Parrots and bats; the silhouettes are drawn by AmbientRenderer.
            for (Ambience.Flyer flyer : FarPlayerTracker.get().ambience().flyers()) {
                if (flyer.puppet == null) continue;
                if (skip(flyer.puppet, true) != null) continue;
                add(frame, minecraft, eye, extract(dispatcher, flyer.puppet, partialTick), null, true, Mark.FAKE, config, null,
                        (flyer.kind == Ambience.Kind.PARROT ? flyer.span : 1.0) * flyer.scale);
            }
        }
        if (LiveTrace.on) LiveTrace.endFrame(ImpostorAtlas.octahedralLive(), LiveTiles.used());
        fr.clixmods.livinghorizon.debug.Allocation.endFrame(allocated);
        Stats.extract(System.nanoTime() - started, drawn, skipped);
        long ended = System.nanoTime();
        Profile.record(Profile.Section.EXTRACT, ended - started);
        FrameCost.spent(started, ended);
        Profile.frame();
        fr.clixmods.livinghorizon.debug.PerfLog.frame();
        TargetFps.frame();
        if (debug) DebugMarks.end();
    }

    /** What {@link #picture} did with the figure asked of it. */
    private enum Outcome {
        /** A model, to be drawn by whoever asked. */
        MODEL,
        /** Nothing: its picture, or its live tile, is on its way. */
        NOTHING,
        /** Its picture, dithered as far as it has come ({@link #part}). */
        PICTURE
    }

    private static Outcome outcome = Outcome.MODEL;
    /** How much of the figure being drawn is there ({@link Dissolve#code}). */
    private static int part = Dissolve.WHOLE;

    /**
     * {@link #impostor}, for a mob that comes in or goes out little by little ({@link Dissolve}). False
     * when its model is to be drawn: never for one going, whose model cannot be dithered.
     *
     * @param going no longer to be drawn, and on its way out
     */
    private static boolean dissolving(Minecraft minecraft, Vec3 eye, Entity entity, Dissolve.Presence presence, boolean going,
                                      float partialTick, FarConfig config, boolean mayWalk) {
        long now = Dissolve.now();
        // Through a spyglass, what the player looks for is there at once; it still goes little by little.
        if ((!config.dissolveMobs || scoping) && !going) presence.whole();
        if (!going) presence.enter(now);
        part = Dissolve.code(presence.part(now));
        outcome = Outcome.MODEL;
        try {
            boolean pictured = impostor(minecraft, eye, entity, partialTick, config, mayWalk);
            if (outcome == Outcome.NOTHING || going && outcome == Outcome.MODEL) presence.none();
            else if (outcome == Outcome.MODEL) presence.whole();
            return pictured || going;
        } finally {
            part = Dissolve.WHOLE;
        }
    }

    /** The mobs nothing holds any more, on their way out. */
    private static void leaving(Minecraft minecraft, Vec3 eye, float partialTick, FarConfig config) {
        if (minecraft.level == null || !config.dissolveMobs || !config.distantMobs && !config.distantEntities) {
            Dissolve.clear();
            return;
        }
        for (Dissolve.Leaving left : Dissolve.leaving(minecraft.level)) {
            // Out of view, it is gone by the time the player looks back.
            if (skipped(left.figure(), true)) left.presence().none();
            else dissolving(minecraft, eye, left.figure(), left.presence(), true, partialTick, config, false);
        }
    }

    /** The figures of the easter eggs that are the game's own: the cow taken, the watcher, those from 9 on. */
    private static void eggs(List<EntityRenderState> frame, Minecraft minecraft, EntityRenderDispatcher dispatcher,
                             Vec3 eye, float partialTick, FarConfig config) {
        Ambience ambience = FarPlayerTracker.get().ambience();
        LivingEntity cow = ambience.ufo().cow();
        if (cow != null) add(frame, minecraft, eye, extract(dispatcher, cow, partialTick), null, true, Mark.FAKE, config, null);
        LivingEntity watcher = ambience.herobrine().figure();
        if (watcher != null) add(frame, minecraft, eye, extract(dispatcher, watcher, partialTick), null, true, Mark.FAKE, config, null);
        for (fr.clixmods.livinghorizon.ambient.Egg egg : ambience.more()) {
            for (Entity figure : egg.figures()) {
                add(frame, minecraft, eye, extract(dispatcher, figure, partialTick), null, true, Mark.FAKE, config, null,
                        egg.size(figure));
            }
        }
    }

    /**
     * Pictured from several heights, not only level with it: a phantom or a ghast, Ice and Fire's
     * dragons, and a boat or a vehicle, which an aircraft is, flying overhead or seen from a cliff.
     */
    private static boolean fromHeights(Entity entity) {
        return MobFlight.pictured(entity) || !(entity instanceof LivingEntity) || MobCompats.picturedFromHeights(entity);
    }

    /**
     * Never a picture: the ender dragon, whose body turns, bends and beats its wings along its
     * flight, read from what it went through and not from where it faces, which no picture turned
     * view by view shows. There is one at most, and it stays a model.
     */
    private static boolean unpictured(Entity entity) {
        return entity instanceof EnderDragon;
    }

    /** Past the distance set in the options; 0 is no limit. */
    private static boolean tooFar(Entity entity, Vec3 eye, int limit) {
        return limit > 0 && entity.distanceToSqr(eye) > (double) limit * limit;
    }

    /**
     * A mob, as the list of mobs files it: alive, mannequins excepted. Boats, vehicles and
     * mannequins are the other entities, with a distance and a switch for pictures of their own.
     */
    public static boolean creature(Entity entity) {
        return CreatureTypes.is(entity.getType());
    }

    /** Whether a mob, or another entity, is drawn as a picture past the thresholds: its kind's mode is not off. */
    private static boolean simplified(Entity entity, FarConfig config) {
        return config.simplification(creature(entity)).on();
    }

    /** How far a remembered or sent figure of the mobs' list is drawn: the mobs' distance, or the other entities'. */
    private static int maxDistance(Entity entity, FarConfig config) {
        return creature(entity) ? TargetFps.mobDistance(config) : TargetFps.entityDistance(config);
    }

    /** Copies left out, with no recent answer saying so, as they took over from their mob: for the game tests. */
    public static long blinked;

    /** Mobs met on the way, where they were, playing their animation. */
    /**
     * What a copy standing still was drawn from as a picture, kept in its row for a few ticks
     * ({@code Glance.pictured}): the frames in between draw it again from this ({@link #again}).
     */
    private static final class Pictured {
        final ImpostorAtlas.Sheet sheet;
        /** What it showed last, as {@link #picture} keeps it: its view, written over each frame. */
        final Shown shown;
        final float yaw;
        final int light, generation;
        /** Turned to the camera round its middle, {@code dy} above its feet; its longest side. */
        final boolean facing;
        final double dy, size;
        /** A copy, or a guessed one, for the debug panel's count. */
        Mark mark = Mark.FAKE;

        Pictured(ImpostorAtlas.Sheet sheet, Shown shown, float yaw, int light, boolean facing, double dy, double size) {
            this.sheet = sheet;
            this.shown = shown;
            this.yaw = yaw;
            this.light = light;
            this.facing = facing;
            this.dy = dy;
            this.size = size;
            this.generation = ImpostorAtlas.generation();
        }
    }

    /**
     * Set by {@link #picture} when it draws a plain picture that may be drawn again as it is while
     * the figure stands: no rider, no step of a walk, no stand-in sheet, no live tile, no light of
     * its own, and the figure where it was at the last tick.
     */
    private static @Nullable Pictured plain;

    /** Copies drawn in the last frame from their row alone, for the game tests. */
    private static int repictured;

    public static int repictured() {
        return repictured;
    }

    /**
     * Draws a copy's picture again from what its row kept, as {@link #picture} did when it was
     * kept: the same sheet, light and facing, placed and turned to the camera of this frame. False,
     * and nothing drawn, when it would no longer be a picture, or its sheet may be gone: the copy
     * is read again.
     *
     * @param dx its feet from the eye, with {@code dy} and {@code dz}
     */
    private static boolean again(Pictured kept, double dx, double dy, double dz, Minecraft minecraft, FarConfig config) {
        if (kept.generation != ImpostorAtlas.generation()) return false;
        double ay = dy + kept.dy;
        double distance = Math.sqrt(dx * dx + ay * ay + dz * dz);
        double apparent = distance < 1e-3 ? Double.MAX_VALUE : kept.size / distance * pixelsPerRadian;
        if (!config.debugAllPictured
                && !ImpostorThreshold.pictured(distance, apparent, true, config.impostorDistance, config.impostorPixels)) {
            return false;
        }
        ImpostorAtlas.Sheet sheet = kept.sheet;
        double boost = Apparent.boost(Apparent.extent(kept.size), distance, pixelsPerRadian, config.minApparentPixels);
        if (distance > drawnRange) FarDepth.needed();
        farthest = Math.max(farthest, distance);
        drawn++;
        double pull = Apparent.pull(distance, DepthFar.of(minecraft));
        if (kept.facing) pull *= Math.max(0.1, 1 - sheet.worldSize() * boost * 0.5 / distance);
        Shown last = kept.shown;
        int view = ImpostorViews.view(kept.yaw, -dx, -dz, last.view);
        last.view = view;
        last.frame = frame;
        if (debug) DebugMarks.tally(kept.mark);
        int outline = minecraft.player == null ? 0 : DebugMarks.impostorOutline(config);
        if (outline != 0 && ImpostorRenderer.OUTLINES) glowing = true;
        ImpostorRenderer.add(dx * pull, ay * pull, dz * pull, sheet.worldSize() * pull * boost, sheet, view, kept.light,
                outline, kept.facing, kept.yaw, null, -1, -1);
        double extent = sheet.worldSize() * boost;
        double centre = kept.facing ? ay : ay + extent * 0.5;
        if (distance > drawnRange) FarDepth.figure(dx, centre, dz, extent * 0.75);
        else FarDepth.around(dx, centre, dz, extent * 0.75);
        return true;
    }

    /**
     * Keeps in its row what a copy was just drawn from as a picture, with what the next frames
     * need to pass it again without reading it: its box, what the hidden-mob test holds of its mob,
     * and whether terrain is known under it. Only a copy that is not turning.
     */
    private static void keepPicture(Glance rows, int row, int tick, Minecraft minecraft, Vec3 eye, MobMemory.Remembered mob,
                                    Entity puppet, boolean creature, Mark copy, Pictured from, boolean hides, FarConfig config) {
        if (puppet instanceof LivingEntity living ? living.yBodyRotO != living.yBodyRot : puppet.yRotO != puppet.getYRot()) return;
        // Its box is asked for only once the copy is left out or tested: asked here for one drawn from the start.
        if (!mob.cull.known()) CullBox.of(puppet, frameTick, mob.cull);
        if (!keep(rows, row, tick, puppet, mob.cull, creature)) return;
        if (hides) rows.hid(row, mob.id(), OcclusionQueries.sight(mob.id()));
        rows.ground(row, !config.onlyOverTerrain || minecraft.level != null
                && DrawnGround.known(minecraft.level, eye, puppet.getX(), puppet.getZ()));
        from.mark = copy;
        rows.pictured(row, tick, from, Glance.facing(puppet));
    }

    /** Copies left out of the last frame from their row alone ({@link Glance}), for the game tests. */
    private static int glanced;

    public static int glanced() {
        return glanced;
    }

    /**
     * Keeps in its row what left a copy out of this frame: where it stands and the box the game
     * culls it by, the one {@link #skip} just tested. Nothing, and false, when that box is not kept.
     */
    private static boolean keep(Glance rows, int row, int tick, Entity puppet, CullBox.Kept kept, boolean creature) {
        if (!kept.known() || kept.none) return false;
        rows.keep(row, tick, puppet.getX(), puppet.getY(), puppet.getZ(), (kept.minX + kept.maxX) * 0.5,
                (kept.minY + kept.maxY) * 0.5, (kept.minZ + kept.maxZ) * 0.5, kept.minY,
                Math.max(kept.maxX - kept.minX, kept.maxZ - kept.minZ), kept.maxY - kept.minY, creature);
        return true;
    }

    private static void mobs(List<EntityRenderState> frame, Minecraft minecraft, EntityRenderDispatcher dispatcher,
                             Vec3 eye, float partialTick, FarConfig config) {
        glanced = 0;
        repictured = 0;
        if (!config.distantMobs && !config.distantEntities) return;
        MobMemory memory = FarPlayerTracker.get().mobs();
        List<MobMemory.Remembered> shown = memory.shown(minecraft.level);
        // Out of view at a glance (Glance): not while each copy must say why it is left out (boxes,
        // the trace of pictures).
        Glance rows = config.optGlance && !LiveTrace.on && !(debug && DebugMarks.drawing())
                ? memory.glance(shown) : null;
        // Behind terrain at a glance too, while the depth says which are.
        boolean hides = rows != null && config.hideOccludedMobs && Occlusion.atAGlance();
        int tick = memory.clock(), glances = 0, mobDistance = TargetFps.mobDistance(config), entityDistance = TargetFps.entityDistance(config);
        for (int row = 0; row < shown.size(); row++) {
            // What its row answered already this frame: terrain under it, and not hidden.
            boolean grounded = false, showing = false;
            glance:
            if (rows != null && rows.known(row, tick)) {
                // The tests made below of the copy itself, from what its row kept of it.
                boolean creature = rows.creature(row);
                if (!config.shows(creature)) continue;
                double dx = rows.x(row) - eyeX, dy = rows.y(row) - eyeY, dz = rows.z(row) - eyeZ;
                double square = dx * dx + dy * dy + dz * dz;
                int limit = creature ? mobDistance : entityDistance;
                double width = rows.width(row), tall = rows.tall(row);
                // Where the spyglass looks, as far as it looks. Past it since its row was kept: read below, to go.
                if (limit > 0 && square > (double) limit * limit
                        && !memory.foresight().inScope(rows.x(row), rows.y(row) + tall * 0.5, rows.z(row))) break glance;
                Mark why = count(why(dx + rows.middleX(row), dy + rows.middleY(row), dz + rows.middleZ(row),
                        Math.max(0.5, Math.max(tall, width)), true));
                if (why != null) {
                    if (debug) DebugMarks.tally(why);
                    glances++;
                    continue;
                }
                // In view: hidden last time, and terrain known under it (overVoid), it is asked about
                // again from its row (occluded). The copy is read once it shows.
                Object sight = hides ? rows.sight(row) : null;
                if (sight != null && OcclusionQueries.kept(sight) && (!config.onlyOverTerrain || rows.grounded(row))) {
                    grounded = config.onlyOverTerrain;
                    double distance = Math.sqrt(square);
                    farthest = Math.max(farthest, distance);
                    double boost = Apparent.boost(Apparent.extent(tall, width), distance, pixelsPerRadian, config.minApparentPixels);
                    if (Occlusion.hiddenAtAGlance(rows.key(row), sight, dx + rows.middleX(row), dy + rows.low(row),
                            dz + rows.middleZ(row), width, tall, boost)) {
                        skipped++;
                        if (debug) DebugMarks.tally(Mark.HIDDEN);
                        glances++;
                        continue;
                    }
                    showing = true;
                }
                // Shown, standing where it was drawn as a picture a moment ago: drawn again from its row.
                if ((showing || !config.hideOccludedMobs) && (!config.onlyOverTerrain || rows.grounded(row))
                        && rows.picture(row, tick) instanceof Pictured kept
                        && !(scopedModels && scopedModel(shown.get(row).puppet(), dx, dy, dz, kept.size, config))
                        && again(kept, dx, dy, dz, minecraft, config)) {
                    grounded = config.onlyOverTerrain;
                    repictured++;
                    continue;
                }
            }
            MobMemory.Remembered mob = shown.get(row);
            Entity puppet = mob.puppet();
            if (puppet == null) {
                if (debug && mob.waiting()) markRemembered(mob, Mark.WAITING);
                continue;
            }
            // Where the spyglass looks, as far as it looks.
            boolean creature = mob.creature(puppet);
            if (!config.shows(creature)) continue;
            // Too far, or over the void: drawn a moment longer, on its way out (Dissolve).
            boolean going = tooFar(puppet, eye, creature ? mobDistance : entityDistance)
                    && !memory.foresight().inScope(puppet.getX(), puppet.getY() + puppet.getBbHeight() / 2, puppet.getZ());
            if (going && !goes(mob.presence, Dissolve.lately(mob.drawnAt()), config)) continue;
            // However close: a copy is only kept while the real mob is not sent. One the server
            // should send there and does not is forgotten within seconds (MobMemory.reconcile).
            // Out of view first: the far world is asked about the ground under those in view
            // only, so that thousands of guessed mobs elsewhere never keep them waiting.
            if (skipped(puppet, true, mob.cull)) {
                if (LiveTrace.on) LiveTrace.absent(mob.id(), LiveTrace.Cause.OUTSIDE);
                mob.leftView();
                aside(mob.presence, going);
                if (rows != null && !going) keep(rows, row, tick, puppet, mob.cull, creature);
                continue;
            }
            if (!going && !grounded && overVoid(minecraft, eye, mob.id(), puppet, config)) {
                if (LiveTrace.on) LiveTrace.absent(mob.id(), LiveTrace.Cause.VOID);
                if (rows != null) rows.ground(row, false);
                going = goes(mob.presence, Dissolve.lately(mob.drawnAt()), config);
                if (!going) continue;
            }
            if (!showing && occluded(mob.id(), puppet, config, mob.cull, !mob.tookOver())) {
                if (LiveTrace.on) LiveTrace.absent(mob.id(), LiveTrace.Cause.HIDDEN);
                if (mob.tookOver() && !OcclusionQueries.answered(mob.id())) blinked++;
                mob.leftView();
                // No answer about it yet: neither there nor behind anything.
                if (going || OcclusionQueries.answered(mob.id())) aside(mob.presence, going);
                if (hides && !going && keep(rows, row, tick, puppet, mob.cull, creature)) {
                    rows.hid(row, mob.id(), OcclusionQueries.sight(mob.id()));
                    // Firm ground only: one drawn for what the GPU saw under it, or while the far world has not answered, is asked each frame.
                    rows.ground(row, !config.onlyOverTerrain || minecraft.level != null
                            && DrawnGround.known(minecraft.level, eye, puppet.getX(), puppet.getZ()));
                }
                continue;
            }
            Mark copy = SeedDraws.foreseen(mob.id()) ? Mark.FORESEEN : Mark.FAKE;
            if (debug) DebugMarks.mark(puppet, copy);
            if (mob.frozen()) memory.thaw(mob);
            mob.drawn();
            Dissolve.back(mob.id(), mob.presence);
            // Held by easter egg 15, its head turned apart from its body: a model, which shows it.
            // A copy resting untouched has legs that were not caught up: shown at rest, which it is.
            plain = null;
            boolean held = Herd.holds(puppet);
            if (held) mob.presence.whole();
            else if (dissolving(minecraft, eye, puppet, mob.presence, going, partialTick, config, !mob.resting())) {
                Pictured drawnFrom = plain;
                if (rows != null && !going && drawnFrom != null) keepPicture(rows, row, tick, minecraft, eye, mob, puppet, creature, copy, drawnFrom, hides, config);
                continue;
            }
            // A model plays its idle movements and its legs from its clocks: made up first, if it rested untouched.
            memory.catchUp(mob);
            EntityRenderState body = extract(dispatcher, puppet, partialTick);
            turned(puppet, body, partialTick);
            // Water mobs are in water, as when last seen: see Puppets.inWater.
            add(frame, minecraft, eye, body, null, true, copy, config, mob.id());
        }
        glanced = glances;
        DrawnGround.ask();
        if (debug && DebugMarks.drawing() && minecraft.level != null) {
            // The ones remembered but past the most shown at once, or underground.
            Set<MobMemory.Remembered> listed = Collections.newSetFromMap(new IdentityHashMap<>());
            listed.addAll(shown);
            boolean underground = Underground.hiding(minecraft.level, config);
            for (MobMemory.Remembered mob : memory.remembered(minecraft.level.dimension().identifier().toString())) {
                if (!listed.contains(mob)) markRemembered(mob, underground && mob.underground() ? Mark.UNDERGROUND : Mark.SPARE);
            }
        }
    }

    /** A mob not to be drawn any more: whether it is on its way out still, on screen until a moment ago ({@code lately}). */
    private static boolean goes(Dissolve.Presence presence, boolean lately, FarConfig config) {
        return presence.leave(Dissolve.now(), config.dissolveMobs && lately);
    }

    /** A mob left out for being out of view or behind terrain: there all the same, it comes back whole, unless it was going. */
    private static void aside(Dissolve.Presence presence, boolean going) {
        if (going) presence.none();
        else presence.whole();
    }

    /**
     * Behind terrain, so not drawn this frame ({@link FarConfig#hideOccludedMobs}). A hidden
     * mob still counts for the far plane: past it, the depth there is the sky's, and the mob
     * could never be seen again to be drawn again.
     *
     * @param waits not drawn until the first answer about it, when the player was not looking at it already
     */
    private static boolean occluded(Object key, Entity entity, FarConfig config, CullBox.@Nullable Kept kept, boolean waits) {
        if (!config.hideOccludedMobs) return false;
        // The box the game culls it by, its whole model; never hidden when the game never culls it.
        AABB box = CullBox.of(entity, frameTick, kept);
        if (box == null) return false;
        double dx = entity.getX() - eyeX, dy = entity.getY() - eyeY, dz = entity.getZ() - eyeZ;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        // Drawn bigger than it is with a minimum size: the bigger box, as drawn, is what must be hidden.
        double boost = Apparent.boost(Apparent.extent(box.getYsize(), Math.max(box.getXsize(), box.getZsize())), distance,
                pixelsPerRadian, config.minApparentPixels);
        if (!Occlusion.hidden(key, box, eyeX, eyeY, eyeZ, boost, waits)) {
            return false;
        }
        // Its box is where the far terrain's depth is needed (Occlusion.hidden): only the far plane here.
        farthest = Math.max(farthest, distance);
        skipped++;
        if (debug) DebugMarks.mark(entity, Mark.HIDDEN);
        return true;
    }

    /**
     * No terrain drawn under it, neither the game's nor the far terrain, so not drawn this frame
     * ({@link FarConfig#onlyOverTerrain}): it would stand in the void.
     */
    private static boolean overVoid(Minecraft minecraft, Vec3 eye, Object key, Entity entity, FarConfig config) {
        if (!config.onlyOverTerrain || minecraft.level == null) return false;
        // Terrain drawn right under its feet, the GPU says: no need to ask the far world. Only within
        // the far plane, which reaches it from the next frame: past it, the box is pressed onto the
        // far plane, where the sky's own depth takes it for hidden.
        double feetX = entity.getX() - eyeX, feetY = entity.getY() - eyeY, feetZ = entity.getZ() - eyeZ;
        double distance = Math.sqrt(feetX * feetX + feetY * feetY + feetZ * feetZ);
        farthest = Math.max(farthest, distance);
        // Asked only while its terrain is not known yet: three boxes a mob cost the GPU.
        if (distance < DepthFar.of(minecraft) * 0.95
                && (Occlusion.lookWhereKnown || !DrawnGround.known(minecraft.level, eye, entity.getX(), entity.getZ()))
                && Occlusion.groundSeen(key, feetX, feetY, feetZ)) {
            DrawnGround.seen(key);
            return false;
        }
        if (DrawnGround.shown(minecraft.level, eye, key, entity.getX(), entity.getZ())) return false;
        if (debug) DebugMarks.mark(entity, Mark.VOID);
        return true;
    }

    private static void markRemembered(MobMemory.Remembered mob, Mark mark) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.tryParse(mob.type())).orElse(null);
        if (type == null) return;
        DebugMarks.mark(mob.x(), mob.y(), mob.z(), type.getWidth(), type.getHeight(), type, mark);
    }

    /**
     * Mobs the server sends, of the kinds shown far away, that the game leaves out of the
     * frame: past its entity distance (the "Entity Distance" slider), or in a part of the
     * world it does not draw. Their copy only takes over once the server stops sending them;
     * until then they are drawn here, so that a mob never blinks out between the two.
     */
    private static void unseen(List<EntityRenderState> frame, Minecraft minecraft, EntityRenderDispatcher dispatcher,
                               Vec3 eye, float partialTick, FarConfig config) {
        if (!config.distantMobs && !config.distantEntities) return;
        // Counted for the panel always; boxed and labelled only when the game's mobs are asked for.
        boolean game = debug && DebugMarks.gameMobs();
        ClientLevel level = minecraft.level;
        boolean underground = level != null && Underground.hiding(level, config);
        Map<EntityType<?>, Boolean> wanted = WANTED;
        wanted.clear();
        MobMemory memory = FarPlayerTracker.get().mobs();
        for (Entity entity : memory.live()) {
            if (EXTRACTED.contains(entity)) {
                if (game) DebugMarks.mark(entity, Mark.GAME);
                else if (debug) DebugMarks.tally(Mark.GAME);
                Dissolve.Sent presence = Dissolve.sent(entity);
                presence.whole();
                presence.drawn();
                continue;
            }
            // Of a level left, until the next tick lets it go: never drawn at its old place in this one.
            if (entity.isRemoved() || entity.isInvisible() || entity.level() != level) continue;
            // A mount with a player on it is drawn with that player; a villager in a minecart,
            // a cow in a boat, each on its own.
            if ((entity.getVehicle() != null || entity.isVehicle()) && carriesPlayer(entity.getRootVehicle())) continue;
            // Its copy is still walking up to it, and drawn in its place.
            if (memory.hides(entity)) continue;
            EntityType<?> type = entity.getType();
            if (!config.shows(CreatureTypes.is(type))) continue;
            // Null once known: hidden whatever its name (FarConfig.hiddenMobs).
            Boolean shown = wanted.get(type);
            if (shown == null && !wanted.containsKey(type)) {
                String id = EntityType.getKey(type).toString();
                shown = config.hidesMob(id) ? null : config.mobTypes.contains(id);
                wanted.put(type, shown);
            }
            if (shown == null || !shown && !(config.rememberNamedMobs && entity.hasCustomName())) continue;
            // Near enough for the game, which left it out for another reason: out of view, or behind
            // the terrain. The game's distance grows with the mob's size and its "Entity Distance"
            // slider: at 50 %, a chicken is left out past 16 blocks, a zombie past 33.
            if (entity.shouldRender(eye.x, eye.y, eye.z)) {
                OcclusionQueries.forget(entity.getUUID());
                // Left to the mod as a picture, it is drawn by forced, which brings it in.
                if (!FORCED.contains(entity)) Dissolve.sent(entity).whole();
                continue;
            }
            Dissolve.Sent presence = Dissolve.sent(entity);
            boolean going = tooFar(entity, eye, maxDistance(entity, config));
            if (going && !goes(presence, presence.lately(), config)) continue;
            // Far View draws it as a box of its own in place of the game's model: once is enough.
            if (FarViewLink.drawsMob(entity, eye)) continue;
            if (underground && Underground.live(level, entity)) {
                if (debug) DebugMarks.mark(entity, Mark.UNDERGROUND);
                continue;
            }
            // Out of view first, as for the copies: the ground under one is asked of the GPU and the
            // far world, worth it only for those in view.
            if (skipped(entity, true)) {
                if (LiveTrace.on) LiveTrace.absent(entity.getUUID(), LiveTrace.Cause.OUTSIDE);
                aside(presence, going);
                continue;
            }
            if (!going && overVoid(minecraft, eye, entity.getUUID(), entity, config)) {
                if (LiveTrace.on) LiveTrace.absent(entity.getUUID(), LiveTrace.Cause.VOID);
                going = goes(presence, presence.lately(), config);
                if (!going) continue;
            }
            if (occluded(entity.getUUID(), entity, config, null, false)) {
                if (LiveTrace.on) LiveTrace.absent(entity.getUUID(), LiveTrace.Cause.HIDDEN);
                aside(presence, going);
                continue;
            }
            presence.drawn();
            Dissolve.back(entity.getUUID(), presence);
            MobCompats.drawn(entity);
            if (debug) DebugMarks.mark(entity, Mark.LIVE);
            if (dissolving(minecraft, eye, entity, presence, going, partialTick, config, true)) continue;
            EntityRenderState body = extract(dispatcher, entity, partialTick);
            turned(entity, body, partialTick);
            add(frame, minecraft, eye, body, null, false, Mark.LIVE, config, entity.getUUID());
        }
        DrawnGround.ask();
    }

    /** Whether each kind of mob met this frame is one shown far away. */
    private static final Map<EntityType<?>, Boolean> WANTED = new IdentityHashMap<>();

    public static boolean livesInWater(Entity entity) {
        MobCategory category = entity.getType().getCategory();
        return category == MobCategory.WATER_CREATURE || category == MobCategory.WATER_AMBIENT
                || category == MobCategory.UNDERGROUND_WATER_CREATURE || category == MobCategory.AXOLOTLS;
    }

    /**
     * Players who logged off: standing, walking or on guard as the game would draw any
     * player, or seated on the ground or asleep in a bed.
     */
    private static void rest(List<EntityRenderState> frame, Minecraft minecraft, EntityRenderDispatcher dispatcher,
                             Vec3 eye, float partialTick, FarConfig config) {
        if (!config.offlinePlayers) return;
        ClientLevel level = minecraft.level;
        if (level == null) return;
        RestingPlayers resting = FarPlayerTracker.get().resting();
        String dimension = SharedPositions.dimensionId(level.dimension());
        // Made a few a frame, each dressed and given its mount: joining a server where many
        // logged off would make them all in one frame. The nearest in view first.
        long makeUntil = System.nanoTime() + MAKE_BUDGET;
        boolean made = false;
        // The nearest only, as many as the settings say.
        for (RestingPlayers.Spot spot : resting.shown()) {
            if (!spot.dimension().equals(dimension)) continue;
            RestingPuppet puppet = resting.made(spot);
            if (puppet == null) {
                if (!inView(spot.x(), spot.y(), spot.z(), 2) || (made && System.nanoTime() > makeUntil)) continue;
                puppet = resting.puppet(level, spot);
                made = true;
            }
            if (!drawable(dispatcher, puppet)) continue;
            if (tooFar(puppet, eye, TargetFps.playerDistance(config))) continue;
            if (skipped(puppet, true)) continue;
            RestingPuppet.Look look = puppet.look();
            // On what they rode when they logged off: the mount drawn under them, they seated on it.
            Entity mount = look == RestingPuppet.Look.RIDE ? puppet.mount() : null;
            // Behind terrain, as mobs are. Not on a mount: the rider's box leaves out a tall
            // mount under it (a happy ghast), which may show while the rider is hidden.
            if (mount == null && occluded(spot.name(), puppet, config, null, true)) continue;
            if (debug) DebugMarks.mark(puppet, Mark.PLAYER);
            // Far away a picture, as for players online, in whatever posture they are: drawn
            // from the puppet and its look, so nothing is extracted for it.
            if (config.impostorPlayers.on() && restingImpostor(minecraft, eye, puppet, mount, look, partialTick, config)) continue;
            EntityRenderState body = extract(dispatcher, puppet, partialTick);
            if (body == null) continue;
            // In a bed, laid along it.
            if (look != RestingPuppet.Look.BED) turned(puppet, body, partialTick);
            EntityRenderState mountState = mount == null ? null : extract(dispatcher, mount, partialTick);
            if (mountState != null) Posture.seat(body);
            if (look != RestingPuppet.Look.STAND && look != RestingPuppet.Look.RIDE
                    && body instanceof LivingEntityRenderState living) {
                living.yRot = 0;
                living.xRot = 0;
                living.walkAnimationSpeed = 0;
            }
            if (look == RestingPuppet.Look.BED) {
                Posture.lie(body, true);
            } else if (look == RestingPuppet.Look.SIT && Posture.seat(body)) {
                // The riding pose, without a mount: legs out in front, on the ground.
                body.y -= Posture.SEAT_DROP;
            }
            // Their name, marked offline, where the game would show it: close by, as for anyone.
            Component name = config.offlineNames ? body.nameTag : null;
            //? if >=1.21.2 {
            if (name != null && look == RestingPuppet.Look.BED && body.nameTagAttachment != null) {
                // Lying down: just above the body, as the game puts a sleeper's name (the tag adds half a block).
                body.nameTagAttachment = new Vec3(0, 0.3, 0);
            }
            //?}
            add(frame, minecraft, eye, body, mountState, true, Mark.PLAYER, config, spot.name());
            body.nameTag = name;
            // Fishing: its bobber on the water, the line drawn from the rod by the game.
            Entity hook = puppet.hook();
            if (hook != null) add(frame, minecraft, eye, extract(dispatcher, hook, partialTick), null, true, Mark.PLAYER, config, null);
        }
        // Then those out of view, with what is left: there when the camera turns to them.
        for (RestingPlayers.Spot spot : resting.shown()) {
            if (made && System.nanoTime() > makeUntil) break;
            if (!spot.dimension().equals(dimension) || resting.made(spot) != null) continue;
            resting.puppet(level, spot);
            made = true;
        }
    }

    private static void add(List<EntityRenderState> frame, Minecraft minecraft, Vec3 eye, @Nullable EntityRenderState body,
                            @Nullable EntityRenderState mount, boolean puppet, Mark kind, FarConfig config,
                            @Nullable Object who) {
        add(frame, minecraft, eye, body, mount, puppet, kind, config, who, 1.0);
    }

    /**
     * @param kind what it is, for its outline: {@link Mark#PLAYER}, {@link Mark#FAKE} or {@link Mark#LIVE}
     * @param size drawn this many times bigger, around the feet
     */
    private static void add(List<EntityRenderState> frame, Minecraft minecraft, Vec3 eye, @Nullable EntityRenderState body,
                            @Nullable EntityRenderState mount, boolean puppet, Mark kind, FarConfig config,
                            @Nullable Object who, double size) {
        if (body == null) return;
        double ax = body.x - eye.x, ay = body.y - eye.y, az = body.z - eye.z;
        double distance = Math.sqrt(ax * ax + ay * ay + az * az);
        if (distance < 1e-3) return;
        if (distance > drawnRange) FarDepth.needed();

        // Drawn where they really are, so that terrain in front hides them through the depth
        // buffer - Voxy's included, see FarDepth - unless that is past the far plane; then
        // closer and smaller in proportion, which looks the same but shows through whatever
        // stands between.
        farthest = Math.max(farthest, distance);
        drawn++;
        double pull = Apparent.pull(distance, DepthFar.of(minecraft));
        double extent = Apparent.extent(body.boundingBoxHeight, body.boundingBoxWidth) * size;
        double boost = Apparent.boost(extent, distance, pixelsPerRadian, config.minApparentPixels);

        Transform transform = nextTransform();
        transform.anchorX = ax;
        transform.anchorY = ay;
        transform.anchorZ = az;
        transform.pull = pull;
        transform.scale = pull * boost * size;
        // Where it shows on screen: as big as drawn, around its middle, a mount included. Nearer
        // than the render distance too, for Distant Horizons' fade, which reaches inside it.
        double shown = extent * boost, radius = shown * (mount == null ? 0.75 : 1.5);
        if (distance > drawnRange) FarDepth.figure(ax, ay + shown * 0.5, az, radius);
        else FarDepth.around(ax, ay + shown * 0.5, az, radius);
        LocalPlayer self = minecraft.player;
        ClientLevel level = minecraft.level;
        if (mount != null) place(frame, mount, transform, puppet, kind, config, self, level);
        place(frame, body, transform, puppet, kind, config, self, level);
    }

    /** One state of a figure, its body or its mount, into the frame, moved as {@code transform} says. */
    private static void place(List<EntityRenderState> frame, EntityRenderState state, Transform transform, boolean puppet,
                              Mark kind, FarConfig config, @Nullable LocalPlayer self, @Nullable ClientLevel level) {
        TRANSFORMS.put(state, transform);
        // A boat hides the water inside its hull with a patch that the water then fails to
        // draw over. Drawn bigger or nearer than it is, that patch hides the water around
        // it; under a shader pack (Photon), drawn with our figures, it turns the game's
        // water clear far around. Taken for under water, a boat has none.
        if (state instanceof BoatRenderState boat) boat.isUnderWater = true;
        state.nameTag = null;
        //? if >=1.21.9 {
        state.shadowPieces.clear();
        state.shadowRadius = 0;
        // A copy that gives itself light was extracted with it.
        if (puppet && !OwnLight.known(state.entityType)) state.lightCoords = light(level, state);
        else if (!lit(level, AT.set(state.x, state.y, state.z))) state.lightCoords = OPEN_SKY;
        int outline = self == null ? 0 : DebugMarks.outline(config, kind);
        if (outline != 0) {
            state.outlineColor = outline;
            glowing = true;
        }
        //?} else {
        /*// Before 1.21.9 the light is handed over when the state is drawn, and outlines
        // need the entity: neither is in the state.
        if (!LIGHTS.containsKey(state)) LIGHTS.put(state, light(level, state));
        *///?}
        frame.add(state);
    }

    private static final int OPEN_SKY = LightTexture.pack(0, 15);

    /**
     * The light a puppet stands in. Where the client has no light, open sky, which the
     * lightmap still darkens at night. Where it has, the brightest of its feet, the block
     * above and the one above that: a puppet stands where its mob was last seen, which may
     * be a little inside a block, or in a pocket the light engine has not reached yet - read
     * there alone, it would be drawn black.
     */
    private static int light(@Nullable ClientLevel level, EntityRenderState state) {
        return light(level, state.x, state.y, state.z);
    }

    /**
     * The light read at each block this half second, by the block's position: hundreds of
     * figures ask every frame, six light lookups each, for a value that changes slowly. Where
     * the client has no light yet, nothing is kept: it comes a few frames later.
     */
    private static final Long2IntOpenHashMap LIGHT = new Long2IntOpenHashMap();
    private static final long LIGHT_KEPT_NANOS = 500_000_000L;
    private static @Nullable ClientLevel lightLevel;
    private static long lightSince;

    static {
        LIGHT.defaultReturnValue(-1);
    }

    private static int light(@Nullable ClientLevel level, double x, double y, double z) {
        long now = System.nanoTime();
        if (level != lightLevel || now - lightSince > LIGHT_KEPT_NANOS) {
            LIGHT.clear();
            lightLevel = level;
            lightSince = now;
        }
        BlockPos.MutableBlockPos at = AT.set(x, y + 0.1, z);
        long key = at.asLong();
        int kept = LIGHT.get(key);
        if (kept >= 0) return kept;
        if (!lit(level, at)) return OPEN_SKY;
        int block = 0, sky = 0;
        for (int up = 0; up < 3; up++) {
            if (up > 0) at.move(Direction.UP);
            block = Math.max(block, level.getBrightness(LightLayer.BLOCK, at));
            sky = Math.max(sky, level.getBrightness(LightLayer.SKY, at));
        }
        int packed = LightTexture.pack(block, sky);
        LIGHT.put(key, packed);
        return packed;
    }

    /** The block being looked at for light: one at a time, on the render thread. */
    private static final BlockPos.MutableBlockPos AT = new BlockPos.MutableBlockPos();

    /**
     * Whether the client has the light of this spot. A chunk that arrives gets its light only
     * a few frames later, through a queue the game empties a little each frame - longer when
     * flying, as chunks come in fast. Until then every block of it reads black.
     */
    private static boolean lit(@Nullable ClientLevel level, BlockPos at) {
        if (level == null || !level.hasChunkAt(at)) return false;
        //? if >=1.21.3 {
        return level.getLightEngine().lightOnInColumn(
                SectionPos.getZeroNode(SectionPos.blockToSectionCoord(at.getX()), SectionPos.blockToSectionCoord(at.getZ())));
        //?} else {
        /*return level.getLightEngine().lightOnInSection(SectionPos.of(at));
        *///?}
    }

    // --- Impostors ------------------------------------------------------------------------

    private static long lastPrewarm;
    /** Copies looked at by one {@link #prewarm}, at most: thousands of them are gone through a share at a time. */
    private static final int PREWARM_MOST = 1024;
    /** Where in the list of copies drawn the next {@link #prewarm} starts. */
    private static int prewarmFrom;

    /**
     * Once a second, asks for the pictures of every figure on hand to be baked, near or far,
     * so that they are ready when the figure walks past the impostor distance: every skin,
     * every kind of mob, in the resource packs as they are. Past {@link #PREWARM_MOST} copies,
     * the next ones the next second: a figure drawn as a picture asks for its own anyway.
     */
    /**
     * Asks for a player's pictures: the posture they are in, and with {@code impostorPlayerPostures}
     * every other one, so that a player who crouches, swims, sits or lies down far away has it ready.
     */
    private static void prewarmPlayer(Player player, FarConfig config) {
        ImpostorKey key = ImpostorKey.of(player);
        ImpostorAtlas.request(key, player);
        if (!config.impostorPlayerPostures) return;
        for (int posture : ImpostorKey.PLAYER_POSTURES) {
            if (posture != key.posture()) ImpostorAtlas.request(ImpostorKey.inPosture(key, posture), player);
        }
    }

    /**
     * Whether an entity the game draws itself may become a picture: what {@link #forcedPicture}
     * asks, but its distance and size, which change as it walks and as the player looks round.
     */
    private static boolean pictureable(Minecraft minecraft, Entity entity, FarConfig config) {
        boolean living = entity instanceof LivingEntity;
        return config.enabled && (living || fr.clixmods.livinghorizon.track.Vehicles.is(entity))
                && simplified(entity, config)
                && !entity.isPassenger() && !entity.isVehicle() && !entity.isInvisible()
                && !(entity instanceof LivingEntity glider && glider.isFallFlying())
                && !unpictured(entity) && drawable(minecraft.getEntityRenderDispatcher(), entity);
    }

    private static void prewarm(FarConfig config) {
        if (!ImpostorAtlas.usable()) return;
        long now = System.currentTimeMillis();
        if (now - lastPrewarm < 1000) return;
        lastPrewarm = now;
        for (FarPlayer player : config.impostorPlayers.on() ? FarPlayerTracker.get().players() : List.<FarPlayer>of()) {
            RemotePlayer puppet = player.puppet();
            // Baked once they land: gliding, the picture would show them lying in the air.
            if (puppet != null && !puppet.isFallFlying()) prewarmPlayer(puppet, config);
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null) {
            // The players and mobs the game draws itself: asked for here too, not only once in view,
            // so that looking away does not leave them waiting.
            int asked = 0;
            for (Entity entity : minecraft.level.entitiesForRendering()) {
                if (asked >= PREWARM_MOST) break;
                if (entity == minecraft.player) continue;
                if (entity instanceof Player player) {
                    if (config.impostorPlayers.on() && !player.isFallFlying() && !player.isPassenger() && !player.isInvisible()) {
                        prewarmPlayer(player, config);
                        asked++;
                    }
                } else if (pictureable(minecraft, entity, config)) {
                    ImpostorKey key = ImpostorKey.of(entity);
                    if (fromHeights(entity) && !ImpostorAtlas.octahedral(key)) {
                        for (int height = 0; height < ImpostorViews.HEIGHTS.length; height++) {
                            ImpostorAtlas.request(ImpostorKey.seenFrom(key, height), entity);
                        }
                    } else {
                        ImpostorAtlas.request(key, entity);
                    }
                    asked++;
                }
            }
        }
        if (!config.distantMobs && !config.distantEntities) return;
        List<MobMemory.Remembered> shown = FarPlayerTracker.get().mobs().shown(Minecraft.getInstance().level);
        int count = Math.min(shown.size(), PREWARM_MOST);
        if (prewarmFrom >= shown.size()) prewarmFrom = 0;
        int from = prewarmFrom;
        prewarmFrom += count;
        for (int i = 0; i < count; i++) {
            MobMemory.Remembered mob = shown.get((from + i) % shown.size());
            Entity puppet = mob.puppet();
            if (puppet == null || !config.shows(creature(puppet)) || unpictured(puppet)
                    || !simplified(puppet, config)) continue;
            ImpostorKey key = ImpostorKey.of(puppet);
            // Octahedral: one sheet holds every height.
            if (!fromHeights(puppet) || ImpostorAtlas.octahedral(key)) {
                ImpostorAtlas.request(key, puppet);
                // Its walk once it has its resting picture, which stands in for every step meanwhile,
                // only within Animated Picture Distance, and only while it walks: the walk takes video
                // memory, which a mob shown standing still or a mannequin would never use.
                if (walks(puppet, key, config) && !mob.resting() && within(puppet, config.impostorAnimationDistance)
                        && ((LivingEntity) puppet).walkAnimation.speed(1f) >= ImpostorWalk.WALKING
                        && ImpostorAtlas.sheet(key) != null) {
                    for (int frame = 1; frame <= ImpostorWalk.FRAMES; frame++) {
                        ImpostorAtlas.request(ImpostorKey.frame(key, frame), puppet);
                    }
                }
                continue;
            }
            // A phantom, a ghast, a dragon, an aircraft: seen from every height, as it flies about.
            for (int height = 0; height < ImpostorViews.HEIGHTS.length; height++) {
                ImpostorAtlas.request(ImpostorKey.seenFrom(key, height), puppet);
            }
        }
    }

    /**
     * What a figure showed last as an impostor, so that neither its sheet nor its picture
     * flickers. Written over in place each frame the figure is a picture.
     */
    private static final class Shown {
        ImpostorKey key;
        int view;
        long frame;
        boolean ridden;
        /** Its tile of the live texture under a shader pack, kept from frame to frame (LiveTiles); -1 for none. */
        int live = -1;
    }

    private static final Map<Entity, Shown> SHOWN = new IdentityHashMap<>();
    private static long frame;

    /**
     * A model nearing its picture, turned this frame part of the way ({@code share}) to how the
     * picture will show it ({@code yaw}, picture {@code view}): no jump as the picture takes over.
     */
    private static final class Turn {
        int view;
        float yaw;
        float share;
        long frame;
    }

    private static final Map<Entity, Turn> TURNS = new IdentityHashMap<>();

    /**
     * Draws a flat picture of a figure in place of its model, when it is past the impostor
     * distance or smaller on screen than the impostor size ({@link ImpostorThreshold}), and its
     * pictures are baked (they are asked for otherwise, and the model is drawn meanwhile).
     * Nothing is extracted: that is what is saved.
     *
     * <p>Once a figure is an impostor it stays one until it is a little inside both the
     * distance and the size, it keeps its picture until it has clearly turned to the next, and
     * when its look changes (a sheep sheared, a player's armour) it keeps its old picture until the
     * new one is baked: none of it blinks between a model and a picture.
     */
    private static boolean impostor(Minecraft minecraft, Vec3 eye, Entity entity, float partialTick, FarConfig config) {
        return impostor(minecraft, eye, entity, partialTick, config, true);
    }

    /** @param mayWalk whether its legs may be read for a picture of its walk: false for a copy resting untouched */
    private static boolean impostor(Minecraft minecraft, Vec3 eye, Entity entity, float partialTick, FarConfig config,
                                    boolean mayWalk) {
        return impostor(minecraft, eye, entity, partialTick, config, 0, 0, 0, Float.NaN, mayWalk);
    }

    private static boolean impostor(Minecraft minecraft, Vec3 eye, Entity entity, float partialTick, FarConfig config,
                                    double dx, double dy, double dz, float facing) {
        return impostor(minecraft, eye, entity, partialTick, config, dx, dy, dz, facing, true);
    }

    /**
     * @param dx     blocks the picture is moved from the figure's feet, with {@code dy} and {@code dz}:
     *               a seated figure lowered to the ground, one in a bed laid along it
     * @param facing the way the figure's body is taken to face, NaN for its own: along its bed
     */
    private static boolean impostor(Minecraft minecraft, Vec3 eye, Entity entity, float partialTick, FarConfig config,
                                    double dx, double dy, double dz, float facing, boolean mayWalk) {
        // A glider is tilted along its flight, which no picture baked standing shows.
        if (!ImpostorAtlas.usable() || entity.getVehicle() != null || entity.isVehicle()
                || entity instanceof LivingEntity glider && glider.isFallFlying() || unpictured(entity)
                || !drawable(minecraft.getEntityRenderDispatcher(), entity)) {
            return false;
        }
        // Players are asked for under their own switch, before; mobs and the rest under theirs.
        if (!(entity instanceof Player) && !simplified(entity, config)) return false;
        sinceLastTick(entity);
        ImpostorKey key = ImpostorKey.of(entity);
        // A mob's body turns on its own; a boat or a vehicle is the way it faces.
        float yaw = !Float.isNaN(facing) ? facing : entity instanceof LivingEntity living
                ? Mth.rotLerp(partialTick, living.yBodyRotO, living.yBodyRot)
                : Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
        boolean aloft = fromHeights(entity) || ImpostorAtlas.octahedral(key);
        if (ImpostorAtlas.octahedral(key)) {
            // Octahedral: baked from every height round its middle, which the shader turns to the camera.
            dy += ImpostorAtlas.middle(entity);
        } else if (aloft) {
            // A phantom, a ghast, a dragon, an aircraft, often seen from below: the picture baked from the nearest
            // height, round its middle, turned to the camera up and down as a bird's is.
            dy += ImpostorAtlas.middle(entity);
            key = seenFrom(key, entity, eye, partialTick, dx, dy, dz);
        }
        // An octahedral sheet is centred like a flier's, but a mob on its feet still walks.
        int walk = !mayWalk || fromHeights(entity) ? 0 : stride(entity, key, partialTick, config);
        return picture(minecraft, eye, entity, entity, key, null, 0, partialTick, config,
                dx, dy, dz, yaw, Math.max(entity.getBbHeight(), entity.getBbWidth()), aloft, walk);
    }

    /** Whether a figure is within {@code blocks} of the camera. */
    private static boolean within(Entity entity, int blocks) {
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        return entity.distanceToSqr(eye) <= (double) blocks * blocks;
    }

    /**
     * Whether a figure's pictures show its walk ({@link FarConfig#impostorAnimation}): a mob
     * standing on its legs, not a player, a flyer or a vehicle.
     */
    private static boolean walks(Entity entity, ImpostorKey key, FarConfig config) {
        // Mobs, players and mannequins alike: each is pictured only under its own switch already.
        return config.impostorAnimation && entity instanceof LivingEntity && key.posture() == ImpostorKey.STANDING
                && !fromHeights(entity);
    }

    /**
     * The picture of its movement a rider and its mount show together this frame: the mount's
     * stride (a horse, a camel), or the stroke of a boat's oars while they row; 0 for anything else.
     */
    private static int carrying(Entity mount, float partialTick, FarConfig config) {
        if (!config.impostorAnimation) return 0;
        if (mount instanceof LivingEntity && !fromHeights(mount)) {
            LivingEntity living = (LivingEntity) mount;
            return ImpostorWalk.frame(living.walkAnimation.position(partialTick), living.walkAnimation.speed(partialTick));
        }
        // Its oars, from 1.21.2, where a boat's picture can be baked with them anywhere in a stroke.
        //? if >=1.21.2 {
        if (mount instanceof net.minecraft.world.entity.vehicle.boat.AbstractBoat boat
                && (boat.getPaddleState(0) || boat.getPaddleState(1))) {
            int side = boat.getPaddleState(0) ? 0 : 1;
            return ImpostorWalk.frameAt((boat.getRowingTime(side, partialTick) - ImpostorAtlas.OARS) / (2 * Math.PI));
        }
        //?}
        return 0;
    }

    /**
     * The picture of its walk a figure shows this frame ({@link ImpostorWalk}), from its own legs:
     * 0 at rest, standing still or its legs crossing.
     */
    private static int stride(Entity entity, ImpostorKey key, float partialTick, FarConfig config) {
        if (!walks(entity, key, config)) return 0;
        LivingEntity living = (LivingEntity) entity;
        float position = living.walkAnimation.position(partialTick);
        //? if <1.21.2 {
        /*// The renderer itself sped a baby's legs up before 1.21.2.
        if (living.isBaby()) position *= 3f;
        *///?}
        return ImpostorWalk.frame(position, living.walkAnimation.speed(partialTick));
    }

    /** The key of the pictures of {@code at} baked from the height nearest the camera's, round the point given. */
    private static ImpostorKey seenFrom(ImpostorKey key, Entity at, Vec3 eye, float partialTick,
                                        double dx, double dy, double dz) {
        double ax = Mth.lerp(partialTick, at.xOld, at.getX()) + dx - eye.x;
        double ay = Mth.lerp(partialTick, at.yOld, at.getY()) + dy - eye.y;
        double az = Mth.lerp(partialTick, at.zOld, at.getZ()) + dz - eye.z;
        double elevation = Math.toDegrees(Math.atan2(-ay, Math.sqrt(ax * ax + az * az)));
        return ImpostorKey.seenFrom(key, ImpostorViews.height(elevation));
    }

    /**
     * A rider and its mount or vehicle as one picture, baked together: a horse, a camel, a
     * happy ghast, a boat, a minecart, the rider seated where it sits, turned as it is
     * turned on it. False when either cannot be pictured (a renderer that gives nothing, a
     * vehicle carrying someone else too), and both are drawn as models.
     */
    private static boolean impostorRiding(Minecraft minecraft, Vec3 eye, Entity rider, Entity mount, float partialTick,
                                          FarConfig config) {
        EntityRenderDispatcher dispatcher = minecraft.getEntityRenderDispatcher();
        if (!ImpostorAtlas.usable() || !(rider instanceof LivingEntity person) || mount.getPassengers().size() > 1
                || !drawable(dispatcher, mount) || !drawable(dispatcher, rider)) {
            return false;
        }
        sinceLastTick(rider);
        sinceLastTick(mount);
        // A mob's body turns on its own, a vehicle is the way it faces.
        float facing = mount instanceof LivingEntity horse ? horse.yBodyRot : mount.getYRot();
        float facingO = mount instanceof LivingEntity horse ? horse.yBodyRotO : mount.yRotO;
        Vec3 seat = rider.position().subtract(mount.position()).yRot((float) Math.toRadians(facing));
        float turned = Mth.wrapDegrees(person.yBodyRot - facing);
        ImpostorKey key = ImpostorKey.riding(rider, mount, seat, turned);
        float yaw = Mth.rotLerp(partialTick, facingO, facing);
        double extent = Math.max(Math.max(mount.getBbHeight(), seat.y + rider.getBbHeight()), mount.getBbWidth());
        // On an aircraft, a boat or a happy ghast, the rider is pictured from the heights its mount is.
        boolean aloft = fromHeights(mount) || ImpostorAtlas.octahedral(key);
        double dy = 0;
        if (aloft) {
            dy = ImpostorAtlas.middle(mount, new ImpostorAtlas.Rider(rider, seat, turned));
            if (!ImpostorAtlas.octahedral(key)) key = seenFrom(key, mount, eye, partialTick, 0, dy, 0);
        }
        return picture(minecraft, eye, rider, mount, key, seat, turned, partialTick, config, 0, dy, 0, yaw, extent, aloft,
                carrying(mount, partialTick, config));
    }

    /**
     * The picture of {@code key} where {@code at} stands, moved by ({@code dx}, {@code dy},
     * {@code dz}), its view chosen for a body facing {@code yaw}; asked for while it is not
     * baked. {@code shown} is the figure the picture stands for, which keeps its last picture
     * until the new one is baked. A rider ({@code shown}) is pictured on its mount ({@code at}),
     * sitting at {@code seat} on it, turned {@code turned} degrees from it. {@code facing}: a
     * picture baked from a height, round the figure's middle, turned to the camera up and down too.
     * {@code walk}: the picture of its walk to show ({@link ImpostorWalk}), its resting one while
     * that one is baked.
     */
    private static boolean picture(Minecraft minecraft, Vec3 eye, Entity shown, Entity at, ImpostorKey key,
                                   @Nullable Vec3 seat, float turned, float partialTick, FarConfig config,
                                   double dx, double dy, double dz, float yaw, double size, boolean facing, int walk) {
        double x = Mth.lerp(partialTick, at.xOld, at.getX()) + dx;
        double y = Mth.lerp(partialTick, at.yOld, at.getY()) + dy;
        double z = Mth.lerp(partialTick, at.zOld, at.getZ()) + dz;
        double ax = x - eye.x, ay = y - eye.y, az = z - eye.z;
        double distance = Math.sqrt(ax * ax + ay * ay + az * az);
        Shown last = SHOWN.get(shown);
        double apparent = distance < 1e-3 ? Double.MAX_VALUE : size / distance * pixelsPerRadian;
        boolean past = config.debugAllPictured
                || ImpostorThreshold.pictured(distance, apparent, last != null, config.impostorDistance, config.impostorPixels);
        // Through a spyglass, one of the largest it shows: its model, though past the thresholds.
        boolean picked = past && part == Dissolve.WHOLE
                && scopedModel(shown, ax - dx, ay - dy, az - dz, size, config);
        // Near or large enough for its model, a mob coming in or going is its picture meanwhile, if there is one.
        if (picked || !past && !(part != Dissolve.WHOLE && ImpostorAtlas.sheet(key) != null)) {
            if (LiveTrace.on) {
                LiveTrace.unpictured(shown.getUUID(), kind(shown), shown, LiveTrace.Cause.THRESHOLD, LiveTrace.Outcome.MODEL,
                        ax, ay, az, distance, apparent);
            }
            // Its live tile stays its own a while: back past the thresholds, it is a picture again at once.
            if (last != null) SHOWN.remove(shown);
            // An octahedral picture shows the figure the way it faces: its model has nothing to turn to. Nor
            // has one through a spyglass, which is not nearing its picture.
            if (!picked && seat == null && config.impostorTurn && !ImpostorAtlas.octahedral(key)) {
                turn(shown, key, last, yaw, ax, az, distance, apparent, size, config);
            }
            return false;
        }
        // A rider is pictured with its mount, at the mount's place.
        boolean ridden = at != shown;
        ImpostorAtlas.Sheet sheet = ImpostorAtlas.sheet(key);
        // Its own sheet at rest: neither one standing in while it is baked, nor a step of its walk.
        boolean own = sheet != null && walk == 0;
        if (sheet == null) {
            if (seat == null) ImpostorAtlas.request(key, at);
            else ImpostorAtlas.request(key, at, new ImpostorAtlas.Rider(shown, seat, turned));
            // The last picture stands in while this one is baked, or refused for want of room,
            // only if it shows the same: never a player on foot for one in a boat, nor the reverse.
            sheet = last == null || last.ridden != ridden ? null : ImpostorAtlas.sheet(last.key);
            // Its picture on its way: nothing meanwhile, however long, never the model it is there to save.
            if (sheet == null) {
                boolean awaited = ImpostorAtlas.awaited(key);
                if (LiveTrace.on) {
                    LiveTrace.unpictured(shown.getUUID(), kind(shown), shown,
                            awaited ? LiveTrace.Cause.AWAITED : LiveTrace.Cause.UNBAKED,
                            awaited ? LiveTrace.Outcome.NOTHING : LiveTrace.Outcome.MODEL, ax, ay, az, distance, apparent);
                }
                if (awaited) outcome = Outcome.NOTHING;
                return awaited;
            }
            key = last.key;
        }
        // As large as its model would be drawn: a figure turning into its picture keeps its size.
        double boost = Apparent.boost(Apparent.extent(size), distance, pixelsPerRadian, config.minApparentPixels);
        // However large on screen (a giant close by, a Min. Size raised): past the thresholds the
        // player set it stays a picture, its pixels sharp, never its model.
        // Past Animated Picture Distance it stands, walking or not, and its walk is never asked for.
        if (walk > 0 && distance <= config.impostorAnimationDistance) {
            // A step of its walk, drawn at its own size and feet: one baked larger fits the same figure.
            ImpostorKey step = ImpostorKey.frame(key, walk);
            ImpostorAtlas.Sheet stride = ImpostorAtlas.sheet(step);
            if (stride != null) {
                sheet = stride;
                striding++;
            } else if (seat == null) {
                ImpostorAtlas.request(step, at);
            } else {
                ImpostorAtlas.request(step, at, new ImpostorAtlas.Rider(shown, seat, turned));
            }
        }
        if (distance > drawnRange) FarDepth.needed();
        farthest = Math.max(farthest, distance);
        drawn++;
        double pull = Apparent.pull(distance, DepthFar.of(minecraft));
        if (facing) {
            // Turned to the camera round its middle, a picture shows what is nearer than that middle
            // (an aircraft's nose, the wheels under it) farther along the line of sight: seen from
            // above, under the ground it stands on, which hid it. Moved nearer by half its size,
            // and made as much smaller, it looks the same and stands in front of that ground.
            pull *= Math.max(0.1, 1 - sheet.worldSize() * boost * 0.5 / distance);
        }
        // Its first picture is the one its model had turned to.
        Turn turning = TURNS.remove(shown);
        int previous = last != null ? last.view : turning != null && frame - turning.frame <= 1 ? turning.view : -1;
        int view = ImpostorViews.view(yaw, -ax, -az, previous);
        if (last == null) SHOWN.put(shown, last = new Shown());
        last.key = key;
        last.view = view;
        last.frame = frame;
        last.ridden = ridden;
        // Under a shader pack, an octahedral figure is blended by the mod's shader into a tile the pack
        // draws (LiveTiles), kept from frame to frame by the figure's id, whichever entity draws it (a
        // copy, its real mob, a puppet made again). Drawn from the last tile drawn for it, its own or the
        // one of another size it had: none, a figure new to its tiles or with no room, and it is not drawn
        // this frame, unless it was its model until now.
        // A sheet baked for the pack itself (standing in while ours is baked) is left out as before.
        int live = -1, from = -1;
        boolean model = false;
        boolean claimed = sheet.octahedral() && sheet.forShader() && ImpostorAtlas.octahedralLive();
        double across = sheet.worldSize() * boost / distance * pixelsPerRadian;
        if (claimed) {
            live = last.live = LiveTiles.claim(shown.getUUID(), last.live, across);
            from = LiveTiles.showing(live);
            model = live >= 0 && from < 0 && !config.debugAllPictured
                    && (ImpostorThreshold.justPast(distance, apparent, config.impostorDistance, config.impostorPixels)
                    || MODELS.had(shown.getUUID()));
            if (live < 0) {
                if (LiveTrace.on) {
                    LiveTrace.figure(shown.getUUID(), kind(shown), shown, last, true, false, -1, -1, sheet,
                            ImpostorAtlas.octahedralShader(), ax, ay, az, distance, across);
                }
                outcome = Outcome.NOTHING;
                return true;
            }
        }
        int light = light(minecraft.level, x, y, z);
        boolean ownLight = OwnLight.has(at);
        if (ownLight) light = ownLight(minecraft.getEntityRenderDispatcher(), at, partialTick, light);
        int outline = minecraft.player == null ? 0 : DebugMarks.impostorOutline(config);
        if (outline != 0 && ImpostorRenderer.OUTLINES) glowing = true;
        // Drawn again as it is while it stands there (again): nothing above depends on more than where it stands.
        if (own && part == Dissolve.WHOLE && seat == null && !ridden && !claimed && !ownLight && dx == 0 && dz == 0
                && at.xOld == at.getX() && at.yOld == at.getY() && at.zOld == at.getZ()) {
            plain = new Pictured(sheet, last, yaw, light, facing, dy, size);
        }
        ImpostorRenderer.add(ax * pull, ay * pull, az * pull, sheet.worldSize() * pull * boost, sheet, view, light,
                outline, facing, yaw, ownLight && !ridden ? at.getType() : null, live, from);
        ImpostorRenderer.dissolve(part);
        outcome = model ? Outcome.MODEL : Outcome.PICTURE;
        double extent = sheet.worldSize() * boost;
        // Round its feet, or round its middle for a picture seen from a height.
        double centre = facing ? ay : ay + extent * 0.5;
        if (distance > drawnRange) FarDepth.figure(ax, centre, az, extent * 0.75);
        else FarDepth.around(ax, centre, az, extent * 0.75);
        if (LiveTrace.on) {
            LiveTrace.figure(shown.getUUID(), kind(shown), shown, last, claimed, model, live, from, sheet,
                    ImpostorAtlas.octahedralShader(), ax, ay, az, distance, across);
        }
        return !model;
    }

    /** What kind of figure an entity is, for {@link LiveTrace}. */
    private static String kind(Entity entity) {
        return EntityType.getKey(entity.getType()).getPath();
    }

    /**
     * Notes how far a model nearing its picture turns to it this frame ({@link #turned}), and
     * to which picture: the one it had turned to, or showed until now, unless it has clearly
     * turned to another. Only a mob or a player whose picture is baked and would be shown.
     */
    private static void turn(Entity shown, ImpostorKey key, @Nullable Shown last, float yaw, double ax, double az,
                             double distance, double apparent, double size, FarConfig config) {
        double share = ImpostorThreshold.approach(distance, apparent, config.impostorDistance, config.impostorPixels,
                config.impostorTurnDistance);
        ImpostorAtlas.Sheet sheet = share <= 0 || !(shown instanceof LivingEntity) ? null : ImpostorAtlas.sheet(key);
        if (sheet == null) {
            TURNS.remove(shown);
            return;
        }
        Turn turn = TURNS.get(shown);
        int previous = last != null ? last.view : turn != null && frame - turn.frame <= 1 ? turn.view : -1;
        if (turn == null) TURNS.put(shown, turn = new Turn());
        turn.view = ImpostorViews.view(yaw, -ax, -az, previous);
        turn.yaw = ImpostorViews.yaw(turn.view, -ax, -az);
        turn.share = (float) share;
        turn.frame = frame;
    }

    /**
     * Turns a model nearing its picture the share of the way {@link #turn} noted: its body to the
     * way the picture shows it, its head straight ahead and level, as it is pictured.
     */
    private static void turned(Entity entity, @Nullable EntityRenderState state, float partialTick) {
        turned(entity, state, partialTick, 0);
    }

    /**
     * Another player the game draws itself, near enough to the thresholds to turn to its picture:
     * the game extracts it, and leaves it to the mod only once it is a picture
     * ({@link #pictureInstead}), so without this it turned all at once as the picture took over.
     * Noted by {@link #pictureInstead}, which the game asks as it culls, before the mod's frame.
     * Called as the game extracts any entity; nothing for the ones the mod extracts itself.
     */
    public static void turnedByGame(Entity entity, @Nullable EntityRenderState state, float partialTick) {
        if (extractLight >= 0 || !(entity instanceof AbstractClientPlayer) || entity instanceof LocalPlayer) return;
        turned(entity, state, partialTick, 1);
    }

    private static void turned(Entity entity, @Nullable EntityRenderState state, float partialTick, int late) {
        Turn turn = TURNS.get(entity);
        if (turn == null || frame - turn.frame > late || !(state instanceof LivingEntityRenderState living)
                || !(entity instanceof LivingEntity mob)) {
            return;
        }
        // Before 1.21.2 an angle the state leaves as NaN is the entity's.
        float body = Float.isNaN(living.bodyRot) ? Mth.rotLerp(partialTick, mob.yBodyRotO, mob.yBodyRot) : living.bodyRot;
        float head = Float.isNaN(living.yRot)
                ? Mth.wrapDegrees(Mth.rotLerp(partialTick, mob.yHeadRotO, mob.yHeadRot) - body) : living.yRot;
        float pitch = Float.isNaN(living.xRot) ? Mth.lerp(partialTick, mob.xRotO, mob.getXRot()) : living.xRot;
        float rest = 1 - turn.share;
        living.bodyRot = Mth.rotLerp(turn.share, body, turn.yaw);
        living.yRot = head * rest;
        living.xRot = pitch * rest;
    }

    /**
     * A player who logged off as a picture, in its posture: standing, seated on the ground,
     * in a bed (laid along the bed, as the game lays a sleeper), or on its mount.
     */
    private static boolean restingImpostor(Minecraft minecraft, Vec3 eye, RestingPuppet puppet, @Nullable Entity mount,
                                           RestingPuppet.Look look, float partialTick, FarConfig config) {
        return switch (look) {
            case STAND -> impostor(minecraft, eye, puppet, partialTick, config);
            case SIT -> impostor(minecraft, eye, puppet, partialTick, config, 0, -Posture.SEAT_DROP, 0, Float.NaN);
            case BED -> {
                Direction bed = puppet.getBedOrientation();
                if (bed == null) {
                    // Lying pictures are baked raised (Posture.BAKED_LIFT): lowered back here.
                    yield impostor(minecraft, eye, puppet, partialTick, config, 0, Posture.LIE_LIFT - Posture.BAKED_LIFT, 0,
                            Float.NaN);
                }
                // As the game lays one: its head on the pillow, its body along the bed.
                double back = puppet.getEyeHeight() - 0.1;
                yield impostor(minecraft, eye, puppet, partialTick, config, -bed.getStepX() * back,
                        -Posture.BAKED_LIFT, -bed.getStepZ() * back, sleeping(bed));
            }
            case RIDE -> mount != null && impostorRiding(minecraft, eye, puppet, mount, partialTick, config);
        };
    }

    /**
     * Whether the game should leave a mob it would draw itself to the mod, which draws its picture
     * ({@link #forced}): past *Simplification Distance* or under *Simplification Size*, as the copies
     * past the game's distance are, or always with Always Simplify (a debug switch,
     * {@code debugAllPictured}). One whose picture is not baked yet is asked for, and drawn by neither
     * until it is; only one no picture can show stays the game's.
     */
    public static boolean forcedPicture(Entity entity) {
        FarConfig config = FarConfig.get();
        // A mob, or a boat or vehicle (an entity the mod knows as one, never an arrow or an item);
        // one carrying someone stays a model, a player and their mount being pictured together.
        boolean living = entity instanceof LivingEntity;
        if (!config.enabled || !ImpostorAtlas.usable() || !living && !fr.clixmods.livinghorizon.track.Vehicles.is(entity)
                || entity instanceof Player || !simplified(entity, config)
                || entity.isPassenger() || entity.isVehicle()
                || entity instanceof LivingEntity glider && glider.isFallFlying()
                || unpictured(entity) || entity.isInvisible() || pixelsPerRadian <= 0) {
            return false;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || entity.level() != minecraft.level) return false;
        if (!config.debugAllPictured) {
            // The thresholds the copies past the game's distance go by, from the camera.
            Vec3 eye = minecraft.gameRenderer.getMainCamera().position();
            double dx = entity.getX() - eye.x, dy = entity.getY() - eye.y, dz = entity.getZ() - eye.z;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            double size = Math.max(entity.getBbHeight(), entity.getBbWidth());
            double apparent = distance < 1e-3 ? Double.MAX_VALUE : size / distance * pixelsPerRadian;
            if (!ImpostorThreshold.pictured(distance, apparent, SHOWN.containsKey(entity), config.impostorDistance,
                    config.impostorPixels) || scopedModel(entity, dx, dy, dz, size, config)) {
                return false;
            }
        }
        if (!drawable(minecraft.getEntityRenderDispatcher(), entity)) return false;
        ImpostorKey key = ImpostorKey.of(entity);
        if (fromHeights(entity) && !ImpostorAtlas.octahedral(key)) {
            key = seenFrom(key, entity, minecraft.gameRenderer.getMainCamera().position(), 1f, 0, ImpostorAtlas.middle(entity), 0);
        }
        if (ImpostorAtlas.sheet(key) != null) return true;
        ImpostorAtlas.request(key, entity);
        // Its picture on its way: left to the mod, which draws nothing until it is baked.
        return ImpostorAtlas.awaited(key);
    }

    /**
     * The mobs the game asked about this frame ({@code EntityRenderDispatcherMixin}, before it chose
     * what it draws) and left to the mod as pictures. Asked once there: going over every entity of
     * the level again in {@link #forced}, each worked out a second time, cost several percent of the
     * frame rate with a crowd near the player. Each once, however often asked.
     */
    private static final Set<Entity> FORCED = Collections.newSetFromMap(new IdentityHashMap<>());

    /** {@link #forcedPicture}, the entity kept for {@link #forced} when the game leaves it to the mod. */
    public static boolean leftToMod(Entity entity) {
        if (!forcedPicture(entity)) {
            if (LiveTrace.on) LiveTrace.notLeft(entity.getUUID(), LiveTrace.Cause.GAME);
            return false;
        }
        if (LiveTrace.on) LiveTrace.leftToMod(entity.getUUID());
        FORCED.add(entity);
        return true;
    }

    /**
     * The mobs the game left to the mod ({@link #leftToMod}) in view, as pictures; as their models,
     * which the game no longer draws, when it is to be one this frame (its first live tile not drawn yet as
     * it passes the threshold, a picture no longer wanted from where the camera stands now). Out of view, nothing: a
     * picture nobody sees would take a live tile under a shader pack.
     */
    private static void forced(List<EntityRenderState> frame, Minecraft minecraft, EntityRenderDispatcher dispatcher,
                               Vec3 eye, float partialTick, FarConfig config) {
        if (FORCED.isEmpty()) return;
        for (Entity entity : FORCED) {
            if (minecraft.level == null || entity.isRemoved() || entity.level() != minecraft.level) continue;
            // Past the game's own distance, unseen draws it or leaves it out: too far, of a kind not shown,
            // underground. Drawn here all the same, a mob stayed past Mob Render Distance.
            if (!config.debugAllPictured && !entity.shouldRender(eye.x, eye.y, eye.z)) continue;
            // Already pictured this frame: a copy, a mob past the game's distance, or asked twice.
            Shown shown = SHOWN.get(entity);
            if (shown != null && shown.frame == GhostRenderer.frame) continue;
            Dissolve.Sent presence = Dissolve.sent(entity);
            if (skipped(entity, true)) {
                if (LiveTrace.on) LiveTrace.absent(entity.getUUID(), LiveTrace.Cause.OUTSIDE);
                presence.whole();
                continue;
            }
            presence.drawn();
            Dissolve.back(entity.getUUID(), presence);
            boolean pictured = dissolving(minecraft, eye, entity, presence, false, partialTick, config, true);
            if (LiveTrace.on) LiveTrace.forced(entity.getUUID(), kind(entity), pictured);
            if (pictured) continue;
            EntityRenderState body = extract(dispatcher, entity, partialTick);
            turned(entity, body, partialTick);
            add(frame, minecraft, eye, body, null, false, Mark.LIVE, config, entity.getUUID());
        }
        FORCED.clear();
    }

    /** The body rotation the game lays a sleeper at in a bed facing {@code bed}. */
    private static float sleeping(Direction bed) {
        return switch (bed) {
            case SOUTH -> 90f;
            case WEST -> 0f;
            case NORTH -> 270f;
            default -> 180f;
        };
    }

    /** Pixels on screen per radian of the view this frame, the field of view a spyglass narrows included. */
    public static double pixelsPerRadian() {
        return pixelsPerRadian;
    }

    /** Whether a figure was drawn as a picture in the last frames: for the game tests and the debug tools. */
    public static boolean pictured(Entity entity) {
        Shown shown = SHOWN.get(entity);
        return shown != null && frame - shown.frame <= 3;
    }

    /** Forgets the figures not drawn as impostors for a while: puppets come and go. */
    private static void forgetShown() {
        frame++;
        if (frame % 600 == 0) {
            SHOWN.values().removeIf(shown -> frame - shown.frame > 600);
            TURNS.values().removeIf(turn -> frame - turn.frame > 600);
            Dissolve.forgetRemoved();
        }
    }

    /** Whether an entity the server sends should be drawn whatever its distance. */
    public static boolean alwaysRender(Entity entity) {
        FarConfig config = FarConfig.get();
        return config.enabled && config.renderTrackedVehiclesFar && carriesOtherPlayer(entity, 0);
    }

    /**
     * Whether the game leaves another player it would draw itself to the mod, to be drawn as a
     * picture: a figure the game draws is never one, and the game draws players ten times as far
     * as other entities, far past the impostor distance and down to a few pixels. Their mount too,
     * when it carries that player alone. Decided on the last frame's view, by the same thresholds
     * as {@link #picture}; the mod then draws a picture, and nothing while that is baked.
     */
    public static boolean pictureInstead(Entity entity, double camX, double camY, double camZ) {
        FarConfig config = FarConfig.get();
        if (!config.enabled || !config.impostorPlayers.on() || pixelsPerRadian <= 0 || !ImpostorAtlas.usable()) return false;
        AbstractClientPlayer rider = null;
        if (entity instanceof AbstractClientPlayer player) {
            rider = player;
        } else if (!entity.isPassenger() && entity.getPassengers().size() == 1
                && entity.getFirstPassenger() instanceof AbstractClientPlayer carried) {
            rider = carried;
        }
        if (rider == null || rider instanceof LocalPlayer || rider.isInvisible() || rider.isSpectator()
                || rider.isFallFlying()) {
            return false;
        }
        FarPlayer far = FarPlayerTracker.get().player(rider.getUUID());
        if (far == null || far.live() != rider) return false;
        Entity mount = rider.getVehicle();
        double size = Math.max(rider.getBbHeight(), rider.getBbWidth());
        Entity at = rider;
        if (mount != null) {
            // Pictured with its mount, and only on one carrying it alone, on nothing else.
            if (mount.isPassenger() || mount.getPassengers().size() > 1) return false;
            size = Math.max(Math.max(mount.getBbHeight(), rider.getY() - mount.getY() + rider.getBbHeight()),
                    mount.getBbWidth());
            at = mount;
        }
        // Always Simplify, the debug switch: whatever the distance and the size.
        if (config.debugAllPictured) return true;
        double dx = at.getX() - camX, dy = at.getY() - camY, dz = at.getZ() - camZ;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double apparent = distance < 1e-3 ? Double.MAX_VALUE : size / distance * pixelsPerRadian;
        boolean pictured = ImpostorThreshold.pictured(distance, apparent, SHOWN.containsKey(rider), config.impostorDistance,
                config.impostorPixels);
        // One of the largest a spyglass shows: the game's to draw, as it is.
        if (pictured && scopedModel(rider, dx, dy, dz, size, config)) return false;
        // Still the game's to draw: turned towards its picture as it nears it, as the mod's models are.
        if (!pictured && mount == null && config.impostorTurn) {
            turn(rider, ImpostorKey.of(rider), SHOWN.get(rider), rider.yBodyRot, dx, dz, distance, apparent, size, config);
        }
        return pictured;
    }

    /** A player, or something carrying one, however deep. */
    private static boolean carriesPlayer(Entity root) {
        if (root instanceof AbstractClientPlayer) return true;
        for (Entity passenger : root.getIndirectPassengers()) {
            if (passenger instanceof AbstractClientPlayer) return true;
        }
        return false;
    }

    private static boolean carriesOtherPlayer(Entity entity, int depth) {
        if (depth > 4) return false;
        for (Entity passenger : entity.getPassengers()) {
            if (passenger instanceof AbstractClientPlayer && !(passenger instanceof LocalPlayer)) return true;
            if (carriesOtherPlayer(passenger, depth + 1)) return true;
        }
        return false;
    }
}
