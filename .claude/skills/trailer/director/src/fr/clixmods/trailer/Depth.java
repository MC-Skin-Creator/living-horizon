package fr.clixmods.trailer;

import fr.clixmods.livinghorizon.render.DepthFar;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL21C;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * How far ahead of the camera each point of the picture is, Voxy's terrain included: the copy the mod
 * makes of the depth it hides the distant mobs with, read before they are drawn. A file a frame,
 * half the picture's size a side, 16 bit floats in blocks, from the top left corner; the sky is infinite.
 */
final class Depth {
    /** Points of the picture skipped between two kept, a side. */
    static final int STEP = 2;

    private static Field copy;
    private static Method wide, high;

    private Depth() {
    }

    static Path folder(Path film) {
        return film.resolveSibling(film.getFileName() + ".depth");
    }

    static void save(Minecraft minecraft, Take take, int frame) throws Exception {
        if (copy == null) {
            Class<?> copies = Class.forName("fr.clixmods.livinghorizon.compat.terrain.depth.DepthCopies");
            copy = copies.getDeclaredField("written");
            copy.setAccessible(true);
            Class<?> far = Class.forName("fr.clixmods.livinghorizon.compat.terrain.depth.FarDepth");
            wide = far.getDeclaredMethod("pictureWidth");
            high = far.getDeclaredMethod("pictureHeight");
            wide.setAccessible(true);
            high.setAccessible(true);
        }
        int texture = copy.getInt(null);
        if (texture == 0) throw new IllegalStateException("the mod merged no depth this frame: nothing far away wanted it");
        int bound = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D), buffer = GL11C.glGetInteger(GL21C.GL_PIXEL_PACK_BUFFER_BINDING);
        int row = GL11C.glGetInteger(GL11C.GL_PACK_ROW_LENGTH), align = GL11C.glGetInteger(GL11C.GL_PACK_ALIGNMENT);
        GL15C.glBindBuffer(GL21C.GL_PIXEL_PACK_BUFFER, 0);
        GL11C.glPixelStorei(GL11C.GL_PACK_ROW_LENGTH, 0);
        GL11C.glPixelStorei(GL11C.GL_PACK_ALIGNMENT, 4);
        GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, texture);
        int w = GL11C.glGetTexLevelParameteri(GL11C.GL_TEXTURE_2D, 0, GL11C.GL_TEXTURE_WIDTH);
        int h = GL11C.glGetTexLevelParameteri(GL11C.GL_TEXTURE_2D, 0, GL11C.GL_TEXTURE_HEIGHT);
        FloatBuffer depth = MemoryUtil.memAllocFloat(w * h);
        try {
            GL11C.glGetTexImage(GL11C.GL_TEXTURE_2D, 0, GL11C.GL_DEPTH_COMPONENT, GL11C.GL_FLOAT, depth);
            write(minecraft, take, frame, depth, w);
        } finally {
            MemoryUtil.memFree(depth);
            GL11C.glBindTexture(GL11C.GL_TEXTURE_2D, bound);
            GL11C.glPixelStorei(GL11C.GL_PACK_ROW_LENGTH, row);
            GL11C.glPixelStorei(GL11C.GL_PACK_ALIGNMENT, align);
            GL15C.glBindBuffer(GL21C.GL_PIXEL_PACK_BUFFER, buffer);
        }
    }

    private static void write(Minecraft minecraft, Take take, int frame, FloatBuffer depth, int row) throws Exception {
        // Under a pack that draws small and enlarges, the world is in a corner of the texture.
        float pictureW = ((Number) wide.invoke(null)).floatValue(), pictureH = ((Number) high.invoke(null)).floatValue();
        float[] terms = DepthFar.terms(minecraft);
        boolean reversed = DepthFar.reversed(), zeroToOne = DepthFar.zeroToOne();
        int w = take.width() / STEP, h = take.height() / STEP;
        ByteBuffer out = ByteBuffer.allocate(w * h * 2).order(ByteOrder.LITTLE_ENDIAN);
        for (int y = 0; y < h; y++) {
            int from = (int) ((h - 1 - y + 0.5f) / h * pictureH) * row;
            for (int x = 0; x < w; x++) {
                float d = depth.get(from + (int) ((x + 0.5f) / w * pictureW));
                float ndc = zeroToOne ? d : d * 2 - 1;
                boolean sky = reversed ? d <= 0 : d >= 1;
                out.putShort(Float.floatToFloat16(sky ? Float.POSITIVE_INFINITY : terms[1] / (ndc + terms[0])));
            }
        }
        Path folder = folder(take.file());
        Files.createDirectories(folder);
        try (OutputStream file = Files.newOutputStream(folder.resolve(String.format("%05d.f16", frame)))) {
            file.write(out.array());
        } catch (IOException e) {
            throw new IOException("the depth could not be written", e);
        }
    }
}
