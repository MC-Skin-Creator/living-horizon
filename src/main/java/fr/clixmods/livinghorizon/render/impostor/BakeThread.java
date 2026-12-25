package fr.clixmods.livinghorizon.render.impostor;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.system.MemoryUtil;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.LinkedBlockingQueue;
//? if >=26.3 {
/*import org.lwjgl.sdl.SDLVideo;
*///?} else {
import org.lwjgl.glfw.GLFW;
//?}
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Matrix4f;
import java.util.List;

/**
 * Draws the replayed views of a figure on a thread of its own ({@link BakeReplay}), so that a
 * sheet costs the game's frame only its first view, drawn by the game to keep its vertices.
 *
 * <p>An OpenGL context of its own, sharing the game's textures, on a hidden window: the game's
 * renderer cannot be used off its thread, so the vertices are drawn by a shader of the mod's that
 * does what the game's entity shader does for a picture (the texture, the vertex colour, the two
 * lights, the cut-out). Only figures whose every piece is a plain entity, armour or item render
 * type are drawn here; one with a glint, glowing eyes or anything else is drawn as before. The
 * colours and depth come back to the game's thread ({@link #drain}), which places them.
 *
 * <p>On every version, with OpenGL: a hidden SDL window from 26.3, where the game's window is SDL's,
 * a hidden GLFW window before. With Vulkan (from 26.2), {@link VulkanBake} draws the same jobs. Off with
 * {@code debugBakeThread}; turned off for the session by any failure of its own, said in the log.
 *
 * <p>It ends before the game closes its window ({@link #stop}): a driver closed under a thread that
 * draws may wait for it for good.
 */
public final class BakeThread {
    private BakeThread() {
    }

    /**
     * The first of a graphics card's memory types ({@code types}, the properties of each) that a resource
     * may use ({@code allowed}, a bit each) with all of {@code needed}, and of {@code better} too if one has
     * them; -1 for none.
     */
    static int memoryType(int[] types, int allowed, int needed, int better) {
        int found = -1;
        for (int i = 0; i < types.length; i++) {
            if ((allowed & 1 << i) == 0 || (types[i] & needed) != needed) continue;
            if ((types[i] & better) == better) return i;
            if (found < 0) found = i;
        }
        return found;
    }

    /** How pixels of a piece meet those already drawn. */
    enum Blend { NONE, ALPHA, ADDITIVE }

    /**
     * How the thread draws one kind of render type the way the game's own shader for it would, in
     * a picture: its blending, whether the two lights shade it (glowing eyes and glints do not),
     * the alpha under which a pixel is dropped, and whether it hides what is drawn after it.
     * {@code skip}: drawn by the game with nothing to show in a picture (a shadow, an outline).
     */
    record Adapter(String name, Blend blend, boolean lit, float cutout, boolean depthWrite, boolean skip) {
        static final Adapter SOLID = new Adapter("solid", Blend.NONE, true, 0.1f, true, false);
        static final Adapter TRANSLUCENT = new Adapter("translucent", Blend.ALPHA, true, 0.1f, true, false);
        /** Glowing eyes (spiders, endermen, phantoms): added over the body, at full light. */
        static final Adapter EYES = new Adapter("eyes", Blend.ADDITIVE, false, 0f, false, false);
        /** An enchantment glint, a charged creeper's swirl: a still frame of it, added over the figure. */
        static final Adapter GLOW = new Adapter("glow", Blend.ADDITIVE, false, 0f, false, false);
        /** Emissive textures (Entity Texture Features' and the game's): blended, at full light. */
        static final Adapter EMISSIVE = new Adapter("emissive", Blend.ALPHA, false, 0.1f, true, false);
        static final Adapter SKIPPED = new Adapter("skipped", Blend.NONE, false, 0f, false, true);

        /**
         * Whether the game draws it at full light wherever the figure stands, in the dark too: it
         * goes into the picture's glow layer. Glints and swirls stay in the picture alone: added
         * over the whole figure, they are no part of it that glows.
         */
        boolean glows() {
            return this == EYES || this == EMISSIVE;
        }
    }

    /**
     * The adapter of a render type, from its pipeline's name: the game's families by what their
     * names hold, and any other mod's as a plain entity type, blended if it blends.
     */
    static Adapter adapter(RenderType type) {
        String location = name(type);
        if (location.contains("shadow") || location.contains("outline") || location.contains("lightning")
                || location.contains("leash") || location.contains("debug")) {
            return Adapter.SKIPPED;
        }
        if (location.contains("eyes")) return Adapter.EYES;
        if (location.contains("glint") || location.contains("energy") || location.contains("beam")) return Adapter.GLOW;
        if (location.contains("emissive")) return Adapter.EMISSIVE;
        return blends(type) ? Adapter.TRANSLUCENT : Adapter.SOLID;
    }

    /**
     * What a render type is called, which says its family: its pipeline's path from 1.21.5, the
     * render type's own name before (entity_cutout_no_cull, eyes...).
     */
    private static String name(RenderType type) {
        //? if >=26.4 {
        /*return type.nonOitPipeline.getLocation().getPath();
        *///?} elif >=1.21.10 {
        return type.pipeline().getLocation().getPath();
        //?} elif >=1.21.5 {
        /*return ((RenderType.CompositeRenderType) type).renderPipeline.getLocation().getPath();
        *///?} else
        /*return type.name;*/
    }

    /** Whether a render type blends what it draws over what is there. */
    private static boolean blends(RenderType type) {
        //? if >=26.1 {
        /*return type.hasBlending();
        *///?} elif >=1.21.10 {
        return type.pipeline().getBlendFunction().isPresent();
        //?} elif >=1.21.5 {
        /*return ((RenderType.CompositeRenderType) type).renderPipeline.getBlendFunction().isPresent();
        *///?} else
        /*return type.name.contains("translucent");*/
    }

    /** One piece to draw: its texture (an OpenGL name, or a Vulkan image view), how, and its vertices. */
    record Piece(BakeReplay.Mesh mesh, long texture, Adapter adapter) {
    }

    /**
     * A texture a job draws with Vulkan: the game's view of it, and the image view of the mod's own
     * the thread reads it through, which lives until {@code release}, whatever the game closes
     * ({@code VulkanBake.hold}). Made and released on the game's thread.
     */
    record Held(Object view, long handle, Runnable release) {
    }

    /**
     * Every view of a figure to draw, the textures held for it, and where its pictures go: its
     * {@code views}, then, for one with glowing parts, each again with everything else black
     * ({@code moves} twice as long).
     */
    record Job(List<Piece> pieces, List<Held> held, Matrix4f[] moves, int views, int width, int height, int render, int columns,
                       boolean depth, Vector3f light0, Vector3f light1, BakeBackend.ReadBack readBack) {
    }

    /** {@code moves}, then the same again in the cells that follow theirs, for the glow layer's views. */
    static Matrix4f[] withGlow(Matrix4f[] moves, int columns, int render) {
        int views = moves.length;
        Matrix4f[] both = java.util.Arrays.copyOf(moves, 2 * views);
        for (int view = 0; view < views; view++) {
            int cell = views + view;
            both[cell] = new Matrix4f().translation((cell % columns - view % columns) * render,
                    (cell / columns - view / columns) * render, 0f).mul(moves[view]);
        }
        return both;
    }

    static final LinkedBlockingQueue<Job> JOBS = new LinkedBlockingQueue<>();
    static final ConcurrentLinkedQueue<Runnable> DONE = new ConcurrentLinkedQueue<>();
    /** Set once the thread takes no more figures: it failed, or the game is closing. */
    private static volatile boolean broken;
    private static boolean started;
    private static long window, context;
    /** The thread, OpenGL's or Vulkan's; null until a figure was asked of it. */
    private static @org.jspecify.annotations.Nullable Thread thread;
    /** Queued by {@link #stop}: the thread ends when it takes it. */
    static final Job END = new Job(List.of(), List.of(), new Matrix4f[0], 0, 0, 0, 0, 0, false, new Vector3f(), new Vector3f(), null);
    /** How long the game waits for the figure being drawn as it closes: far longer than one takes. */
    private static final long STOP_MILLIS = 5000;

    /** Every figure still waiting is asked for again, or forgotten as the game closes. */
    static void giveUp() {
        Job left;
        while ((left = JOBS.poll()) != null) {
            if (left != END) finish(left, null, null);
        }
    }

    /** What draws the jobs, called on the thread alone: a context of the mod's, or {@link VulkanBake}. */
    interface Painter {
        /** Once, before the first job. */
        void setUp();

        void draw(Job job) throws InterruptedException;

        /** As the thread ends, whatever ended it. */
        default void release() {
        }
    }

    /** Starts the thread, which draws what is queued until {@link #END}, or a failure. */
    static void launch(String name, Painter painter) {
        thread = new Thread(() -> run(painter), name);
        thread.setDaemon(true);
        thread.start();
    }

    private static void run(Painter painter) {
        try {
            painter.setUp();
            Job job;
            while ((job = JOBS.take()) != END) draw(painter, job);
        } catch (Throwable e) {
            off("the picture thread failed", e);
            giveUp();
        } finally {
            painter.release();
        }
    }

    /** One that fails is asked for again, and drawn on the game's thread. */
    private static void draw(Painter painter, Job job) throws InterruptedException {
        try {
            painter.draw(job);
        } catch (Throwable e) {
            finish(job, null, null);
            throw e;
        }
    }

    /**
     * Ends the thread, on the game's thread as the game closes, before anything of the graphics
     * is destroyed: no figure is taken any more, those waiting are given up, and the one being
     * drawn is waited for, a few seconds at most. A window closed under the thread froze the game
     * for good: the driver waited for its own threads, which waited for a figure being read back.
     */
    public static void stop() {
        stop(STOP_MILLIS);
    }

    static void stop(long millis) {
        broken = true;
        if (thread == null) return;
        giveUp();
        JOBS.add(END);
        long until = System.nanoTime() + millis * 1_000_000L;
        try {
            // With Vulkan the figure being drawn may wait for this thread to submit it.
            do {
                drain();
                thread.join(1);
            } while (thread.isAlive() && System.nanoTime() < until);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        drain();
        if (thread.isAlive()) LivingHorizonClient.LOGGER.warn("The picture thread is still drawing as the game closes");
    }

    /** Places what the thread has drawn: on the game's thread, once a frame. */
    public static void drain() {
        //? if >=26.2 {
        /*VulkanBake.submitReady();
        *///?}
        Runnable done;
        while ((done = DONE.poll()) != null) done.run();
    }

    /**
     * Hands a job's pictures to the game's thread, null for a figure to ask for again, and gives
     * back the textures held for it: every job ends here, drawn or not.
     */
    static void finish(Job job, int @org.jspecify.annotations.Nullable [][] pictures,
                       float @org.jspecify.annotations.Nullable [][] depths) {
        DONE.add(() -> {
            job.held.forEach(held -> held.release.run());
            job.readBack.done(pictures, depths, null);
        });
    }

    /**
     * Whether the thread draws figures, their depth included, where the game has no OpenGL (Vulkan,
     * from 26.2): until it failed once, or is turned off.
     */
    static boolean drawsWithoutOpenGl() {
        //? if >=26.2 {
        /*return FarConfig.get().debugBakeThread && !broken;
        *///?} else
        return false;
    }

    /** Figures waiting for the thread. */
    public static int waiting() {
        return JOBS.size();
    }

    /**
     * Hands every view of a figure to the thread: true when it took them, the views then coming
     * back through {@code readBack}; false to draw them on the game's thread.
     */
    static boolean submit(List<BakeReplay.Mesh> meshes, Matrix4f[] moves, int width, int height, int render, int columns,
                          boolean depth, boolean even, BakeBackend.ReadBack readBack) {
        if (!FarConfig.get().debugBakeThread || broken || !start()) return false;
        boolean vulkan = !fr.clixmods.livinghorizon.render.DepthFar.openGl();
        List<Piece> pieces = new ArrayList<>(meshes.size());
        Map<Object, Held> held = new IdentityHashMap<>();
        if (!pieces(meshes, pieces, held)) {
            held.values().forEach(texture -> texture.release.run());
            return false;
        }
        taken++;
        // Opaque pieces first, then blended, then added: the order the game draws its phases in.
        pieces.sort((a, b) -> Integer.compare(a.adapter.blend().ordinal(), b.adapter.blend().ordinal()));
        // What the game drew with the textures is there for the other context to read.
        if (!vulkan) GL33C.glFlush();
        Vector3f light0 = new Vector3f(even ? ImpostorAtlas.EVEN_0 : ImpostorAtlas.LIGHT_0);
        Vector3f light1 = new Vector3f(even ? ImpostorAtlas.EVEN_1 : ImpostorAtlas.LIGHT_1);
        int views = moves.length;
        if (pieces.stream().anyMatch(piece -> piece.adapter.glows())) {
            moves = withGlow(moves, columns, render);
            height = (moves.length + columns - 1) / columns * render;
        }
        JOBS.add(new Job(pieces, List.copyOf(held.values()), moves, views, width, height, render, columns, depth, light0, light1, readBack));
        return true;
    }

    /**
     * The pieces of a figure the thread draws, and the textures held for them with Vulkan, by the
     * game's view; false for a figure the game draws, one of its pieces being out of the thread's reach.
     */
    private static boolean pieces(List<BakeReplay.Mesh> meshes, List<Piece> pieces, Map<Object, Held> held) {
        for (BakeReplay.Mesh mesh : meshes) {
            if (mesh.count == 0) continue;
            Adapter adapter = adapter(mesh.type);
            if (adapter.skip()) continue;
            long texture = mesh.uv && mesh.count % 4 == 0 ? texture(mesh.type, held) : 0L;
            if (texture == 0L) {
                leftOut(mesh.type, !mesh.uv ? "no texture coordinates" : mesh.count % 4 != 0 ? "not quads" : "its texture not found");
                return false;
            }
            used(mesh.type, adapter);
            pieces.add(new Piece(mesh, texture, adapter));
        }
        return !pieces.isEmpty();
    }

    /** Figures the thread took, and render types that kept a figure on the game's thread, said once each. */
    private static int taken;
    private static final java.util.Set<String> LEFT_OUT = new java.util.HashSet<>();

    /** How many figures the thread has taken: for the game tests. */
    public static int taken() {
        return taken;
    }

    /**
     * Whether an SDL window is the thread's own hidden one: the game takes every window's events as
     * its own window's ({@code WindowEventMixin}), and this one's size (1×1) made the game 1×1.
     */
    public static boolean ownsWindow(long handle) {
        return handle != 0 && handle == window;
    }

    private static void leftOut(RenderType type, String why) {
        String name = name(type) + " (" + type + ")";
        if (LEFT_OUT.add(name)) {
            LivingHorizonClient.LOGGER.info("Simplified images with {} are drawn on the game's thread: {}", name, why);
        }
    }

    /** Render types drawn by the thread, said once each with their adapter, for other mods' figures. */
    private static final java.util.Set<String> USED = new java.util.HashSet<>();

    private static void used(RenderType type, Adapter adapter) {
        String name = name(type);
        if (USED.add(name)) LivingHorizonClient.LOGGER.debug("Simplified images: {} drawn by the picture thread as {}", name, adapter.name());
    }

    //? if >=26.1 {
    /*/^* Where each render type's first texture is: never the texture itself, which the game makes again. ^/
    private static final Map<RenderType, Identifier> LOCATIONS = new HashMap<>();
    private static Field state, textures;
    private static Method location;

    /^* Where a render type's first texture is; null for none. ^/
    private static @org.jspecify.annotations.Nullable Identifier location(RenderType type) throws ReflectiveOperationException {
        Identifier known = LOCATIONS.get(type);
        if (known != null) return known;
        // From 26.1 the game is not obfuscated: its fields found by their names.
        if (state == null) {
            state = RenderType.class.getDeclaredField("state");
            state.setAccessible(true);
        }
        Object setup = state.get(type);
        if (textures == null) {
            textures = setup.getClass().getDeclaredField("textures");
            textures.setAccessible(true);
        }
        Object binding = ((Map<?, ?>) textures.get(setup)).get("Sampler0");
        if (binding == null) return null;
        if (location == null) {
            location = binding.getClass().getDeclaredMethod("location");
            location.setAccessible(true);
        }
        Identifier found = (Identifier) location.invoke(binding);
        LOCATIONS.put(type, found);
        return found;
    }
    *///?}

    /**
     * A render type's first texture as it is now: its OpenGL name, or with Vulkan the image view
     * held for the job; 0 for none known. Asked of the game every time: a texture made again (a
     * resource pack changed, a skin replaced) has another, and the old one is destroyed.
     */
    private static long texture(RenderType type, Map<Object, Held> held) {
        long id = 0;
        try {
            //? if >=26.1 {
            /*Identifier location = location(type);
            if (location != null) id = handle(location, held);
            *///?} elif >=1.21.11 {
            // The render type's setup, opened by the access widener: obfuscated, reflection cannot find it.
            net.minecraft.client.renderer.rendertype.RenderSetup.TextureAndSampler bound = type.state.getTextures().get("Sampler0");
            if (bound != null && bound.textureView().texture() instanceof com.mojang.blaze3d.opengl.GlTexture gl) id = gl.glId();
            //?} else {
            /*if (type instanceof RenderType.CompositeRenderType composite) {
                java.util.Optional<?> first = ((fr.clixmods.livinghorizon.mixin.TextureStateAccessor) composite.state.textureState)
                        .livinghorizon$cutoutTexture();
                if (first.isPresent()) id = glName((Identifier) first.get());
            }
            *///?}
        } catch (Exception e) {
            id = 0;
        }
        return id;
    }

    //? if >=26.1 {
    /*/^* A texture of the game's by its location: its OpenGL name, or with Vulkan the image view held of it. ^/
    private static long handle(Identifier location, Map<Object, Held> held) {
        //? if >=26.2 {
        /^if (!fr.clixmods.livinghorizon.render.DepthFar.openGl()) {
            Object view = VulkanBake.view(location);
            return view == null ? 0L : held.computeIfAbsent(view, VulkanBake::hold).handle();
        }
        ^///?}
        return glName(location);
    }
    *///?}

    /** The OpenGL name of a texture of the game's, by its location; 0 for one with none. */
    private static int glName(Identifier location) {
        // From 26.4 the texture manager hands out a texture's view and sampler alone.
        //? if >=26.4 {
        /*var texture = Minecraft.getInstance().getTextureManager().getTexture(location).textureView().texture();
        return texture instanceof com.mojang.blaze3d.opengl.GlTexture gl ? gl.glId() : 0;
        *///?} elif >=1.21.5 {
        AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(location);
        return texture.getTexture() instanceof com.mojang.blaze3d.opengl.GlTexture gl ? gl.glId() : 0;
        //?} else {
        /*AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(location);
        return texture.getId();
        *///?}
    }

    /** The context and its thread, made once, on the game's thread, which holds the game's context. */
    private static boolean start() {
        if (started) return !broken;
        started = true;
        //? if >=26.2 {
        /*if (!fr.clixmods.livinghorizon.render.DepthFar.openGl()) {
            try {
                VulkanBake.start();
                return true;
            } catch (Throwable e) {
                return off("the Vulkan thread could not start", e);
            }
        }
        *///?}
        try {
            //? if >=26.3 {
            /*long mainWindow = SDLVideo.SDL_GL_GetCurrentWindow(), mainContext = SDLVideo.SDL_GL_GetCurrentContext();
            if (mainWindow == 0 || mainContext == 0) return off("the game draws without OpenGL", null);
            // The attributes the game asks for its own context: OpenGL 3.3 core.
            SDLVideo.SDL_GL_SetAttribute(SDLVideo.SDL_GL_CONTEXT_MAJOR_VERSION, 3);
            SDLVideo.SDL_GL_SetAttribute(SDLVideo.SDL_GL_CONTEXT_MINOR_VERSION, 3);
            SDLVideo.SDL_GL_SetAttribute(SDLVideo.SDL_GL_CONTEXT_PROFILE_MASK, SDLVideo.SDL_GL_CONTEXT_PROFILE_CORE);
            SDLVideo.SDL_GL_SetAttribute(SDLVideo.SDL_GL_SHARE_WITH_CURRENT_CONTEXT, 1);
            window = SDLVideo.SDL_CreateWindow("Living Horizon pictures", 1, 1,
                    SDLVideo.SDL_WINDOW_OPENGL | SDLVideo.SDL_WINDOW_HIDDEN);
            // Made on this thread, whose current context is the game's, the one it shares with: SDL's
            // own function, past the Java method, which Ixeris hands to the main thread, where no
            // context is current, and the textures were not shared (the pictures read red). Not on
            // macOS, whose windows take their contexts on the main thread only; the first job finds
            // an unshared context there ({@code shares}).
            boolean direct = org.lwjgl.system.Platform.get() != org.lwjgl.system.Platform.MACOSX;
            context = window == 0 ? 0 : direct ? org.lwjgl.system.JNI.invokePP(window, SDLVideo.Functions.GL_CreateContext)
                    : SDLVideo.SDL_GL_CreateContext(window);
            SDLVideo.SDL_GL_SetAttribute(SDLVideo.SDL_GL_SHARE_WITH_CURRENT_CONTEXT, 0);
            // Making the new context changed the game's thread's: given back at once.
            SDLVideo.SDL_GL_MakeCurrent(mainWindow, mainContext);
            if (context == 0) return off("no shared context: " + org.lwjgl.sdl.SDLError.SDL_GetError(), null);
            *///?} else {
            // Before 26.3 the game's window is GLFW's: a hidden one beside it, its context sharing the
            // game's textures, OpenGL 3.3 core (forward compatible, as macOS wants).
            long mainWindow = GLFW.glfwGetCurrentContext();
            if (mainWindow == 0) return off("the game draws without OpenGL", null);
            GLFW.glfwDefaultWindowHints();
            GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
            GLFW.glfwWindowHint(GLFW.GLFW_CLIENT_API, GLFW.GLFW_OPENGL_API);
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 3);
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 3);
            GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE);
            GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT, GLFW.GLFW_TRUE);
            window = GLFW.glfwCreateWindow(1, 1, "Living Horizon pictures", 0L, mainWindow);
            // The hints are the library's own: put back as they were for any window made after.
            GLFW.glfwDefaultWindowHints();
            // GLFW leaves the game's context current; said again in case a driver did not.
            GLFW.glfwMakeContextCurrent(mainWindow);
            context = window;
            if (window == 0) return off("no shared context could be made", null);
            //?}
            launch("Living Horizon picture drawing", new SharedContext());
            return true;
        } catch (Throwable e) {
            return off("it could not start", e);
        }
    }

    static boolean off(String why, @org.jspecify.annotations.Nullable Throwable error) {
        broken = true;
        LivingHorizonClient.LOGGER.warn("Simplified images are drawn on the game's thread: {}", why, error);
        return false;
    }

    // --- On the thread -----------------------------------------------------------------------

    private static int program, vertexArray, vertexBuffer, sampler, framebuffer, colour, depthTexture;
    private static int fbWidth, fbHeight, projection, light0, light1, lit, cutout, opaque;
    /** Bytes the vertex buffer was last given. */
    private static long vertexBytes;
    /** Bytes of video memory the thread's target and vertex buffer take, read on the render thread. */
    private static volatile long held;

    /**
     * Bytes of video memory the thread holds: its target (a colour and a depth texture, the size
     * of the last job) and its vertex buffer, with Vulkan its read-back buffer too. Kept once made:
     * the thread never gives them back.
     */
    static long memory() {
        //? if >=26.2 {
        /*return held + VulkanBake.memory();
        *///?} else
        return held;
    }

    /** Draws with the context that shares the game's textures. */
    private static final class SharedContext implements Painter {
        @Override
        public void setUp() {
            //? if >=26.3 {
            /*if (!SDLVideo.SDL_GL_MakeCurrent(window, context)) {
                throw new IllegalStateException("the shared context could not be made current");
            }
            *///?} else
            GLFW.glfwMakeContextCurrent(window);
            GL.createCapabilities();
            BakeThread.setUp();
        }

        @Override
        public void draw(Job job) {
            BakeThread.draw(job);
        }

        /** Let go by the thread: the game destroys it with its own window's. */
        @Override
        public void release() {
            GL.setCapabilities(null);
            //? if >=26.3 {
            /*SDLVideo.SDL_GL_MakeCurrent(window, 0L);
            *///?} else
            GLFW.glfwMakeContextCurrent(0L);
        }
    }

    private static final String VERTEX = """
            #version 330 core
            layout(location = 0) in vec3 Position;
            layout(location = 1) in vec2 UV0;
            layout(location = 2) in vec4 Color;
            layout(location = 3) in vec3 Normal;
            uniform mat4 Projection;
            uniform vec3 Light0;
            uniform vec3 Light1;
            uniform int Lit;
            out vec2 uv;
            out vec4 colour;
            void main() {
                gl_Position = Projection * vec4(Position, 1.0);
                uv = UV0;
                // The game's minecraft_mix_light; none for what glows.
                float light = Lit == 0 ? 1.0
                        : min(1.0, (max(0.0, dot(Light0, Normal)) + max(0.0, dot(Light1, Normal))) * 0.6 + 0.4);
                colour = vec4(Color.rgb * light, Color.a);
            }
            """;

    private static final String FRAGMENT = """
            #version 330 core
            uniform sampler2D Sampler0;
            uniform float Cutout;
            uniform int Opaque;
            in vec2 uv;
            in vec4 colour;
            out vec4 fragColor;
            void main() {
                vec4 c = texture(Sampler0, uv) * colour;
                if (c.a < Cutout) discard;
                // Drawn unblended: kept with its colour times its alpha, as what is blended over the
                // empty picture is, since the views are straightened as they are read (ImpostorPixels.straighten).
                fragColor = Opaque == 1 ? vec4(c.rgb * c.a, c.a) : c;
            }
            """;

    private static void setUp() {
        int vertex = shader(GL33C.GL_VERTEX_SHADER, VERTEX), fragment = shader(GL33C.GL_FRAGMENT_SHADER, FRAGMENT);
        program = GL33C.glCreateProgram();
        GL33C.glAttachShader(program, vertex);
        GL33C.glAttachShader(program, fragment);
        GL33C.glLinkProgram(program);
        if (GL33C.glGetProgrami(program, GL33C.GL_LINK_STATUS) == 0) {
            throw new IllegalStateException("link: " + GL33C.glGetProgramInfoLog(program));
        }
        projection = GL33C.glGetUniformLocation(program, "Projection");
        light0 = GL33C.glGetUniformLocation(program, "Light0");
        light1 = GL33C.glGetUniformLocation(program, "Light1");
        lit = GL33C.glGetUniformLocation(program, "Lit");
        cutout = GL33C.glGetUniformLocation(program, "Cutout");
        opaque = GL33C.glGetUniformLocation(program, "Opaque");
        GL33C.glUseProgram(program);
        GL33C.glUniform1i(GL33C.glGetUniformLocation(program, "Sampler0"), 0);
        vertexArray = GL33C.glGenVertexArrays();
        vertexBuffer = GL33C.glGenBuffers();
        GL33C.glBindVertexArray(vertexArray);
        GL33C.glBindBuffer(GL33C.GL_ARRAY_BUFFER, vertexBuffer);
        int stride = FLOATS * Float.BYTES;
        GL33C.glVertexAttribPointer(0, 3, GL33C.GL_FLOAT, false, stride, 0);
        GL33C.glVertexAttribPointer(1, 2, GL33C.GL_FLOAT, false, stride, 3L * Float.BYTES);
        GL33C.glVertexAttribPointer(2, 4, GL33C.GL_FLOAT, false, stride, 5L * Float.BYTES);
        GL33C.glVertexAttribPointer(3, 3, GL33C.GL_FLOAT, false, stride, 9L * Float.BYTES);
        for (int i = 0; i < 4; i++) GL33C.glEnableVertexAttribArray(i);
        // The pixels of the textures as they are: the game's own sampler state is not shared.
        sampler = GL33C.glGenSamplers();
        GL33C.glSamplerParameteri(sampler, GL33C.GL_TEXTURE_MIN_FILTER, GL33C.GL_NEAREST);
        GL33C.glSamplerParameteri(sampler, GL33C.GL_TEXTURE_MAG_FILTER, GL33C.GL_NEAREST);
        GL33C.glSamplerParameteri(sampler, GL33C.GL_TEXTURE_WRAP_S, GL33C.GL_REPEAT);
        GL33C.glSamplerParameteri(sampler, GL33C.GL_TEXTURE_WRAP_T, GL33C.GL_REPEAT);
        framebuffer = GL33C.glGenFramebuffers();
    }

    private static int shader(int kind, String source) {
        int shader = GL33C.glCreateShader(kind);
        GL33C.glShaderSource(shader, source);
        GL33C.glCompileShader(shader);
        if (GL33C.glGetShaderi(shader, GL33C.GL_COMPILE_STATUS) == 0) {
            throw new IllegalStateException("compile: " + GL33C.glGetShaderInfoLog(shader));
        }
        return shader;
    }

    /** Floats a vertex takes: position, texture, colour, normal. */
    static final int FLOATS = 12;

    /** A colour and a depth texture as large as the job's cells, attached to the framebuffer. */
    private static void target(int width, int height) {
        if (width == fbWidth && height == fbHeight) return;
        if (colour != 0) GL33C.glDeleteTextures(colour);
        if (depthTexture != 0) GL33C.glDeleteTextures(depthTexture);
        colour = GL33C.glGenTextures();
        GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, colour);
        GL33C.glTexImage2D(GL33C.GL_TEXTURE_2D, 0, GL33C.GL_RGBA8, width, height, 0, GL33C.GL_RGBA, GL33C.GL_UNSIGNED_BYTE, (java.nio.ByteBuffer) null);
        depthTexture = GL33C.glGenTextures();
        GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, depthTexture);
        GL33C.glTexImage2D(GL33C.GL_TEXTURE_2D, 0, GL33C.GL_DEPTH_COMPONENT32F, width, height, 0, GL33C.GL_DEPTH_COMPONENT,
                GL33C.GL_FLOAT, (java.nio.ByteBuffer) null);
        GL33C.glBindFramebuffer(GL33C.GL_FRAMEBUFFER, framebuffer);
        GL33C.glFramebufferTexture2D(GL33C.GL_FRAMEBUFFER, GL33C.GL_COLOR_ATTACHMENT0, GL33C.GL_TEXTURE_2D, colour, 0);
        GL33C.glFramebufferTexture2D(GL33C.GL_FRAMEBUFFER, GL33C.GL_DEPTH_ATTACHMENT, GL33C.GL_TEXTURE_2D, depthTexture, 0);
        if (GL33C.glCheckFramebufferStatus(GL33C.GL_FRAMEBUFFER) != GL33C.GL_FRAMEBUFFER_COMPLETE) {
            throw new IllegalStateException("framebuffer incomplete");
        }
        fbWidth = width;
        fbHeight = height;
        held = (long) width * height * 2 * ImpostorAtlas.PIXEL_BYTES + vertexBytes;
    }

    /** Whether the context was found to share the game's textures, looked at on the first job. */
    private static boolean shares;

    private static void draw(Job job) {
        int width = job.width, height = job.height, render = job.render, views = job.moves.length;
        // Before the thread makes a texture of its own: one of the game's is a texture here only in a
        // context that shares them. Unshared, the last texture bound (its depth) was read, all red.
        if (!shares) {
            for (Piece piece : job.pieces) {
                if (!GL33C.glIsTexture((int) piece.texture)) throw new IllegalStateException("its context does not share the game's textures");
            }
            shares = true;
        }
        target(width, height);
        GL33C.glBindFramebuffer(GL33C.GL_FRAMEBUFFER, framebuffer);
        GL33C.glViewport(0, 0, width, height);
        GL33C.glClearColor(0f, 0f, 0f, 0f);
        GL33C.glClearDepth(1.0);
        GL33C.glDepthMask(true);
        GL33C.glClear(GL33C.GL_COLOR_BUFFER_BIT | GL33C.GL_DEPTH_BUFFER_BIT);
        GL33C.glEnable(GL33C.GL_DEPTH_TEST);
        GL33C.glDepthFunc(GL33C.GL_LEQUAL);
        GL33C.glDisable(GL33C.GL_CULL_FACE);
        GL33C.glUseProgram(program);
        float[] matrix = new Matrix4f().setOrtho(0f, width, height, 0f, -1000f, 1000f).get(new float[16]);
        GL33C.glUniformMatrix4fv(projection, false, matrix);
        GL33C.glUniform3f(light0, job.light0.x, job.light0.y, job.light0.z);
        GL33C.glUniform3f(light1, job.light1.x, job.light1.y, job.light1.z);
        GL33C.glActiveTexture(GL33C.GL_TEXTURE0);
        GL33C.glBindSampler(0, sampler);
        GL33C.glBindVertexArray(vertexArray);
        GL33C.glBindBuffer(GL33C.GL_ARRAY_BUFFER, vertexBuffer);
        for (Piece piece : job.pieces) {
            Adapter adapter = piece.adapter;
            switch (adapter.blend()) {
                case NONE -> GL33C.glDisable(GL33C.GL_BLEND);
                case ALPHA -> {
                    GL33C.glEnable(GL33C.GL_BLEND);
                    GL33C.glBlendFuncSeparate(GL33C.GL_SRC_ALPHA, GL33C.GL_ONE_MINUS_SRC_ALPHA, GL33C.GL_ONE, GL33C.GL_ONE_MINUS_SRC_ALPHA);
                }
                case ADDITIVE -> {
                    // Added to the figure's colour, never to the empty pixels round it.
                    GL33C.glEnable(GL33C.GL_BLEND);
                    GL33C.glBlendFuncSeparate(GL33C.GL_ONE, GL33C.GL_ONE, GL33C.GL_ZERO, GL33C.GL_ONE);
                }
            }
            GL33C.glDepthMask(adapter.depthWrite());
            GL33C.glUniform1i(lit, adapter.lit() ? 1 : 0);
            GL33C.glUniform1f(cutout, adapter.cutout());
            GL33C.glUniform1i(opaque, adapter.blend() == Blend.NONE ? 1 : 0);
            GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, (int) piece.texture);
            FloatBuffer data = vertices(piece, job);
            try {
                GL33C.glBufferData(GL33C.GL_ARRAY_BUFFER, data, GL33C.GL_STREAM_DRAW);
                vertexBytes = (long) data.limit() * Float.BYTES;
                held = (long) fbWidth * fbHeight * 2 * ImpostorAtlas.PIXEL_BYTES + vertexBytes;
                GL33C.glDrawArrays(GL33C.GL_TRIANGLES, 0, data.limit() / FLOATS);
            } finally {
                MemoryUtil.memFree(data);
            }
        }
        GL33C.glDisable(GL33C.GL_BLEND);
        GL33C.glDepthMask(true);
        IntBuffer pixels = MemoryUtil.memAllocInt(width * height);
        FloatBuffer depth = job.depth ? MemoryUtil.memAllocFloat(width * height) : null;
        try {
            GL33C.glPixelStorei(GL33C.GL_PACK_ALIGNMENT, 4);
            GL33C.glReadPixels(0, 0, width, height, GL33C.GL_RGBA, GL33C.GL_UNSIGNED_BYTE, pixels);
            if (depth != null) GL33C.glReadPixels(0, 0, width, height, GL33C.GL_DEPTH_COMPONENT, GL33C.GL_FLOAT, depth);
            int[][] pictures = new int[views][];
            float[][] depths = depth == null ? null : new float[job.views][];
            for (int view = 0; view < views; view++) {
                int left = view % job.columns * render, bottom = height - (view / job.columns + 1) * render;
                int[] picture = pictures[view] = new int[render * render];
                for (int row = 0; row < render; row++) pixels.get((bottom + row) * width + left, picture, row * render, render);
                if (depths != null && view < job.views) {
                    float[] cell = new float[render * render];
                    for (int row = 0; row < render; row++) depth.get((bottom + row) * width + left, cell, row * render, render);
                    depths[view] = ImpostorPixels.heights(cell, false);
                }
            }
            finish(job, pictures, depths);
        } finally {
            MemoryUtil.memFree(pixels);
            if (depth != null) MemoryUtil.memFree(depth);
        }
    }

    /**
     * A piece's quads as triangles, in every view, moved where each has it; black in the views of
     * the glow layer unless it glows, so that it still hides what is behind it.
     */
    static FloatBuffer vertices(Piece piece, Job job) {
        BakeReplay.Mesh mesh = piece.mesh;
        Matrix4f[] moves = job.moves;
        int quads = mesh.count / 4;
        FloatBuffer out = MemoryUtil.memAllocFloat(quads * 6 * FLOATS * moves.length);
        Vector3f point = new Vector3f(), normal = new Vector3f();
        int[] order = {0, 1, 2, 0, 2, 3};
        for (int view = 0; view < moves.length; view++) {
            Matrix4f move = moves[view];
            boolean black = view >= job.views && !piece.adapter.glows();
            Matrix3f turn = new Matrix3f(move).normal();
            for (int quad = 0; quad < quads; quad++) {
                for (int corner : order) {
                    int i = quad * 4 + corner;
                    point.set(mesh.positions[3 * i], mesh.positions[3 * i + 1], mesh.positions[3 * i + 2]);
                    move.transformPosition(point);
                    out.put(point.x).put(point.y).put(point.z);
                    out.put(mesh.uvs[2 * i]).put(mesh.uvs[2 * i + 1]);
                    int argb = mesh.color ? mesh.colors[i] : 0xFFFFFFFF;
                    if (black) argb &= 0xFF000000;
                    out.put((argb >> 16 & 0xFF) / 255f).put((argb >> 8 & 0xFF) / 255f).put((argb & 0xFF) / 255f)
                            .put((argb >>> 24) / 255f);
                    if (mesh.normal) {
                        normal.set(mesh.normals[3 * i], mesh.normals[3 * i + 1], mesh.normals[3 * i + 2]);
                        turn.transform(normal);
                        if (normal.lengthSquared() > 1e-8f) normal.normalize();
                    } else {
                        normal.set(0f, 1f, 0f);
                    }
                    out.put(normal.x).put(normal.y).put(normal.z);
                }
            }
        }
        return out.flip();
    }
}
