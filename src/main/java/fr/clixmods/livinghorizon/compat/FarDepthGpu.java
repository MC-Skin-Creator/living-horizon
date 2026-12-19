//? if >=26.3 {
/*package fr.clixmods.livinghorizon.compat;

import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.buffers.Std140SizeCalculator;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
//? if >=26.4 {
/^import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import net.minecraft.client.renderer.RenderPassLayouts;
^///?}
import net.minecraft.client.renderer.RenderPipelines;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.backend.opengl.GlBuffer;
import com.mojang.renderpearl.backend.opengl.GlTexture;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.render.DepthFar;
import fr.clixmods.livinghorizon.render.DepthMath;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/^*
 * What {@link FarDepth} does with OpenGL, done through the game's own GPU device (26.3): with
 * Vulkan, and with OpenGL where the merged mod prefers it (see {@link FarDepth#gpuPath()}). The
 * depth of the first far-terrain mod the device can read ({@link GpuDepth}; Distant Horizons
 * today, whose depth layout its shaders read, {@code DhFrame}) merged before the entities, the distant figures kept out of its fade, and
 * which distant mobs the depth hides, in place of OpenGL's occlusion queries.
 *
 * <p>Nothing may be copied in the middle of the world's render pass there. The pass is split round
 * the entities instead ({@link SplitPass}): the depth is kept, Distant Horizons' merged in, and the
 * game's given back after them, with or without a shader pack. A pass that could not be split gets
 * the merge as a draw of its own, which stays in the depth for the rest of the frame. The fade,
 * outside any pass, works on a copy of the depth: whatever lies outside the game's own chunks is
 * emptied, which can only be the distant figures or that merged depth; inside them, whatever stands
 * clearly in front of Distant Horizons' terrain is too, which is an entity, its terrain matching the
 * game's there. The copy is put back once the fade is done.
 ^/
public final class FarDepthGpu {
    private static final String NAMESPACE = "livinghorizon";

    private static final BindGroupLayout MERGE_INPUTS = BindGroupLayout.builder()
            .withUniform("DhDepth", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("LhChunks", UniformType.COMBINED_IMAGE_SAMPLER)
            .withUniform("LhFarDepth", UniformType.UNIFORM_BUFFER)
            .build();

    private static final RenderPipeline MERGE = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(NAMESPACE, "pipeline/far_depth_merge"))
            .withVertexShader("core/screenquad")
            .withFragmentShader(Identifier.fromNamespaceAndPath(NAMESPACE, "core/far_depth_merge"))
            .withBindGroupLayout(MERGE_INPUTS)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            // Drawn in the world's pass, with its colour target: written to depth only.
            //? if >=26.4 {
            /^.withColorTargetState(new ColorTargetState(Optional.empty(), ColorTargetState.WRITE_NONE))
            ^///?} else {
            .withColorTargetState(new ColorTargetState(Optional.empty(), ColorTargetState.DEFAULT.format(),
                    ColorTargetState.WRITE_NONE))
            //?}
            // Only where Distant Horizons' terrain is nearer than what the game drew.
            .withDepthStencilState(new DepthStencilState(
                    DepthFar.REVERSED ? CompareOp.GREATER_THAN : CompareOp.LESS_THAN, true))
            .build();

    /^*
     * The same merge in a pass of its own, into the depth alone: with the world's pass split
     * ({@link SplitPass}). Under a shader pack Iris makes the world's pass its own, where a
     * pipeline the pack has no program for draws nothing; a pass with no colour it leaves alone.
     ^/
    private static final RenderPipeline MERGE_SPLIT = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(NAMESPACE, "pipeline/far_depth_merge_split"))
            .withVertexShader("core/screenquad")
            .withFragmentShader(Identifier.fromNamespaceAndPath(NAMESPACE, "core/far_depth_merge"))
            .withBindGroupLayout(MERGE_INPUTS)
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withDepthStencilState(new DepthStencilState(
                    DepthFar.REVERSED ? CompareOp.GREATER_THAN : CompareOp.LESS_THAN, true))
            .build();

    private static final RenderPipeline FADE_MASK = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(NAMESPACE, "pipeline/far_fade_mask"))
            .withVertexShader("core/screenquad")
            .withFragmentShader(Identifier.fromNamespaceAndPath(NAMESPACE, "core/far_fade_mask"))
            .withBindGroupLayout(BindGroupLayout.builder()
                    .withUniform("InSampler", UniformType.COMBINED_IMAGE_SAMPLER)
                    .withUniform("DhDepth", UniformType.COMBINED_IMAGE_SAMPLER)
                    .withUniform("LhChunks", UniformType.COMBINED_IMAGE_SAMPLER)
                    .withUniform("LhFadeMask", UniformType.UNIFORM_BUFFER)
                    .build())
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, true))
            .build();

    /^* The game's depth given back after the entities, the world's pass split around them: see {@link SplitPass}. ^/
    private static final RenderPipeline RESTORE = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(NAMESPACE, "pipeline/far_depth_restore"))
            .withVertexShader("core/screenquad")
            .withFragmentShader(Identifier.fromNamespaceAndPath(NAMESPACE, "core/far_depth_restore"))
            .withBindGroupLayout(BindGroupLayout.builder()
                    .withUniform("Saved", UniformType.COMBINED_IMAGE_SAMPLER)
                    .withUniform("Current", UniformType.COMBINED_IMAGE_SAMPLER)
                    .withUniform("DhDepth", UniformType.COMBINED_IMAGE_SAMPLER)
                    .withUniform("LhFarDepth", UniformType.UNIFORM_BUFFER)
                    .build())
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, true))
            .build();

    /^* The depth view of the debug screen, in a corner of the picture. ^/
    private static final RenderPipeline VIEW = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(NAMESPACE, "pipeline/far_depth_view"))
            .withVertexShader("core/screenquad")
            .withFragmentShader(Identifier.fromNamespaceAndPath(NAMESPACE, "core/far_depth_view"))
            .withBindGroupLayout(BindGroupLayout.builder()
                    .withUniform("InSampler", UniformType.COMBINED_IMAGE_SAMPLER)
                    .withUniform("LhDepthView", UniformType.UNIFORM_BUFFER)
                    .build())
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withColorTargetState(ColorTargetState.DEFAULT)
            .build();

    /^*
     * Which distant mobs the depth hides, in place of OpenGL's occlusion queries, which the
     * game's device does not have: one pixel per mob, its box projected on the screen and a grid
     * of the depth inside it tested against the box's nearest point. Read back a frame or two later.
     ^/
    private static final RenderPipeline VISIBILITY = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(NAMESPACE, "pipeline/far_visibility"))
            .withVertexShader("core/screenquad")
            .withFragmentShader(Identifier.fromNamespaceAndPath(NAMESPACE, "core/far_visibility"))
            .withBindGroupLayout(BindGroupLayout.builder()
                    .withUniform("InSampler", UniformType.COMBINED_IMAGE_SAMPLER)
                    .withUniform("LhVisibility", UniformType.UNIFORM_BUFFER)
                    .build())
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            //? if >=26.4 {
            /^.withColorTargetState(new ColorTargetState(Optional.empty(), ColorTargetState.WRITE_ALL))
            ^///?} else
            .withColorTargetState(new ColorTargetState(Optional.empty(), GpuFormat.RGBA8_UNORM, ColorTargetState.WRITE_ALL))
            .build();
    // One depth texture drawn into another: the game's own pipeline until 26.4, which has none.
    //? if >=26.4 {
    /^private static final RenderPipeline BLIT = RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(NAMESPACE, "pipeline/far_blit_depth"))
            .withVertexShader("core/screenquad")
            .withFragmentShader(Identifier.fromNamespaceAndPath(NAMESPACE, "core/far_blit_depth"))
            .withBindGroupLayout(BindGroupLayout.builder()
                    .withUniform("InSampler", UniformType.COMBINED_IMAGE_SAMPLER)
                    .build())
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, true))
            .build();
    ^///?} else
    private static final RenderPipeline BLIT = RenderPipelines.BLIT_DEPTH;

    /^* Mobs tested per frame: the boxes fit the 16 KiB every device gives a uniform buffer. The others wait a frame. ^/
    private static final int VISIBILITY_MAX = 480;
    private static final int VISIBILITY_SIZE = new Std140SizeCalculator().putMat4f().putVec4().get() + VISIBILITY_MAX * 32;
    /^* Read-backs waiting for the GPU: past this, a frame asks nothing. ^/
    private static final int READBACKS = 4;

    private static final int VIEW_SIZE = new Std140SizeCalculator().putVec4().putVec4().putVec4().get();
    private static final int MERGE_SIZE = new Std140SizeCalculator().putVec4().putVec4().putMat4f().putVec4()
            .putMat4f().putVec4().putVec4().get();
    private static final int FADE_SIZE = new Std140SizeCalculator().putMat4f().putVec4().putVec4().putVec4().putVec4()
            .putMat4f().putVec4().putVec4().get();
    /^* Frames a uniform buffer is kept before it is written again: the GPU may still be reading it. ^/
    private static final int RING = 8;

    private static @Nullable MappableRingBuffer mergeUniforms, fadeUniforms, viewUniforms;
    /^* The depth of the last frame once the world is drawn, for the depth view. ^/
    private static @Nullable GpuTexture viewDepth;
    private static @Nullable GpuTextureView viewDepthView;
    /^* Written before the world's pass for the merge in it: Distant Horizons' depth and the terms. ^/
    private static @Nullable GpuBuffer preparedUniforms;
    private static @Nullable GpuTextureView preparedDepth;
    /^* Distant Horizons' projection terms of this frame, and the game's, for the fade mask. ^/
    private static final float[] PREPARED_DH = new float[4], PREPARED_GAME = new float[2];
    /^* The inverse of Distant Horizons' whole projection this frame, when known: see {@link DhFrame#inverse()}. ^/
    private static final Matrix4f PREPARED_INVERSE = new Matrix4f();
    private static boolean preparedExact;
    private static String preparedReason = "no frame yet";
    /^* The game's depth as it was before the fade, to give back after it. ^/
    private static @Nullable GpuTexture saved;
    private static @Nullable GpuTextureView savedView;
    private static boolean fading, broken;

    private static @Nullable MappableRingBuffer visibilityUniforms;
    private static @Nullable GpuTexture visibility;
    private static @Nullable GpuTextureView visibilityView;
    /^* One read-back per frame in flight: the buffer, the keys it answers for, and their frame. ^/
    private static final GpuBuffer[] READBACK_BUFFERS = new GpuBuffer[READBACKS];
    private static final Object[][] READBACK_KEYS = new Object[READBACKS][];
    private static final long[] READBACK_FRAMES = new long[READBACKS];
    private static final int[] READBACK_COUNTS = new int[READBACKS];
    private static final boolean[] READBACK_BUSY = new boolean[READBACKS];
    private static final Object[] KEYS = new Object[VISIBILITY_MAX];
    private static final float[] BOXES = new float[VISIBILITY_MAX * 6];

    private FarDepthGpu() {
    }

    /^*
     * The terms of the merge for a pass split around the entities ({@link SplitPass}): no chunk
     * of the game's left out, since the depth is given back before anything else reads it.
     ^/
    private static @Nullable GpuBuffer splitUniforms;
    /^* The game's depth before the merge, and as the entities left it: see {@link #restore}. ^/
    private static @Nullable GpuTexture splitSaved, splitCurrent;
    private static @Nullable GpuTextureView splitSavedView, splitCurrentView;
    /^* The merge was asked for this frame: once, for the world's entities, never again for the hand. ^/
    private static boolean merged;
    /^* The merge went into a split pass and waits to be given back; it went in this frame. ^/
    private static boolean splitMerged, mergedThisFrame, tested;
    /^* The depth view was kept this frame, from the split pass, merged depth and all. ^/
    private static boolean viewKept;
    private static @Nullable SplitPass translucentPass;
    /^* Merges made in a split pass, for the game tests. ^/
    private static long splitFrames;

    /^* Merges made in a split pass since the game started. ^/
    public static long splitFrames() {
        return splitFrames;
    }

    /^*
     * Whether the game's main pass is to be handed to it as a {@link SplitPass} this frame:
     * Distant Horizons' depth is there to merge. Asked as the pass opens, after {@link #prepare}.
     ^/
    public static boolean wantsSplit() {
        return !broken && preparedDepth != null && splitUniforms != null;
    }

    /^* A texel per chunk of {@link #chunks}, red where the game holds it: see {@link #uploadChunks}. ^/
    private static @Nullable GpuTexture gameChunks;
    private static @Nullable GpuTextureView gameChunksView;
    private static java.nio.@Nullable ByteBuffer gameChunkBytes;
    /^* The camera's height in its section, and Sodium's render distance in blocks (0 without it): see {@link DepthMath#sodiumDrawsHeight}. ^/
    private static final float[] VERTICAL = new float[2];
    /^* Blocks short of Sodium's render distance where Distant Horizons' depth is merged all the same. ^/
    private static final float EDGE = 16f;

    /^*
     * The chunks the game draws round the camera, for the shaders' {@code lhGameChunk}: over
     * those it draws its own terrain, and Distant Horizons' is left out. One it has not loaded
     * yet, or does not draw (outside its circle of chunks, or with Sodium, too far up or down,
     * which the shaders test), is drawn by Distant Horizons alone: left out too, its terrain
     * there hid no mob and read as sky in the depth view, more of it the higher the player flew.
     * Written before the world's pass, every frame: a byte per chunk, a few thousand at most.
     ^/
    private static boolean uploadChunks() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return false;
        int distance = minecraft.options.getEffectiveRenderDistance(), side = 2 * distance + 1;
        if (gameChunks == null || gameChunks.isClosed() || gameChunks.getWidth(0) != side) {
            if (gameChunksView != null) gameChunksView.close();
            if (gameChunks != null) gameChunks.close();
            gameChunks = RenderSystem.getDevice().createTexture(() -> "Living Horizon game chunks",
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, side, side, 1, 1);
            gameChunksView = RenderSystem.getDevice().createTextureView(gameChunks);
            gameChunkBytes = java.nio.ByteBuffer.allocateDirect(side * side * 4);
        }
        Vec3 camera = minecraft.gameRenderer.mainCamera().position();
        int cameraX = Math.floorDiv((int) Math.floor(camera.x), 16), cameraZ = Math.floorDiv((int) Math.floor(camera.z), 16);
        int chunkX = cameraX - distance, chunkZ = cameraZ - distance;
        // Sodium draws the sections within its render distance across and up or down; the game,
        // within a circle of chunks, whatever their height.
        boolean sodium = fr.clixmods.livinghorizon.platform.Platform.isModLoaded("sodium");
        // A section short of Sodium's distance: whether it draws a section is told from where
        // Distant Horizons' terrain lies, coarser than the game's, and a wrong guess on the edge
        // left a line of pixels with no depth at all. Merged there, its depth roughly matches.
        float blocks = Math.max(1f, distance * 16f - EDGE);
        VERTICAL[0] = (float) (camera.y - Math.floor(camera.y / 16.0) * 16.0);
        VERTICAL[1] = sodium ? blocks : 0f;
        // The client's level says yes for every chunk: its chunk source knows which it holds.
        var source = minecraft.level.getChunkSource();
        java.nio.ByteBuffer bytes = gameChunkBytes;
        bytes.clear();
        for (int z = 0; z < side; z++) {
            for (int x = 0; x < side; x++) {
                int cx = chunkX + x, cz = chunkZ + z;
                boolean drawn = sodium
                        ? DepthMath.sodiumDrawsColumn((float) (cx * 16 - camera.x), (float) (cz * 16 - camera.z), blocks)
                        : net.minecraft.server.level.ChunkTrackingView.isInViewDistance(cameraX, cameraZ, distance, cx, cz);
                byte held = drawn && source.hasChunk(cx, cz) ? (byte) 255 : 0;
                bytes.put(held).put(held).put(held).put((byte) 255);
            }
        }
        bytes.flip();
        RenderSystem.getDevice().createCommandEncoder().writeToTexture(gameChunks, bytes, 0, 0, 0, 0, side, side);
        return true;
    }

    /^*
     * Before the world's pass opens, where buffers may still be written: Distant Horizons'
     * depth of this frame - drawn by then - and the terms of both projections, for {@link #merge}.
     ^/
    public static void prepare() {
        preparedUniforms = null;
        preparedDepth = null;
        splitUniforms = null;
        merged = splitMerged = mergedThisFrame = tested = viewKept = false;
        DhComposite.frame();
        FarDepth.gpuAvailable();
        GpuDepth gpu = FarTerrainMods.gpuReady();
        if (broken || !FarDepth.gpuPath() || gpu == null) return;
        try {
            if (!uploadChunks()) {
                preparedReason = "no level";
                return;
            }
            DhFrame dh = gpu.read();
            if (dh == null || !(dh.view() instanceof GpuTextureView dhView)) {
                preparedReason = gpu.why();
                return;
            }
            float[] game = DepthFar.terms(Minecraft.getInstance());
            org.joml.Matrix4fc inverse = dh.inverse();
            preparedExact = inverse != null;
            if (inverse != null) PREPARED_INVERSE.set(inverse);
            else PREPARED_INVERSE.identity();
            if (mergeUniforms == null) {
                mergeUniforms = new MappableRingBuffer(() -> "Living Horizon far depth", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, MERGE_SIZE);
            }
            GpuBuffer uniforms = next(mergeUniforms);
            float[] chunks = chunks();
            // A shader pack may draw the world in the bottom left corner of the textures (Photon's TAAU).
            float scale = ShaderPacks.renderScale();
            try (GpuBufferSlice.MappedView view = uniforms.map(false, true)) {
                Std140Builder.intoBuffer(view.data())
                        .putVec4(dh.a(), dh.b(), dh.signedFlag(), dh.nothing())
                        .putVec4(game[0], game[1], DepthFar.REVERSED ? 1f : 0f, DepthFar.zeroToOne() ? 1f : 0f)
                        .putMat4f(PREPARED_INVERSE)
                        .putVec4(preparedExact ? 1f : 0f, scale, 0f, 0f)
                        .putMat4f(new Matrix4f(FarDepth.viewProjection()).invert())
                        .putVec4(chunks[0], chunks[1], chunks[2], chunks[3])
                        .putVec4(VERTICAL[0], VERTICAL[1], 0f, 0f);
            }
            preparedUniforms = uniforms;
            // The same, with no chunk of the game's left out: the split pass gives the depth back.
            GpuBuffer split = next(mergeUniforms);
            try (GpuBufferSlice.MappedView view = split.map(false, true)) {
                Std140Builder.intoBuffer(view.data())
                        .putVec4(dh.a(), dh.b(), dh.signedFlag(), dh.nothing())
                        .putVec4(game[0], game[1], DepthFar.REVERSED ? 1f : 0f, DepthFar.zeroToOne() ? 1f : 0f)
                        .putMat4f(PREPARED_INVERSE)
                        .putVec4(preparedExact ? 1f : 0f, scale, 0f, 0f)
                        .putMat4f(new Matrix4f(FarDepth.viewProjection()).invert())
                        .putVec4(1f, 1f, -1f, -1f)
                        .putVec4(0f, 0f, 0f, 0f);
            }
            splitUniforms = split;
            preparedDepth = dhView;
            PREPARED_DH[0] = dh.a();
            PREPARED_DH[1] = dh.b();
            PREPARED_DH[2] = dh.signedFlag();
            PREPARED_DH[3] = dh.nothing();
            PREPARED_GAME[0] = game[0];
            PREPARED_GAME[1] = game[1];
        } catch (Throwable e) {
            fail(e);
        }
    }

    /^* The game's chunks round the camera, relative to it: see {@link DepthMath#chunks}. ^/
    private static float[] chunks() {
        Minecraft minecraft = Minecraft.getInstance();
        Vec3 camera = minecraft.gameRenderer.mainCamera().position();
        return DepthMath.chunks(camera.x, camera.z, minecraft.options.getEffectiveRenderDistance());
    }

    /^* In the world's pass, before the entities are drawn: Distant Horizons' terrain into the depth. ^/
    public static void merge(RenderPass pass) {
        if (broken || merged || !FarDepth.gpuMerge() || ShaderPacks.shadowPass()) return;
        merged = true;
        try {
            if (preparedUniforms == null || preparedDepth == null) {
                FarDepth.gpuResult(false, preparedReason, 0, 0);
                return;
            }
            //? if >=26.4 {
            /^CompiledRenderPipeline pipeline = RenderSystem.getCompiledPipelineNullable(MERGE, pass.activeSubpass());
            ^///?} else
            CompiledRenderPipeline pipeline = RenderSystem.getCompiledPipelineNullable(MERGE);
            if (pipeline == null) {
                FarDepth.gpuResult(false, "the depth merge pipeline did not compile", 0, 0);
                return;
            }
            if (pass instanceof SplitPass split && splitUniforms != null) {
                mergeSplit(split);
                return;
            }
            // Distant Horizons 3.4.1 lays its terrain in where the game left sky, after the
            // entities: laid in now, before its depth takes that sky away.
            if (!DhComposite.early(pass)) {
                FarDepth.gpuResult(false, DhComposite.why(), 0, 0);
                return;
            }
            pass.setPipeline(pipeline);
            pass.setUniform("DhDepth", preparedDepth, nearest());
            pass.setUniform("LhChunks", gameChunksView, nearest());
            pass.setUniform("LhFarDepth", preparedUniforms);
            // Only round the figures: elsewhere the world's pass keeps the game's own depth.
            int[] region = FarDepth.gpuRegion();
            if (region != null) pass.enableScissor(region[0], region[1], region[2], region[3]);
            pass.draw(3, 1, 0, 0);
            if (region != null) pass.disableScissor();
            RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
            FarDepth.gpuResult(true, "", main.width, main.height);
        } catch (Throwable e) {
            fail(e);
        }
    }

    /^*
     * The merge with the world's pass split around the entities, as the OpenGL path does it: the
     * game's depth kept, Distant Horizons' merged in, and the game's given back after the
     * entities ({@link #restore}). Nothing is left in the game's depth for anyone else to read:
     * no chunk of the game's to leave out, Distant Horizons' own terrain laid in by itself.
     ^/
    private static void mergeSplit(SplitPass split) {
        RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        GpuTexture depth = main.getDepthTexture();
        GpuTextureView depthView = main.getDepthTextureView();
        CompiledRenderPipeline blit = compiled(BLIT, true), merge = compiled(MERGE_SPLIT, true);
        if (depth == null || depthView == null || blit == null || merge == null) {
            FarDepth.gpuResult(false, "the depth merge pipelines did not compile", 0, 0);
            return;
        }
        GpuTextureView saved = splitTexture(depth, true);
        split.split(() -> {
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            blitDepth(encoder, blit, depthView, saved, "Living Horizon: depth before the merge", false);
            try (RenderPass pass = depthPass(encoder, "Living Horizon: far depth merged", depthView)) {
                RenderSystem.bindDefaultUniforms(pass);
                pass.setPipeline(merge);
                pass.setUniform("DhDepth", preparedDepth, nearest());
                pass.setUniform("LhChunks", gameChunksView, nearest());
                pass.setUniform("LhFarDepth", splitUniforms);
                pass.draw(3, 1, 0, 0);
            }
            testVisibility(depthView);
        });
        splitMerged = mergedThisFrame = true;
        splitFrames++;
        FarDepth.gpuResult(true, "", main.width, main.height);
    }

    /^*
     * The translucent step, once the solid one gave the depth back: merged again for it, as the
     * OpenGL path's late bracket does, a slime's outer layer behind Distant Horizons' hills too.
     ^/
    public static void mergeTranslucent(RenderPass pass) {
        if (broken || !mergedThisFrame || splitMerged || !(pass instanceof SplitPass split) || splitUniforms == null) return;
        try {
            mergeSplit(split);
        } catch (Throwable e) {
            fail(e);
        }
    }

    // The pass of the translucent step, under a shader pack: Iris closes the main pass just before
    // it, copies the depth for the pack and opens another, which is split like the main one. The
    // copy is made by then: it never holds Distant Horizons' terrain.
    public static RenderPass splitTranslucent(RenderPass pass) {
        if (broken || !mergedThisFrame || pass instanceof SplitPass) return pass;
        RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        return translucentPass = new SplitPass(RenderSystem.getDevice().createCommandEncoder(), () -> "Living Horizon: translucent step",
                //? if >=26.4
                /^RenderPassLayouts.COLOR_DEPTH,^/
                main.getColorTextureView(), main.getDepthTextureView(), pass);
    }

    // The translucent step is drawn: the pass a split opened again is closed, Iris closing only its own.
    public static void closeTranslucent() {
        if (translucentPass != null) translucentPass.close();
        translucentPass = null;
    }

    /^*
     * After the entities: the world's pass split again, and the game's depth given back where
     * nothing was drawn since the merge (far_depth_restore.fsh). The depth view keeps the depth
     * as the entities saw it.
     ^/
    public static void restore(RenderPass pass) {
        if (!splitMerged || !(pass instanceof SplitPass split)) return;
        splitMerged = false;
        try {
            RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
            GpuTexture depth = main.getDepthTexture();
            GpuTextureView depthView = main.getDepthTextureView();
            CompiledRenderPipeline blit = compiled(BLIT, true), restore = compiled(RESTORE, true);
            if (depth == null || depthView == null || blit == null || restore == null || splitSavedView == null) {
                throw new IllegalStateException("the depth could not be given back after the entities");
            }
            GpuTextureView current = splitTexture(depth, false);
            split.split(() -> {
                CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
                blitDepth(encoder, blit, depthView, current, "Living Horizon: depth after the entities", false);
                if (!viewKept && FarConfig.get().debugDepthView != 0) {
                    blitDepth(encoder, blit, depthView, viewTexture(depth), "Living Horizon: depth for the depth view", false);
                    viewKept = true;
                }
                try (RenderPass back = depthPass(encoder, "Living Horizon: depth given back", depthView)) {
                    RenderSystem.bindDefaultUniforms(back);
                    back.setPipeline(restore);
                    back.setUniform("Saved", splitSavedView, nearest());
                    back.setUniform("Current", current, nearest());
                    back.setUniform("DhDepth", preparedDepth, nearest());
                    back.setUniform("LhFarDepth", splitUniforms);
                    back.draw(3, 1, 0, 0);
                }
            });
        } catch (Throwable e) {
            fail(e);
        }
    }

    /^* A depth texture like the game's: the one before the merge, or the one after the entities. ^/
    private static GpuTextureView splitTexture(GpuTexture depth, boolean before) {
        GpuTexture texture = before ? splitSaved : splitCurrent;
        GpuTextureView view = before ? splitSavedView : splitCurrentView;
        int w = depth.getWidth(0), h = depth.getHeight(0);
        if (texture == null || texture.isClosed() || texture.getWidth(0) != w || texture.getHeight(0) != h
                || texture.getFormat() != depth.getFormat()) {
            if (view != null) view.close();
            if (texture != null) texture.close();
            texture = RenderSystem.getDevice().createTexture(() -> before ? "Living Horizon depth before the merge" : "Living Horizon depth after the entities",
                    GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING, depth.getFormat(), w, h, 1, 1);
            view = RenderSystem.getDevice().createTextureView(texture);
            if (before) {
                splitSaved = texture;
                splitSavedView = view;
            } else {
                splitCurrent = texture;
                splitCurrentView = view;
            }
        }
        return view;
    }

    /^* Distant Horizons is about to fade the game's picture into its terrain. ^/
    public static void beforeFade() {
        if (broken || fading || !FarDepth.gpuFade()) return;
        try {
            Minecraft minecraft = Minecraft.getInstance();
            RenderTarget main = minecraft.gameRenderer.mainRenderTarget();
            GpuTexture depth = main.getDepthTexture();
            GpuTextureView depthView = main.getDepthTextureView();
            if (depth == null || depthView == null) return;
            CompiledRenderPipeline mask = compiled(FADE_MASK, true);
            CompiledRenderPipeline blit = compiled(BLIT, true);
            if (mask == null || blit == null || gameChunksView == null) return;
            GpuTextureView copy = savedView(depth);

            if (fadeUniforms == null) {
                fadeUniforms = new MappableRingBuffer(() -> "Living Horizon fade mask", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, FADE_SIZE);
            }
            GpuBuffer uniforms = next(fadeUniforms);
            float[] chunks = chunks();
            try (GpuBufferSlice.MappedView view = uniforms.map(false, true)) {
                Std140Builder.intoBuffer(view.data())
                        .putMat4f(new Matrix4f(FarDepth.viewProjection()).invert())
                        .putVec4(chunks[0], chunks[1], chunks[2], chunks[3])
                        .putVec4(DepthFar.zeroToOne() ? 1f : 0f, DepthFar.REVERSED ? 0f : 1f, preparedDepth != null ? 1f : 0f, 0f)
                        .putVec4(PREPARED_DH[0], PREPARED_DH[1], PREPARED_DH[2], PREPARED_DH[3])
                        .putVec4(PREPARED_GAME[0], PREPARED_GAME[1], 0f, 0f)
                        .putMat4f(PREPARED_INVERSE)
                        .putVec4(preparedExact && preparedDepth != null ? 1f : 0f, 0f, 0f, 0f)
                        .putVec4(VERTICAL[0], VERTICAL[1], 0f, 0f);
            }

            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            blitDepth(encoder, blit, depthView, copy, "Living Horizon: depth before the fade");
            try (RenderPass pass = depthPass(encoder, "Living Horizon: fade mask", depthView)) {
                RenderSystem.bindDefaultUniforms(pass);
                pass.setPipeline(mask);
                pass.setUniform("InSampler", copy, nearest());
                // Without Distant Horizons' depth this frame, the copy stands in and goes unread.
                pass.setUniform("DhDepth", preparedDepth != null ? preparedDepth : copy, nearest());
                pass.setUniform("LhChunks", gameChunksView, nearest());
                pass.setUniform("LhFadeMask", uniforms);
                scissor(pass);
                pass.draw(3, 1, 0, 0);
            }
            fading = true;
        } catch (Throwable e) {
            fail(e);
        }
    }

    /^* Distant Horizons' fade is done: the depth comes back as it was. ^/
    public static void afterFade() {
        if (!fading) return;
        fading = false;
        try {
            RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
            CompiledRenderPipeline blit = compiled(BLIT, true);
            if (blit == null || savedView == null || main.getDepthTextureView() == null) return;
            blitDepth(RenderSystem.getDevice().createCommandEncoder(), blit, savedView, main.getDepthTextureView(),
                    "Living Horizon: depth after the fade");
        } catch (Throwable e) {
            fail(e);
        }
    }

    // --- Once the world is drawn -------------------------------------------------------------

    /^* The world's pass is closed: the mobs asked about are tested, and the depth view kept. ^/
    public static void afterWorld() {
        testVisibility(Minecraft.getInstance().gameRenderer.mainRenderTarget().getDepthTextureView());
        captureView();
    }

    /^*
     * Once a frame, against the depth as the entities are about to find it, where the world's pass is
     * split for the merge: after them, mobs a few pixels high were hidden by their own pictures, so
     * left out, so shown again, over and over. Not split: once the world is drawn.
     ^/
    private static void testVisibility(@Nullable GpuTextureView depth) {
        if (tested) return;
        tested = true;
        if (broken || !FarDepth.gpuPath()) {
            OcclusionQueries.gpuReady(false);
            return;
        }
        OcclusionQueries.gpuReady(true);
        FarConfig config = FarConfig.get();
        if (!config.hideOccludedMobs || !config.optOcclusionQueries) return;
        try {
            int slot = -1;
            for (int i = 0; i < READBACKS; i++) {
                if (!READBACK_BUSY[i]) {
                    slot = i;
                    break;
                }
            }
            // The GPU is behind: these mobs are asked again next frame.
            if (slot < 0) return;
            int n = OcclusionQueries.takeAsked(KEYS, BOXES);
            if (n == 0) return;
            CompiledRenderPipeline pipeline = compiled(VISIBILITY, false);
            if (depth == null || pipeline == null) return;
            if (visibility == null || visibility.isClosed()) {
                visibility = RenderSystem.getDevice().createTexture(() -> "Living Horizon visibility",
                        GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_COPY_SRC, GpuFormat.RGBA8_UNORM, VISIBILITY_MAX, 1, 1, 1);
                visibilityView = RenderSystem.getDevice().createTextureView(visibility);
            }
            if (READBACK_BUFFERS[slot] == null) {
                READBACK_BUFFERS[slot] = RenderSystem.getDevice().createBuffer(() -> "Living Horizon visibility read-back",
                        GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, (long) VISIBILITY_MAX * 4);
            }
            if (visibilityUniforms == null) {
                visibilityUniforms = new MappableRingBuffer(() -> "Living Horizon visibility", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, VISIBILITY_SIZE);
            }
            GpuBuffer uniforms = next(visibilityUniforms);
            try (GpuBufferSlice.MappedView view = uniforms.map(false, true)) {
                Std140Builder builder = Std140Builder.intoBuffer(view.data())
                        .putMat4f(new Matrix4f(FarDepth.viewProjection()))
                        .putVec4(n, DepthFar.REVERSED ? 1f : 0f, DepthFar.zeroToOne() ? 1f : 0f, ShaderPacks.renderScale());
                for (int i = 0; i < n; i++) {
                    builder.putVec4(BOXES[6 * i], BOXES[6 * i + 1], BOXES[6 * i + 2], 0f)
                            .putVec4(BOXES[6 * i + 3], BOXES[6 * i + 4], BOXES[6 * i + 5], 0f);
                }
            }
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            try (RenderPass pass = colourPass(encoder, "Living Horizon: visibility", visibilityView)) {
                RenderSystem.bindDefaultUniforms(pass);
                pass.setPipeline(pipeline);
                pass.setUniform("InSampler", depth, nearest());
                pass.setUniform("LhVisibility", uniforms);
                pass.draw(3, 1, 0, 0);
            }
            Object[] keys = new Object[n];
            System.arraycopy(KEYS, 0, keys, 0, n);
            int index = slot;
            READBACK_KEYS[index] = keys;
            READBACK_COUNTS[index] = n;
            READBACK_FRAMES[index] = OcclusionQueries.frame();
            READBACK_BUSY[index] = true;
            // Never the game's own copy with OpenGL: see GlCalls.readColour.
            if (visibility instanceof GlTexture texture && READBACK_BUFFERS[index] instanceof GlBuffer buffer) {
                GlCalls.readColour(texture.glId(), buffer.handle());
                RenderSystem.queueFencedTask(() -> readBack(index));
            } else {
                //? if >=26.4 {
                /^encoder.copyTextureToBuffer(visibility, READBACK_BUFFERS[index], 0, 0);
                RenderSystem.queueFencedTask(() -> readBack(index));
                ^///?} else
                encoder.copyTextureToBuffer(visibility, READBACK_BUFFERS[index], 0, () -> readBack(index), 0);
            }
        } catch (Throwable e) {
            fail(e);
        }
    }

    /^* The GPU has answered: one pixel per mob, its number in red and green, visible in blue, half of it outside the screen. ^/
    private static void readBack(int slot) {
        try {
            GpuBuffer buffer = READBACK_BUFFERS[slot];
            Object[] keys = READBACK_KEYS[slot];
            if (buffer == null || keys == null) return;
            int n = READBACK_COUNTS[slot];
            try (GpuBufferSlice.MappedView view = buffer.map(true, false)) {
                java.nio.ByteBuffer data = view.data();
                for (int i = 0; i < n; i++) {
                    int index = (data.get(4 * i) & 0xFF) | (data.get(4 * i + 1) & 0xFF) << 8;
                    if (index >= n) continue;
                    int seen = data.get(4 * i + 2) & 0xFF;
                    if (seen > 64 && seen < 192) OcclusionQueries.offScreen(keys[index], READBACK_FRAMES[slot]);
                    else OcclusionQueries.answer(keys[index], seen >= 192, READBACK_FRAMES[slot]);
                }
            }
        } catch (Throwable e) {
            fail(e);
        } finally {
            READBACK_KEYS[slot] = null;
            READBACK_BUSY[slot] = false;
        }
    }

    // --- Depth view ----------------------------------------------------------------------

    /^*
     * Once the world is drawn, its depth kept for the depth view. With Vulkan the view has one
     * picture whatever its mode: the depth after the entities, Distant Horizons' merged in, as
     * nothing can be copied before that in the middle of the world's pass.
     ^/
    private static void captureView() {
        if (broken || viewKept || !FarDepth.gpuPath() || FarConfig.get().debugDepthView == 0) return;
        try {
            RenderTarget main = Minecraft.getInstance().gameRenderer.mainRenderTarget();
            GpuTexture depth = main.getDepthTexture();
            GpuTextureView depthView = main.getDepthTextureView();
            CompiledRenderPipeline blit = compiled(BLIT, true);
            if (depth == null || depthView == null || blit == null) return;
            blitDepth(RenderSystem.getDevice().createCommandEncoder(), blit, depthView, viewTexture(depth),
                    "Living Horizon: depth for the depth view", false);
        } catch (Throwable e) {
            fail(e);
        }
    }

    /^* The depth view's texture, like the game's depth. ^/
    private static GpuTextureView viewTexture(GpuTexture depth) {
        int w = depth.getWidth(0), h = depth.getHeight(0);
        if (viewDepth == null || viewDepth.isClosed() || viewDepth.getWidth(0) != w || viewDepth.getHeight(0) != h
                || viewDepth.getFormat() != depth.getFormat()) {
            if (viewDepthView != null) viewDepthView.close();
            if (viewDepth != null) viewDepth.close();
            viewDepth = RenderSystem.getDevice().createTexture(() -> "Living Horizon depth view",
                    GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING, depth.getFormat(), w, h, 1, 1);
            viewDepthView = RenderSystem.getDevice().createTextureView(viewDepth);
        }
        return viewDepthView;
    }

    /^* Draws the kept depth in the bottom right corner, near white to far black, the sky in dark blue. ^/
    public static void drawView(int mode) {
        if (broken || mode == 0 || !FarDepth.gpuPath() || viewDepthView == null) return;
        try {
            Minecraft minecraft = Minecraft.getInstance();
            RenderTarget main = minecraft.gameRenderer.mainRenderTarget();
            GpuTextureView color = main.getColorTextureView();
            CompiledRenderPipeline pipeline = compiled(VIEW, false);
            if (color == null || pipeline == null) return;
            if (viewUniforms == null) {
                viewUniforms = new MappableRingBuffer(() -> "Living Horizon depth view", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, VIEW_SIZE);
            }
            GpuBuffer uniforms = next(viewUniforms);
            float[] terms = DepthFar.terms(minecraft), planes = DepthFar.planes(minecraft);
            float margin = 8f / Math.max(1, main.width);
            try (GpuBufferSlice.MappedView view = uniforms.map(false, true)) {
                Std140Builder.intoBuffer(view.data())
                        .putVec4(1f - 0.4f - margin, 8f / Math.max(1, main.height), 0.4f, 0.4f)
                        .putVec4(terms[0], terms[1], planes[0], DepthView.VIEW_FAR)
                        .putVec4(DepthFar.REVERSED ? 1f : 0f, DepthFar.zeroToOne() ? 1f : 0f, ShaderPacks.renderScale(), 0f);
            }
            try (RenderPass pass = colourPass(RenderSystem.getDevice().createCommandEncoder(), "Living Horizon: depth view", color)) {
                RenderSystem.bindDefaultUniforms(pass);
                pass.setPipeline(pipeline);
                pass.setUniform("InSampler", viewDepthView, nearest());
                pass.setUniform("LhDepthView", uniforms);
                pass.draw(3, 1, 0, 0);
            }
        } catch (Throwable e) {
            fail(e);
        }
    }

    /^* One depth texture drawn into another, as the game does it, held to the figures' rectangle. ^/
    private static void blitDepth(CommandEncoder encoder, CompiledRenderPipeline blit, GpuTextureView from,
                                  GpuTextureView to, String label) {
        blitDepth(encoder, blit, from, to, label, true);
    }

    /^*
     * As above; {@code held} false for the depth view's copy, which shows the whole picture, and
     * for the split pass's copies: held to the figures there, lines of the game's own terrain
     * along the rectangle's edges were painted over by Distant Horizons (the dhregion scenario).
     ^/
    private static void blitDepth(CommandEncoder encoder, CompiledRenderPipeline blit, GpuTextureView from,
                                  GpuTextureView to, String label, boolean held) {
        try (RenderPass pass = depthPass(encoder, label, to)) {
            RenderSystem.bindDefaultUniforms(pass);
            pass.setPipeline(blit);
            pass.setUniform("InSampler", from, nearest());
            if (held) scissor(pass);
            pass.draw(3, 1, 0, 0);
        }
    }

    /^*
     * Holds a pass of the fade to the part of the picture this frame works on
     * ({@link FarDepth#gpuRegion()}): outside it nothing was merged, so the mask has nothing to
     * empty there and the depth needs no copy. Full-screen passes, four for each of Distant
     * Horizons' two fades, were most of what the mod cost with it.
     ^/
    private static void scissor(RenderPass pass) {
        int[] region = FarDepth.gpuRegion();
        if (region != null) pass.enableScissor(region[0], region[1], region[2], region[3]);
    }

    /^* A depth texture like the game's, to keep its depth in while the fade runs. ^/
    private static GpuTextureView savedView(GpuTexture depth) {
        int w = depth.getWidth(0), h = depth.getHeight(0);
        if (saved == null || saved.isClosed() || saved.getWidth(0) != w || saved.getHeight(0) != h
                || saved.getFormat() != depth.getFormat()) {
            if (savedView != null) savedView.close();
            if (saved != null) saved.close();
            saved = RenderSystem.getDevice().createTexture(() -> "Living Horizon saved depth",
                    GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING, depth.getFormat(), w, h, 1, 1);
            savedView = RenderSystem.getDevice().createTextureView(saved);
        }
        return savedView;
    }

    // From 26.4 a pass names the layout of its attachments, and a pipeline is compiled for one:
    // the depth alone, or a colour target alone, as each pass here draws into.

    private static RenderPass depthPass(CommandEncoder encoder, String label, GpuTextureView depth) {
        //? if >=26.4 {
        /^return encoder.createRenderPass(() -> label, RenderPassLayouts.DEPTH_ONLY, depth);
        ^///?} else
        return encoder.createRenderPass(RenderPassDescriptor.builder(() -> label).withDepthAttachment(depth).build());
    }

    private static RenderPass colourPass(CommandEncoder encoder, String label, GpuTextureView colour) {
        //? if >=26.4 {
        /^return encoder.createRenderPass(() -> label, RenderPassLayouts.COLOR_ONLY, colour);
        ^///?} else
        return encoder.createRenderPass(RenderPassDescriptor.builder(() -> label).withColorAttachment(colour).build());
    }

    private static @Nullable CompiledRenderPipeline compiled(RenderPipeline pipeline, boolean depthOnly) {
        //? if >=26.4 {
        /^RenderPassLayout layout = depthOnly ? RenderPassLayouts.DEPTH_ONLY : RenderPassLayouts.COLOR_ONLY;
        return RenderSystem.getCompiledPipelineNullable(pipeline, layout.subpass(0));
        ^///?} else
        return RenderSystem.getCompiledPipelineNullable(pipeline);
    }

    private static GpuBuffer next(MappableRingBuffer ring) {
        ring.rotate();
        return ring.currentBuffer();
    }

    private static GpuSampler nearest() {
        return RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
    }

    /^*
     * Compiles the pipelines here, through the game's own shader loader, and throws at the
     * first that does not: for the game tests, which run without Distant Horizons.
     ^/
    public static void compileAll() {
        for (RenderPipeline pipeline : new RenderPipeline[]{MERGE, MERGE_SPLIT, FADE_MASK, VIEW, VISIBILITY, BLIT, RESTORE}) {
            //? if >=26.4 {
            /^RenderPassLayout layout = pipeline == MERGE_SPLIT || pipeline == FADE_MASK || pipeline == BLIT || pipeline == RESTORE
                    ? RenderPassLayouts.DEPTH_ONLY
                    : pipeline == MERGE ? RenderPassLayouts.COLOR_DEPTH : RenderPassLayouts.COLOR_ONLY;
            if (RenderSystem.getCompiledPipelineNullable(pipeline, layout.subpass(0)) == null) {
            ^///?} else
            if (RenderSystem.getCompiledPipelineNullable(pipeline) == null) {
                throw new IllegalStateException(pipeline.getLocation() + " did not compile");
            }
        }
    }

    private static void fail(Throwable e) {
        broken = true;
        OcclusionQueries.gpuReady(false);
        fading = false;
        FarDepth.gpuResult(false, "off: " + e, 0, 0);
        LivingHorizonClient.LOGGER.warn("Using Distant Horizons' depth with the game's GPU device failed: distant mobs show through its terrain", e);
    }
}
*///?}
