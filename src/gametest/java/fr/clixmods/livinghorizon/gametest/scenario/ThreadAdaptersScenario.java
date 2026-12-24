package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.BakeThread;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorKey;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/**
 * The render types the picture thread draws through an adapter ({@code BakeThread.Adapter}; with
 * Vulkan too, {@code LH_GRAPHICS=vulkan}):
 * glowing eyes (a spider, an enderman), a charged creeper's swirl, an enchanted armour's glint.
 * Baked with the thread, then without it: the two screenshots should show the same figures.
 */
public final class ThreadAdaptersScenario implements Scenario {
    @Override
    public String name() {
        return "threadadapters";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.entityDistanceScaling().set(0.5));
        Scene.configure(context, config -> {
            config.impostors = Simplification.OFF;
            config.impostorDistance = 24;
            config.impostorPixels = 0;
            config.hideOccludedMobs = false;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.command(world, "difficulty easy");
            Scene.command(world, "time set midnight");
            String[] mobs = {"spider", "enderman", "creeper", "zombie", "pillager"};
            for (int i = 0; i < mobs.length; i++) {
                String data = switch (mobs[i]) {
                    case "creeper" -> " {powered:1b,NoAI:1b,PersistenceRequired:1b}";
                    case "zombie" -> " {NoAI:1b,PersistenceRequired:1b,equipment:{chest:{id:\"minecraft:diamond_chestplate\",count:1,"
                            + "components:{\"minecraft:enchantments\":{\"minecraft:protection\":1}}},"
                            + "head:{id:\"minecraft:diamond_helmet\",count:1,components:{\"minecraft:enchantments\":{\"minecraft:protection\":1}}}}}";
                    // A captain: its banner's patterns are a render type of their own.
                    case "pillager" -> " {NoAI:1b,PersistenceRequired:1b,equipment:{head:{id:\"minecraft:white_banner\",count:1,"
                            + "components:{\"minecraft:banner_patterns\":[{pattern:\"minecraft:creeper\",color:\"black\"}]}}}}";
                    default -> " {NoAI:1b,PersistenceRequired:1b}";
                };
                Scene.command(world, "summon minecraft:" + mobs[i] + " " + ((i - 2) * 3) + " -60 40" + data);
            }
            context.waitTicks(40);
            context.runOnClient(minecraft -> minecraft.options.fov().set(30));
            Scene.screenshot(context, this, "models");
            bake(context, true);
            bake(context, false);
            Scene.configure(context, config -> config.debugBakeThread = true);
        }
    }

    private void bake(ClientGameTestContext context, boolean thread) {
        context.runOnClient(minecraft -> ImpostorAtlas.regenerate());
        Scene.configure(context, config -> {
            config.impostors = Simplification.OCTAHEDRAL;
            config.debugBakeThread = thread;
        });
        int before = context.computeOnClient(minecraft -> BakeThread.taken());
        context.runOnClient(minecraft -> {
            for (Entity entity : minecraft.level.entitiesForRendering()) {
                if (entity instanceof LivingEntity && entity != minecraft.player) ImpostorAtlas.request(ImpostorKey.of(entity), entity);
            }
        });
        context.waitTicks(120);
        int taken = context.computeOnClient(minecraft -> BakeThread.taken()) - before;
        Scene.log("threadadapters thread=" + thread + " taken by the thread=" + taken + " sheets=" + context.computeOnClient(m -> ImpostorAtlas.sheets()));
        Scene.screenshot(context, this, thread ? "thread" : "game");
        if (thread && taken < 4) throw new AssertionError("threadadapters: only " + taken + " figures went to the picture thread");
        // The thread's hidden window must never resize the game's (it made it 1x1, and Voxy crashed).
        int[] size = context.computeOnClient(minecraft -> new int[]{minecraft.getWindow().getWidth(), minecraft.getWindow().getHeight()});
        Scene.log("threadadapters game window " + size[0] + "x" + size[1]);
        if (size[0] <= 1 || size[1] <= 1) throw new AssertionError("threadadapters: the game's window became " + size[0] + "x" + size[1]);
    }
}
