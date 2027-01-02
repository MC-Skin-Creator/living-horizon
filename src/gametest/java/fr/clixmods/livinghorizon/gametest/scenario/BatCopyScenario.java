package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.Entity;

/**
 * Real bats in a flooded place, one in a small air pocket and one in a wider one, left behind past
 * where the server sends them: their remembered copies stay in the pockets' air (issue #591).
 */
public final class BatCopyScenario implements Scenario {
    /** How far the pockets are, and half the side of each. */
    private static final int AWAY = 44;
    private static final int[][] POCKETS = {{-12, 2}, {12, 6}};

    @Override
    public String name() {
        return "batcopy";
    }

    @Override
    public void run(ClientGameTestContext context) {
        Scene.configure(context, config -> {
            config.hideOccludedMobs = false;
            // Not among the mobs drawn far away by default: nobody sees such a copy without choosing bats.
            if (config.showsMob("minecraft:bat", false)) throw new AssertionError("Bats drawn far away by default");
            config.setMobShown("minecraft:bat", true);
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            int ground = context.computeOnClient(minecraft -> minecraft.player.getBlockY());
            Scene.command(world, "fill -22 " + ground + " " + (AWAY - 9) + " 22 " + (ground + 7) + " " + (AWAY + 9) + " glass");
            Scene.command(world, "fill -21 " + ground + " " + (AWAY - 8) + " 21 " + (ground + 6) + " " + (AWAY + 8) + " water");
            for (int[] pocket : POCKETS) {
                int x = pocket[0], half = pocket[1];
                Scene.command(world, "fill " + (x - half) + " " + (ground + 1) + " " + (AWAY - half) + " " + (x + half) + " "
                        + (ground + 4) + " " + (AWAY + half) + " air");
                Scene.command(world, "summon bat " + x + " " + (ground + 2) + " " + AWAY + " {PersistenceRequired:1b,NoAI:1b}");
            }
            context.waitTicks(20);
            Scene.log("batcopy real bats sent: " + context.computeOnClient(minecraft -> FarPlayerTracker.get().mobs().live().size()));
            Scene.command(world, "tp @a 0 ~ -70 0 0");
            context.waitTicks(200);
            int copies = 0, out = 0;
            for (int tick = 0; tick < 200; tick++) {
                context.waitTick();
                int[] seen = context.computeOnClient(minecraft -> {
                    int[] n = new int[2];
                    for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) {
                        Entity puppet = mob.puppet();
                        if (puppet != null && mob.type().equals("minecraft:bat")) n[inPocket(puppet, ground) ? 0 : 1]++;
                    }
                    return n;
                });
                copies = Math.max(copies, seen[0] + seen[1]);
                out += seen[1];
            }
            Scene.log("batcopy copies=" + copies + " seen out of their air=" + out);
            if (copies < POCKETS.length) throw new AssertionError("Copies of the real bats: " + copies);
            if (out > 0) throw new AssertionError("A real bat's copy out of its air pocket");
        }
    }

    private static boolean inPocket(Entity bat, int ground) {
        for (int[] pocket : POCKETS) {
            double x = bat.getX() - pocket[0] - 0.5, z = bat.getZ() - AWAY - 0.5, half = pocket[1] + 0.5;
            if (Math.abs(x) < half && Math.abs(z) < half && bat.getY() >= ground + 1 && bat.getY() < ground + 5) return true;
        }
        return false;
    }
}
