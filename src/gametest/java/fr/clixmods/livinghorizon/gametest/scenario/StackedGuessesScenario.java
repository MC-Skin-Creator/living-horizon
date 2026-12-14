package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.livinghorizon.track.SeedDraws;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * Guessed mobs drawn on top of each other (issue #502): the game places a group's members a few
 * blocks apart at random, often none, and pushes them apart on their first tick; copies never push,
 * and two guessed on one spot stood on each other for good. A world of the usual terrain, the player
 * still: every pair of guessed copies of one kind whose bodies overlap is one too many.
 */
public final class StackedGuessesScenario implements Scenario {
    @Override
    public String name() {
        return "stackedguesses";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(6));
        Scene.configure(context, config -> {
            config.seedMobs = true;
            config.onlyOverTerrain = false;
            config.hideOccludedMobs = false;
        });
        try (TestSingleplayerContext world = context.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("living horizon"))
                .create()) {
            context.waitTicks(400);
            int stacked = context.computeOnClient(minecraft -> {
                MobMemory memory = FarPlayerTracker.get().mobs();
                List<MobMemory.Remembered> guessed = new ArrayList<>();
                int guessedCount = 0;
                for (MobMemory.Remembered mob : memory.shown()) {
                    if (mob.puppet() == null || !SeedDraws.foreseen(mob.id())) continue;
                    guessedCount++;
                    guessed.add(mob);
                }
                int pairs = 0;
                for (int i = 0; i < guessed.size(); i++) {
                    for (int j = i + 1; j < guessed.size(); j++) {
                        MobMemory.Remembered a = guessed.get(i), b = guessed.get(j);
                        Entity pa = a.puppet(), pb = b.puppet();
                        // Bodies on each other: closer than half their widths, on one level.
                        if (pa.getType() != pb.getType() || Math.abs(pa.getY() - pb.getY()) >= 1
                                || Math.hypot(pa.getX() - pb.getX(), pa.getZ() - pb.getZ())
                                >= (pa.getBbWidth() + pb.getBbWidth()) / 2) continue;
                        pairs++;
                        if (pairs <= 12) {
                            Scene.log(String.format("stackedguesses %s %.2f apart%n  a %s %s%n  b %s %s",
                                    EntityType.getKey(pa.getType()), pa.distanceTo(pb), a.id(), describe(a), b.id(), describe(b)));
                        }
                    }
                }
                Scene.log("stackedguesses guessed copies drawn " + guessedCount + ", pairs stacked " + pairs);
                return pairs;
            });
            // What a player sends with a report: the copies around, and why each is still drawn.
            context.runOnClient(minecraft -> minecraft.player.connection.sendCommand("livinghorizon debug copies 512"));
            context.waitTicks(5);
            context.runOnClient(minecraft -> {
                java.util.List<String> lines = FarPlayerTracker.get().mobs().describeNear(minecraft.level,
                        minecraft.player.getX(), minecraft.player.getZ(), 512);
                Scene.log("stackedguesses debug copies: " + lines.size() + (lines.isEmpty() ? "" : ", first: " + lines.get(0)));
                if (lines.isEmpty()) throw new AssertionError("debug copies lists no copy around the player");
            });
            if (stacked > 0) throw new AssertionError(stacked + " pairs of guessed mobs drawn on top of each other");
        }
    }

    /** Where a remembered mob came from and stands, and its id's chunk and place among the chunk's draws. */
    private static String describe(MobMemory.Remembered mob) {
        long least = mob.id().getLeastSignificantBits();
        return String.format("index %d chunk-part %016x%016x at %.2f %.2f %.2f, copy at %.2f %.2f %.2f, fromPack %s, foreseenHere %s",
                least & 0xFFFF, mob.id().getMostSignificantBits(), least & ~0xFFFFL, mob.x(), mob.y(), mob.z(),
                mob.puppet().getX(), mob.puppet().getY(), mob.puppet().getZ(), mob.fromPack(), field(mob, "foreseenHere"));
    }

    private static Object field(Object owner, String name) {
        try {
            Field field = owner.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(owner);
        } catch (ReflectiveOperationException e) {
            return "?";
        }
    }
}
