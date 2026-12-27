package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.List;

/**
 * Small Ships' ships left on a lake ({@code LH_NODE=1.21.4 run.sh smallships --with small-ships},
 * the newest version of the game it has a Fabric build for that these tests run on): each one has a
 * copy where it was once the server no longer sends it, with its sails, and is pictured with
 * Simplified Entities. Without Small Ships, nothing is checked.
 */
public final class SmallShipsScenario implements Scenario {
    private static final String[] SHIPS = {
            "smallships:cog", "smallships:brigg", "smallships:galley", "smallships:drakkar"};

    @Override
    public String name() {
        return "smallships";
    }

    @Override
    public void run(ClientGameTestContext context) {
        if (!FabricLoader.getInstance().isModLoaded("smallships")) {
            Scene.log("smallships: Small Ships not loaded, nothing checked (LH_NODE=1.21.4, --with small-ships)");
            return;
        }
        context.runOnClient(minecraft -> {
            minecraft.options.entityDistanceScaling().set(0.5);
            minecraft.options.renderDistance().set(16);
        });
        Scene.configure(context, config -> config.hideOccludedMobs = false);
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            // A lake ahead, past 32 blocks: a ship that vanishes closer is taken as gone for good.
            Scene.command(world, "fill -40 -63 40 40 -61 150 minecraft:water");
            double[][] at = {{30, 75}, {10, 75}, {-10, 75}, {-30, 75}};
            for (int i = 0; i < SHIPS.length; i++) {
                Scene.command(world, "summon " + SHIPS[i] + " " + at[i][0] + " -60 " + at[i][1]
                        + " {Rotation:[90f,0f],Type:\"spruce\",Sail:{State:4,Color:\"red\"}}");
            }
            context.waitTicks(100);
            context.runOnClient(minecraft -> minecraft.options.fov().set(30));
            for (String id : SHIPS) {
                String look = context.computeOnClient(minecraft -> look(live(id)));
                Scene.log("smallships: " + id + " sent as " + look);
                if (look == null) throw new AssertionError("smallships: " + id + " is not sent by the server");
            }
            Scene.screenshot(context, this, "near");

            // Walk away: the copies take over once the server no longer sends the ships.
            Scene.command(world, "tp @a 0 ~ -160 0 0");
            context.waitTicks(300);
            StringBuilder wrong = new StringBuilder();
            for (String id : SHIPS) {
                String look = context.computeOnClient(minecraft -> look(copy(id)));
                boolean live = context.computeOnClient(minecraft -> live(id) != null);
                List<ImpostorAtlas.Baked> sheets = context.computeOnClient(minecraft -> ImpostorAtlas.baked().stream()
                        .filter(baked -> baked.key().type().equals(id)).toList());
                Scene.log("smallships: " + id + ": sent by the server " + live + ", copy " + look + ", pictures " + sheets.size());
                if (look == null) wrong.append(" no copy of ").append(id).append(';');
                else if (!look.contains("=red")) wrong.append(" the sails of ").append(id).append(" lost their colour;");
                if (sheets.isEmpty()) wrong.append(" no picture of ").append(id).append(';');
            }
            Scene.screenshot(context, this, "remembered");
            Scene.screenshotAtlas(context, this);
            Scene.configure(context, config -> config.impostorEntities = Simplification.OFF);
            context.waitTicks(20);
            Scene.screenshot(context, this, "remembered-models");
            if (!wrong.isEmpty()) throw new AssertionError("smallships:" + wrong);
        }
    }

    /** Where a ship is, and the values the game synchronises of it: sails, colour, wood. */
    private static String look(Entity ship) {
        if (ship == null) return null;
        List<?> values = ship.getEntityData().getNonDefaultValues() == null ? List.of() : ship.getEntityData()
                .getNonDefaultValues().stream().map(value -> value.id() + "=" + value.value()).toList();
        return ship.blockPosition().toShortString() + " " + values;
    }

    private static Entity copy(String id) {
        MobMemory memory = FarPlayerTracker.get().mobs();
        return memory.shown().stream().filter(mob -> mob.type().equals(id)).findFirst()
                .map(MobMemory.Remembered::puppet).orElse(null);
    }

    /** The ship of this kind the server sends, or null. */
    private static Entity live(String id) {
        for (Entity entity : FarPlayerTracker.get().mobs().live()) {
            if (EntityType.getKey(entity.getType()).toString().equals(id)) return entity;
        }
        return null;
    }
}
