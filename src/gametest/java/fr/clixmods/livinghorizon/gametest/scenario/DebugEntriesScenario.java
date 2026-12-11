package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * The mod's two lines in the game's F3 debug options (F3 + F6): both are registered with the
 * game's own entries, as the game reads them (a list until 26.3, a client registry from 26.4),
 * and each writes its lines when the F3 screen asks. Taken on with the F3 screen open, for a look.
 * The F3 screen lists entries a mod can add from 1.21.9; before, there is nothing to check.
 */
public final class DebugEntriesScenario implements Scenario {
    @Override
    public String name() {
        return "debugentries";
    }

    @Override
    public void run(ClientGameTestContext context) {
        //? if >=1.21.9 {
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.summon(world, "cow", 0, 12, 0);
            context.runOnClient(minecraft -> {
                fr.clixmods.livinghorizon.debug.DebugHud.setEntry(true);
                minecraft.debugEntries.setStatus(fr.clixmods.livinghorizon.debug.FakeEntitiesDebugEntry.ID,
                        net.minecraft.client.gui.components.debug.DebugScreenEntryStatus.IN_OVERLAY);
                overlay(minecraft, true);
            });
            context.waitTicks(10);
            context.runOnClient(minecraft -> {
                var panel = lines(minecraft, entry(fr.clixmods.livinghorizon.debug.DebugHudEntry.ID));
                var entities = lines(minecraft, entry(fr.clixmods.livinghorizon.debug.FakeEntitiesDebugEntry.ID));
                Scene.log("debugentries panel " + panel.size() + " lines, entities " + entities.size() + " lines: "
                        + (entities.isEmpty() ? "" : entities.get(0)));
                if (!fr.clixmods.livinghorizon.debug.DebugHud.entryEnabled()) {
                    throw new AssertionError("the mod's F3 line is not on once turned on");
                }
                if (panel.isEmpty() || entities.isEmpty()) {
                    throw new AssertionError("an F3 entry wrote nothing: " + panel.size() + " and " + entities.size() + " lines");
                }
            });
            Scene.screenshot(context, this, "f3");
            context.runOnClient(minecraft -> {
                overlay(minecraft, false);
                fr.clixmods.livinghorizon.debug.DebugHud.setEntry(false);
            });
        }
        //?} else {
        /*Scene.log("debugentries: the F3 screen has no entries a mod can add before 1.21.9");
        *///?}
    }

    //? if >=1.21.9 {
    /** Shows or hides the F3 screen: renamed in 1.21.11. */
    private static void overlay(net.minecraft.client.Minecraft minecraft, boolean shown) {
        //? if >=1.21.11 {
        minecraft.debugEntries.setOverlayVisible(shown);
        //?} else
        /*minecraft.debugEntries.setF3Visible(shown);*/
    }

    /** The game's own entry for an id, as the F3 screen finds it; throws when it is not registered. */
    @SuppressWarnings("unchecked")
    private static net.minecraft.client.gui.components.debug.DebugScreenEntry entry(Object id) {
        //? if >=26.4 {
        /*var entry = net.minecraft.client.core.registries.BuiltInClientRegistries.DEBUG_SCREEN_ENTRY.getValue(
                (net.minecraft.resources.ResourceKey<net.minecraft.client.gui.components.debug.DebugScreenEntry>) id);
        *///?} else
        var entry = net.minecraft.client.gui.components.debug.DebugScreenEntries.getEntry((net.minecraft.resources.Identifier) id);
        if (entry == null) throw new AssertionError(id + " is not among the game's F3 entries");
        return entry;
    }

    /** The lines an entry writes, as the F3 screen would ask it for them. */
    private static java.util.List<String> lines(net.minecraft.client.Minecraft minecraft,
                                                net.minecraft.client.gui.components.debug.DebugScreenEntry entry) {
        java.util.List<String> out = new java.util.ArrayList<>();
        entry.display(new net.minecraft.client.gui.components.debug.DebugScreenDisplayer() {
            @Override
            public void addPriorityLine(String line) {
                out.add(line);
            }

            //? if >=26.4 {
            /*@Override
            public void addToGroup(net.minecraft.client.gui.components.debug.DebugGroup group, java.util.Collection<String> lines) {
                out.addAll(lines);
            }

            @Override
            public void addToGroup(net.minecraft.client.gui.components.debug.DebugGroup group, String line) {
                out.add(line);
            }

            @Override
            public void addFactToGroup(net.minecraft.client.gui.components.debug.DebugGroup group, String name,
                                       java.util.function.Consumer<net.minecraft.client.gui.components.debug.DebugFact> fact) {
                out.add(name);
            }

            @Override
            public void addToGroup(net.minecraft.client.gui.components.debug.DebugGroup group,
                                   net.minecraft.client.gui.components.debug.DebugCustomRenderer renderer) {
            }
            *///?} else {
            @Override
            public void addLine(String line) {
                out.add(line);
            }

            @Override
            public void addToGroup(net.minecraft.resources.Identifier group, java.util.Collection<String> lines) {
                out.addAll(lines);
            }

            @Override
            public void addToGroup(net.minecraft.resources.Identifier group, String line) {
                out.add(line);
            }
            //?}
        }, minecraft.level, null, null);
        return out;
    }
    //?}
}
