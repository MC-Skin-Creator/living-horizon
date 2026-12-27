package fr.clixmods.livinghorizon.render.impostor;

//? if >=1.21.6 {
import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.buffers.GpuBuffer;
//? if >=26.2
/*import com.mojang.blaze3d.buffers.GpuBufferSlice;*/
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
//? if >=26.3 {
/*import com.mojang.renderpearl.api.commands.RenderPass;
import java.util.Optional;
import java.util.OptionalDouble;
*///?}
//? if >=26.2 {
/*import com.mojang.blaze3d.GpuFormat;
import net.minecraft.client.renderer.Projection;
import org.joml.Vector4f;
*///?} else {
import com.mojang.blaze3d.textures.TextureFormat;
//?}
//? if >=26.1 {
/*import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import org.joml.Matrix4f;
*///?} else {
import net.minecraft.client.renderer.CachedOrthoProjectionMatrixBuffer;
//?}
//? if >=1.21.9 {
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
//?}
//? if <26.2
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.render.DepthFar;
import fr.clixmods.livinghorizon.render.Sink;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import org.jspecify.annotations.Nullable;

/**
 * Bakes from 1.21.6 ({@link BakeBackend}): the game's GPU device, pointed at a target of ours by
 * its output overrides (from 26.3, a render pass on it), in the GUI pass, where the game itself
 * renders entities to textures. The views are copied into a buffer one by one and read back a
 * frame or two later.
 */
final class OverrideBake implements BakeBackend {
    /** The formats of the pages and of the target a view is drawn in. */
    //? if >=26.2 {
    /*private static final GpuFormat COLOR = GpuFormat.RGBA8_UNORM, DEPTH = GpuFormat.D32_FLOAT;
    *///?} else {
    private static final TextureFormat COLOR = TextureFormat.RGBA8, DEPTH = TextureFormat.DEPTH32;
    //?}

    /**
     * Whether the depth of a view is read straight from OpenGL as it is drawn, not copied out
     * through the game's encoder: from 26.3 its copy of a depth texture reads a colour buffer
     * that is not there, an OpenGL error that left the screen black under a shader pack.
     */
    //? if >=26.3 {
    /*private static final boolean DIRECT_DEPTH = true;
    *///?} else {
    private static final boolean DIRECT_DEPTH = false;
    //?}

    /** Whether {@link #readDepth} can read a depth texture straight from OpenGL (every version with this backend). */
    private static final boolean DIRECT_DEPTH_READS = true;

    /** Whether the depth runs from 1 near to 0 far, as it does from 26.2. */
    //? if >=26.2 {
    /*private static final boolean REVERSED = true;
    *///?} else {
    private static final boolean REVERSED = false;
    //?}

    /** The target one view is drawn in before it is read back. */
    private static final class Target {
        GpuTexture color, depth;
        GpuTextureView colorView, depthView;
        //? if >=26.1 {
        /*ProjectionMatrixBuffer projection;
        *///?} else {
        CachedOrthoProjectionMatrixBuffer projection;
        //?}
        //? if >=26.2 {
        /*// The game's feature renderer no longer keeps a storage of its own to borrow.
        final SubmitNodeStorage storage = new SubmitNodeStorage();
        final Projection ortho = new Projection();
        *///?}
    }

    private static final class PageTexture extends AbstractTexture {
        PageTexture(String label, int width, int height, int mips) {
            GpuDevice device = RenderSystem.getDevice();
            // A source of copies too: the impostor screen reads a packed page back to show it.
            texture = device.createTexture(label, GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                    COLOR, width, height, 1, mips);
            textureView = device.createTextureView(texture);
            // Smooth from far, but the pixels of the model when a figure is larger than its tile.
            //? if >=1.21.11 {
            sampler = RenderSystem.getSamplerCache().getSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE,
                    FilterMode.LINEAR, FilterMode.NEAREST, true);
            //?} else {
            /*texture.setAddressMode(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE);
            texture.setTextureFilter(FilterMode.LINEAR, FilterMode.NEAREST, true);
            *///?}
            CommandEncoder encoder = device.createCommandEncoder();
            // Nothing in it yet, at every level: the filter reads a little past each tile.
            for (int level = 0; level < mips; level++) {
                int wide = width >> level, tall = height >> level;
                try (NativeImage empty = new NativeImage(wide, tall, true)) {
                    //? if >=26.4 {
                    /*empty.writeToGpuTexture(encoder, texture, level, 0, 0, 0);
                    *///?} elif >=26.2 {
                    /*encoder.writeToTexture(texture, empty, level, 0, 0, 0);
                    *///?} else {
                    encoder.writeToTexture(texture, empty, level, 0, 0, 0, wide, tall, 0, 0);
                    //?}
                }
            }
        }
    }

    /**
     * The targets views are drawn in, by their width and height in pixels: one view (128, or 64 for
     * an octahedral frame), or every view of a figure side by side ({@link #replayAll}).
     */
    private final java.util.Map<Long, Target> targets = new java.util.HashMap<>();
    private @Nullable Lighting lighting;
    /** The read-back buffers not closed yet, for {@link #memory}. */
    private final LiveBuffers buffers = new LiveBuffers();

    @Override
    public long memory() {
        long bytes = buffers.bytes();
        // A colour and a depth texture of one level each, 4 bytes a pixel.
        for (long key : targets.keySet()) bytes += (key >>> 32) * (key & 0xFFFFFFFFL) * 2 * ImpostorAtlas.PIXEL_BYTES;
        return bytes;
    }

    @Override
    public AbstractTexture create(String label, int width, int height, int mips) {
        return new PageTexture(label, width, height, mips);
    }

    // The live tiles (LiveTiles): drawn in colour alone into a texture of the mod's own.
    /** The texture the live tiles are drawn into: one level, read texel by texel, as the mod's shader reads a page. */
    private static final class LiveTexture extends AbstractTexture {
        LiveTexture(String label, int width, int height) {
            GpuDevice device = RenderSystem.getDevice();
            // A source of copies too, which the game tests read back to look at; cleared as a copy's destination.
            texture = device.createTexture(label, GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_COPY_DST
                    | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT, COLOR, width, height, 1, 1);
            textureView = device.createTextureView(texture);
            //? if >=1.21.11 {
            sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
            //?} else {
            /*texture.setAddressMode(AddressMode.CLAMP_TO_EDGE);
            texture.setTextureFilter(FilterMode.NEAREST, false);
            *///?}
            //? if >=26.2 {
            /*device.createCommandEncoder().clearColorTexture(texture, new Vector4f(0f));
            *///?} else
            device.createCommandEncoder().clearColorTexture(texture, 0);
        }
    }

    /** The live tiles' projection, in the live texture's pixels, y down; from 26.2, what they are handed to the game in. */
    //? if >=26.2 {
    /*private final SubmitNodeStorage liveStorage = new SubmitNodeStorage();
    private final Projection liveOrtho = new Projection();
    private @Nullable ProjectionMatrixBuffer liveProjection;
    *///?} elif >=26.1 {
    /*private @Nullable ProjectionMatrixBuffer liveProjection;
    *///?} else
    private @Nullable CachedOrthoProjectionMatrixBuffer liveProjection;

    @Override
    public boolean drawsLive() {
        return true;
    }

    @Override
    public AbstractTexture createLive(String label, int width, int height) {
        return new LiveTexture(label, width, height);
    }

    @Override
    public void drawLive(Minecraft minecraft, AbstractTexture live, java.util.function.Consumer<Sink> drawing) {
        GpuTexture texture = live.getTexture();
        int width = texture.getWidth(0), height = texture.getHeight(0);
        //? if >=26.2 {
        /*if (liveProjection == null) liveProjection = new ProjectionMatrixBuffer("living horizon live impostors");
        liveOrtho.setupOrtho(-1000f, 1000f, width, height, true);
        RenderSystem.setProjectionMatrix(liveProjection.getBuffer(liveOrtho), ProjectionType.ORTHOGRAPHIC);
        *///?} elif >=26.1 {
        /*if (liveProjection == null) liveProjection = new ProjectionMatrixBuffer("living horizon live impostors");
        RenderSystem.setProjectionMatrix(liveProjection.getBuffer(new Matrix4f().setOrtho(0f, width, height, 0f, -1000f, 1000f)),
                ProjectionType.ORTHOGRAPHIC);
        *///?} else {
        if (liveProjection == null) liveProjection = new CachedOrthoProjectionMatrixBuffer("living horizon live impostors", -1000f, 1000f, true);
        RenderSystem.setProjectionMatrix(liveProjection.getBuffer(width, height), ProjectionType.ORTHOGRAPHIC);
        //?}
        // Before 1.21.11 the shader textures the tiles' render types set (a page, its normal map or table, the
        // lightmap) are given back as they were: the game's texture states never clear them, and the next draw
        // binds every one it finds, Iris's sky and batched entities too. A page closed meanwhile was bound.
        // From 1.21.11 a render type binds its textures into its own pass, and the game keeps none.
        //? if <1.21.11 {
        /*GpuTextureView[] shaderTextures = new GpuTextureView[3];
        for (int unit = 0; unit < shaderTextures.length; unit++) shaderTextures[unit] = RenderSystem.getShaderTexture(unit);
        *///?}
        // The world's light: a sheet with normal maps is lit as the figure would be in the world.
        minecraft.gameRenderer.getLighting().setupFor(Lighting.Entry.LEVEL);
        try {
            // Not cleared: each tile drawn writes every texel it shows, and the others keep what they showed.
            drawLiveStorage(minecraft, live, drawing);
        } finally {
            // What the GUI pass draws next expects the game's own light.
            minecraft.gameRenderer.getLighting().setupFor(Lighting.Entry.ITEMS_3D);
            //? if <1.21.11
            /*for (int unit = 0; unit < shaderTextures.length; unit++) RenderSystem.setShaderTexture(unit, shaderTextures[unit]);*/
        }
    }

    //? if >=26.3 {
    /*/^* What {@code drawing} hands over, drawn in a render pass of colour alone on the live texture. ^/
    private void drawLiveStorage(Minecraft minecraft, AbstractTexture live, java.util.function.Consumer<Sink> drawing) {
        drawing.accept(new Sink(liveStorage));
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        FeatureRenderDispatcher features = minecraft.gameRenderer.getFeatureRenderDispatcher();
        try (FeatureRenderDispatcher.PreparedFrame frame = features.prepareFrame(liveStorage);
             RenderPass pass = livePass(encoder, live.getTextureView())) {
            RenderSystem.bindDefaultUniforms(pass);
            FeatureRenderDispatcher.renderAllFeatures(pass, frame);
        }
    }
    *///?} else {
    /**
     * A target of colour alone round the live texture: the output of the live tiles' render type
     * (before 26.3 each render type opens a pass of its own, on its output's target), with no depth,
     * so nothing is tested against the screen's, nor clipped to its size. The texture stays the live one's.
     */
    private static final class LiveTarget extends com.mojang.blaze3d.pipeline.RenderTarget {
        final AbstractTexture of;

        LiveTarget(AbstractTexture of) {
            //? if >=26.2 {
            /*super("living horizon live impostors", false, COLOR);
            *///?} else
            super("living horizon live impostors", false);
            this.of = of;
            GpuTexture texture = of.getTexture();
            width = texture.getWidth(0);
            height = texture.getHeight(0);
            colorTexture = texture;
            colorTextureView = of.getTextureView();
        }

        @Override
        public void destroyBuffers() {
            // Not its own: closed with the live texture.
            colorTexture = null;
            colorTextureView = null;
        }
    }

    /** The target round the live texture last drawn into, and whether it is being drawn into now. */
    private @Nullable LiveTarget liveTarget;
    private boolean drawingLive;

    @Override
    public com.mojang.blaze3d.pipeline.@Nullable RenderTarget liveTarget() {
        return drawingLive ? liveTarget : null;
    }

    /** What {@code drawing} hands over, each render type drawing into the live texture as its output. */
    private void drawLiveStorage(Minecraft minecraft, AbstractTexture live, java.util.function.Consumer<Sink> drawing) {
        if (liveTarget == null || liveTarget.of != live) liveTarget = new LiveTarget(live);
        // The output's own texture, whatever another drawing left behind.
        GpuTextureView colour = RenderSystem.outputColorTextureOverride, depth = RenderSystem.outputDepthTextureOverride;
        RenderSystem.outputColorTextureOverride = null;
        RenderSystem.outputDepthTextureOverride = null;
        drawingLive = true;
        try {
            //? if >=26.2 {
            /*drawing.accept(new Sink(liveStorage));
            minecraft.gameRenderer.getFeatureRenderDispatcher().renderAllFeatures(liveStorage);
            *///?} elif >=1.21.9 {
            FeatureRenderDispatcher features = minecraft.gameRenderer.getFeatureRenderDispatcher();
            drawing.accept(new Sink(features.getSubmitNodeStorage()));
            features.renderAllFeatures();
            // Drawn now, while the render type's output is the live texture.
            minecraft.renderBuffers().bufferSource().endBatch();
            //?} else {
            /*MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
            drawing.accept(new Sink(buffers));
            buffers.endBatch();
            *///?}
        } finally {
            drawingLive = false;
            RenderSystem.outputColorTextureOverride = colour;
            RenderSystem.outputDepthTextureOverride = depth;
        }
    }
    //?}

    // From 26.4 a pass names the layout of its attachments: a colour target alone here.
    //? if >=26.4 {
    /*private static RenderPass livePass(CommandEncoder encoder, GpuTextureView colour) {
        return encoder.createRenderPass(() -> "living horizon live impostors",
                net.minecraft.client.renderer.RenderPassLayouts.COLOR_ONLY, colour, Optional.empty());
    }
    *///?} elif >=26.3 {
    /*private static RenderPass livePass(CommandEncoder encoder, GpuTextureView colour) {
        return encoder.createRenderPass(() -> "living horizon live impostors", colour, Optional.empty());
    }
    *///?}

    @Override
    public void read(AbstractTexture texture, int level, int width, int height, java.util.function.Consumer<int @Nullable []> done) {
        GpuBuffer buffer = buffers.add(RenderSystem.getDevice().createBuffer(() -> "living horizon impostor page read back",
                GpuBuffer.USAGE_COPY_DST | GpuBuffer.USAGE_MAP_READ, /*? if >=1.21.11 {*/ (long) /*?} else {*/ /*(int) *//*?}*/ width * height * ImpostorAtlas.PIXEL_BYTES));
        Runnable readBack = () -> {
            int[] pixels = null;
            //? if >=26.2 {
            /*try (GpuBufferSlice.MappedView mapped = buffer.map(true, false)) {
            *///?} else {
            try (GpuBuffer.MappedView mapped = RenderSystem.getDevice().createCommandEncoder().mapBuffer(buffer, true, false)) {
            //?}
                pixels = new int[width * height];
                mapped.data().order(java.nio.ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(pixels);
            } catch (RuntimeException error) {
                pixels = null;
            } finally {
                buffer.close();
            }
            done.accept(pixels);
        };
        // From 26.4 a copy says nothing when it is done: a task fenced after it does.
        //? if >=26.4 {
        /*RenderSystem.getDevice().createCommandEncoder().copyTextureToBuffer(texture.getTexture(), buffer, 0L, level);
        RenderSystem.queueFencedTask(readBack);
        *///?} else
        RenderSystem.getDevice().createCommandEncoder().copyTextureToBuffer(texture.getTexture(), buffer, 0, readBack, level);
    }

    private Target target(int render) {
        return target(render, render);
    }

    private Target target(int width, int height) {
        long key = (long) width << 32 | height;
        Target target = targets.get(key);
        if (target != null) return target;
        GpuDevice device = RenderSystem.getDevice();
        Target created = new Target();
        created.color = device.createTexture("living horizon impostor",
                GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING
                        | GpuTexture.USAGE_RENDER_ATTACHMENT,
                COLOR, width, height, 1, 1);
        created.colorView = device.createTextureView(created.color);
        // Copied out too: the pictures' normal maps are made from it (ImpostorAtlas.relief).
        created.depth = device.createTexture("living horizon impostor depth",
                GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_RENDER_ATTACHMENT,
                DEPTH, width, height, 1, 1);
        created.depthView = device.createTextureView(created.depth);
        //? if >=26.1 {
        /*created.projection = new ProjectionMatrixBuffer("living horizon impostor");
        *///?} else {
        created.projection = new CachedOrthoProjectionMatrixBuffer("living horizon impostor", -1000f, 1000f, true);
        //?}
        targets.put(key, created);
        return created;
    }

    private Lighting lighting(boolean even) {
        if (lighting == null || evenLighting != even) {
            if (lighting == null) lighting = new Lighting();
            evenLighting = even;
            lighting.updateBuffer(Lighting.Entry.LEVEL, even ? ImpostorAtlas.EVEN_0 : ImpostorAtlas.LIGHT_0,
                    even ? ImpostorAtlas.EVEN_1 : ImpostorAtlas.LIGHT_1);
        }
        return lighting;
    }

    /** Whether {@link #lighting} holds the even light of pictures a shader pack lights. */
    private boolean evenLighting;

    @Override
    public boolean reliefs() {
        return true;
    }

    @Override
    public AbstractTexture borrowed(AbstractTexture texture) {
        return new Borrowed(texture);
    }

    /** Another texture's picture, which closing does not free. */
    private static final class Borrowed extends AbstractTexture {
        Borrowed(AbstractTexture of) {
            texture = of.getTexture();
            textureView = of.getTextureView();
            //? if >=1.21.11
            sampler = of.getSampler();
        }

        @Override
        public void close() {
            // Not ours: the page's normal map is closed with its page.
        }
    }

    /** A figure's views being drawn, a few at a time: the buffers they are copied into, and the next one. */
    private static final class Batch {
        ImpostorAtlas.Request request;
        double size;
        ReadBack readBack;
        int render, bytes, depthBytes, views, next;
        GpuBuffer buffer;
        @Nullable GpuBuffer depths;
        float @Nullable [][] direct;
    }

    @Override
    public void drawViews(Minecraft minecraft, ImpostorAtlas.Request request, double size, ReadBack readBack) {
        Object batch = start(minecraft, request, size, readBack);
        resume(minecraft, batch, Integer.MAX_VALUE);
    }

    @Override
    public Object start(Minecraft minecraft, ImpostorAtlas.Request request, double size, ReadBack readBack) {
        Batch batch = new Batch();
        batch.request = request;
        batch.size = size;
        batch.readBack = readBack;
        int render = batch.render = request.render();
        GpuDevice device = RenderSystem.getDevice();
        batch.bytes = render * render * ImpostorAtlas.PIXEL_BYTES;
        int views = batch.views = request.views();
        batch.buffer = buffers.add(device.createBuffer(() -> "living horizon impostor read back",
                GpuBuffer.USAGE_COPY_DST | GpuBuffer.USAGE_MAP_READ, /*? if >=1.21.11 {*/ (long) /*?} else {*/ /*(int) *//*?}*/ batch.bytes * views));
        // The depth, one float a pixel, for the normal maps.
        batch.depthBytes = render * render * Float.BYTES;
        // Octahedral frames read their depth straight from OpenGL too: the game's copy of a depth
        // texture reads from a framebuffer without colour, which some drivers (Mesa) refuse. With
        // Vulkan (from 26.2) there is no OpenGL to read from, and the game's copy works.
        boolean directDepth = DepthFar.openGl() && (DIRECT_DEPTH || request.octahedral() && DIRECT_DEPTH_READS);
        batch.depths = !ImpostorAtlas.normalMaps(request) || directDepth ? null : buffers.add(device.createBuffer(() -> "living horizon impostor depth read back",
                GpuBuffer.USAGE_COPY_DST | GpuBuffer.USAGE_MAP_READ, /*? if >=1.21.11 {*/ (long) /*?} else {*/ /*(int) *//*?}*/ batch.depthBytes * views));
        // Read straight from OpenGL, view by view (DIRECT_DEPTH).
        batch.direct = ImpostorAtlas.normalMaps(request) && directDepth ? new float[views][] : null;
        return batch;
    }

    @Override
    public void abandon(Object started) {
        Batch batch = (Batch) started;
        batch.buffer.close();
        if (batch.depths != null) batch.depths.close();
    }

    @Override
    public boolean resume(Minecraft minecraft, Object started, int count) {
        Batch batch = (Batch) started;
        ImpostorAtlas.Request request = batch.request;
        double size = batch.size;
        int render = batch.render, bytes = batch.bytes, depthBytes = batch.depthBytes, views = batch.views;
        GpuBuffer buffer = batch.buffer, depths = batch.depths;
        float[][] direct = batch.direct;
        ReadBack readBack = batch.readBack;
        GpuDevice device = RenderSystem.getDevice();
        int until = (int) Math.min(views, (long) batch.next + count);
        boolean sent = false;
        try {
            Target target = target(render);
            CommandEncoder encoder = device.createCommandEncoder();
            for (int view = batch.next; view < until; view++) {
                PoseStack pose = ImpostorAtlas.pose(request, size, render, view);
                lighting(ImpostorAtlas.evenLight(request)).setupFor(Lighting.Entry.LEVEL);
                int drawn = view;
                // The first view of a mob drawn by the game, its vertices kept: every view is then those
                // vertices turned, all drawn at once into one target (replayAll).
                // Replayed views read their depth from OpenGL in one go: with Vulkan, drawn one by one
                // where normal maps want it, each copied out by the game.
                boolean keep = view == 0 && ImpostorAtlas.replayable(request)
                        && (DepthFar.openGl() || !ImpostorAtlas.normalMaps(request) || BakeThread.drawsWithoutOpenGl());
                java.util.List<BakeReplay.Mesh> meshes = null;
                if (keep) BakeReplay.start();
                try {
                    draw(minecraft, encoder, target, render, render,
                            out -> ImpostorAtlas.draw(minecraft, request, drawn, pose, out));
                } finally {
                    if (keep) meshes = BakeReplay.stop();
                }
                if (meshes != null) {
                    replayAll(minecraft, encoder, batch, meshes);
                    batch.next = views;
                    sent = true;
                    return true;
                }
                if (direct != null) direct[view] = readDepth(target.depth, render);
                boolean last = view == views - 1;
                // Before the colour: done by the time the last colour copy says it is.
                // From 26.4 a copy says nothing when it is done: a task fenced after it does.
                //? if >=26.4 {
                /*if (depths != null) encoder.copyTextureToBuffer(target.depth, depths, (long) depthBytes * view, 0);
                encoder.copyTextureToBuffer(target.color, buffer, (long) bytes * view, 0);
                if (last) RenderSystem.queueFencedTask(() -> readBack(request, buffer, depths, direct, readBack));
                *///?} else {
                if (depths != null) {
                    encoder.copyTextureToBuffer(target.depth, depths, /*? if >=1.21.11 {*/ (long) /*?} else {*/ /*(int) *//*?}*/ depthBytes * view,
                            () -> {
                            }, 0);
                }
                encoder.copyTextureToBuffer(target.color, buffer, /*? if >=1.21.11 {*/ (long) /*?} else {*/ /*(int) *//*?}*/ bytes * view,
                        last ? () -> readBack(request, buffer, depths, direct, readBack) : () -> {
                        }, 0);
                //?}
            }
            batch.next = until;
            sent = true;
        } finally {
            //? if <26.3 {
            RenderSystem.outputColorTextureOverride = null;
            RenderSystem.outputDepthTextureOverride = null;
            //?}
            // What the GUI pass draws next expects the game's own light.
            minecraft.gameRenderer.getLighting().setupFor(Lighting.Entry.ITEMS_3D);
            if (!sent) abandon(batch);
        }
        return batch.next >= views;
    }

    /** What a view hands the game to draw: the figure, or its kept vertices. */
    @FunctionalInterface
    private interface Drawing {
        //? if >=1.21.9 {
        void into(SubmitNodeStorage out);
        //?} else
        /*void into(MultiBufferSource.BufferSource out);*/
    }

    /**
     * Clears {@code target} and draws into it what {@code drawing} hands over, with an orthographic
     * projection in its pixels, {@code width} by {@code height}.
     */
    private void draw(Minecraft minecraft, CommandEncoder encoder, Target target, int width, int height, Drawing drawing) {
        //? if >=1.21.9 {
        FeatureRenderDispatcher features = minecraft.gameRenderer.getFeatureRenderDispatcher();
        //?} else
        /*MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();*/
        // From 26.3 the drawing goes through a render pass on the target, opened below.
        //? if <26.3 {
        RenderSystem.outputColorTextureOverride = target.colorView;
        RenderSystem.outputDepthTextureOverride = target.depthView;
        //?}
        //? if >=26.2 {
        /*// Depth runs from 1 near to 0 far from 26.2.
        encoder.clearColorAndDepthTextures(target.color, new Vector4f(0f), target.depth, 0.0);
        target.ortho.setupOrtho(-1000f, 1000f, width, height, true);
        RenderSystem.setProjectionMatrix(target.projection.getBuffer(target.ortho), ProjectionType.ORTHOGRAPHIC);
        *///?} elif >=26.1 {
        /*encoder.clearColorAndDepthTextures(target.color, 0, target.depth, 1.0);
        RenderSystem.setProjectionMatrix(
                target.projection.getBuffer(new Matrix4f().setOrtho(0f, width, height, 0f, -1000f, 1000f)),
                ProjectionType.ORTHOGRAPHIC);
        *///?} else {
        encoder.clearColorAndDepthTextures(target.color, 0, target.depth, 1.0);
        RenderSystem.setProjectionMatrix(target.projection.getBuffer(width, height), ProjectionType.ORTHOGRAPHIC);
        //?}
        //? if >=26.4 {
        /*drawing.into(target.storage);
        try (FeatureRenderDispatcher.PreparedFrame frame = features.prepareFrame(target.storage);
             RenderPass pass = encoder.createRenderPass(() -> "living horizon impostor",
                     net.minecraft.client.renderer.RenderPassLayouts.COLOR_DEPTH, target.colorView,
                     Optional.empty(), target.depthView, OptionalDouble.empty())) {
            RenderSystem.bindDefaultUniforms(pass);
            FeatureRenderDispatcher.renderAllFeatures(pass, frame);
        }
        *///?} elif >=26.3 {
        /*drawing.into(target.storage);
        try (FeatureRenderDispatcher.PreparedFrame frame = features.prepareFrame(target.storage);
             RenderPass pass = encoder.createRenderPass(() -> "living horizon impostor", target.colorView,
                     Optional.empty(), target.depthView, OptionalDouble.empty())) {
            RenderSystem.bindDefaultUniforms(pass);
            FeatureRenderDispatcher.renderAllFeatures(pass, frame);
        }
        *///?} elif >=26.2 {
        /*drawing.into(target.storage);
        features.renderAllFeatures(target.storage);
        *///?} elif >=1.21.9 {
        drawing.into(features.getSubmitNodeStorage());
        features.renderAllFeatures();
        minecraft.renderBuffers().bufferSource().endBatch();
        //?} else {
        /*drawing.into(buffers);
        buffers.endBatch();
        *///?}
    }

    /** Views side by side in the target every view of a replayed figure is drawn into. */
    private static int columns(int views) {
        return Math.min(views, 8);
    }

    /**
     * Every view of a figure from the vertices its first view kept ({@link BakeReplay}), each turned
     * and moved to a cell of its own in one target, drawn in one go and read back once, colour and
     * depth: no renderer run again, and one wait for the GPU instead of one a view.
     */
    private void replayAll(Minecraft minecraft, CommandEncoder encoder, Batch batch, java.util.List<BakeReplay.Mesh> meshes) {
        ImpostorAtlas.Request request = batch.request;
        int render = batch.render, views = batch.views, columns = columns(views), rows = (views + columns - 1) / columns;
        int width = columns * render, height = rows * render;
        org.joml.Matrix4f fromFirst = ImpostorAtlas.placement(request, batch.size, render, 0).invert();
        org.joml.Matrix4f[] moves = new org.joml.Matrix4f[views];
        for (int view = 0; view < views; view++) {
            moves[view] = new org.joml.Matrix4f()
                    .translation(view % columns * render, view / columns * render, 0f)
                    .mul(ImpostorAtlas.placement(request, batch.size, render, view))
                    .mul(fromFirst);
        }
        // On a thread of its own where it can: the game's frame paid for the first view only.
        if (BakeThread.submit(meshes, moves, width, height, render, columns, ImpostorAtlas.normalMaps(request),
                ImpostorAtlas.evenLight(request), batch.readBack)) {
            batch.buffer.close();
            if (batch.depths != null) {
                batch.depths.close();
                batch.depths = null;
            }
            return;
        }
        if (!DepthFar.openGl() && ImpostorAtlas.normalMaps(request)) {
            // With Vulkan the depth of replayed views is the thread's to read: asked for again, then
            // drawn view by view now that the thread is off.
            batch.buffer.close();
            if (batch.depths != null) {
                batch.depths.close();
                batch.depths = null;
            }
            batch.readBack.done(null, null, null);
            return;
        }
        // Made only now: the thread draws in a target of its own, and a target is kept once made.
        Target all = target(width, height);
        draw(minecraft, encoder, all, width, height, out -> {
            Sink sink = new Sink(out);
            for (org.joml.Matrix4f move : moves) BakeReplay.replay(meshes, move, sink);
        });
        float[] depth = ImpostorAtlas.normalMaps(request) ? readDepth(all.depth, width, height) : null;
        float[][] direct = depth == null ? null : new float[views][];
        if (direct != null) {
            for (int view = 0; view < views; view++) direct[view] = cell(depth, width, height, render, columns, view);
        }
        // The buffer started for one view after another is laid out the same once read back.
        if (batch.depths != null) {
            batch.depths.close();
            batch.depths = null;
        }
        GpuBuffer whole = buffers.add(RenderSystem.getDevice().createBuffer(() -> "living horizon impostor read back",
                GpuBuffer.USAGE_COPY_DST | GpuBuffer.USAGE_MAP_READ, /*? if >=1.21.11 {*/ (long) /*?} else {*/ /*(int) *//*?}*/ width * height * ImpostorAtlas.PIXEL_BYTES));
        // The buffer started for one view after another is not needed: the cells are read from this one.
        batch.buffer.close();
        ReadBack readBack = batch.readBack;
        //? if >=26.4 {
        /*encoder.copyTextureToBuffer(all.color, whole, 0L, 0);
        RenderSystem.queueFencedTask(() -> readBackCells(request, whole, direct, readBack, width, height, columns));
        *///?} else {
        encoder.copyTextureToBuffer(all.color, whole, 0,
                () -> readBackCells(request, whole, direct, readBack, width, height, columns), 0);
        //?}
    }

    /** {@link #readBack} for every view of a replayed figure, from the cells of one target. */
    private static void readBackCells(ImpostorAtlas.Request request, GpuBuffer whole, float @Nullable [][] direct,
                                      ReadBack readBack, int width, int height, int columns) {
        int[][] pictures = null;
        float[][] depths = null;
        Throwable failure = null;
        int render = request.render(), views = request.views();
        long started = Profile.begin(Profile.Section.BAKE_READ_BACK);
        try {
            if (readBack.wanted()) {
                //? if >=26.2 {
                /*try (GpuBufferSlice.MappedView mapped = whole.map(true, false)) {
                *///?} else {
                try (GpuBuffer.MappedView mapped = RenderSystem.getDevice().createCommandEncoder().mapBuffer(whole, true, false)) {
                //?}
                    java.nio.IntBuffer pixels = mapped.data().order(java.nio.ByteOrder.LITTLE_ENDIAN).asIntBuffer();
                    pictures = new int[views][];
                    for (int view = 0; view < views; view++) {
                        int[] picture = pictures[view] = new int[render * render];
                        int left = view % columns * render, bottom = height - (view / columns + 1) * render;
                        for (int row = 0; row < render; row++) pixels.get((bottom + row) * width + left, picture, row * render, render);
                    }
                }
                if (direct != null) {
                    depths = new float[views][];
                    for (int view = 0; view < views; view++) {
                        depths[view] = direct[view] == null ? ImpostorPixels.noDepth(render) : ImpostorPixels.heights(direct[view], REVERSED);
                    }
                }
            }
        } catch (RuntimeException | LinkageError error) {
            failure = error;
        } finally {
            whole.close();
            Profile.end(Profile.Section.BAKE_READ_BACK, started);
            ImpostorAtlas.COSTS[1] += System.nanoTime() - started;
        }
        readBack.done(pictures, depths, failure);
    }

    /** One view's cell of a target read back, bottom row first, as a view of its own reads. */
    private static float[] cell(float[] whole, int width, int height, int render, int columns, int view) {
        float[] out = new float[render * render];
        int left = view % columns * render, bottom = height - (view / columns + 1) * render;
        for (int row = 0; row < render; row++) System.arraycopy(whole, (bottom + row) * width + left, out, row * render, render);
        return out;
    }

    /**
     * The depth of a view just drawn, bottom row first, straight from OpenGL; null under
     * another renderer. The pack state OpenGL reads it with is put back as it was found.
     */
    private static float @Nullable [] readDepth(GpuTexture depth, int render) {
        return readDepth(depth, render, render);
    }

    private static float @Nullable [] readDepth(GpuTexture depth, int width, int height) {
        if (!(depth instanceof com.mojang.blaze3d.opengl.GlTexture gl)) return null;
        float[] out = new float[width * height];
        int pack = org.lwjgl.opengl.GL11C.glGetInteger(org.lwjgl.opengl.GL21C.GL_PIXEL_PACK_BUFFER_BINDING);
        int alignment = org.lwjgl.opengl.GL11C.glGetInteger(org.lwjgl.opengl.GL11C.GL_PACK_ALIGNMENT);
        int rowLength = org.lwjgl.opengl.GL11C.glGetInteger(org.lwjgl.opengl.GL11C.GL_PACK_ROW_LENGTH);
        int skipPixels = org.lwjgl.opengl.GL11C.glGetInteger(org.lwjgl.opengl.GL11C.GL_PACK_SKIP_PIXELS);
        int skipRows = org.lwjgl.opengl.GL11C.glGetInteger(org.lwjgl.opengl.GL11C.GL_PACK_SKIP_ROWS);
        try {
            org.lwjgl.opengl.GL15C.glBindBuffer(org.lwjgl.opengl.GL21C.GL_PIXEL_PACK_BUFFER, 0);
            org.lwjgl.opengl.GL11C.glPixelStorei(org.lwjgl.opengl.GL11C.GL_PACK_ALIGNMENT, 4);
            org.lwjgl.opengl.GL11C.glPixelStorei(org.lwjgl.opengl.GL11C.GL_PACK_ROW_LENGTH, 0);
            org.lwjgl.opengl.GL11C.glPixelStorei(org.lwjgl.opengl.GL11C.GL_PACK_SKIP_PIXELS, 0);
            org.lwjgl.opengl.GL11C.glPixelStorei(org.lwjgl.opengl.GL11C.GL_PACK_SKIP_ROWS, 0);
            fr.clixmods.livinghorizon.compat.gl.GlCalls.readDepth(gl.glId(), out);
        } finally {
            org.lwjgl.opengl.GL11C.glPixelStorei(org.lwjgl.opengl.GL11C.GL_PACK_ALIGNMENT, alignment);
            org.lwjgl.opengl.GL11C.glPixelStorei(org.lwjgl.opengl.GL11C.GL_PACK_ROW_LENGTH, rowLength);
            org.lwjgl.opengl.GL11C.glPixelStorei(org.lwjgl.opengl.GL11C.GL_PACK_SKIP_PIXELS, skipPixels);
            org.lwjgl.opengl.GL11C.glPixelStorei(org.lwjgl.opengl.GL11C.GL_PACK_SKIP_ROWS, skipRows);
            org.lwjgl.opengl.GL15C.glBindBuffer(org.lwjgl.opengl.GL21C.GL_PIXEL_PACK_BUFFER, pack);
        }
        return out;
    }

    /** The views are read back: their pixels go on to {@code readBack}. */
    private static void readBack(ImpostorAtlas.Request request, GpuBuffer buffer, @Nullable GpuBuffer depthBuffer,
                                 float @Nullable [][] direct, ReadBack readBack) {
        int[][] pictures = null;
        float[][] depths = null;
        Throwable failure = null;
        long started = Profile.begin(Profile.Section.BAKE_READ_BACK);
        try {
            if (readBack.wanted()) {
                //? if >=26.2 {
                /*try (GpuBufferSlice.MappedView mapped = buffer.map(true, false)) {
                *///?} else {
                try (GpuBuffer.MappedView mapped = RenderSystem.getDevice().createCommandEncoder().mapBuffer(buffer, true, false)) {
                //?}
                    pictures = ImpostorPixels.views(mapped.data(), request.views(), request.render());
                }
                if (depthBuffer != null) {
                    //? if >=26.2 {
                    /*try (GpuBufferSlice.MappedView mapped = depthBuffer.map(true, false)) {
                    *///?} else {
                    try (GpuBuffer.MappedView mapped = RenderSystem.getDevice().createCommandEncoder().mapBuffer(depthBuffer, true, false)) {
                    //?}
                        depths = ImpostorPixels.depths(mapped.data(), request.views(), request.render(), REVERSED);
                    }
                } else if (direct != null) {
                    depths = new float[direct.length][];
                    for (int view = 0; view < direct.length; view++) {
                        // A view whose depth could not be read is lit as a flat picture.
                        depths[view] = direct[view] == null ? ImpostorPixels.noDepth(request.render())
                                : ImpostorPixels.heights(direct[view], REVERSED);
                    }
                }
            }
        } catch (RuntimeException | LinkageError error) {
            failure = error;
        } finally {
            buffer.close();
            if (depthBuffer != null) depthBuffer.close();
            Profile.end(Profile.Section.BAKE_READ_BACK, started);
            ImpostorAtlas.COSTS[1] += System.nanoTime() - started;
        }
        readBack.done(pictures, depths, failure);
    }

    @Override
    public void write(AbstractTexture page, int level, int x, int y, int width, int height, int[] pixels) {
        try (NativeImage strip = new NativeImage(width, height, false)) {
            for (int row = 0; row < height; row++) {
                for (int column = 0; column < width; column++) strip.setPixelABGR(column, row, pixels[row * width + column]);
            }
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            //? if >=26.4 {
            /*strip.writeToGpuTexture(encoder, page.getTexture(), level, 0, x, y);
            *///?} elif >=26.2 {
            /*encoder.writeToTexture(page.getTexture(), strip, level, 0, x, y);
            *///?} else {
            encoder.writeToTexture(page.getTexture(), strip, level, 0, x, y, width, height, 0, 0);
            //?}
        }
    }
}
//?}
