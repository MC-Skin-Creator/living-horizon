package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.CardMemory;
import fr.clixmods.livinghorizon.render.GraphicsMemory;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.ui.ImpostorScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Automatic Picture Memory as it is played: a crowd of mobs of different looks, some of which glow, on a
 * card of 4 GB with 800 MB free that the images eat into. Every look has its picture, nothing is said to be
 * over, and the limit follows; then the card runs nearly full, and the images in use stay. Screenshots
 * {@code automaticmemory-<step>} of the Simplified Images screen.
 */
public final class AutomaticMemoryScenario implements Scenario {
    private static final long MB = 1L << 20, TOTAL = 3962 * MB;
    private static final String[] PLAIN = {"cow", "pig", "chicken", "villager", "zombie", "skeleton", "creeper", "spider",
            "cave_spider", "enderman", "blaze", "wolf", "goat", "fox", "panda", "bee", "husk", "witch", "drowned", "stray"};

    /** What the game and other programs leave free, the images' part included. */
    private long left = 800 * MB;

    @Override
    public String name() {
        return "automaticmemory";
    }

    @Override
    public void run(ClientGameTestContext context) {
        FarConfig config = context.computeOnClient(minecraft -> FarConfig.get());
        Simplification mobs = config.impostors;
        int grid = config.impostorOctaGrid;
        boolean automatic = config.impostorMemoryAuto;
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            context.runOnClient(minecraft -> GraphicsMemory.pretendAsPlayed(
                    () -> CardMemory.of(TOTAL, Math.max(0, left - ImpostorAtlas.videoMemory().total()))));
            Scene.configure(context, c -> {
                c.impostors = Simplification.OCTAHEDRAL;
                c.impostorOctaGrid = 16;
                c.impostorMemoryAuto = true;
            });
            context.runOnClient(minecraft -> ImpostorAtlas.invalidate());
            List<String> looks = looks();
            for (int i = 0; i < looks.size(); i++) {
                String[] look = looks.get(i).split(" ", 2);
                Scene.command(world, "execute at @p run summon " + look[0] + " ~" + (i % 12 * 3 - 16) + " ~ ~" + (14 + i / 12 * 3)
                        + " {NoAI:1b,Silent:1b,PersistenceRequired:1b" + (look.length > 1 ? "," + look[1] : "") + "}");
            }
            settled(context, "crowd", looks.size());
            long crowd = context.computeOnClient(minecraft -> ImpostorAtlas.loaded(false));
            if (crowd <= 256 * MB) throw new AssertionError("The crowd is too small to need more than the least: " + crowd / MB);

            // Another program takes most of what was left: what is in use stays, and nothing is an error yet.
            left = context.computeOnClient(minecraft -> ImpostorAtlas.videoMemory().total()) + 100 * MB;
            context.waitTicks(300);
            settled(context, "less-left", looks.size());
        } finally {
            context.setScreen(() -> null);
            context.runOnClient(minecraft -> GraphicsMemory.pretend(null));
            Scene.configure(context, c -> {
                c.impostors = mobs;
                c.impostorOctaGrid = grid;
                c.impostorMemoryAuto = automatic;
            });
        }
    }

    private static List<String> looks() {
        List<String> looks = new ArrayList<>(List.of(PLAIN));
        for (int colour = 0; colour < 16; colour++) looks.add("sheep Color:" + colour + "b");
        for (int colour = 0; colour < 7; colour++) {
            for (int markings = 0; markings < 5; markings++) looks.add("horse Tame:1b,Variant:" + (colour | markings << 8));
        }
        for (int variant = 0; variant < 4; variant++) looks.add("llama Variant:" + variant);
        for (int variant = 0; variant < 5; variant++) looks.add("axolotl Variant:" + variant);
        for (int variant = 0; variant < 5; variant++) looks.add("parrot Variant:" + variant);
        for (String biome : new String[]{"desert", "jungle", "snow", "swamp"}) {
            for (String job : new String[]{"farmer", "librarian", "cleric", "armorer", "butcher", "fisherman", "shepherd", "mason"}) {
                looks.add("villager VillagerData:{type:" + biome + ",profession:" + job + ",level:2}");
            }
        }
        return looks;
    }

    /** Once nothing waits any more: every look pictured, none left out, the limit over what is held, no error. */
    private void settled(ClientGameTestContext context, String step, int looks) {
        int same = 0, sheets = -1;
        for (int i = 0; i < 300 && same < 6; i++) {
            context.waitTicks(10);
            int now = context.computeOnClient(minecraft -> ImpostorAtlas.waiting() > 0 ? -1 : ImpostorAtlas.sheets());
            same = now > 0 && now == sheets ? same + 1 : 0;
            sheets = now;
        }
        context.setScreen(() -> new ImpostorScreen(null));
        context.waitTicks(5);
        Scene.screenshot(context, this, step);
        String wrong = context.computeOnClient(minecraft -> {
            long held = ImpostorAtlas.loaded(false), limit = ImpostorAtlas.memoryLimit(false);
            CardMemory card = GraphicsMemory.read();
            CardMemory.Forecast forecast = GraphicsMemory.forecast();
            Scene.log("automaticmemory " + step + ": " + looks + " mobs, " + ImpostorAtlas.sheets() + " sheets, " + held / MB + " MB of "
                    + limit / MB + ", budget " + GraphicsMemory.budget() + ", " + card.free() / MB + " MB free, " + forecast.state()
                    + ", without room " + ImpostorAtlas.withoutRoom() + ", waiting " + ImpostorAtlas.waiting());
            if (ImpostorAtlas.withoutRoom() > 0) return "Mobs are left out for want of room";
            if (ImpostorAtlas.sheets() < looks * 9 / 10) return "Not every look has its picture";
            if (held > limit) return "The images are over their limit";
            if (forecast.state().error()) return "An error with room left on the card";
            return null;
        });
        context.setScreen(() -> null);
        if (same < 6) throw new AssertionError(step + ": pictures are still not made");
        if (wrong != null) throw new AssertionError(step + ": " + wrong);
    }
}
