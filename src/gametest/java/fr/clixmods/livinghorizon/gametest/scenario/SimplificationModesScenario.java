package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorKey;
import fr.clixmods.livinghorizon.render.impostor.PolygonStats;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.RestingPlayers;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Each kind of figure in a mode of its own (issue #440): mobs, boats and players who logged off,
 * 50 blocks off, pictured classic for one kind and octahedral for another, then the other way
 * round, then every kind off. Each kind's pictures must be looked up in its own mode, whatever
 * the others', and nothing pictured with every kind off; a shot of each, and of the impostor
 * screen with both kinds of sheets in it.
 */
public final class SimplificationModesScenario implements Scenario {
    private static final String[] MOBS = {"cow", "sheep", "pig", "villager", "horse", "iron_golem"};
    private static final String[] NAMES = {"ModeLeft", "ModeRight"};
    private static final int GROUND = -60;

    private record Case(String name, Simplification mobs, Simplification entities, Simplification players) {
        void apply(FarConfig config) {
            config.impostors = mobs;
            config.impostorEntities = entities;
            config.impostorPlayers = players;
        }
    }

    private static final Case[] CASES = {
            new Case("mobs-classic", Simplification.CLASSIC, Simplification.OCTAHEDRAL, Simplification.OCTAHEDRAL),
            new Case("mobs-octahedral", Simplification.OCTAHEDRAL, Simplification.CLASSIC, Simplification.CLASSIC),
            new Case("all-off", Simplification.OFF, Simplification.OFF, Simplification.OFF),
    };

    @Override
    public String name() {
        return "modes";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.entityDistanceScaling().set(5.0));
        Scene.configure(context, config -> {
            config.offlineLife = false;
            config.impostorDistance = 32;
            config.impostorPixels = 0;
            config.hideOccludedMobs = false;
        });
        List<String> failures = new ArrayList<>();
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.row(world, MOBS, 2, 50, 2.6);
            Scene.command(world, "execute at @p run summon oak_boat ~-4 ~ ~46");
            Scene.command(world, "execute at @p run summon birch_boat ~4 ~ ~46");
            for (int i = 0; i < NAMES.length; i++) {
                Scene.command(world, "tp @a " + (i * 6 - 3 + 0.5) + " " + GROUND + " 54.5 180 0");
                context.waitTicks(10);
                command(context, "livinghorizon debug offline test spawn " + NAMES[i]);
                context.waitTicks(5);
            }
            Scene.command(world, "tp @a 0.5 " + GROUND + " 0.5 0 0");
            context.waitTicks(60);
            context.runOnClient(minecraft -> minecraft.options.fov().set(30));

            for (Case each : CASES) {
                Scene.configure(context, each::apply);
                // The modes are read a few times a second.
                context.waitTicks(10);
                context.runOnClient(minecraft -> {
                    for (Entity figure : figures(minecraft)) ImpostorAtlas.request(ImpostorKey.of(figure), figure);
                });
                context.waitTicks(150);
                check(context, each, failures);
                Scene.screenshot(context, this, each.name);
                if (each.mobs != Simplification.OFF) Scene.screenshotAtlas(context, this);
            }
            // The mod's screen, the cursor over Simplified Mobs: its modes explained in its tooltip.
            context.setScreen(() -> new fr.clixmods.livinghorizon.ui.FarConfigScreen(null));
            context.getInput().setCursorPos(180, 171);
            context.waitTicks(5);
            Scene.screenshot(context, this, "tooltip");
            context.setScreen(() -> null);
            command(context, "livinghorizon debug offline test clear");
            context.runOnClient(minecraft -> minecraft.options.entityDistanceScaling().set(1.0));
        }
        if (!failures.isEmpty()) throw new AssertionError("modes: " + String.join("; ", failures));
    }

    /** Each figure looked up in its kind's mode: an octahedral sheet only where its kind is octahedral. */
    private static void check(ClientGameTestContext context, Case each, List<String> failures) {
        context.runOnClient(minecraft -> {
            int[] counts = new int[3], octahedral = new int[3], baked = new int[3];
            for (Entity figure : figures(minecraft)) {
                int kind = figure instanceof Player ? 2 : figure instanceof LivingEntity ? 0 : 1;
                Simplification mode = kind == 0 ? each.mobs : kind == 1 ? each.entities : each.players;
                ImpostorKey key = ImpostorKey.of(figure);
                counts[kind]++;
                if (ImpostorAtlas.octahedral(key)) octahedral[kind]++;
                ImpostorAtlas.Sheet sheet = ImpostorAtlas.sheet(key);
                if (sheet != null && sheet.octahedral() == mode.octahedral()) baked[kind]++;
                if (ImpostorAtlas.octahedral(key) != mode.octahedral()) {
                    failures.add(each.name + ": " + ImpostorKey.of(figure).type() + " looked up "
                            + (mode.octahedral() ? "classic" : "octahedral") + ", its kind is " + mode.id());
                }
            }
            Scene.log("modes " + each.name + " mobs=" + counts[0] + "/" + octahedral[0] + "/" + baked[0]
                    + " entities=" + counts[1] + "/" + octahedral[1] + "/" + baked[1]
                    + " players=" + counts[2] + "/" + octahedral[2] + "/" + baked[2]
                    + " (figures/octahedral/baked in their mode) drawn=" + PolygonStats.impostors()
                    + " models=" + PolygonStats.models() + " sheets=" + ImpostorAtlas.sheets());
            String[] kinds = {"mobs", "entities", "players"};
            Simplification[] modes = {each.mobs, each.entities, each.players};
            for (int kind = 0; kind < 3; kind++) {
                if (counts[kind] == 0) failures.add(each.name + ": no " + kinds[kind] + " found");
                else if (modes[kind].on() && baked[kind] == 0) {
                    failures.add(each.name + ": no " + kinds[kind] + " baked " + modes[kind].id());
                }
            }
            if (!each.mobs.on() && !each.entities.on() && !each.players.on() && PolygonStats.impostors() > 0) {
                failures.add(each.name + ": " + PolygonStats.impostors() + " pictures drawn with every kind off");
            }
        });
    }

    /** The mobs, the boats and the test players' puppets. */
    private static List<Entity> figures(Minecraft minecraft) {
        List<Entity> out = new ArrayList<>();
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (entity != minecraft.player && !(entity instanceof Player)) out.add(entity);
        }
        RestingPlayers resting = FarPlayerTracker.get().resting();
        for (RestingPlayers.Spot spot : resting.spots()) {
            for (String name : NAMES) {
                if (spot.name().equals(name)) {
                    Entity puppet = resting.puppet(minecraft.level, spot);
                    if (puppet != null) out.add(puppet);
                }
            }
        }
        return out;
    }

    private static void command(ClientGameTestContext context, String command) {
        context.runOnClient(minecraft -> minecraft.player.connection.sendCommand(command));
    }
}
