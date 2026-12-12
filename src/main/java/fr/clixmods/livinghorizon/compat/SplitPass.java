//? if >=26.3 {
/*package fr.clixmods.livinghorizon.compat;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.GpuQueryPool;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.IndexType;
//? if >=26.4
/^import com.mojang.renderpearl.api.pipeline.RenderPassLayout;^/
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import org.jspecify.annotations.Nullable;
import org.lwjgl.PointerBuffer;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;

/^*
 * The game's main pass, handed to it in place of the real one on the frames the far terrain's
 * depth is merged on the game's GPU device. The sky, the terrain, the entities and the
 * translucent step are drawn in that one pass, and inside a pass nothing can be copied: the
 * merged depth could never be given back, and the mod had to guess where the game draws its own
 * terrain (Distant Horizons gone from the screen, water flickering, mobs through its hills).
 *
 * <p>{@link #split} closes the real pass, runs what needs the depth outside one (a copy, the
 * depth given back) and opens it again on the same targets, keeping what they hold, with every
 * state the game set on it replayed: its pipeline, uniforms, buffers, scissor and debug groups.
 * Everything else goes straight through. Never made under a shader pack: Iris wraps the world's
 * passes in its own then, and reads them by their class.
 ^/
public final class SplitPass implements RenderPass {
    private final CommandEncoder encoder;
    private final Supplier<String> label;
    //? if >=26.4
    /^private final RenderPassLayout layout;^/
    private final @Nullable GpuTextureView colour, depth;
    private RenderPass pass;

    private final Deque<Supplier<String>> groups = new ArrayDeque<>();
    private final Map<String, Object[]> uniforms = new LinkedHashMap<>();
    private final Map<Integer, GpuBufferSlice> vertexBuffers = new LinkedHashMap<>();
    private @Nullable CompiledRenderPipeline pipeline;
    private @Nullable GpuBuffer indexBuffer;
    private @Nullable IndexType indexType;
    private @Nullable ByteBuffer constants;
    private int @Nullable [] scissor;
    //? if >=26.4 || neoforge
    /^private int @Nullable [] viewport;^/
    //? if >=26.4
    /^private int subpass;^/

    //? if >=26.4 {
    /^public SplitPass(CommandEncoder encoder, Supplier<String> label, RenderPassLayout layout, @Nullable GpuTextureView colour,
                     @Nullable GpuTextureView depth, RenderPass pass) {
        this.layout = layout;
    ^///?} else {
    public SplitPass(CommandEncoder encoder, Supplier<String> label, @Nullable GpuTextureView colour,
                     @Nullable GpuTextureView depth, RenderPass pass) {
    //?}
        this.encoder = encoder;
        this.label = label;
        this.colour = colour;
        this.depth = depth;
        this.pass = pass;
    }

    /^*
     * Closes the pass, runs {@code between} with none open, and opens it again where it was:
     * the same targets kept as they are, the same state. Throws if it could not be opened again.
     ^/
    public void split(Runnable between) {
        for (int i = 0; i < groups.size(); i++) pass.popDebugGroup();
        pass.close();
        try {
            between.run();
        } finally {
            reopen();
        }
    }

    /^* The real pass, for what the mod draws itself: none of its state is kept to replay. ^/
    public RenderPass raw() {
        return pass;
    }

    private void reopen() {
        //? if >=26.4 {
        /^pass = encoder.createRenderPass(label, layout, colour, Optional.empty(), depth, OptionalDouble.empty());
        for (int i = 0; i < subpass; i++) pass.nextSubpass();
        ^///?} else
        pass = encoder.createRenderPass(label, colour, Optional.empty(), depth, OptionalDouble.empty());
        //? if >=26.4 || neoforge
        /^if (viewport != null) pass.setViewport(viewport[0], viewport[1], viewport[2], viewport[3]);^/
        for (Supplier<String> group : groups.reversed()) pass.pushDebugGroup(group);
        if (pipeline != null) pass.setPipeline(pipeline);
        for (Map.Entry<String, Object[]> uniform : uniforms.entrySet()) {
            Object[] value = uniform.getValue();
            if (value[0] instanceof GpuTextureView view) {
                if (value[1] instanceof GpuSampler sampler) pass.setUniform(uniform.getKey(), view, sampler);
                //? if >=26.4
                /^else pass.setUniform(uniform.getKey(), view);^/
            } else if (value[0] instanceof GpuBufferSlice slice) {
                pass.setUniform(uniform.getKey(), slice);
            } else if (value[0] instanceof GpuBuffer buffer) {
                pass.setUniform(uniform.getKey(), buffer);
            }
        }
        if (constants != null) pass.pushConstants(constants.duplicate());
        if (scissor != null) pass.enableScissor(scissor[0], scissor[1], scissor[2], scissor[3]);
        for (Map.Entry<Integer, GpuBufferSlice> buffer : vertexBuffers.entrySet()) pass.setVertexBuffer(buffer.getKey(), buffer.getValue());
        if (indexBuffer != null && indexType != null) pass.setIndexBuffer(indexBuffer, indexType);
    }

    //? if >=26.4 {
    /^@Override
    public RenderPassLayout layout() {
        return pass.layout();
    }

    @Override
    public RenderPassLayout.Subpass activeSubpass() {
        return pass.activeSubpass();
    }

    @Override
    public void nextSubpass() {
        subpass++;
        pass.nextSubpass();
    }

    @Override
    public void setUniform(String name, GpuTextureView view) {
        uniforms.put(name, new Object[]{view, null});
        pass.setUniform(name, view);
    }

    @Override
    public <T> void drawMultipleIndexed(Collection<Draw<T>> draws, Collection<String> dynamic, T data) {
        pass.drawMultipleIndexed(draws, dynamic, data);
    }
    ^///?} else {
    @Override
    public <T> void drawMultipleIndexed(Collection<Draw<T>> draws, GpuBuffer buffer, IndexType type, Collection<String> dynamic, T data) {
        pass.drawMultipleIndexed(draws, buffer, type, dynamic, data);
    }
    //?}

    // NeoForge adds it to the game's passes before 26.4.
    //? if >=26.4 || neoforge {
    /^@Override
    public void setViewport(int x, int y, int width, int height) {
        viewport = new int[]{x, y, width, height};
        pass.setViewport(x, y, width, height);
    }
    ^///?}

    @Override
    public void pushDebugGroup(Supplier<String> name) {
        groups.push(name);
        pass.pushDebugGroup(name);
    }

    @Override
    public void popDebugGroup() {
        groups.poll();
        pass.popDebugGroup();
    }

    @Override
    public void writeTimestamp(GpuQueryPool pool, int index) {
        pass.writeTimestamp(pool, index);
    }

    @Override
    public void setPipeline(CompiledRenderPipeline pipeline) {
        this.pipeline = pipeline;
        pass.setPipeline(pipeline);
    }

    @Override
    public void setUniform(String name, GpuTextureView view, GpuSampler sampler) {
        uniforms.put(name, new Object[]{view, sampler});
        pass.setUniform(name, view, sampler);
    }

    @Override
    public void setUniform(String name, GpuBuffer buffer) {
        uniforms.put(name, new Object[]{buffer});
        pass.setUniform(name, buffer);
    }

    @Override
    public void setUniform(String name, GpuBufferSlice slice) {
        uniforms.put(name, new Object[]{slice});
        pass.setUniform(name, slice);
    }

    @Override
    public void pushConstants(ByteBuffer data) {
        ByteBuffer copy = ByteBuffer.allocateDirect(data.remaining()).order(data.order());
        copy.put(data.duplicate()).flip();
        constants = copy;
        pass.pushConstants(data);
    }

    @Override
    public void enableScissor(int x, int y, int width, int height) {
        scissor = new int[]{x, y, width, height};
        pass.enableScissor(x, y, width, height);
    }

    @Override
    public void disableScissor() {
        scissor = null;
        pass.disableScissor();
    }

    @Override
    public void setVertexBuffer(int slot, GpuBufferSlice buffer) {
        vertexBuffers.put(slot, buffer);
        pass.setVertexBuffer(slot, buffer);
    }

    @Override
    public void setIndexBuffer(GpuBuffer buffer, IndexType type) {
        indexBuffer = buffer;
        indexType = type;
        pass.setIndexBuffer(buffer, type);
    }

    @Override
    public void drawIndexed(int a, int b, int c, int d, int e) {
        pass.drawIndexed(a, b, c, d, e);
    }

    @Override
    public void multiDrawIndexed(IntBuffer a, int b, int c, int d) {
        pass.multiDrawIndexed(a, b, c, d);
    }

    @Override
    public void multiDrawIndexed(PointerBuffer a, IntBuffer b, IntBuffer c, int d) {
        pass.multiDrawIndexed(a, b, c, d);
    }

    @Override
    public void drawIndexedIndirect(GpuBufferSlice buffer, int count) {
        pass.drawIndexedIndirect(buffer, count);
    }

    @Override
    public void draw(int a, int b, int c, int d) {
        pass.draw(a, b, c, d);
    }

    @Override
    public void multiDraw(IntBuffer a, int b, int c, int d) {
        pass.multiDraw(a, b, c, d);
    }

    @Override
    public void multiDraw(IntBuffer a, IntBuffer b, int c) {
        pass.multiDraw(a, b, c);
    }

    @Override
    public void drawIndirect(GpuBufferSlice buffer, int count) {
        pass.drawIndirect(buffer, count);
    }

    @Override
    public void close() {
        pass.close();
    }
}
*///?}
