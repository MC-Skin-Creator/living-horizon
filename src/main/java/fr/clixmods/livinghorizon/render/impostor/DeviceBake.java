package fr.clixmods.livinghorizon.render.impostor;

//? if >=1.21.5 && <1.21.6 {
/*import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.buffers.BufferType;
import com.mojang.blaze3d.buffers.BufferUsage;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.TextureFormat;
import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.render.Sink;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogParameters;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.AbstractTexture;
import org.jspecify.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

/^*
 * Bakes on 1.21.5 ({@link BakeBackend}): the game's GPU device, at the start of the frame. This
 * version has no output override to point the drawing elsewhere, so a target of ours stands in
 * for the main one while a figure is drawn ({@link ImpostorAtlas#drawing()}). The views are
 * copied into a buffer one by one, a few a frame for an octahedral sheet, and read back a frame
 * or two after the last.
 ^/
final class DeviceBake implements BakeBackend {
    /^* The format of the pages. ^/
    private static final TextureFormat COLOR = TextureFormat.RGBA8;

    private static final class PageTexture extends AbstractTexture {
        PageTexture(String label, int width, int height, int mips) {
            GpuDevice device = RenderSystem.getDevice();
            texture = device.createTexture(label, COLOR, width, height, mips);
            // Smooth from far, but the pixels of the model when a figure is larger than its tile.
            texture.setAddressMode(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE);
            texture.setTextureFilter(FilterMode.LINEAR, FilterMode.NEAREST, true);
            // Nothing in it yet, at every level: the filter reads a little past each tile.
            for (int level = 0; level < mips; level++) {
                upload(texture, new NativeImage(width >> level, height >> level, true), level, 0, 0);
            }
        }
    }

    /^* The targets views are drawn in, one per size of view (classic or octahedral). ^/
    private final java.util.Map<Integer, RenderTarget> targets = new java.util.HashMap<>();
    /^* The read-back buffers not closed yet, for {@link #memory}. ^/
    private final LiveBuffers buffers = new LiveBuffers();

    @Override
    public long memory() {
        long bytes = buffers.bytes();
        // A colour and a depth texture of one level each, 4 bytes a pixel.
        for (int side : targets.keySet()) bytes += (long) side * side * 2 * ImpostorAtlas.PIXEL_BYTES;
        return bytes;
    }

    @Override
    public AbstractTexture create(String label, int width, int height, int mips) {
        return new PageTexture(label, width, height, mips);
    }

    @Override
    public void read(AbstractTexture texture, int level, int width, int height, java.util.function.Consumer<int @Nullable []> done) {
        GpuBuffer buffer = buffers.add(RenderSystem.getDevice().createBuffer(() -> "living horizon impostor page read back",
                BufferType.PIXEL_PACK, BufferUsage.STATIC_READ, width * height * ImpostorAtlas.PIXEL_BYTES));
        RenderSystem.getDevice().createCommandEncoder().copyTextureToBuffer(texture.getTexture(), buffer, 0, () -> {
            int[] pixels = null;
            try (GpuBuffer.ReadView mapped = RenderSystem.getDevice().createCommandEncoder().readBuffer(buffer)) {
                pixels = new int[width * height];
                mapped.data().order(java.nio.ByteOrder.LITTLE_ENDIAN).asIntBuffer().get(pixels);
            } catch (RuntimeException error) {
                pixels = null;
            } finally {
                buffer.close();
            }
            done.accept(pixels);
        }, level);
    }

    /^* The depth of each view is read back with it, for the octahedral sheets' normal maps. ^/
    @Override
    public boolean readsDepth() {
        return true;
    }

    private RenderTarget target(int render) {
        return targets.computeIfAbsent(render, side -> new TextureTarget("living horizon impostor", side, side, true));
    }

    /^* A figure whose views are being drawn, a few a frame. ^/
    private static final class Batch {
        ImpostorAtlas.Request request;
        double size;
        ReadBack readBack;
        int render, bytes, views, next;
        GpuBuffer buffer;
        /^* The first view's vertices, which the others replay ({@link BakeReplay}); null when drawn view by view. ^/
        java.util.List<BakeReplay.Mesh> meshes;
        /^* From where the first view has the figure back to the figure's own place. ^/
        org.joml.Matrix4f fromFirst;
        /^* Handed to the picture thread, which hands the pictures back itself. ^/
        boolean handed;
        /^* The depth of each view, read straight from OpenGL, for a sheet with a normal map; null otherwise. ^/
        float[][] depths;
    }

    @Override
    public void drawViews(Minecraft minecraft, ImpostorAtlas.Request request, double size, ReadBack readBack) {
        Object batch = start(minecraft, request, size, readBack);
        try {
            resume(minecraft, batch, Integer.MAX_VALUE);
        } catch (RuntimeException | LinkageError error) {
            abandon(batch);
            throw error;
        }
    }

    @Override
    public Object start(Minecraft minecraft, ImpostorAtlas.Request request, double size, ReadBack readBack) {
        Batch batch = new Batch();
        batch.request = request;
        batch.size = size;
        batch.readBack = readBack;
        int render = batch.render = request.render();
        batch.bytes = render * render * ImpostorAtlas.PIXEL_BYTES;
        batch.views = request.views();
        if (ImpostorAtlas.normalMaps(request)) batch.depths = new float[batch.views][];
        batch.buffer = buffers.add(RenderSystem.getDevice().createBuffer(() -> "living horizon impostor read back",
                BufferType.PIXEL_PACK, BufferUsage.STATIC_READ, batch.bytes * batch.views));
        return batch;
    }

    @Override
    public void abandon(Object started) {
        ((Batch) started).buffer.close();
    }

    /^*
     * Draws the next views one by one into our target, which the game takes for its main one
     * meanwhile: this version has no output override to point the drawing elsewhere.
     ^/
    @Override
    public boolean resume(Minecraft minecraft, Object started, int count) {
        Batch batch = (Batch) started;
        int render = batch.render;
        GpuDevice device = RenderSystem.getDevice();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        // Whatever is still pending goes where it belongs, before our target stands in.
        buffers.endBatch();
        RenderTarget target = target(render);
        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        FogParameters fog = RenderSystem.getShaderFog();
        RenderSystem.backupProjectionMatrix();
        modelView.pushMatrix().identity();
        ImpostorAtlas.drawing(target);
        try {
            CommandEncoder encoder = device.createCommandEncoder();
            RenderSystem.setShaderFog(FogParameters.NO_FOG);
            // A sheet with a normal map is lit evenly: its shader lights it from that map.
            boolean even = ImpostorAtlas.evenLight(batch.request);
            RenderSystem.setShaderLights(even ? ImpostorAtlas.EVEN_0 : ImpostorAtlas.LIGHT_0,
                    even ? ImpostorAtlas.EVEN_1 : ImpostorAtlas.LIGHT_1);
            RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0f, render, render, 0f, -1000f, 1000f),
                    ProjectionType.ORTHOGRAPHIC);
            int until = (int) Math.min(batch.views, (long) batch.next + count);
            for (int view = batch.next; view < until; view++) {
                encoder.clearColorAndDepthTextures(target.getColorTexture(), 0, target.getDepthTexture(), 1.0);
                // The first view of a mob drawn by the game, its vertices kept: the others replay them, turned.
                boolean keep = view == 0 && ImpostorAtlas.replayable(batch.request);
                if (keep) BakeReplay.start();
                try {
                    if (batch.meshes != null) {
                        BakeReplay.replay(batch.meshes, new org.joml.Matrix4f(ImpostorAtlas.placement(batch.request, batch.size, render, view))
                                .mul(batch.fromFirst), new fr.clixmods.livinghorizon.render.Sink(buffers));
                    } else {
                        ImpostorAtlas.draw(minecraft, batch.request, view, ImpostorAtlas.pose(batch.request, batch.size, render, view), buffers);
                    }
                    buffers.endBatch();
                } finally {
                    if (keep) {
                        batch.meshes = BakeReplay.stop();
                        batch.fromFirst = ImpostorAtlas.placement(batch.request, batch.size, render, 0).invert();
                    }
                }
                // Every view drawn on the picture thread where it can: this frame paid for the first alone.
                if (keep && batch.meshes != null && handOver(batch, batch.request, render, batch.views)) {
                    batch.next = batch.views;
                    batch.handed = true;
                    // Nothing is read back from this buffer: the thread reads its own.
                    batch.buffer.close();
                    break;
                }
                if (batch.depths != null && target.getDepthTexture() instanceof com.mojang.blaze3d.opengl.GlTexture gl) {
                    batch.depths[view] = ImpostorPixels.heights(readDepth(gl, render), false);
                }
                boolean last = view == batch.views - 1;
                encoder.copyTextureToBuffer(target.getColorTexture(), batch.buffer, batch.bytes * view,
                        last ? () -> readBack(batch) : () -> {
                        }, 0);
            }
            if (!batch.handed) batch.next = until;
        } finally {
            ImpostorAtlas.drawing(null);
            modelView.popMatrix();
            RenderSystem.restoreProjectionMatrix();
            RenderSystem.setShaderFog(fog);
            Lighting.setupFor3DItems();
        }
        return batch.next >= batch.views;
    }

    /^*
     * The depth of a view just drawn, bottom row first, straight from OpenGL, into memory of ours. The
     * game leaves the last read-back buffer it made bound for pixel reads (the read then went into that
     * buffer, past its end: an OpenGL error, and no depth), and its last copy's row length set. The pack
     * state OpenGL reads it with is put back as it was found.
     ^/
    private static float[] readDepth(com.mojang.blaze3d.opengl.GlTexture depth, int render) {
        float[] out = new float[render * render];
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
            fr.clixmods.livinghorizon.compat.gl.GlCalls.readDepth(depth.glId(), out);
        } finally {
            org.lwjgl.opengl.GL11C.glPixelStorei(org.lwjgl.opengl.GL11C.GL_PACK_ALIGNMENT, alignment);
            org.lwjgl.opengl.GL11C.glPixelStorei(org.lwjgl.opengl.GL11C.GL_PACK_ROW_LENGTH, rowLength);
            org.lwjgl.opengl.GL11C.glPixelStorei(org.lwjgl.opengl.GL11C.GL_PACK_SKIP_PIXELS, skipPixels);
            org.lwjgl.opengl.GL11C.glPixelStorei(org.lwjgl.opengl.GL11C.GL_PACK_SKIP_ROWS, skipRows);
            org.lwjgl.opengl.GL15C.glBindBuffer(org.lwjgl.opengl.GL21C.GL_PIXEL_PACK_BUFFER, pack);
        }
        return out;
    }

    /^* The views are read back: their pixels go on to the batch's read back. ^/
    private static void readBack(Batch batch) {
        int[][] pictures = null;
        float[][] depths = null;
        Throwable failure = null;
        long started = Profile.begin(Profile.Section.BAKE_READ_BACK);
        try {
            if (batch.readBack.wanted()) {
                try (GpuBuffer.ReadView mapped = RenderSystem.getDevice().createCommandEncoder().readBuffer(batch.buffer)) {
                    pictures = ImpostorPixels.views(mapped.data(), batch.views, batch.render);
                }
                if (batch.depths != null) {
                    depths = batch.depths;
                    // A view whose depth could not be read is lit as a flat picture.
                    for (int view = 0; view < depths.length; view++) {
                        if (depths[view] == null) depths[view] = ImpostorPixels.noDepth(batch.render);
                    }
                }
            }
        } catch (RuntimeException | LinkageError error) {
            failure = error;
        } finally {
            batch.buffer.close();
            Profile.end(Profile.Section.BAKE_READ_BACK, started);
        }
        batch.readBack.done(pictures, depths, failure);
    }

    /^*
     * Every view of a figure, from its first view's vertices, to the picture thread: each turned and
     * moved to a cell of its own in one target, eight to a row. Whether the thread took them.
     ^/
    private static boolean handOver(Batch batch, ImpostorAtlas.Request request, int render, int views) {
        int columns = Math.min(views, 8), rows = (views + columns - 1) / columns;
        org.joml.Matrix4f[] moves = new org.joml.Matrix4f[views];
        for (int view = 0; view < views; view++) {
            moves[view] = new org.joml.Matrix4f()
                    .translation(view % columns * render, view / columns * render, 0f)
                    .mul(ImpostorAtlas.placement(request, batch.size, render, view))
                    .mul(batch.fromFirst);
        }
        return BakeThread.submit(batch.meshes, moves, columns * render, rows * render, render, columns,
                ImpostorAtlas.normalMaps(request), ImpostorAtlas.evenLight(request), batch.readBack);
    }

    // The live tiles (LiveTiles): drawn in colour alone into a texture of the mod's own.
    /^* The texture the live tiles are drawn into: one level, read texel by texel, as the mod's shader reads a page. ^/
    private static final class LiveTexture extends AbstractTexture {
        LiveTexture(String label, int width, int height) {
            GpuDevice device = RenderSystem.getDevice();
            texture = device.createTexture(label, COLOR, width, height, 1);
            texture.setAddressMode(AddressMode.CLAMP_TO_EDGE);
            texture.setTextureFilter(FilterMode.NEAREST, false);
            device.createCommandEncoder().clearColorTexture(texture, 0);
        }
    }

    /^*
     * A target of colour alone round the live texture: the output of the live tiles' render type
     * (each render type opens a pass of its own, on its output's target), with no depth, so nothing is
     * tested against the screen's, nor clipped to its size. The texture stays the live one's.
     ^/
    private static final class LiveTarget extends RenderTarget {
        final AbstractTexture of;

        LiveTarget(AbstractTexture of) {
            super("living horizon live impostors", false);
            this.of = of;
            GpuTexture texture = of.getTexture();
            width = viewWidth = texture.getWidth(0);
            height = viewHeight = texture.getHeight(0);
            colorTexture = texture;
        }

        @Override
        public void destroyBuffers() {
            // Not its own: closed with the live texture.
            colorTexture = null;
        }
    }

    /^* The target round the live texture last drawn into, and whether it is being drawn into now. ^/
    private @Nullable LiveTarget liveTarget;
    private boolean drawingLive;

    @Override
    public boolean drawsLive() {
        return true;
    }

    @Override
    public AbstractTexture createLive(String label, int width, int height) {
        return new LiveTexture(label, width, height);
    }

    @Override
    public @Nullable RenderTarget liveTarget() {
        return drawingLive ? liveTarget : null;
    }

    /^*
     * Draws the live tiles at the start of the frame, as the views are drawn: the world's figures of
     * the frame before, each render type into the live texture as its output, the main target left alone.
     ^/
    @Override
    public void drawLive(Minecraft minecraft, AbstractTexture live, java.util.function.Consumer<Sink> drawing) {
        if (liveTarget == null || liveTarget.of != live) liveTarget = new LiveTarget(live);
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        // Whatever is still pending goes where it belongs, before the live tiles' render types are filled.
        buffers.endBatch();
        // The shader textures the tiles' render types set (a page, its normal map or table, the lightmap),
        // given back as they were: the game's texture states never clear them, and the next draw binds every
        // one it finds, Iris's batched entities too. A page closed meanwhile (a resource reload) was bound.
        GpuTexture[] shaderTextures = new GpuTexture[3];
        for (int unit = 0; unit < shaderTextures.length; unit++) shaderTextures[unit] = RenderSystem.getShaderTexture(unit);
        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        RenderSystem.backupProjectionMatrix();
        modelView.pushMatrix().identity();
        drawingLive = true;
        try {
            RenderSystem.setProjectionMatrix(new Matrix4f().setOrtho(0f, liveTarget.width, liveTarget.height, 0f, -1000f, 1000f),
                    ProjectionType.ORTHOGRAPHIC);
            // The world's light, as the game sets it for its entities: a sheet with normal maps is lit as
            // the figure would be in the world.
            if (minecraft.level != null && minecraft.level.effects().constantAmbientLight()) Lighting.setupNetherLevel();
            else Lighting.setupLevel();
            // Not cleared: each tile drawn writes every texel it shows, and the others keep what they showed.
            drawing.accept(new Sink(buffers));
            buffers.endBatch();
        } finally {
            drawingLive = false;
            modelView.popMatrix();
            RenderSystem.restoreProjectionMatrix();
            Lighting.setupFor3DItems();
            for (int unit = 0; unit < shaderTextures.length; unit++) RenderSystem.setShaderTexture(unit, shaderTextures[unit]);
        }
    }

    @Override
    public void write(AbstractTexture page, int level, int x, int y, int width, int height, int[] pixels) {
        NativeImage strip = new NativeImage(width, height, false);
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) strip.setPixelABGR(column, row, pixels[row * width + column]);
        }
        upload(page.getTexture(), strip, level, x, y);
    }

    /^*
     * Writes a whole image into one level of a texture, and frees it once the GPU is past that write.
     * Freed at once, AMD's driver still read it: it copies the pixels later, on a thread of its own,
     * and the page got whatever was written there since, the next mob's pictures most often.
     ^/
    private static void upload(GpuTexture texture, NativeImage image, int level, int x, int y) {
        try {
            RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture, image, level, x, y,
                    image.getWidth(), image.getHeight(), 0, 0);
        } catch (RuntimeException | LinkageError error) {
            image.close();
            throw error;
        }
        RenderSystem.queueFencedTask(image::close);
    }
}
*///?}
