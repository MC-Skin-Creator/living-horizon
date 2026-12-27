package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.gametest.OtherPlayer;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayer;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Two other players in one boat, then one alone, far away: one boat is drawn, not one under each, where the
 * server has it, and it keeps the way it faces as they look around. With Small Ships ({@code --with
 * small-ships}, on 1.21.4), on its cog too, whose seats are farther from its middle.
 */
public final class CrewScenario implements Scenario {
    @Override
    public String name() {
        return "crew";
    }

    @Override
    public void run(ClientGameTestContext context) {
        List<String> vehicles = new ArrayList<>(List.of("minecraft:oak_boat"));
        if (FabricLoader.getInstance().isModLoaded("smallships")) vehicles.add("smallships:cog");
        context.runOnClient(minecraft -> {
            minecraft.options.entityDistanceScaling().set(0.5);
            minecraft.options.renderDistance().set(8);
        });
        StringBuilder wrong = new StringBuilder();
        for (String vehicle : vehicles) {
            try (TestSingleplayerContext world = Scene.flatWorld(context)) {
                Scene.command(world, "fill -20 -63 40 20 -61 100 minecraft:water");
                sail(context, world, vehicle, wrong);
            }
        }
        if (!wrong.isEmpty()) throw new AssertionError("crew:" + wrong);
    }

    private void sail(ClientGameTestContext context, TestSingleplayerContext world, String type, StringBuilder wrong) {
        String kind = type.substring(type.indexOf(':') + 1);
        OtherPlayer pilot = OtherPlayer.join(world, "Pilot", 0.5, -60, 60.5);
        OtherPlayer mate = OtherPlayer.join(world, "Mate", 2.5, -60, 60.5);
        Scene.command(world, "summon " + type + " 0.5 -60.5 60.5 {Rotation:[90f,0f]}");
        Scene.command(world, "ride Pilot mount @e[type=" + type + ",limit=1]");
        Scene.command(world, "ride Mate mount @e[type=" + type + ",limit=1]");
        OtherPlayer.wait(context, world, 60, pilot, mate);
        Scene.screenshot(context, this, kind + "-near");

        Scene.command(world, "tp @p 0 ~ -100 0 0");
        OtherPlayer.wait(context, world, 60, pilot, mate);
        check(context, world, kind + " with two aboard", wrong, pilot, mate);

        // Standing still, they look around: the boat stays as it is.
        world.getServer().runOnServer(server -> {
            look(pilot, 20);
            look(mate, 150);
        });
        OtherPlayer.wait(context, world, 60, pilot, mate);
        check(context, world, kind + " with two looking around", wrong, pilot, mate);

        mate.leave(world);
        // The server's word on a mount comes within five seconds.
        OtherPlayer.wait(context, world, 140, pilot);
        world.getServer().runOnServer(server -> look(pilot, -40));
        OtherPlayer.wait(context, world, 60, pilot);
        check(context, world, kind + " with its pilot alone", wrong, pilot);
        pilot.leave(world);
    }

    private static void look(OtherPlayer other, float yaw) {
        other.onServer().setYRot(yaw);
        other.onServer().setYHeadRot(yaw);
    }

    private static void check(ClientGameTestContext context, TestSingleplayerContext world, String when, StringBuilder wrong,
                              OtherPlayer... crew) {
        float[] facing = new float[1];
        Vec3 at = world.getServer().computeOnServer(server -> {
            Entity vehicle = crew[0].onServer().getRootVehicle();
            facing[0] = vehicle.getYRot();
            return vehicle.position();
        });
        String said = context.computeOnClient(minecraft -> {
            int mounts = 0;
            StringBuilder bad = new StringBuilder();
            for (OtherPlayer other : crew) {
                FarPlayer far = FarPlayerTracker.get().player(other.id);
                if (far == null || !far.showsPuppet(FarConfig.get())) {
                    bad.append(" a player has no copy;");
                    continue;
                }
                Entity mount = far.mountPuppet();
                if (mount == null) continue;
                mounts++;
                double off = mount.position().distanceTo(at);
                float turned = Math.abs(Mth.wrapDegrees(mount.getYRot() - facing[0]));
                Scene.log("crew " + when + ": drawn " + off + " blocks from its place, turned " + turned);
                if (off > 0.3) bad.append(" drawn ").append(off).append(" blocks from its place;");
                if (turned > 10) bad.append(" turned by ").append(turned).append(';');
            }
            Scene.log("crew " + when + ": drawn " + mounts + " times");
            if (mounts != 1) bad.append(" drawn ").append(mounts).append(" times;");
            return bad.toString();
        });
        if (!said.isEmpty()) wrong.append(' ').append(when).append(':').append(said);
    }
}
