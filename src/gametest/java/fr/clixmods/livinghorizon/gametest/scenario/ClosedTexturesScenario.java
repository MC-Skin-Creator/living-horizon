package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.BakeThread;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorKey;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The game closes a texture the picture thread draws figures with ({@code BakeThread}): a resource
 * pack the server sends, a skin replaced. First the mobs' textures are made again between two
 * bakes, then over and over while figures wait for the thread. The pictures must come back, the
 * same as before, and the game must not crash: with Vulkan ({@code -Plh.graphics=vulkan}) the
 * thread was handed image views the game had destroyed.
 */
public final class ClosedTexturesScenario implements Scenario {
    private static final String[] MOBS = {"cow", "pig", "sheep", "chicken", "spider", "creeper", "zombie", "wolf"};

    @Override
    public String name() {
        return "closedtextures";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.entityDistanceScaling().set(0.5));
        Scene.configure(context, config -> {
            config.impostors = Simplification.OCTAHEDRAL;
            config.impostorDistance = 24;
            config.impostorPixels = 0;
            config.hideOccludedMobs = false;
            config.debugBakeThread = true;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.command(world, "difficulty easy");
            Scene.command(world, "time set midnight");
            for (int i = 0; i < MOBS.length; i++) {
                Scene.command(world, "summon minecraft:" + MOBS[i] + " " + ((i - 3.5) * 3) + " -60 60 {NoAI:1b,PersistenceRequired:1b}");
            }
            context.waitTicks(40);
            context.runOnClient(minecraft -> minecraft.options.fov().set(30));

            bakeAll(context, "first");
            Scene.screenshot(context, this, "before");

            // Made again while nothing is drawn: the next pictures must be drawn with the new ones.
            int closed = context.computeOnClient(ClosedTexturesScenario::closeTextures);
            if (closed < MOBS.length) throw new AssertionError("closedtextures: only " + closed + " textures closed");
            context.waitTicks(20);
            bakeAll(context, "made again");
            Scene.screenshot(context, this, "made-again");

            // Made again every tick, the figures' jobs waiting for the thread.
            int before = context.computeOnClient(minecraft -> BakeThread.taken()), most = 0;
            for (int i = 0; i < 60; i++) {
                most = Math.max(most, context.computeOnClient(minecraft -> {
                    closeTextures(minecraft);
                    ImpostorAtlas.regenerate();
                    request(minecraft);
                    return BakeThread.waiting();
                }));
                context.waitTick();
            }
            Scene.log("closedtextures while drawing: " + (context.computeOnClient(minecraft -> BakeThread.taken()) - before)
                    + " figures taken, at most " + most + " waiting");
            if (most < 2) throw new AssertionError("closedtextures: no figure waited while its textures were closed");
            int left = most;
            for (int i = 0; i < 1200 && left > 0; i++) {
                context.waitTick();
                left = context.computeOnClient(minecraft -> BakeThread.waiting());
            }
            if (left > 0) throw new AssertionError("closedtextures: " + left + " figures still wait for the picture thread");
            bakeAll(context, "after the storm");
            Scene.screenshot(context, this, "after");
        }
    }

    /** Every mob's picture thrown away and made anew, all of them by the thread. */
    private static void bakeAll(ClientGameTestContext context, String when) {
        int before = context.computeOnClient(minecraft -> {
            ImpostorAtlas.regenerate();
            return BakeThread.taken();
        });
        int ticks = 0, missing = MOBS.length;
        for (; ticks < 400 && missing > 0; ticks++) {
            missing = context.computeOnClient(ClosedTexturesScenario::request);
            context.waitTick();
        }
        int taken = context.computeOnClient(minecraft -> BakeThread.taken()) - before;
        Scene.log("closedtextures " + when + ": " + missing + " of " + MOBS.length + " pictures missing after " + ticks
                + " ticks, " + taken + " figures taken by the thread");
        if (missing > 0) throw new AssertionError("closedtextures " + when + ": " + missing + " pictures never came back");
        if (taken < MOBS.length) throw new AssertionError("closedtextures " + when + ": only " + taken + " figures went to the picture thread");
    }

    /** Asks for every mob's picture; how many are not made yet. */
    private static int request(Minecraft minecraft) {
        int missing = 0;
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity) || entity == minecraft.player) continue;
            ImpostorKey key = ImpostorKey.of(entity);
            if (ImpostorAtlas.sheet(key) != null) continue;
            missing++;
            ImpostorAtlas.request(key, entity);
        }
        return missing;
    }

    /** Closes every entity texture of the game's, which makes it again the next time it is asked for; how many. */
    private static int closeTextures(Minecraft minecraft) {
        TextureManager manager = minecraft.getTextureManager();
        List<Identifier> entities = new ArrayList<>();
        try {
            var field = TextureManager.class.getDeclaredField("byPath");
            field.setAccessible(true);
            for (Object location : ((Map<?, ?>) field.get(manager)).keySet()) {
                if (location instanceof Identifier id && id.getPath().startsWith("textures/entity/")) entities.add(id);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        entities.forEach(manager::release);
        return entities.size();
    }
}
