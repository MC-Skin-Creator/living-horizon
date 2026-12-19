package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.livinghorizon.track.SharedPositions;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The owner's repro of issue #502: in the End, the islands' endermen guessed all round; killed,
 * back in the Overworld by respawning, some mobs drawn twice. No copy may then stand on a real mob
 * of its kind, on another copy of its kind, or stay drawn once the memory no longer holds it.
 */
public final class EndReturnScenario implements Scenario {
    @Override
    public String name() {
        return "endreturn";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(8));
        Scene.configure(context, config -> {
            config.seedMobs = true;
            config.onlyOverTerrain = false;
            config.hideOccludedMobs = false;
            if (!config.mobTypes.contains("minecraft:enderman")) config.mobTypes.add("minecraft:enderman");
        });
        try (TestSingleplayerContext world = context.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("living horizon"))
                .create()) {
            context.waitTicks(300);
            Scene.command(world, "gamerule keep_inventory true");
            check(context, "overworld before", null);
            // The End: its islands' endermen guessed all round, the player looking about.
            Scene.command(world, "execute in minecraft:the_end run tp @a 1200 110 0 90 30");
            context.waitTicks(300);
            for (int yaw = 0; yaw < 360; yaw += 45) {
                Scene.command(world, "execute as @a at @s run tp @s ~ ~ ~ " + yaw + " 20");
                context.waitTicks(40);
            }
            context.waitTicks(100);
            context.runOnClient(minecraft -> Scene.log("endreturn in the End: copies drawn "
                    + FarPlayerTracker.get().mobs().shown().size()));
            // Killed: back in the Overworld, at the spawn.
            Scene.command(world, "kill @a");
            context.waitTicks(40);
            context.runOnClient(minecraft -> minecraft.player.respawn());
            context.waitTicks(300);
            context.takeScreenshot("endreturn-back");
            List<String> found = new ArrayList<>();
            check(context, "overworld after", found);
            context.waitTicks(200);
            check(context, "overworld later", found);
            if (!found.isEmpty()) throw new AssertionError(found.size() + " mobs drawn twice: " + String.join("; ", found));
        }
    }

    /** Guessed, shared by the server, or seen here, with its id and where it came from. */
    private static String kind(MobMemory memory, MobMemory.Remembered mob) {
        String kind = fr.clixmods.livinghorizon.track.SeedDraws.foreseen(mob.id()) ? "guessed" : mob.fromPack() ? "shared" : "seen";
        Object here;
        try {
            java.lang.reflect.Field field = mob.getClass().getDeclaredField("foreseenHere");
            field.setAccessible(true);
            here = field.get(mob);
        } catch (ReflectiveOperationException e) {
            here = "?";
        }
        return kind + " " + mob.id() + " fromPack " + mob.fromPack() + " foreseenHere " + here;
    }

    private static void check(ClientGameTestContext context, String step, List<String> found) {
        context.runOnClient(minecraft -> {
            MobMemory memory = FarPlayerTracker.get().mobs();
            String dimension = SharedPositions.dimensionId(minecraft.level.dimension());
            Set<UUID> held = new HashSet<>();
            for (MobMemory.Remembered mob : memory.remembered(dimension)) held.add(mob.id());
            List<Entity> real = new ArrayList<>();
            for (Entity entity : minecraft.level.entitiesForRendering()) if (entity != minecraft.player) real.add(entity);
            List<String> lines = new ArrayList<>();
            List<Entity> puppets = new ArrayList<>();
            List<MobMemory.Remembered> owners = new ArrayList<>();
            int orphans = 0, onReal = 0, stacked = 0;
            for (MobMemory.Remembered mob : memory.shown()) {
                Entity puppet = mob.puppet();
                if (puppet == null) continue;
                if (!held.contains(mob.id()) && !memory.handingOver(mob)) {
                    orphans++;
                    lines.add(step + " orphan " + mob.type() + " " + mob.id());
                }
                for (Entity entity : real) {
                    if (entity.getType() == puppet.getType() && entity.distanceTo(puppet) < 1.5 && !memory.handingOver(mob)) {
                        onReal++;
                        lines.add(String.format("%s %s copy on a real one at %.0f %.0f %.0f", step,
                                EntityType.getKey(puppet.getType()), puppet.getX(), puppet.getY(), puppet.getZ()));
                        break;
                    }
                }
                for (int o = 0; o < puppets.size(); o++) {
                    Entity other = puppets.get(o);
                    if (other.getType() == puppet.getType() && Math.abs(other.getY() - puppet.getY()) < 1
                            && Math.hypot(other.getX() - puppet.getX(), other.getZ() - puppet.getZ())
                            < (other.getBbWidth() + puppet.getBbWidth()) / 2) {
                        stacked++;
                        lines.add(String.format("%s two %s copies stacked at %.0f %.0f %.0f, %.2f apart (%s)", step,
                                EntityType.getKey(puppet.getType()), puppet.getX(), puppet.getY(), puppet.getZ(),
                                Math.hypot(other.getX() - puppet.getX(), other.getZ() - puppet.getZ()),
                                kind(memory, mob) + " / " + kind(memory, owners.get(o))));
                        break;
                    }
                }
                puppets.add(puppet);
                owners.add(mob);
            }
            Scene.log(String.format("endreturn %s (%s): real %d, copies drawn %d, remembered here %d, orphans %d, on a real mob %d, stacked %d",
                    step, dimension, real.size(), memory.shown().size(), held.size(), orphans, onReal, stacked));
            for (int i = 0; i < Math.min(8, lines.size()); i++) Scene.log("  " + lines.get(i));
            if (found != null) found.addAll(lines);
        });
    }
}
