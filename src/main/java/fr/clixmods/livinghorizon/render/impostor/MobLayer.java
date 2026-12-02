package fr.clixmods.livinghorizon.render.impostor;

//? if >=26.3 {
/*import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.compat.FarDepth;
import fr.clixmods.livinghorizon.render.DepthFar;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.system.MemoryUtil;
import java.nio.FloatBuffer;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;

/^*
 * Experimental ({@code debugMobLayer}): the simplified images of distant figures drawn on the
 * picture thread ({@link BakeThread}) into a layer of their own, colour and depth, which
 * {@code compat.MobLayerPaste} pastes into the game's image in one full-screen pass, tested
 * against the world's depth. The game's frame only collects the quads; the layer it pastes is the
 * one the thread finished last, a frame behind. Shader packs do not light it.
 ^/
public final class MobLayer {
    /^* x, y, z from the camera, u, v, brightness: one vertex. ^/
    private static final int FLOATS = 6;
    private static float[][] byPage = new float[0][];
    private static int[] used = new int[0];
    private static final AtomicBoolean BUSY = new AtomicBoolean();
    private static volatile boolean failed;

    /^* A layer the thread drew: its colour and depth textures, and the fence that says it is done. ^/
    public record Layer(int colour, int depth, long fence, int width, int height) {
    }

    private static volatile Layer ready;

    private MobLayer() {
    }

    public static boolean active() {
        return FarConfig.get().debugMobLayer && !failed && DepthFar.openGl();
    }

    /^* The layer to paste this frame, or null. ^/
    public static Layer ready() {
        return ready;
    }

    public static void fail(Throwable error) {
        if (failed) return;
        failed = true;
        ready = null;
        LivingHorizonClient.LOGGER.warn("The picture layer failed: the simplified images are drawn by the game again", error);
    }

    static void begin() {
        Arrays.fill(used, 0);
    }

    /^* One billboard's quad, at {@code x, y, z} from the camera, its corners and texture as {@code ImpostorRenderer} works them out. ^/
    static void quad(int page, double x, double y, double z, float[] corners, float[] uv, int light) {
        if (page >= byPage.length) {
            byPage = Arrays.copyOf(byPage, page + 1);
            used = Arrays.copyOf(used, page + 1);
        }
        float[] data = byPage[page];
        if (data == null || used[page] + 6 * FLOATS > data.length) {
            data = byPage[page] = Arrays.copyOf(data == null ? new float[0] : data, Math.max(6 * FLOATS * 64, used[page] * 2 + 6 * FLOATS));
        }
        // The light where the figure stands, as the lightmap would give it in daylight: a first approximation.
        int block = light >> 4 & 15, sky = light >> 20 & 15;
        float bright = 0.2f + 0.8f * Math.max(block, sky) / 15f;
        // Two triangles: bottom left, bottom right, top right; top right, top left, bottom left.
        int[] order = {0, 1, 2, 2, 3, 0};
        int at = used[page];
        for (int corner : order) {
            data[at++] = (float) x + corners[corner * 3];
            data[at++] = (float) y + corners[corner * 3 + 1];
            data[at++] = (float) z + corners[corner * 3 + 2];
            data[at++] = corner == 0 || corner == 3 ? uv[0] : uv[1];
            data[at++] = corner < 2 ? uv[3] : uv[2];
            data[at++] = bright;
        }
        used[page] = at;
    }

    /^* Hands this frame's quads to the thread, unless it is still drawing the last ones. ^/
    static void end() {
        boolean any = false;
        for (int count : used) any |= count > 0;
        if (!any) {
            ready = null;
            return;
        }
        if (BUSY.get() || pending != null) return;
        Minecraft minecraft = Minecraft.getInstance();
        int pages = 0;
        for (int count : used) if (count > 0) pages++;
        int[] textures = new int[pages];
        float[][] data = new float[pages][];
        int i = 0;
        for (int page = 0; page < used.length; page++) {
            if (used[page] == 0) continue;
            textures[i] = BakeThread.texture(ImpostorAtlas.type(page));
            data[i++] = Arrays.copyOf(byPage[page], used[page]);
        }
        pending = new Frame(new Matrix4f(FarDepth.viewProjection()), minecraft.getMainRenderTarget().width,
                minecraft.getMainRenderTarget().height, textures, data);
    }

    /^* This frame's figures, waiting for the world's depth ({@link #post}). ^/
    private static Frame pending;

    /^* Whether this frame's figures wait for the world's depth: {@code MobLayerPaste} copies it then. ^/
    public static boolean waiting() {
        return pending != null;
    }

    /^*
     * Hands this frame's figures to the thread with the world's depth, as distances from the camera
     * in {@code scene}, copied before {@code copied} was signalled: each pixel behind it is left out.
     ^/
    public static void post(int scene, long copied) {
        Frame frame = pending;
        pending = null;
        if (frame == null) return;
        BUSY.set(true);
        // What the game uploaded to the pages, and the copy, are there for the other context to read.
        GL33C.glFlush();
        if (!BakeThread.post(() -> draw(frame, scene, copied))) {
            BUSY.set(false);
            GL33C.glDeleteSync(copied);
            fail(new IllegalStateException("the picture thread is off"));
        }
    }

    private record Frame(Matrix4f viewProjection, int width, int height, int[] textures, float[][] data) {
    }

    // --- On the thread -----------------------------------------------------------------------

    private static final int BUFFERS = 3;
    private static int program, vertexArray, vertexBuffer, sampler, matrix, width, height, next;
    private static final int[] FRAMEBUFFERS = new int[BUFFERS], COLOURS = new int[BUFFERS], DEPTHS = new int[BUFFERS],
            DEPTH_BUFFERS = new int[BUFFERS];
    private static final long[] FENCES = new long[BUFFERS];

    private static final String VERTEX = """
            #version 330 core
            layout(location = 0) in vec3 Position;
            layout(location = 1) in vec2 UV;
            layout(location = 2) in float Bright;
            uniform mat4 ViewProjection;
            out vec2 uv;
            out float bright;
            out vec4 clip;
            void main() {
                clip = ViewProjection * vec4(Position, 1.0);
                gl_Position = clip;
                uv = UV;
                bright = Bright;
            }
            """;

    private static final String FRAGMENT = """
            #version 330 core
            uniform sampler2D Page;
            uniform sampler2D Scene; // the world's distance from the camera, pixel by pixel
            in vec2 uv;
            in float bright;
            in vec4 clip;
            layout(location = 0) out vec4 colour;
            layout(location = 1) out vec4 depth;
            void main() {
                vec4 c = texture(Page, uv);
                if (c.a < 0.1) discard;
                // Behind the world's terrain, the far terrain's merged in: left out.
                if (clip.w > texelFetch(Scene, ivec2(gl_FragCoord.xy), 0).r * 1.002 + 0.05) discard;
                colour = vec4(c.rgb * bright, 1.0);
                // How far in front of the camera: the paste turns it into the world's depth.
                depth = vec4(clip.w);
                // Between the layer's own figures, the nearer wins, whatever the projection's layout.
                gl_FragDepth = clamp(clip.w / 65536.0, 0.0, 1.0);
            }
            """;

    private static void draw(Frame frame, int scene, long copied) {
        try {
            // The GPU waits for the game's copy of the world's depth; this thread does not.
            GL33C.glWaitSync(copied, 0, GL33C.GL_TIMEOUT_IGNORED);
            if (program == 0) setUp();
            if (frame.width != width || frame.height != height) resize(frame.width, frame.height);
            int index = next;
            next = (next + 1) % BUFFERS;
            if (FENCES[index] != 0) {
                GL33C.glDeleteSync(FENCES[index]);
                FENCES[index] = 0;
            }
            GL33C.glBindFramebuffer(GL33C.GL_FRAMEBUFFER, FRAMEBUFFERS[index]);
            GL33C.glViewport(0, 0, width, height);
            GL33C.glDrawBuffers(new int[]{GL33C.GL_COLOR_ATTACHMENT0, GL33C.GL_COLOR_ATTACHMENT1});
            GL33C.glDisable(GL33C.GL_BLEND);
            GL33C.glDisable(GL33C.GL_CULL_FACE);
            GL33C.glColorMask(true, true, true, true);
            GL33C.glDepthMask(true);
            GL33C.glClearBufferfv(GL33C.GL_COLOR, 0, new float[]{0f, 0f, 0f, 0f});
            GL33C.glClearBufferfv(GL33C.GL_COLOR, 1, new float[]{0f, 0f, 0f, 0f});
            GL33C.glClearBufferfv(GL33C.GL_DEPTH, 0, new float[]{1f});
            GL33C.glEnable(GL33C.GL_DEPTH_TEST);
            GL33C.glDepthFunc(GL33C.GL_LESS);
            GL33C.glUseProgram(program);
            GL33C.glUniformMatrix4fv(matrix, false, frame.viewProjection.get(new float[16]));
            GL33C.glBindVertexArray(vertexArray);
            GL33C.glBindBuffer(GL33C.GL_ARRAY_BUFFER, vertexBuffer);
            GL33C.glActiveTexture(GL33C.GL_TEXTURE1);
            GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, scene);
            GL33C.glBindSampler(1, 0);
            GL33C.glActiveTexture(GL33C.GL_TEXTURE0);
            GL33C.glBindSampler(0, sampler);
            for (int page = 0; page < frame.textures.length; page++) {
                if (frame.textures[page] == 0) continue;
                float[] data = frame.data[page];
                FloatBuffer buffer = MemoryUtil.memAllocFloat(data.length);
                try {
                    buffer.put(data).flip();
                    GL33C.glBufferData(GL33C.GL_ARRAY_BUFFER, buffer, GL33C.GL_STREAM_DRAW);
                } finally {
                    MemoryUtil.memFree(buffer);
                }
                GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, frame.textures[page]);
                GL33C.glDrawArrays(GL33C.GL_TRIANGLES, 0, data.length / FLOATS);
            }
            FENCES[index] = GL33C.glFenceSync(GL33C.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
            GL33C.glFlush();
            ready = new Layer(COLOURS[index], DEPTHS[index], FENCES[index], width, height);
        } catch (Throwable e) {
            fail(e);
        } finally {
            GL33C.glDeleteSync(copied);
            BUSY.set(false);
        }
    }

    private static void setUp() {
        int vertex = BakeThread.shader(GL33C.GL_VERTEX_SHADER, VERTEX), fragment = BakeThread.shader(GL33C.GL_FRAGMENT_SHADER, FRAGMENT);
        int linked = GL33C.glCreateProgram();
        GL33C.glAttachShader(linked, vertex);
        GL33C.glAttachShader(linked, fragment);
        GL33C.glLinkProgram(linked);
        if (GL33C.glGetProgrami(linked, GL33C.GL_LINK_STATUS) == 0) {
            throw new IllegalStateException("picture layer link: " + GL33C.glGetProgramInfoLog(linked));
        }
        program = linked;
        matrix = GL33C.glGetUniformLocation(program, "ViewProjection");
        GL33C.glUseProgram(program);
        GL33C.glUniform1i(GL33C.glGetUniformLocation(program, "Page"), 0);
        GL33C.glUniform1i(GL33C.glGetUniformLocation(program, "Scene"), 1);
        vertexArray = GL33C.glGenVertexArrays();
        vertexBuffer = GL33C.glGenBuffers();
        GL33C.glBindVertexArray(vertexArray);
        GL33C.glBindBuffer(GL33C.GL_ARRAY_BUFFER, vertexBuffer);
        int stride = FLOATS * Float.BYTES;
        GL33C.glEnableVertexAttribArray(0);
        GL33C.glVertexAttribPointer(0, 3, GL33C.GL_FLOAT, false, stride, 0L);
        GL33C.glEnableVertexAttribArray(1);
        GL33C.glVertexAttribPointer(1, 2, GL33C.GL_FLOAT, false, stride, 3L * Float.BYTES);
        GL33C.glEnableVertexAttribArray(2);
        GL33C.glVertexAttribPointer(2, 1, GL33C.GL_FLOAT, false, stride, 5L * Float.BYTES);
        sampler = GL33C.glGenSamplers();
        GL33C.glSamplerParameteri(sampler, GL33C.GL_TEXTURE_MIN_FILTER, GL33C.GL_NEAREST_MIPMAP_LINEAR);
        GL33C.glSamplerParameteri(sampler, GL33C.GL_TEXTURE_MAG_FILTER, GL33C.GL_NEAREST);
        GL33C.glSamplerParameteri(sampler, GL33C.GL_TEXTURE_WRAP_S, GL33C.GL_CLAMP_TO_EDGE);
        GL33C.glSamplerParameteri(sampler, GL33C.GL_TEXTURE_WRAP_T, GL33C.GL_CLAMP_TO_EDGE);
    }

    private static void resize(int w, int h) {
        for (int i = 0; i < BUFFERS; i++) {
            if (FRAMEBUFFERS[i] != 0) {
                GL33C.glDeleteFramebuffers(FRAMEBUFFERS[i]);
                GL33C.glDeleteTextures(COLOURS[i]);
                GL33C.glDeleteTextures(DEPTHS[i]);
                GL33C.glDeleteRenderbuffers(DEPTH_BUFFERS[i]);
            }
            COLOURS[i] = texture(GL33C.GL_RGBA8, GL33C.GL_RGBA, GL33C.GL_UNSIGNED_BYTE, w, h);
            DEPTHS[i] = texture(GL33C.GL_R32F, GL33C.GL_RED, GL33C.GL_FLOAT, w, h);
            DEPTH_BUFFERS[i] = GL33C.glGenRenderbuffers();
            GL33C.glBindRenderbuffer(GL33C.GL_RENDERBUFFER, DEPTH_BUFFERS[i]);
            GL33C.glRenderbufferStorage(GL33C.GL_RENDERBUFFER, GL33C.GL_DEPTH_COMPONENT32F, w, h);
            FRAMEBUFFERS[i] = GL33C.glGenFramebuffers();
            GL33C.glBindFramebuffer(GL33C.GL_FRAMEBUFFER, FRAMEBUFFERS[i]);
            GL33C.glFramebufferTexture2D(GL33C.GL_FRAMEBUFFER, GL33C.GL_COLOR_ATTACHMENT0, GL33C.GL_TEXTURE_2D, COLOURS[i], 0);
            GL33C.glFramebufferTexture2D(GL33C.GL_FRAMEBUFFER, GL33C.GL_COLOR_ATTACHMENT1, GL33C.GL_TEXTURE_2D, DEPTHS[i], 0);
            GL33C.glFramebufferRenderbuffer(GL33C.GL_FRAMEBUFFER, GL33C.GL_DEPTH_ATTACHMENT, GL33C.GL_RENDERBUFFER, DEPTH_BUFFERS[i]);
            int status = GL33C.glCheckFramebufferStatus(GL33C.GL_FRAMEBUFFER);
            if (status != GL33C.GL_FRAMEBUFFER_COMPLETE) throw new IllegalStateException("picture layer framebuffer " + status);
        }
        width = w;
        height = h;
        ready = null;
    }

    private static int texture(int internal, int format, int type, int w, int h) {
        int name = GL33C.glGenTextures();
        GL33C.glBindTexture(GL33C.GL_TEXTURE_2D, name);
        GL33C.glTexImage2D(GL33C.GL_TEXTURE_2D, 0, internal, w, h, 0, format, type, 0L);
        // Read with texelFetch, but complete only without mip levels.
        GL33C.glTexParameteri(GL33C.GL_TEXTURE_2D, GL33C.GL_TEXTURE_MIN_FILTER, GL33C.GL_NEAREST);
        GL33C.glTexParameteri(GL33C.GL_TEXTURE_2D, GL33C.GL_TEXTURE_MAG_FILTER, GL33C.GL_NEAREST);
        return name;
    }
}
*///?} else {
/**
 * The experimental picture layer, 26.3 only: here nothing.
 */
public final class MobLayer {
    private MobLayer() {
    }

    public static boolean active() {
        return false;
    }

    public static @org.jspecify.annotations.Nullable Object ready() {
        return null;
    }

    static void begin() {
    }

    static void quad(int page, double x, double y, double z, float[] corners, float[] uv, int light) {
    }

    static void end() {
    }
}
//?}
