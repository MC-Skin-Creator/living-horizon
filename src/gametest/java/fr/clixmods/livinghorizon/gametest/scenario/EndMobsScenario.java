package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.debug.DebugMarks;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobKinds;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.livinghorizon.track.SeedDraws;
import fr.clixmods.livinghorizon.track.SharedPositions;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The End, whose endermen the game never puts there as it generates the land: they are guessed on
 * its islands instead. The player hovers over the outer islands; the server shares guessed
 * endermen around them, the client draws them, never in a chunk it holds, and only endermen.
 */
public final class EndMobsScenario implements Scenario {
    @Override
    public String name() {
        return "endmobs";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(4));
        Scene.configure(context, config -> {
            config.seedMobs = true;
            config.onlyOverTerrain = false;
            config.hideOccludedMobs = false;
            // Listed as the game starts (FarConfig.adoptNewMobs), which the defaults between scenarios leave out.
            if (!config.mobTypes.contains("minecraft:enderman")) config.mobTypes.add("minecraft:enderman");
        });
        try (TestSingleplayerContext world = context.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("living horizon"))
                .create()) {
            context.waitTicks(100);
            //? if >=1.21.11 {
            Scene.command(world, "gamerule spawn_mobs true");
            //?} else {
            /*Scene.command(world, "gamerule doMobSpawning true");
            *///?}
            Scene.command(world, "gamemode spectator @p");
            // Over the outer islands, past the void ring round the main island.
            Scene.command(world, "execute in minecraft:the_end run tp @p 1200 110 0 90 30");
            context.waitTicks(300);

            String enderman = "minecraft:enderman";
            List<SharedPositions.MobReport> guessed = new ArrayList<>();
            context.runOnClient(minecraft -> {
                String here = SharedPositions.dimensionId(minecraft.level.dimension());
                if (!here.equals("minecraft:the_end")) throw new AssertionError("not in the End: " + here);
                SharedPositions shared = FarPlayerTracker.get().shared();
                for (UUID id : shared.mobs()) {
                    SharedPositions.MobReport mob = shared.readMob(id);
                    if (mob == null || !SeedDraws.foreseen(id) || !here.equals(mob.dimension())) continue;
                    if (!enderman.equals(MobKinds.type(mob.kind()))) {
                        throw new AssertionError("a guessed " + MobKinds.type(mob.kind()) + " in the End");
                    }
                    guessed.add(mob);
                }
                if (guessed.isEmpty()) throw new AssertionError("the server guesses no enderman on the islands of the End");
                long drawn = 0;
                for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) {
                    if (!SeedDraws.foreseen(mob.id())) continue;
                    if (minecraft.level.getChunkSource().hasChunk((int) Math.floor(mob.x()) >> 4, (int) Math.floor(mob.z()) >> 4)) {
                        throw new AssertionError("a guessed enderman drawn in a chunk this client holds");
                    }
                    drawn++;
                }
                if (drawn == 0) {
                    var config = fr.clixmods.livinghorizon.FarConfig.get();
                    var all = FarPlayerTracker.get().mobs().remembered(here);
                    long ours = all.stream().filter(mob -> SeedDraws.foreseen(mob.id())).count();
                    long underground = all.stream().filter(mob -> SeedDraws.foreseen(mob.id()) && mob.underground()).count();
                    double nearest = all.stream().filter(mob -> SeedDraws.foreseen(mob.id()))
                            .mapToDouble(mob -> Math.hypot(mob.x() - minecraft.player.getX(), mob.z() - minecraft.player.getZ()))
                            .min().orElse(-1);
                    throw new AssertionError("no guessed enderman drawn: remembered " + FarPlayerTracker.get().mobs().size()
                            + ", guessed here " + ours + ", underground " + underground + ", nearest " + nearest
                            + ", listed " + config.mobTypes.contains(enderman) + ", hidden " + config.hidesMob(enderman)
                            + ", shown " + FarPlayerTracker.get().mobs().shown().size() + ", mob distance " + config.mobMaxDistance);
                }
                Scene.log("endmobs shared " + guessed.size() + ", drawn " + drawn + ", foreseen by the client "
                        + FarPlayerTracker.get().mobs().foresight().size());
            });

            // Turned to the nearest group, their marks counted: without Voxy the End's fog hides them past the render distance.
            float[] look = context.computeOnClient(minecraft -> {
                SharedPositions.MobReport near = guessed.stream()
                        .filter(mob -> Math.hypot(mob.x() - minecraft.player.getX(), mob.z() - minecraft.player.getZ()) > 72)
                        .min(java.util.Comparator.comparingDouble(mob -> Math.hypot(mob.x() - minecraft.player.getX(),
                                mob.z() - minecraft.player.getZ())))
                        .orElse(guessed.get(0));
                double dx = near.x() - minecraft.player.getX(), dz = near.z() - minecraft.player.getZ();
                double dy = near.y() - minecraft.player.getEyeY();
                return new float[]{(float) Math.toDegrees(Math.atan2(-dx, dz)),
                        (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)))};
            });
            Scene.command(world, "execute in minecraft:the_end run tp @p ~ ~ ~ " + look[0] + " " + look[1]);
            Scene.configure(context, config -> config.debugBoxes = config.debugLabels = true);
            context.waitTicks(100);
            Scene.screenshot(context, this, "guessed");
            int marks = context.computeOnClient(minecraft -> DebugMarks.count(DebugMarks.Mark.FORESEEN));
            Scene.log("endmobs in view: " + marks + " guessed (pink)");
            if (marks == 0) throw new AssertionError("no guessed enderman drawn in front of the camera");
            Scene.configure(context, config -> config.debugBoxes = config.debugLabels = false);
        }
    }
}
