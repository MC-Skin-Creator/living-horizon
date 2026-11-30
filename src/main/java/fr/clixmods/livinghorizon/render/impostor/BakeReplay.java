package fr.clixmods.livinghorizon.render.impostor;

//? if >=1.21.11 && <26.2 {
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
//?}
//? if <26.2
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import java.util.List;

/**
 * A figure drawn once, its other views replayed from what the game drew ({@link OverrideBake}).
 *
 * <p>The game builds a figure's every vertex on the CPU, for every view: an octahedral sheet's 64
 * views cost 64 times its renderer, its animations and its model, most of a sheet's baking. The
 * figure is the same in every view, only turned: its first view is drawn by the game and the meshes
 * it hands its render types are kept ({@link #drawn}, from {@code RenderTypeDrawMixin}); the other
 * views are those vertices moved where that view has them ({@link #replay}), each into the same
 * render type, so the same textures, shaders and light.
 *
 * <p>Only a mesh of the plain entity elements is kept (position, colour, texture, overlay, light,
 * normal); with anything else the figure is drawn by the game view by view, as before. A mod that
 * draws past the render types (its own render pass) would be missing from the replayed views.
 * From 1.21.11 to 26.1: the versions whose render types draw their meshes this way.
 */
public final class BakeReplay {
    /** One mesh the game drew into a render type, its vertices as they were. */
    public record Mesh(RenderType type, Object format, byte[] vertices, int count) {
    }

    /** The meshes drawn since {@link #start}; null when nothing is kept. */
    private static @Nullable List<Mesh> capturing;
    /** A mesh could not be kept: the figure is drawn view by view. */
    private static boolean unusable;

    /** Whether this game version can replay a figure. */
    //? if >=1.21.11 && <26.2 {
    public static final boolean SUPPORTED = true;
    //?} else
    /*public static final boolean SUPPORTED = false;*/

    private BakeReplay() {
    }

    /** Keeps what the game draws from now on, until {@link #stop}. */
    static void start() {
        //? if >=1.21.11 && <26.2 {
        capturing = new ArrayList<>();
        unusable = false;
        //?}
    }

    /** What was kept since {@link #start}: null when nothing was, or something could not be. */
    static @Nullable List<Mesh> stop() {
        List<Mesh> kept = capturing;
        capturing = null;
        return kept == null || kept.isEmpty() || unusable ? null : kept;
    }

    //? if >=1.21.11 && <26.2 {
    /** The elements a replayed vertex may carry. */
    private static final List<VertexFormatElement> KNOWN = List.of(VertexFormatElement.POSITION,
            VertexFormatElement.COLOR, VertexFormatElement.UV0, VertexFormatElement.UV1, VertexFormatElement.UV2,
            VertexFormatElement.NORMAL);

    /** A render type draws a mesh: kept while a figure is being drawn for replay. */
    public static void drawn(RenderType type, MeshData mesh) {
        List<Mesh> into = capturing;
        if (into == null || unusable) return;
        MeshData.DrawState state = mesh.drawState();
        VertexFormat format = state.format();
        if (!KNOWN.containsAll(format.getElements()) || !format.contains(VertexFormatElement.POSITION)) {
            unusable = true;
            return;
        }
        ByteBuffer vertices = mesh.vertexBuffer().duplicate();
        byte[] bytes = new byte[state.vertexCount() * format.getVertexSize()];
        vertices.get(bytes);
        into.add(new Mesh(type, format, bytes, state.vertexCount()));
    }

    /**
     * Draws the kept meshes again, moved by {@code move} (from where the first view had them to
     * where this one does), into {@code buffers}, which the caller ends.
     */
    static void replay(List<Mesh> meshes, Matrix4f move, MultiBufferSource.BufferSource buffers) {
        // The view's own turn of the normals: the moves only ever turn, mirror or scale alike.
        Matrix3f turn = new Matrix3f(move).normal();
        Vector3f at = new Vector3f(), normal = new Vector3f();
        for (Mesh mesh : meshes) {
            VertexFormat format = (VertexFormat) mesh.format();
            int size = format.getVertexSize();
            int position = format.getOffset(VertexFormatElement.POSITION);
            int color = format.contains(VertexFormatElement.COLOR) ? format.getOffset(VertexFormatElement.COLOR) : -1;
            int uv0 = format.contains(VertexFormatElement.UV0) ? format.getOffset(VertexFormatElement.UV0) : -1;
            int uv1 = format.contains(VertexFormatElement.UV1) ? format.getOffset(VertexFormatElement.UV1) : -1;
            int uv2 = format.contains(VertexFormatElement.UV2) ? format.getOffset(VertexFormatElement.UV2) : -1;
            int normals = format.contains(VertexFormatElement.NORMAL) ? format.getOffset(VertexFormatElement.NORMAL) : -1;
            ByteBuffer data = ByteBuffer.wrap(mesh.vertices()).order(ByteOrder.nativeOrder());
            VertexConsumer out = buffers.getBuffer(mesh.type());
            for (int vertex = 0; vertex < mesh.count(); vertex++) {
                int base = vertex * size;
                at.set(data.getFloat(base + position), data.getFloat(base + position + 4), data.getFloat(base + position + 8));
                move.transformPosition(at);
                out.addVertex(at.x, at.y, at.z);
                if (color >= 0) {
                    out.setColor(data.get(base + color) & 0xFF, data.get(base + color + 1) & 0xFF,
                            data.get(base + color + 2) & 0xFF, data.get(base + color + 3) & 0xFF);
                }
                if (uv0 >= 0) out.setUv(data.getFloat(base + uv0), data.getFloat(base + uv0 + 4));
                if (uv1 >= 0) out.setUv1(data.getShort(base + uv1), data.getShort(base + uv1 + 2));
                if (uv2 >= 0) out.setUv2(data.getShort(base + uv2), data.getShort(base + uv2 + 2));
                if (normals >= 0) {
                    normal.set(data.get(base + normals) / 127f, data.get(base + normals + 1) / 127f,
                            data.get(base + normals + 2) / 127f);
                    turn.transform(normal);
                    if (normal.lengthSquared() > 1e-8f) normal.normalize();
                    out.setNormal(normal.x, normal.y, normal.z);
                }
            }
        }
    }
    //?} elif <26.2 {
    /*static void replay(List<Mesh> meshes, Matrix4f move, MultiBufferSource.BufferSource buffers) {
        throw new UnsupportedOperationException("No replayed bakes on this version");
    }
    *///?}
}
