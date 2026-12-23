package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.livinghorizon.track.MobScan;
import fr.clixmods.livinghorizon.track.SharedPositions;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Copies left behind by the memory's own limit (issue #502: "fake mobs that never go away, even
 * right next to them", since 0.20). Past its limit the memory dropped the mobs met longest ago, those
 * drawn at that moment too: kept on screen, nothing could forget one any more, and it stood still for
 * good, beside its real mob once that came back; taken off it, it blinked. One drawn is never let go.
 */
public final class TrimmedCopiesScenario implements Scenario {
    /** More than the memory keeps of mobs met. */
    private static final int CROWD = 2100;

    @Override
    public String name() {
        return "trimmedcopies";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(8));
        Scene.configure(context, config -> {
            config.hideOccludedMobs = false;
            config.onlyOverTerrain = false;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.command(world, "forceload add -16 -16 16 64");
            Scene.command(world, "summon cow 0 ~ 40 {NoAI:1b}");
            context.waitTicks(40);
            // Away: the cow is remembered, and drawn as a copy.
            Scene.command(world, "tp @a 0 ~ -400");
            context.waitTicks(100);
            context.runOnClient(minecraft -> {
                long cows = cowsDrawn();
                Scene.log("trimmedcopies cow copies drawn before the crowd: " + cows);
                if (cows == 0) throw new AssertionError("the cow was not drawn as a copy");
                // A crowd met since, far off: the memory goes past its limit and drops the oldest, the cow.
                String dimension = SharedPositions.dimensionId(minecraft.level.dimension());
                List<MobScan.Found> crowd = new ArrayList<>();
                for (int i = 0; i < CROWD; i++) {
                    crowd.add(new MobScan.Found(UUID.randomUUID(), "minecraft:sheep", 30000 + (i % 50) * 3,
                            -60, (i / 50) * 3, 0, new CompoundTag(), false, null));
                }
                FarPlayerTracker.get().mobs().adopt(new MobScan.Result(dimension, 1875, 0, 0, 1, crowd));
            });
            context.waitTicks(60);
            // A mob drawn now is never the one let go: it vanished, and came back at the server's next word.
            context.runOnClient(minecraft -> {
                long cows = cowsDrawn();
                Scene.log("trimmedcopies after the crowd: orphans " + orphans(minecraft) + ", cow copies drawn " + cows);
                if (cows == 0) throw new AssertionError("the memory let go a cow it was drawing");
            });
            // Back by the real cow: no copy of it may stand there.
            Scene.command(world, "tp @a 0 ~ 30");
            context.waitTicks(100);
            context.takeScreenshot("trimmedcopies-back");
            context.runOnClient(minecraft -> {
                List<String> left = orphans(minecraft);
                int beside = 0;
                for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) {
                    Entity puppet = mob.puppet();
                    if (puppet == null || puppet.getType() != EntityType.COW) continue;
                    for (Entity real : minecraft.level.entitiesForRendering()) {
                        if (real.getType() == EntityType.COW && real.distanceTo(puppet) < 3) beside++;
                    }
                }
                Scene.log("trimmedcopies back by the cow: orphans " + left + ", cow copies beside the real cow " + beside);
                if (!left.isEmpty() || beside > 0) {
                    throw new AssertionError("copies drawn that the memory no longer holds: " + left
                            + ", " + beside + " beside the real cow");
                }
            });
        }
    }

    private static long cowsDrawn() {
        return FarPlayerTracker.get().mobs().shown().stream()
                .filter(mob -> mob.type().equals("minecraft:cow") && mob.puppet() != null).count();
    }

    /** Copies drawn whose mob the memory no longer holds: nothing can forget them any more. */
    private static List<String> orphans(net.minecraft.client.Minecraft minecraft) {
        MobMemory memory = FarPlayerTracker.get().mobs();
        Set<UUID> held = new HashSet<>();
        for (MobMemory.Remembered mob : memory.remembered(SharedPositions.dimensionId(minecraft.level.dimension()))) held.add(mob.id());
        List<String> orphans = new ArrayList<>();
        for (MobMemory.Remembered mob : memory.shown()) {
            if (mob.puppet() != null && !held.contains(mob.id()) && !memory.handingOver(mob)) {
                orphans.add(mob.type() + " " + mob.id());
            }
        }
        return orphans;
    }
}
