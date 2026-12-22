package fr.clixmods.livinghorizon.render.impostor;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.clixmods.livinghorizon.GameBoot;
import fr.clixmods.livinghorizon.render.Sink;
//? if >=1.21.9 {
import net.minecraft.client.renderer.SubmitNodeCollector;
//?} else {
/*import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
*///?}
import net.minecraft.world.entity.EntityType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** The pictures of a frame are handed to the game a batch per page, however many pages there are. */
class ImpostorRendererTest {
    @BeforeEach
    void begin() {
        GameBoot.start();
        ImpostorRenderer.beginFrame();
    }

    @AfterEach
    void end() {
        ImpostorRenderer.beginFrame();
    }

    /** Page 8 is slot 16, the first past the room the slots start with. */
    @Test
    void aGlowingMobAloneOnAFarPageIsDrawn() {
        ImpostorAtlas.Sheet sheet = new ImpostorAtlas.Sheet(8 * SheetAllocator.STRIDE, 8, 2, 0f);
        ImpostorRenderer.add(10, 0, 10, 2, sheet, 0, 0, 0, false, 0f, EntityType.BLAZE);
        AtomicInteger drawn = new AtomicInteger();
        ImpostorRenderer.submit(new PoseStack(), sink(drawn));
        assertTrue(drawn.get() > 0, "its picture reached the game");
    }

    /** A sink that draws nothing and counts what it is handed. */
    private static Sink sink(AtomicInteger drawn) {
        //? if >=1.21.9 {
        return new Sink(counting(SubmitNodeCollector.class, drawn));
        //?} else {
        /*VertexConsumer out = counting(VertexConsumer.class, new AtomicInteger());
        MultiBufferSource buffers = type -> {
            drawn.incrementAndGet();
            return out;
        };
        return new Sink(buffers);
        *///?}
    }

    /** A {@code type} that counts the calls it gets, and answers itself where it is asked for another. */
    private static <T> T counting(Class<T> type, AtomicInteger calls) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (self, method, args) -> {
            calls.incrementAndGet();
            return method.getReturnType().isInstance(self) ? self : null;
        }));
    }
}
