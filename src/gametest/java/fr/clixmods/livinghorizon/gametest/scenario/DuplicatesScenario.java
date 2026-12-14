package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.livinghorizon.track.SeedDraws;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.ArrayList;
import java.util.List;

/**
 * A world played as a player would (issue #502): the usual terrain with its first animals, mobs
 * spawning, the player walking off and back. At every step, a copy drawn within a few blocks of a
 * real mob of its kind is a mob seen twice. None may stay, nor after <i>Forget All</i> with
 * <i>Show Guessed Mobs</i> off.
 */
public final class DuplicatesScenario implements Scenario {
    /** Blocks between a copy and a real mob of its kind under which the two are one mob seen twice. */
    private static final double TWICE = 3;
    private static final int STEP = 96, STEPS = 4;

    @Override
    public String name() {
        return "duplicates";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(6));
        Scene.configure(context, config -> {
            config.seedMobs = true;
            config.onlyOverTerrain = false;
            config.hideOccludedMobs = false;
        });
        // Not the consistent settings: they make a flat world, which has no first animals.
        try (TestSingleplayerContext world = context.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("living horizon"))
                .create()) {
            context.waitTicks(200);
            Scene.command(world, "time set day");
            Scene.command(world, "weather clear");
            // Set down where the terrain is: in water or a cave a player in survival drowns.
            Scene.command(world, "gamemode creative @a");
            List<String> seen = new ArrayList<>();
            step(context, "start", seen);
            for (int i = 1; i <= STEPS; i++) {
                Scene.command(world, "execute as @p at @s run tp @s " + (i * STEP) + " ~ 0");
                Scene.command(world, "execute as @p at @s run spreadplayers " + (i * STEP) + " 0 0 1 false @s");
                context.waitTicks(160);
                step(context, "out x=" + i * STEP, seen);
            }
            for (int i = STEPS - 1; i >= 0; i--) {
                Scene.command(world, "execute as @p at @s run spreadplayers " + (i * STEP) + " 0 0 1 false @s");
                context.waitTicks(160);
                step(context, "back x=" + i * STEP, seen);
            }
            context.waitTicks(200);
            context.takeScreenshot("duplicates-back");
            int stay = step(context, "settled", seen);
            Scene.configure(context, config -> config.seedMobs = false);
            context.runOnClient(minecraft -> FarPlayerTracker.get().mobs().forgetAll());
            context.waitTicks(100);
            int after = step(context, "guessed off, forgotten", seen);
            Scene.log("duplicates seen along the way: " + seen.size());
            if (stay > 0 || after > 0) {
                throw new AssertionError("mobs drawn twice: " + stay + " settled, " + after + " after Forget All; "
                        + String.join("; ", seen));
            }
        }
    }

    /** The copies drawn on top of a real mob of their kind, logged; how many. */
    private static int step(ClientGameTestContext context, String step, List<String> seen) {
        return context.computeOnClient(minecraft -> {
            List<Entity> real = new ArrayList<>();
            for (Entity entity : minecraft.level.entitiesForRendering()) {
                if (entity != minecraft.player) real.add(entity);
            }
            MobMemory memory = FarPlayerTracker.get().mobs();
            List<MobMemory.Remembered> shown = memory.shown();
            int twice = 0;
            StringBuilder where = new StringBuilder();
            for (MobMemory.Remembered mob : shown) {
                Entity puppet = mob.puppet();
                if (puppet == null || memory.handingOver(mob)) continue;
                for (Entity entity : real) {
                    if (entity.getType() != puppet.getType() || entity.distanceTo(puppet) > TWICE) continue;
                    twice++;
                    String kind = SeedDraws.foreseen(mob.id()) ? "guessed" : mob.fromPack() ? "shared" : "seen";
                    String line = String.format("%s %s copy (%s) %.1f from the real one at %.0f %.0f %.0f, same id %s",
                            step, EntityType.getKey(puppet.getType()), kind, entity.distanceTo(puppet),
                            entity.getX(), entity.getY(), entity.getZ(), entity.getUUID().equals(mob.id()));
                    where.append("\n  ").append(line);
                    seen.add(line);
                    break;
                }
            }
            Scene.log("duplicates " + step + ": real " + real.size() + ", copies drawn " + shown.size()
                    + ", remembered " + memory.remembered(minecraft.level.dimension().identifier().toString()).size()
                    + ", drawn twice " + twice + where);
            return twice;
        });
    }
}
