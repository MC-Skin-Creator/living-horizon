package fr.clixmods.livinghorizon.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.rendertype.RenderType;
//? if >=1.21.9 {
import net.minecraft.client.renderer.SubmitNodeCollector;
//?} else {
/*import net.minecraft.client.renderer.MultiBufferSource;
*///?}

/**
 * Where the mod's own geometry goes (birds, the saucer, impostors), with the world's
 * entities. From 1.21.9 the game collects what is drawn and draws it later, in order;
 * before, it is written straight into the buffers the entities are drawn from.
 */
public final class Sink {
    /**
     * Writes the vertices of one piece, at the pose it is given. From 1.21.9 it is the game's
     * own kind of geometry too, handed over as it is, with nothing wrapped round it each time.
     */
    @FunctionalInterface
    //? if >=1.21.9 {
    public interface Geometry extends SubmitNodeCollector.CustomGeometryRenderer {
        void draw(PoseStack.Pose at, VertexConsumer out);

        @Override
        default void render(PoseStack.Pose at, VertexConsumer out) {
            draw(at, out);
        }
    }
    //?} else {
    /*public interface Geometry {
        void draw(PoseStack.Pose at, VertexConsumer out);
    }
    *///?}

    //? if >=1.21.9 {
    private final SubmitNodeCollector collector;

    public Sink(SubmitNodeCollector collector) {
        this.collector = collector;
    }

    /** Where the game's own renderers hand over what they draw. */
    public SubmitNodeCollector collector() {
        return collector;
    }

    public void draw(PoseStack pose, RenderType type, Geometry geometry) {
        collector.submitCustomGeometry(pose, type, geometry);
    }

    /**
     * The same, over what {@link #draw} was handed: up to 26.1 the game draws those in no order of
     * their own, and a type that writes no depth would be painted over by what is behind it.
     */
    public void drawOver(PoseStack pose, RenderType type, Geometry geometry) {
        collector.order(1).submitCustomGeometry(pose, type, geometry);
    }

    /**
     * The same, drawn after everything handed with a lower {@code order}: within one order the game
     * groups the pieces by render type, in no order of their own, and of two layers at the same
     * depth (a villager's skin and its clothes) the one drawn last shows.
     */
    public void drawInOrder(int order, PoseStack pose, RenderType type, Geometry geometry) {
        collector.order(order).submitCustomGeometry(pose, type, geometry);
    }
    //?} else {
    /*private final MultiBufferSource buffers;

    public Sink(MultiBufferSource buffers) {
        this.buffers = buffers;
    }

    /^* Where the game's own renderers write what they draw. ^/
    public MultiBufferSource buffers() {
        return buffers;
    }

    public void draw(PoseStack pose, RenderType type, Geometry geometry) {
        geometry.draw(pose.last(), buffers.getBuffer(type));
    }

    /^* The same, over what was drawn before: these versions draw in the order they are handed. ^/
    public void drawOver(PoseStack pose, RenderType type, Geometry geometry) {
        draw(pose, type, geometry);
    }

    /^* The same, in the order handed: these versions draw in that order already. ^/
    public void drawInOrder(int order, PoseStack pose, RenderType type, Geometry geometry) {
        draw(pose, type, geometry);
    }
    *///?}
}
