package fr.clixmods.livinghorizon.render.impostor;

//? if >=1.21.1 && <26.2 {
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
//?}
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.clixmods.livinghorizon.render.Sink;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A figure drawn once, its other views replayed from what the game drew ({@link OverrideBake}).
 *
 * <p>The game builds a figure's every vertex on the CPU, for every view: an octahedral sheet's 64
 * views cost 64 times its renderer, its animations and its model, most of a sheet's baking. The
 * figure is the same in every view, only turned: its first view is drawn by the game and the
 * vertices it hands its render types are kept; every view is then those vertices moved where that
 * view has them ({@link #replay}), handed back to the same render types through a {@link Sink}, so
 * the same textures, shaders and light.
 *
 * <p>Kept from the meshes the render types draw up to 26.1 ({@link #drawn}, from
 * {@code RenderTypeDrawMixin}, or {@code CompositeRenderTypeDrawMixin} from 1.21.5 to 1.21.10), and from the vertex builders the feature renderers write into from
 * 26.2 ({@link #recording}, from {@code RenderTypeFeatureRendererMixin}). Only the plain entity
 * elements are kept (position, colour, texture, overlay, light, normal); with anything else the
 * figure is drawn by the game view by view, as before. A mod that draws past the render types (its
 * own render pass) would be missing from the replayed views. Before 1.21.1 the render types draw
 * what was built for them ({@code RenderTypeEndMixin}), and vertices are written the old way.
 */
public final class BakeReplay {
    /** One piece the game drew into a render type, its vertices as they were. */
    public static final class Mesh {
        final RenderType type;
        int count;
        float[] positions = new float[3 * 64];
        int[] colors = new int[64], overlays = new int[64], lights = new int[64];
        float[] uvs = new float[2 * 64], normals = new float[3 * 64];
        boolean color, uv, overlay, light, normal;

        Mesh(RenderType type) {
            this.type = type;
        }

        /** Room for one more vertex, which becomes the current one. */
        void next() {
            if (count == colors.length) {
                int size = count * 2;
                positions = Arrays.copyOf(positions, 3 * size);
                colors = Arrays.copyOf(colors, size);
                overlays = Arrays.copyOf(overlays, size);
                lights = Arrays.copyOf(lights, size);
                uvs = Arrays.copyOf(uvs, 2 * size);
                normals = Arrays.copyOf(normals, 3 * size);
            }
            count++;
        }
    }

    /** The meshes kept since {@link #start}; null when nothing is kept. */
    private static @Nullable List<Mesh> capturing;
    /** A piece could not be kept: the figure is drawn view by view. */
    private static boolean unusable;

    /** Whether this game version can replay a figure. */
    public static final boolean SUPPORTED = true;

    private BakeReplay() {
    }

    /** Keeps what the game draws from now on, until {@link #stop}. */
    static void start() {
        capturing = SUPPORTED ? new ArrayList<>() : null;
        unusable = false;
    }

    /** What was kept since {@link #start}: null when nothing was, or something could not be. */
    static @Nullable List<Mesh> stop() {
        List<Mesh> kept = capturing;
        capturing = null;
        return kept == null || kept.isEmpty() || unusable ? null : kept;
    }

    /** Whether the game's vertices are being kept now. */
    public static boolean capturing() {
        return capturing != null;
    }

    //? if >=1.21.1 && <26.2 {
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
        int size = format.getVertexSize();
        int position = format.getOffset(VertexFormatElement.POSITION);
        int color = format.contains(VertexFormatElement.COLOR) ? format.getOffset(VertexFormatElement.COLOR) : -1;
        int uv0 = format.contains(VertexFormatElement.UV0) ? format.getOffset(VertexFormatElement.UV0) : -1;
        int uv1 = format.contains(VertexFormatElement.UV1) ? format.getOffset(VertexFormatElement.UV1) : -1;
        int uv2 = format.contains(VertexFormatElement.UV2) ? format.getOffset(VertexFormatElement.UV2) : -1;
        int normals = format.contains(VertexFormatElement.NORMAL) ? format.getOffset(VertexFormatElement.NORMAL) : -1;
        ByteBuffer data = mesh.vertexBuffer().duplicate().order(ByteOrder.nativeOrder());
        int start = data.position();
        Mesh kept = new Mesh(type);
        kept.color = color >= 0;
        kept.uv = uv0 >= 0;
        kept.overlay = uv1 >= 0;
        kept.light = uv2 >= 0;
        kept.normal = normals >= 0;
        for (int vertex = 0; vertex < state.vertexCount(); vertex++) {
            int base = start + vertex * size;
            int i = kept.count;
            kept.next();
            kept.positions[3 * i] = data.getFloat(base + position);
            kept.positions[3 * i + 1] = data.getFloat(base + position + 4);
            kept.positions[3 * i + 2] = data.getFloat(base + position + 8);
            if (color >= 0) {
                // Stored red, green, blue, alpha.
                kept.colors[i] = (data.get(base + color + 3) & 0xFF) << 24 | (data.get(base + color) & 0xFF) << 16
                        | (data.get(base + color + 1) & 0xFF) << 8 | data.get(base + color + 2) & 0xFF;
            }
            if (uv0 >= 0) {
                kept.uvs[2 * i] = data.getFloat(base + uv0);
                kept.uvs[2 * i + 1] = data.getFloat(base + uv0 + 4);
            }
            if (uv1 >= 0) kept.overlays[i] = (data.getShort(base + uv1) & 0xFFFF) | (data.getShort(base + uv1 + 2) & 0xFFFF) << 16;
            if (uv2 >= 0) kept.lights[i] = (data.getShort(base + uv2) & 0xFFFF) | (data.getShort(base + uv2 + 2) & 0xFFFF) << 16;
            if (normals >= 0) {
                kept.normals[3 * i] = data.get(base + normals) / 127f;
                kept.normals[3 * i + 1] = data.get(base + normals + 1) / 127f;
                kept.normals[3 * i + 2] = data.get(base + normals + 2) / 127f;
            }
        }
        into.add(kept);
    }
    //?}

    //? if <1.21.1 {
    /*/^* The elements a replayed vertex may carry, and the padding after the normal. ^/
    private static final List<com.mojang.blaze3d.vertex.VertexFormatElement> KNOWN = List.of(
            com.mojang.blaze3d.vertex.DefaultVertexFormat.ELEMENT_POSITION, com.mojang.blaze3d.vertex.DefaultVertexFormat.ELEMENT_COLOR,
            com.mojang.blaze3d.vertex.DefaultVertexFormat.ELEMENT_UV0, com.mojang.blaze3d.vertex.DefaultVertexFormat.ELEMENT_UV1,
            com.mojang.blaze3d.vertex.DefaultVertexFormat.ELEMENT_UV2, com.mojang.blaze3d.vertex.DefaultVertexFormat.ELEMENT_NORMAL,
            com.mojang.blaze3d.vertex.DefaultVertexFormat.ELEMENT_PADDING);

    /^*
     * A render type draws what was built for it, before 1.21.1 ({@code RenderTypeEndMixin}): kept
     * while a figure is being drawn for replay, read from the buffer as the game laid it out.
     ^/
    public static void drawn(RenderType type, com.mojang.blaze3d.vertex.BufferBuilder.RenderedBuffer built) {
        List<Mesh> into = capturing;
        if (into == null || unusable) return;
        com.mojang.blaze3d.vertex.BufferBuilder.DrawState state = built.drawState();
        com.mojang.blaze3d.vertex.VertexFormat format = state.format();
        List<com.mojang.blaze3d.vertex.VertexFormatElement> elements = format.getElements();
        if (!KNOWN.containsAll(elements) || !elements.contains(com.mojang.blaze3d.vertex.DefaultVertexFormat.ELEMENT_POSITION)) {
            unusable = true;
            return;
        }
        int position = -1, color = -1, uv0 = -1, uv1 = -1, uv2 = -1, normals = -1, offset = 0;
        for (com.mojang.blaze3d.vertex.VertexFormatElement element : elements) {
            if (element == com.mojang.blaze3d.vertex.DefaultVertexFormat.ELEMENT_POSITION) position = offset;
            else if (element == com.mojang.blaze3d.vertex.DefaultVertexFormat.ELEMENT_COLOR) color = offset;
            else if (element == com.mojang.blaze3d.vertex.DefaultVertexFormat.ELEMENT_UV0) uv0 = offset;
            else if (element == com.mojang.blaze3d.vertex.DefaultVertexFormat.ELEMENT_UV1) uv1 = offset;
            else if (element == com.mojang.blaze3d.vertex.DefaultVertexFormat.ELEMENT_UV2) uv2 = offset;
            else if (element == com.mojang.blaze3d.vertex.DefaultVertexFormat.ELEMENT_NORMAL) normals = offset;
            offset += element.getByteSize();
        }
        int size = format.getVertexSize();
        java.nio.ByteBuffer data = built.vertexBuffer().duplicate().order(java.nio.ByteOrder.nativeOrder());
        int start = data.position();
        Mesh kept = new Mesh(type);
        kept.color = color >= 0;
        kept.uv = uv0 >= 0;
        kept.overlay = uv1 >= 0;
        kept.light = uv2 >= 0;
        kept.normal = normals >= 0;
        for (int vertex = 0; vertex < state.vertexCount(); vertex++) {
            int base = start + vertex * size;
            int i = kept.count;
            kept.next();
            kept.positions[3 * i] = data.getFloat(base + position);
            kept.positions[3 * i + 1] = data.getFloat(base + position + 4);
            kept.positions[3 * i + 2] = data.getFloat(base + position + 8);
            if (color >= 0) {
                // Stored red, green, blue, alpha.
                kept.colors[i] = (data.get(base + color + 3) & 0xFF) << 24 | (data.get(base + color) & 0xFF) << 16
                        | (data.get(base + color + 1) & 0xFF) << 8 | data.get(base + color + 2) & 0xFF;
            }
            if (uv0 >= 0) {
                kept.uvs[2 * i] = data.getFloat(base + uv0);
                kept.uvs[2 * i + 1] = data.getFloat(base + uv0 + 4);
            }
            if (uv1 >= 0) kept.overlays[i] = (data.getShort(base + uv1) & 0xFFFF) | (data.getShort(base + uv1 + 2) & 0xFFFF) << 16;
            if (uv2 >= 0) kept.lights[i] = (data.getShort(base + uv2) & 0xFFFF) | (data.getShort(base + uv2 + 2) & 0xFFFF) << 16;
            if (normals >= 0) {
                kept.normals[3 * i] = data.get(base + normals) / 127f;
                kept.normals[3 * i + 1] = data.get(base + normals + 1) / 127f;
                kept.normals[3 * i + 2] = data.get(base + normals + 2) / 127f;
            }
        }
        into.add(kept);
    }
    *///?}

    //? if >=1.21.1 {
    /**
     * The vertex builder a feature renderer writes {@code type}'s vertices into, while a figure is
     * drawn for replay: the same one, its vertices kept as they go by. Itself otherwise.
     */
    public static VertexConsumer recording(RenderType type, VertexConsumer out) {
        List<Mesh> into = capturing;
        if (into == null || unusable) return out;
        Mesh kept = new Mesh(type);
        into.add(kept);
        return new Recorder(out, kept);
    }

    /** Passes every vertex on, and keeps it. */
    private static final class Recorder implements VertexConsumer {
        private final VertexConsumer out;
        private final Mesh mesh;

        Recorder(VertexConsumer out, Mesh mesh) {
            this.out = out;
            this.mesh = mesh;
        }

        private int at() {
            return mesh.count - 1;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            int i = mesh.count;
            mesh.next();
            mesh.positions[3 * i] = x;
            mesh.positions[3 * i + 1] = y;
            mesh.positions[3 * i + 2] = z;
            out.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            if (mesh.count > 0) {
                mesh.color = true;
                mesh.colors[at()] = (alpha & 0xFF) << 24 | (red & 0xFF) << 16 | (green & 0xFF) << 8 | blue & 0xFF;
            }
            out.setColor(red, green, blue, alpha);
            return this;
        }

        @Override
        public VertexConsumer setColor(int argb) {
            if (mesh.count > 0) {
                mesh.color = true;
                mesh.colors[at()] = argb;
            }
            out.setColor(argb);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            if (mesh.count > 0) {
                mesh.uv = true;
                mesh.uvs[2 * at()] = u;
                mesh.uvs[2 * at() + 1] = v;
            }
            out.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            if (mesh.count > 0) {
                mesh.overlay = true;
                mesh.overlays[at()] = (u & 0xFFFF) | (v & 0xFFFF) << 16;
            }
            out.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            if (mesh.count > 0) {
                mesh.light = true;
                mesh.lights[at()] = (u & 0xFFFF) | (v & 0xFFFF) << 16;
            }
            out.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            if (mesh.count > 0) {
                mesh.normal = true;
                mesh.normals[3 * at()] = x;
                mesh.normals[3 * at() + 1] = y;
                mesh.normals[3 * at() + 2] = z;
            }
            out.setNormal(x, y, z);
            return this;
        }

        //? if >=26.3 {
        /*@Override
        public VertexConsumer setUv3(float u, float v) {
            unusable = true;
            out.setUv3(u, v);
            return this;
        }
        *///?}

        //? if >=1.21.11 {
        @Override
        public VertexConsumer setLineWidth(float width) {
            unusable = true;
            out.setLineWidth(width);
            return this;
        }
        //?}
    }

    /**
     * Hands the kept meshes to {@code sink}, each vertex moved by {@code move} (from where the first
     * view had it to where this view has it, in the target's pixels).
     */
    static void replay(List<Mesh> meshes, Matrix4f move, Sink sink) {
        // The view's own turn of the normals: the moves only ever turn, mirror or scale alike.
        Matrix3f turn = new Matrix3f(move).normal();
        PoseStack identity = new PoseStack();
        // Each mesh after the one kept before it, as the game drew them: a layer handed in the same
        // order as the skin under it was drawn under it, as often as not (villagers without clothes).
        int order = 0;
        for (Mesh mesh : meshes) {
            if (mesh.count == 0) continue;
            sink.drawInOrder(order++, identity, mesh.type, (at, out) -> {
                Vector3f point = new Vector3f(), normal = new Vector3f();
                for (int i = 0; i < mesh.count; i++) {
                    point.set(mesh.positions[3 * i], mesh.positions[3 * i + 1], mesh.positions[3 * i + 2]);
                    move.transformPosition(point);
                    out.addVertex(point.x, point.y, point.z);
                    if (mesh.color) out.setColor(mesh.colors[i]);
                    if (mesh.uv) out.setUv(mesh.uvs[2 * i], mesh.uvs[2 * i + 1]);
                    if (mesh.overlay) out.setUv1(mesh.overlays[i] & 0xFFFF, mesh.overlays[i] >>> 16);
                    if (mesh.light) out.setUv2(mesh.lights[i] & 0xFFFF, mesh.lights[i] >>> 16);
                    if (mesh.normal) {
                        normal.set(mesh.normals[3 * i], mesh.normals[3 * i + 1], mesh.normals[3 * i + 2]);
                        turn.transform(normal);
                        if (normal.lengthSquared() > 1e-8f) normal.normalize();
                        out.setNormal(normal.x, normal.y, normal.z);
                    }
                }
            });
        }
    }
    //?} else {
    /*/^* As above, through the vertex builder of these versions, element by element in the format's order. ^/
    static void replay(List<Mesh> meshes, Matrix4f move, Sink sink) {
        Matrix3f turn = new Matrix3f(move).normal();
        PoseStack identity = new PoseStack();
        for (Mesh mesh : meshes) {
            if (mesh.count == 0) continue;
            sink.draw(identity, mesh.type, (at, out) -> {
                Vector3f point = new Vector3f(), normal = new Vector3f();
                for (int i = 0; i < mesh.count; i++) {
                    point.set(mesh.positions[3 * i], mesh.positions[3 * i + 1], mesh.positions[3 * i + 2]);
                    move.transformPosition(point);
                    out.vertex(point.x, point.y, point.z);
                    if (mesh.color) out.color(mesh.colors[i]);
                    if (mesh.uv) out.uv(mesh.uvs[2 * i], mesh.uvs[2 * i + 1]);
                    if (mesh.overlay) out.overlayCoords(mesh.overlays[i] & 0xFFFF, mesh.overlays[i] >>> 16);
                    if (mesh.light) out.uv2(mesh.lights[i] & 0xFFFF, mesh.lights[i] >>> 16);
                    if (mesh.normal) {
                        normal.set(mesh.normals[3 * i], mesh.normals[3 * i + 1], mesh.normals[3 * i + 2]);
                        turn.transform(normal);
                        if (normal.lengthSquared() > 1e-8f) normal.normalize();
                        out.normal(normal.x, normal.y, normal.z);
                    }
                    out.endVertex();
                }
            });
        }
    }
    *///?}
}
