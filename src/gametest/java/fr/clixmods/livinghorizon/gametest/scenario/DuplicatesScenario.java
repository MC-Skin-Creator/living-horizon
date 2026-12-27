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
                Scene.command(world, "execute as @p at @s run tp @s " + (i * STEP) + " ~ 0");
                Scene.command(world, "execute as @p at @s run spreadplayers " + (i * STEP) + " 0 0 1 false @s");
                context.waitTicks(160);
                step(context, "back x=" + i * STEP, seen);
            }
            context.waitTicks(200);
            context.takeScreenshot("duplicates-back");
            // Night: monsters spawn and despawn round the player, who stands still. A copy left of
            // one that despawned close by is a ghost: it should be forgotten within a second or so.
            Scene.command(world, "time set midnight");
            int ghosts = 0;
            java.util.Set<java.util.UUID> before = ghosts(context, java.util.Set.of(), "night");
            for (int i = 0; i < 6; i++) {
                context.waitTicks(100);
                java.util.Set<java.util.UUID> now = ghosts(context, before, "night " + (i + 1));
                java.util.Set<java.util.UUID> stayed = new java.util.HashSet<>(now);
                stayed.retainAll(before);
                ghosts = Math.max(ghosts, stayed.size());
                before = now;
            }
            context.takeScreenshot("duplicates-night");
            Scene.command(world, "time set day");
            if (ghosts > 0) seen.add(ghosts + " ghost copies close by, kept 5 s without their mob");
            int stay = step(context, "settled", seen);
            Scene.configure(context, config -> config.seedMobs = false);
            context.runOnClient(minecraft -> FarPlayerTracker.get().mobs().forgetAll());
            context.waitTicks(100);
            int after = step(context, "guessed off, forgotten", seen);
            Scene.log("duplicates seen along the way: " + seen.size());
            if (stay > 0 || after > 0 || ghosts > 0) {
                throw new AssertionError("mobs drawn twice: " + stay + " settled, " + after + " after Forget All, "
                        + ghosts + " ghosts; "
                        + String.join("; ", seen));
            }
        }
    }

    /**
     * The copies of mobs seen (not guessed, not shared by the server) drawn within 48 blocks of the
     * player while their mob is not sent, logged with whether they were there at the last look.
     */
    private static java.util.Set<java.util.UUID> ghosts(ClientGameTestContext context, java.util.Set<java.util.UUID> last,
                                                        String step) {
        return context.computeOnClient(minecraft -> {
            java.util.Set<java.util.UUID> here = new java.util.HashSet<>();
            MobMemory memory = FarPlayerTracker.get().mobs();
            StringBuilder where = new StringBuilder();
            for (MobMemory.Remembered mob : memory.shown()) {
                Entity puppet = mob.puppet();
                if (puppet == null || memory.handingOver(mob) || SeedDraws.foreseen(mob.id()) || mob.fromPack()) continue;
                double across = Math.hypot(puppet.getX() - minecraft.player.getX(), puppet.getZ() - minecraft.player.getZ());
                if (across > 48) continue;
                here.add(mob.id());
                where.append(String.format("\n  %s %s at %.0f blocks%s", step, EntityType.getKey(puppet.getType()), across,
                        last.contains(mob.id()) ? ", still there" : ""));
            }
            Scene.log("duplicates " + step + ": copies of mobs seen within 48 blocks " + here.size()
                    + ", reach " + memory.reach() + where);
            return here;
        });
    }

    /** A guess waiting for its real mob, or walking into one: gone within seconds, by design. */
    private static boolean meeting(MobMemory memory, MobMemory.Remembered mob) {
        return SeedDraws.foreseen(mob.id()) && (memory.awaitsReal(mob) || memory.handingOver(mob));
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
                if (puppet == null || meeting(memory, mob)) continue;
                for (Entity entity : real) {
                    if (entity.getType() != puppet.getType() || entity.distanceTo(puppet) > TWICE) continue;
                    twice++;
                    // A copy walking up to its real mob stands for it, and the game must not draw the real one.
                    String kind = (memory.handingOver(mob) ? "handing over, " : "")
                            + (SeedDraws.foreseen(mob.id()) ? "guessed" : mob.fromPack() ? "shared" : "seen");
                    String line = String.format("%s %s copy (%s) %.1f from the real one at %.0f %.0f %.0f, same id %s",
                            step, EntityType.getKey(puppet.getType()), kind, entity.distanceTo(puppet),
                            entity.getX(), entity.getY(), entity.getZ(), entity.getUUID().equals(mob.id()));
                    where.append("\n  ").append(line);
                    seen.add(line);
                    break;
                }
            }
            // Copies of one kind standing on each other: one mob guessed or remembered twice.
            int stacked = 0, guessedHeld = 0;
            List<Entity> puppets = new ArrayList<>();
            for (MobMemory.Remembered mob : shown) {
                Entity puppet = mob.puppet();
                if (puppet == null || meeting(memory, mob)) continue;
                for (Entity other : puppets) {
                    if (other.getType() != puppet.getType() || Math.abs(other.getY() - puppet.getY()) >= 1
                            || Math.hypot(other.getX() - puppet.getX(), other.getZ() - puppet.getZ())
                            >= (other.getBbWidth() + puppet.getBbWidth()) / 2) continue;
                    stacked++;
                    String line = String.format("%s two %s copies stacked at %.0f %.0f %.0f (%s)", step,
                            EntityType.getKey(puppet.getType()), puppet.getX(), puppet.getY(), puppet.getZ(),
                            SeedDraws.foreseen(mob.id()) ? "guessed" : mob.fromPack() ? "shared" : "seen");
                    where.append("\n  ").append(line);
                    seen.add(line);
                    twice++;
                    break;
                }
                puppets.add(puppet);
                // A guessed mob is never settled in a chunk this client holds: the real ones stand there.
                if (SeedDraws.foreseen(mob.id()) && minecraft.level.getChunkSource().hasChunk(
                        (int) Math.floor(puppet.getX()) >> 4, (int) Math.floor(puppet.getZ()) >> 4)) {
                    guessedHeld++;
                    if (guessedHeld <= 5) {
                        String line = String.format("%s guessed %s drawn in a loaded chunk at %.0f %.0f %.0f, %.0f blocks away",
                                step, EntityType.getKey(puppet.getType()), puppet.getX(), puppet.getY(), puppet.getZ(),
                                puppet.distanceTo(minecraft.player));
                        where.append("\n  ").append(line);
                        seen.add(line);
                    }
                    twice++;
                }
            }
            if (stacked + guessedHeld > 0) where.append(String.format("\n  %s: %d stacked, %d guessed in loaded chunks", step, stacked, guessedHeld));
            Scene.log("duplicates " + step + String.format(" (player at %.0f %.0f %.0f)", minecraft.player.getX(),
                    minecraft.player.getY(), minecraft.player.getZ()) + ": real " + real.size() + ", copies drawn " + shown.size()
                    + ", remembered " + memory.remembered(minecraft.level.dimension().identifier().toString()).size()
                    + ", drawn twice " + twice + where);
            return twice;
        });
    }
}
