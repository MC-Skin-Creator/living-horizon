package fr.clixmods.trailer;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.backend.opengl.GlTexture;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL21C;
import org.lwjgl.system.MemoryUtil;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.WritableByteChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

/**
 * The frames of a take, read from the texture the game drew them in and handed to ffmpeg one after
 * the other. Read straight from OpenGL, through no framebuffer: Distant Horizons leaves the game's
 * own copies black on 26.3.
 */
final class Capture implements AutoCloseable {
    /** Frames on their way from the graphics card: asked for now, read two frames later, never waited for. */
    private static final int RING = 3;
    private static final ByteBuffer END = ByteBuffer.allocate(0);

    private final int width, height, bytes;
    private final int[] buffers = new int[RING];
    private final Process ffmpeg;
    private final Thread writer;
    private final BlockingQueue<ByteBuffer> free = new ArrayBlockingQueue<>(4), full = new ArrayBlockingQueue<>(5);
    private final List<ByteBuffer> memory = new ArrayList<>();
    private volatile Throwable failure;
    private long asked, read;

    Capture(Take take) throws IOException {
        width = take.width();
        height = take.height();
        bytes = width * height * 4;
        Files.createDirectories(take.file().getParent());
        String size = take.scale() == 1 ? "" : "w=" + width / take.scale() + ":h=" + height / take.scale() + ":flags=area:";
        // Ten bits and whole colours, on the graphics card's own encoder: the computer's processor has the game to draw.
        List<String> command = new ArrayList<>(List.of(System.getProperty("lh.director.ffmpeg", "ffmpeg"), "-y", "-v", "error",
                "-f", "rawvideo", "-pix_fmt", "rgb0", "-s", width + "x" + height, "-r", String.valueOf(take.fps()), "-i", "-",
                "-vf", "vflip,scale=" + size + "out_color_matrix=bt709:out_range=tv,format=yuv444p10le", "-an"));
        command.addAll(List.of(System.getProperty("lh.director.codec", "-c:v hevc_nvenc -preset p4 -rc constqp -qp 12").split(" ")));
        command.addAll(List.of("-colorspace", "bt709", "-color_primaries", "bt709", "-color_trc", "bt709", "-color_range", "tv",
                take.file().toString()));
        ffmpeg = new ProcessBuilder(command).redirectErrorStream(true)
                .redirectOutput(take.file().resolveSibling(take.file().getFileName() + ".log").toFile()).start();
        for (int i = 0; i < 4; i++) {
            ByteBuffer buffer = MemoryUtil.memAlloc(bytes);
            memory.add(buffer);
            free.add(buffer);
        }
        writer = new Thread(this::write, "lh-director-film");
        writer.start();
        int bound = GL11C.glGetInteger(GL21C.GL_PIXEL_PACK_BUFFER_BINDING);
        for (int i = 0; i < RING; i++) {
            buffers[i] = GL15C.glGenBuffers();
            GL15C.glBindBuffer(GL21C.GL_PIXEL_PACK_BUFFER, buffers[i]);
            GL15C.glBufferData(GL21C.GL_PIXEL_PACK_BUFFER, bytes, GL15C.GL_STREAM_READ);
        }
        GL15C.glBindBuffer(GL21C.GL_PIXEL_PACK_BUFFER, bound);
    }

    /** Asks for the picture just drawn; one asked for earlier has come and goes to the film. */
    void grab(RenderTarget target) {
        if (failure != null) throw new IllegalStateException("the film could not be written", failure);
        if (target.width != width || target.height != height) {
            throw new IllegalStateException("drawn at " + target.width + "x" + target.height + ", not " + width + "x" + height);
        }
        int slot = (int) (asked % RING);
        int bound = GL11C.glGetInteger(GL21C.GL_PIXEL_PACK_BUFFER_BINDING);
        if (asked - read == RING) take(slot);
        GL15C.glBindBuffer(GL21C.GL_PIXEL_PACK_BUFFER, buffers[slot]);
        read(target, null);
        GL15C.glBindBuffer(GL21C.GL_PIXEL_PACK_BUFFER, bound);
        asked++;
    }

    /** The texture's pixels, into the buffer bound or into {@code into}; the game's own state is put back. */
    private static void read(RenderTarget target, ByteBuffer into) {
        if (!(target.getColorTexture() instanceof GlTexture texture)) throw new IllegalStateException("OpenGL only");
        int bound = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
        int row = GL11C.glGetInteger(GL11C.GL_PACK_ROW_LENGTH), align = GL11C.glGetInteger(GL11C.GL_PACK_ALIGNMENT);
        GL11C.glPixelStorei(GL11C.GL_PACK_ROW_LENGTH, 0);
        GL11C.glPixelStorei(GL11C.GL_PACK_ALIGNMENT, 4);
        GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, texture.glId());
        if (into == null) GL11C.glGetTexImage(GL11C.GL_TEXTURE_2D, 0, GL11C.GL_RGBA, GL11C.GL_UNSIGNED_BYTE, 0L);
        else GL11C.glGetTexImage(GL11C.GL_TEXTURE_2D, 0, GL11C.GL_RGBA, GL11C.GL_UNSIGNED_BYTE, into);
        GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, bound);
        GL11C.glPixelStorei(GL11C.GL_PACK_ROW_LENGTH, row);
        GL11C.glPixelStorei(GL11C.GL_PACK_ALIGNMENT, align);
    }

    private void take(int slot) {
        try {
            ByteBuffer into = free.take();
            into.clear();
            GL15C.glBindBuffer(GL21C.GL_PIXEL_PACK_BUFFER, buffers[slot]);
            GL15C.glGetBufferSubData(GL21C.GL_PIXEL_PACK_BUFFER, 0, into);
            full.put(into);
            read++;
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private void write() {
        try (WritableByteChannel out = Channels.newChannel(ffmpeg.getOutputStream())) {
            for (ByteBuffer frame = full.take(); frame != END; frame = full.take()) {
                if (failure == null) {
                    try {
                        while (frame.hasRemaining()) out.write(frame);
                    } catch (IOException e) {
                        failure = e;
                    }
                }
                free.put(frame);
            }
        } catch (Exception e) {
            failure = e;
        }
    }

    /** The last frames, then the end of the film; how ffmpeg ended is checked. */
    @Override
    public void close() {
        int bound = GL11C.glGetInteger(GL21C.GL_PIXEL_PACK_BUFFER_BINDING);
        while (read < asked) take((int) (read % RING));
        GL15C.glBindBuffer(GL21C.GL_PIXEL_PACK_BUFFER, bound == 0 ? 0 : bound);
        for (int buffer : buffers) GL15C.glDeleteBuffers(buffer);
        try {
            full.put(END);
            writer.join();
            int code = ffmpeg.waitFor();
            if (code != 0 && failure == null) failure = new IOException("ffmpeg ended with " + code);
        } catch (InterruptedException e) {
            failure = e;
        }
        memory.forEach(MemoryUtil::memFree);
        if (failure != null) throw new IllegalStateException("the film could not be written", failure);
    }

    /** One picture, a PNG or a JPEG by its name. */
    static BufferedImage picture(RenderTarget target) {
        int w = target.width, h = target.height;
        ByteBuffer pixels = MemoryUtil.memAlloc(w * h * 4);
        int bound = GL11C.glGetInteger(GL21C.GL_PIXEL_PACK_BUFFER_BINDING);
        try {
            GL15C.glBindBuffer(GL21C.GL_PIXEL_PACK_BUFFER, 0);
            read(target, pixels);
            int[] rgb = new int[w * h];
            for (int y = 0; y < h; y++) {
                for (int x = 0, at = (h - 1 - y) * w * 4; x < w; x++, at += 4) {
                    rgb[y * w + x] = (pixels.get(at) & 255) << 16 | (pixels.get(at + 1) & 255) << 8 | pixels.get(at + 2) & 255;
                }
            }
            BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            image.setRGB(0, 0, w, h, rgb, 0, w);
            return image;
        } finally {
            GL15C.glBindBuffer(GL21C.GL_PIXEL_PACK_BUFFER, bound);
            MemoryUtil.memFree(pixels);
        }
    }

    static void save(BufferedImage image, Path file) throws IOException {
        Files.createDirectories(file.getParent());
        String name = file.getFileName().toString();
        javax.imageio.ImageIO.write(image, name.endsWith(".png") ? "png" : "jpg", file.toFile());
    }
}
