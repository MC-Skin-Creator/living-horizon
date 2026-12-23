package fr.clixmods.livinghorizon.render.impostor;

//? if <1.21.5 {
/*import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.AbstractTexture;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.system.MemoryUtil;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayDeque;
//? if >=1.21.2 {
import com.mojang.blaze3d.ProjectionType;
import net.minecraft.client.renderer.FogParameters;
//?}
//? if >=1.20.5
import org.joml.Matrix4fStack;
//? if <1.21.2 {
/^import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.renderer.FogRenderer;
^///?}
//? if <1.21.4
//import net.minecraft.server.packs.resources.ResourceManager;

/^*
 * Bakes before 1.21.5 ({@link BakeBackend}): plain OpenGL, at the start of the frame. The views
 * are drawn one by one, a few a frame for an octahedral sheet, into a target of ours that the game
 * takes for its main one meanwhile ({@link ImpostorAtlas#drawing()}), each read back at once.
 ^/
final class GlBake implements BakeBackend {
    /^* A page as a plain OpenGL texture, its mip levels allocated and cleared up front. ^/
    private static final class PageTexture extends AbstractTexture {
        PageTexture(String label, int width, int height, int mips) {
            bind();
            // No level past the last: a render type asking for mipmaps would leave the texture incomplete.
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, mips - 1);
            // Smooth from far, but the pixels of the model when a figure is larger than its tile.
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
            unpack();
            // Nothing in it yet, at every level: the filter reads a little past each tile.
            for (int level = 0; level < mips; level++) {
                int wide = width >> level, tall = height >> level;
                ByteBuffer empty = MemoryUtil.memCalloc(wide * tall * ImpostorAtlas.PIXEL_BYTES);
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, level, GL11.GL_RGBA8, wide, tall, 0, GL11.GL_RGBA,
                        GL11.GL_UNSIGNED_BYTE, empty);
                freeOnceRead(empty);
            }
        }

        //? if <1.21.4 {
        /^@Override
        public void load(ResourceManager manager) {
        }
        ^///?}
    }

    /^* Towards the camera of a view, where the faces a picture shows are turned. ^/
    private static final org.joml.Vector3f FACING = new org.joml.Vector3f(0f, 0f, 1f);

    /^* The targets views are drawn in, one per size of view (classic or octahedral). ^/
    private final java.util.Map<Integer, RenderTarget> targets = new java.util.HashMap<>();

    @Override
    public long memory() {
        // A colour and a depth texture of one level each, 4 bytes a pixel; the views are read back
        // into the CPU's memory, with no buffer of the GPU's.
        long bytes = 0;
        for (int side : targets.keySet()) bytes += (long) side * side * 2 * ImpostorAtlas.PIXEL_BYTES;
        return bytes;
    }

    @Override
    public AbstractTexture create(String label, int width, int height, int mips) {
        return new PageTexture(label, width, height, mips);
    }

    @Override
    public void read(AbstractTexture texture, int level, int width, int height, java.util.function.Consumer<int @Nullable []> done) {
        int[] pixels = new int[width * height];
        IntBuffer all = MemoryUtil.memAllocInt(width * height);
        try {
            texture.bind();
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 4);
            GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, 0);
            GL11.glPixelStorei(GL11.GL_PACK_SKIP_PIXELS, 0);
            GL11.glPixelStorei(GL11.GL_PACK_SKIP_ROWS, 0);
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, level, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, all);
            all.get(pixels);
        } finally {
            MemoryUtil.memFree(all);
        }
        done.accept(pixels);
    }

    /^* The depth of each view is read back with it, for the octahedral sheets' normal maps. ^/
    @Override
    public boolean readsDepth() {
        return true;
    }

    private RenderTarget target(int render) {
        return targets.computeIfAbsent(render, side -> {
            //? if >=1.21.2 {
            RenderTarget created = new TextureTarget(side, side, true);
            //?} else
            //RenderTarget created = new TextureTarget(side, side, true, Minecraft.ON_OSX);
            created.setClearColor(0f, 0f, 0f, 0f);
            return created;
        });
    }

    /^* A figure whose views are being drawn, a few a frame. ^/
    private static final class Batch {
        ImpostorAtlas.Request request;
        double size;
        ReadBack readBack;
        int[][] pictures;
        /^* The first view's vertices, which the others replay ({@link BakeReplay}); null when drawn view by view. ^/
        java.util.List<BakeReplay.Mesh> meshes;
        /^* From where the first view has the figure back to the figure's own place. ^/
        org.joml.Matrix4f fromFirst;
        /^* Handed to the picture thread, which hands the pictures back itself. ^/
        boolean handed;
        /^* The depth of each view, for a sheet with a normal map; null otherwise. ^/
        float[][] depths;
        int next;
    }

    @Override
    public void drawViews(Minecraft minecraft, ImpostorAtlas.Request request, double size, ReadBack readBack) {
        resume(minecraft, start(minecraft, request, size, readBack), Integer.MAX_VALUE);
    }

    @Override
    public Object start(Minecraft minecraft, ImpostorAtlas.Request request, double size, ReadBack readBack) {
        Batch batch = new Batch();
        batch.request = request;
        batch.size = size;
        batch.readBack = readBack;
        batch.pictures = new int[request.views()][];
        if (ImpostorAtlas.normalMaps(request)) batch.depths = new float[request.views()][];
        return batch;
    }

    /^*
     * Draws the next views one by one into our target, which the game takes for its main one
     * meanwhile, each read back at once; the last hands them all over.
     ^/
    @Override
    public boolean resume(Minecraft minecraft, Object started, int count) {
        Batch batch = (Batch) started;
        ImpostorAtlas.Request request = batch.request;
        int render = request.render(), views = batch.pictures.length;
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        // Whatever is still pending goes where it belongs, before our target stands in.
        buffers.endBatch();
        RenderTarget target = target(render);
        Matrix4f ortho = new Matrix4f().setOrtho(0f, render, render, 0f, -1000f, 1000f);
        //? if >=1.20.5 {
        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix().identity();
        //?} else {
        /^PoseStack modelView = RenderSystem.getModelViewStack();
        modelView.pushPose();
        modelView.setIdentity();
        ^///?}
        //? if <1.21.2
        //RenderSystem.applyModelViewMatrix();
        //? if >=1.21.2 {
        FogParameters fog = RenderSystem.getShaderFog();
        RenderSystem.setShaderFog(FogParameters.NO_FOG);
        //?} else {
        /^float fogStart = RenderSystem.getShaderFogStart();
        FogRenderer.setupNoFog();
        ^///?}
        RenderSystem.backupProjectionMatrix();
        ImpostorAtlas.drawing(target);
        int until = (int) Math.min(views, (long) batch.next + count);
        try {
            // A sheet with a normal map is lit evenly: its shader lights it from that map.
            boolean even = ImpostorAtlas.evenLight(request);
            //? if >=1.20.5 {
            RenderSystem.setShaderLights(even ? ImpostorAtlas.EVEN_0 : ImpostorAtlas.LIGHT_0,
                    even ? ImpostorAtlas.EVEN_1 : ImpostorAtlas.LIGHT_1);
            //?} else {
            /^// The game's light shader makes the directions of unit length before 1.20.5, so the
            // even light's long ones do nothing: both lights from the camera's side, every face
            // turned less than 60 degrees from it in full light, as near even as two lights get.
            RenderSystem.setShaderLights(even ? FACING : ImpostorAtlas.LIGHT_0, even ? FACING : ImpostorAtlas.LIGHT_1);
            ^///?}
            RenderSystem.depthMask(true);
            //? if >=1.21.2 {
            RenderSystem.setProjectionMatrix(ortho, ProjectionType.ORTHOGRAPHIC);
            //?} else {
            /^RenderSystem.setProjectionMatrix(ortho, VertexSorting.ORTHOGRAPHIC_Z);
            ^///?}
            for (int view = batch.next; view < until; view++) {
                //? if >=1.21.2 {
                target.clear();
                //?} else
                //target.clear(Minecraft.ON_OSX);
                target.bindWrite(true);
                // The first view of a mob drawn by the game, its vertices kept: the others replay them, turned.
                boolean keep = view == 0 && ImpostorAtlas.replayable(request);
                if (keep) BakeReplay.start();
                try {
                    if (batch.meshes != null) {
                        BakeReplay.replay(batch.meshes, new org.joml.Matrix4f(ImpostorAtlas.placement(request, batch.size, render, view))
                                .mul(batch.fromFirst), new fr.clixmods.livinghorizon.render.Sink(buffers));
                    } else {
                        ImpostorAtlas.draw(minecraft, request, view, ImpostorAtlas.pose(request, batch.size, render, view), buffers);
                    }
                    buffers.endBatch();
                } finally {
                    if (keep) {
                        batch.meshes = BakeReplay.stop();
                        batch.fromFirst = ImpostorAtlas.placement(request, batch.size, render, 0).invert();
                    }
                }
                // Every view drawn on the picture thread where it can: this frame paid for the first alone.
                if (keep && batch.meshes != null && handOver(batch, request, render, views)) {
                    batch.next = views;
                    batch.handed = true;
                    break;
                }
                batch.pictures[view] = download(target, render);
                if (batch.depths != null) {
                    float[] depth = new float[render * render];
                    fr.clixmods.livinghorizon.compat.gl.GlCalls.readDepth(target.getDepthTextureId(), depth);
                    batch.depths[view] = ImpostorPixels.heights(depth, false);
                }
            }
            if (!batch.handed) batch.next = until;
        } finally {
            ImpostorAtlas.drawing(null);
            RenderSystem.restoreProjectionMatrix();
            //? if >=1.20.5 {
            modelView.popMatrix();
            //?} else
            //modelView.popPose();
            //? if <1.21.2
            //RenderSystem.applyModelViewMatrix();
            //? if >=1.21.2 {
            RenderSystem.setShaderFog(fog);
            //?} else
            //RenderSystem.setShaderFogStart(fogStart);
            minecraft.getMainRenderTarget().bindWrite(true);
            Lighting.setupFor3DItems();
        }
        if (batch.next < views) return false;
        // The thread hands its pictures back itself.
        if (batch.handed) return true;
        boolean wanted = batch.readBack.wanted();
        batch.readBack.done(wanted ? batch.pictures : null, wanted ? batch.depths : null, null);
        return true;
    }

    /^* Reads one view back from our target: bottom row first, as the GPU device does. ^/
    private static int[] download(RenderTarget target, int render) {
        int[] pixels = new int[render * render];
        IntBuffer all = MemoryUtil.memAllocInt(render * render);
        try {
            GlStateManager._bindTexture(target.getColorTextureId());
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 4);
            GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, 0);
            GL11.glPixelStorei(GL11.GL_PACK_SKIP_PIXELS, 0);
            GL11.glPixelStorei(GL11.GL_PACK_SKIP_ROWS, 0);
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, all);
            all.get(pixels);
        } finally {
            MemoryUtil.memFree(all);
        }
        return pixels;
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

    // The live tiles (LiveTiles): drawn at the start of the frame, as the views are, into a texture of
    // the mod's own, from the world's figures of the frame before.
    /^*
     * The texture the live tiles are drawn into: the colour of a target of its own, with no depth (nothing
     * tested against the screen's), one level, NEAREST and clamped to its edge, read texel by texel as the
     * mod's shader reads a page. Never a {@link PageTexture}: Iris finds a page's normal map by its class
     * ({@code IrisNormalMaps}), and a tile has none. Its target owns the texture, deleted with it.
     ^/
    private static final class LiveTexture extends AbstractTexture {
        final RenderTarget target;

        LiveTexture(int width, int height) {
            // Making a target leaves no framebuffer bound: the one bound before is bound again.
            int bound = GlStateManager.getBoundFramebuffer();
            try {
                //? if >=1.21.2 {
                target = new TextureTarget(width, height, false);
                //?} else
                //target = new TextureTarget(width, height, false, Minecraft.ON_OSX);
                target.setClearColor(0f, 0f, 0f, 0f);
                //? if >=1.21.2 {
                target.clear();
                //?} else
                //target.clear(Minecraft.ON_OSX);
            } finally {
                GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, bound);
            }
            id = target.getColorTextureId();
        }

        @Override
        public void releaseId() {
            if (!RenderSystem.isOnRenderThread()) {
                RenderSystem.recordRenderCall(this::releaseId);
                return;
            }
            if (id == -1) return;
            // Deleting a target leaves no framebuffer bound: the one bound before, unless it was this one.
            int bound = GlStateManager.getBoundFramebuffer(), own = target.frameBufferId;
            target.destroyBuffers();
            id = -1;
            if (bound != own) GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, bound);
        }

        //? if <1.21.4 {
        /^@Override
        public void load(ResourceManager manager) {
        }
        ^///?}
    }

    /^*
     * On every version of this backend. Before 1.21.2 the octahedral shader's render types share one
     * shader and set the variant as a uniform, each as it is set up: the live one's too
     * ({@link OctahedralImpostors#liveType}).
     ^/
    @Override
    public boolean drawsLive() {
        return true;
    }

    @Override
    public AbstractTexture createLive(String label, int width, int height) {
        return new LiveTexture(width, height);
    }

    /^*
     * Draws the live tiles at the start of the frame, as the views are drawn: into the live texture's
     * target, which the game takes for its main one meanwhile ({@link ImpostorAtlas#drawing()}), since
     * every render type binds the main target as it is set up; the world's light along the world's axes,
     * as the figures' vertices come (an identity model view).
     ^/
    @Override
    public void drawLive(Minecraft minecraft, AbstractTexture live, java.util.function.Consumer<fr.clixmods.livinghorizon.render.Sink> drawing) {
        RenderTarget target = ((LiveTexture) live).target;
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        // Whatever is still pending goes where it belongs, before our target stands in.
        buffers.endBatch();
        // The shader textures the tiles' render types set (a page, its normal map or table, the lightmap),
        // given back as they were: a page thrown away before the next draw sets them again left its name
        // there, which Iris binds for each shader of its own (units 0 to 2), the sky's first: a crash.
        int[] shaderTextures = new int[3];
        for (int unit = 0; unit < shaderTextures.length; unit++) shaderTextures[unit] = RenderSystem.getShaderTexture(unit);
        Matrix4f ortho = new Matrix4f().setOrtho(0f, target.width, target.height, 0f, -1000f, 1000f);
        //? if >=1.20.5 {
        Matrix4fStack modelView = RenderSystem.getModelViewStack();
        modelView.pushMatrix().identity();
        //?} else {
        /^PoseStack modelView = RenderSystem.getModelViewStack();
        modelView.pushPose();
        modelView.setIdentity();
        ^///?}
        //? if <1.21.2
        //RenderSystem.applyModelViewMatrix();
        RenderSystem.backupProjectionMatrix();
        ImpostorAtlas.drawing(target);
        try {
            //? if >=1.21.2 {
            RenderSystem.setProjectionMatrix(ortho, ProjectionType.ORTHOGRAPHIC);
            //?} else {
            /^RenderSystem.setProjectionMatrix(ortho, VertexSorting.ORTHOGRAPHIC_Z);
            ^///?}
            // The world's light, as the game sets it for its entities: a sheet with normal maps is lit as
            // the figure would be in the world.
            boolean nether = minecraft.level != null && minecraft.level.effects().constantAmbientLight();
            //? if >=1.20.5 {
            if (nether) Lighting.setupNetherLevel();
            else Lighting.setupLevel();
            //?} else {
            /^if (nether) Lighting.setupNetherLevel(new Matrix4f());
            else Lighting.setupLevel(new Matrix4f());
            ^///?}
            target.bindWrite(true);
            try {
                // Not cleared: each tile drawn writes every texel it shows, and the others keep what they showed.
                drawing.accept(new fr.clixmods.livinghorizon.render.Sink(buffers));
            } finally {
                // Into the live texture even when the drawing threw: nothing of it is left for the game's next draw.
                buffers.endBatch();
            }
        } finally {
            ImpostorAtlas.drawing(null);
            RenderSystem.restoreProjectionMatrix();
            //? if >=1.20.5 {
            modelView.popMatrix();
            //?} else
            //modelView.popPose();
            //? if <1.21.2
            //RenderSystem.applyModelViewMatrix();
            minecraft.getMainRenderTarget().bindWrite(true);
            Lighting.setupFor3DItems();
            for (int unit = 0; unit < shaderTextures.length; unit++) RenderSystem.setShaderTexture(unit, shaderTextures[unit]);
        }
    }

    @Override
    public void write(AbstractTexture page, int level, int x, int y, int width, int height, int[] pixels) {
        IntBuffer strip = MemoryUtil.memAllocInt(pixels.length);
        strip.put(pixels).flip();
        page.bind();
        unpack();
        GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, level, x, y, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, strip);
        freeOnceRead(strip);
    }

    /^* Memory a texture was written from, and the fence placed right after that write. ^/
    private record Upload(long fence, java.nio.Buffer memory) {
    }

    /^* The writes the GPU may not be past yet, the oldest first. ^/
    private static final ArrayDeque<Upload> UPLOADS = new ArrayDeque<>();

    /^*
     * Frees the memory of the texture write just made, once the GPU is past it ({@link #beginFrame}).
     * Freed at once, AMD's driver still read it: it copies the pixels later, on a thread of its own,
     * and the page got whatever was written there since, the next mob's pictures most often.
     ^/
    private static void freeOnceRead(java.nio.Buffer memory) {
        UPLOADS.add(new Upload(GL32C.glFenceSync(GL32C.GL_SYNC_GPU_COMMANDS_COMPLETE, 0), memory));
    }

    @Override
    public void beginFrame() {
        Upload oldest;
        while ((oldest = UPLOADS.peek()) != null) {
            // No fence: the driver had no room for one. Nothing is left to ask, a frame later.
            if (oldest.fence != 0) {
                if (GL32C.glClientWaitSync(oldest.fence, 0, 0L) == GL32C.GL_TIMEOUT_EXPIRED) return;
                GL32C.glDeleteSync(oldest.fence);
            }
            MemoryUtil.memFree(oldest.memory);
            UPLOADS.remove();
        }
    }

    /^* What the game's own uploads may have left in the unpack state, reset to plain rows. ^/
    private static void unpack() {
        GlStateManager._pixelStore(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_PIXELS, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GlStateManager._pixelStore(GL11.GL_UNPACK_ALIGNMENT, 4);
    }
}
*///?}
