package fr.clixmods.livinghorizon.gametest.scenario;

import com.mojang.blaze3d.platform.InputConstants;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.CardMemory;
import fr.clixmods.livinghorizon.render.GraphicsMemory;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.PictureNeed;
import fr.clixmods.livinghorizon.ui.FarConfigScreen;
import fr.clixmods.livinghorizon.ui.OctahedralScreen;
import fr.clixmods.livinghorizon.ui.SimplificationAdvancedScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The graphics card's memory above the settings: there on each screen whose settings weigh on it, never
 * moving as the rows scroll; what it says on made-up cards (with room, nearly full, without room for what
 * the settings allow, full, one that says nothing); and what it expects of other settings, against what
 * the images take once made again with them; then Automatic Picture Memory, clicked on. Screenshots {@code videomemoryleft-<card>}. The real card's
 * answer is logged first.
 */
public final class VideoMemoryLeftScenario implements Scenario {
    private static final long MB = 1L << 20;
    private static final String[] MOBS = {"cow", "pig", "sheep", "chicken", "villager", "zombie", "skeleton", "creeper",
            "spider", "horse", "wolf", "cat", "goat", "fox", "panda", "llama", "bee", "rabbit", "husk", "witch"};

    @Override
    public String name() {
        return "videomemoryleft";
    }

    @Override
    public void run(ClientGameTestContext context) {
        FarConfig before = context.computeOnClient(minecraft -> copy(FarConfig.get()));
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.log("videomemoryleft: this card " + context.computeOnClient(minecraft -> GraphicsMemory.read()));
            Scene.configure(context, config -> {
                config.impostors = config.impostorEntities = config.impostorPlayers = Simplification.OCTAHEDRAL;
                config.impostorOctaGrid = 8;
                config.impostorMemoryAuto = false;
                config.impostorPlayerMemory = 512;
                config.impostorMobMemory = 1024;
            });
            for (int i = 0; i < MOBS.length; i++) Scene.summon(world, MOBS[i], i % 5 * 4 - 8, 12 + i / 5 * 4, 0);

            baked(context);
            context.runOnClient(minecraft -> GraphicsMemory.pretend(CardMemory.of(12_288 * MB, 9000 * MB)));
            CardMemory.Forecast usual = expected(context, config -> {});
            near("the settings as they are", usual.expected(), usual.now());
            // The settings the bar answers to at once, before anything is made again.
            less("off", expected(context, config -> config.impostors = Simplification.OFF), usual);
            less("a coarser grid", expected(context, config -> config.impostorOctaGrid = 4), usual);
            CardMemory.Forecast finer = expected(context, config -> config.impostorOctaGrid = 16);
            less("the usual grid", usual, finer);
            // Everything made again with that grid takes about what was said.
            Scene.configure(context, config -> config.impostorOctaGrid = 16);
            context.runOnClient(minecraft -> ImpostorAtlas.invalidate());
            baked(context);
            near("a finer grid", finer.expected(), expected(context, config -> {}).now());

            still(context, () -> new OctahedralScreen(null), "octahedral");
            still(context, () -> new SimplificationAdvancedScreen(null), "advanced");
            still(context, () -> new FarConfigScreen(null), "room");
            expect(context, "room", CardMemory.of(12_288 * MB, 9000 * MB), "Simplified images:");
            expect(context, "tight", CardMemory.of(8192 * MB, 1700 * MB), "most of the video memory left");
            expect(context, "too-much", CardMemory.of(8192 * MB, 1200 * MB), "Not enough video memory");
            // The same card: asking for less is enough to put it right.
            Scene.configure(context, config -> config.impostorMobMemory = FarConfig.MIN_MOB_MEMORY);
            expect(context, "lowered", CardMemory.of(8192 * MB, 1200 * MB), "Simplified images:");
            expect(context, "full", CardMemory.of(8192 * MB, 0), "Video memory full!");
            expect(context, "free-unknown", CardMemory.of(8192 * MB, -1), "Simplified images:");
            expect(context, "unknown", CardMemory.UNKNOWN, "Simplified images:");
            leftToTheMod(context);
        } finally {
            context.runOnClient(minecraft -> GraphicsMemory.pretend(null));
            Scene.configure(context, config -> {
                config.impostors = before.impostors;
                config.impostorEntities = before.impostorEntities;
                config.impostorPlayers = before.impostorPlayers;
                config.impostorOctaGrid = before.impostorOctaGrid;
                config.impostorMobMemory = before.impostorMobMemory;
                config.impostorMemoryAuto = before.impostorMemoryAuto;
                config.impostorPlayerMemory = before.impostorPlayerMemory;
            });
            context.setScreen(() -> null);
        }
    }

    /**
     * Automatic Picture Memory: turned on by its row, which greys the two sliders out; the images then
     * follow the card and say what else to do once it is full. Then a lower limit gives back what nobody looks at.
     */
    private void leftToTheMod(ClientGameTestContext context) {
        Scene.configure(context, config -> config.impostorMobMemory = 1024);
        context.runOnClient(minecraft -> GraphicsMemory.pretend(CardMemory.of(12_288 * MB, 9000 * MB)));
        for (boolean automatic : new boolean[]{true, false, true}) {
            click(context, "Automatic Picture Memory");
            context.waitTicks(2);
            context.runOnClient(minecraft -> {
                if (FarConfig.get().impostorMemoryAuto != automatic) throw new AssertionError("The row did not set the memory to automatic: " + automatic);
                for (String slider : new String[]{"Mob Picture Memory", "Player Picture Memory"}) {
                    if (row(minecraft, slider).active == automatic) throw new AssertionError(slider + " with automatic " + automatic);
                }
            });
        }
        click(context, "Player Picture Memory");
        int players = context.computeOnClient(minecraft -> FarConfig.get().impostorPlayerMemory);
        if (players != 512) throw new AssertionError("Greyed out, the players' slider went to " + players);
        expect(context, "automatic", CardMemory.of(12_288 * MB, 9000 * MB), "Simplified images:");
        long roomy = context.computeOnClient(minecraft -> ImpostorAtlas.memoryLimit(false));
        expect(context, "automatic-small", CardMemory.of(2048 * MB, 1200 * MB), "Simplified images:");
        long small = context.computeOnClient(minecraft -> ImpostorAtlas.memoryLimit(false));
        Scene.log("videomemoryleft: automatic, up to " + roomy / MB + " MB for the mobs, " + small / MB + " on a small card");
        if (roomy <= 1024 * MB || small >= 512 * MB) throw new AssertionError("The images do not follow the card: " + roomy + ", " + small);
        expect(context, "automatic-full", CardMemory.of(2048 * MB, 0), "Close other programs");

        // A limit lowered by hand, and nobody looking at the mobs any more: their images go down to it.
        Scene.configure(context, config -> {
            config.impostorMemoryAuto = false;
            config.impostorMobMemory = FarConfig.MIN_MOB_MEMORY;
        });
        long before = context.computeOnClient(minecraft -> ImpostorAtlas.loaded(false));
        context.runOnClient(minecraft -> FarConfig.get().impostors = Simplification.OFF);
        context.waitTicks(400);
        long after = context.computeOnClient(minecraft -> ImpostorAtlas.loaded(false));
        Scene.log("videomemoryleft: with a lower limit, " + before / MB + " MB of images became " + after / MB);
        if (before > FarConfig.MIN_MOB_MEMORY * MB && after > FarConfig.MIN_MOB_MEMORY * MB * 3 / 2) {
            throw new AssertionError("The images gave nothing back: " + before + " bytes, then " + after);
        }
    }

    /** A left click in the middle of this row, scrolled to first: a row the list has not drawn yet has no place. */
    private static void click(ClientGameTestContext context, String name) {
        context.runOnClient(minecraft -> list(minecraft).setScrollAmount(0));
        for (int i = 0; i < 60; i++) {
            context.waitTicks(2);
            double[] at = context.computeOnClient(minecraft -> {
                AbstractSelectionList<?> list = list(minecraft);
                AbstractWidget row = row(minecraft, name);
                double x = row.getX() + row.getWidth() / 2.0, y = row.getY() + row.getHeight() / 2.0;
                // A row scrolled out of view keeps the place it had: whatever is there now is another one.
                boolean there = list.getChildAt(x, y).filter(entry -> ((ContainerEventHandler) entry).children().contains(row)).isPresent();
                if (!there || row.getY() < list.getY() || row.getBottom() > list.getBottom()) {
                    list.setScrollAmount(list.scrollAmount() + list.getHeight() / 2.0);
                    return null;
                }
                double scale = minecraft.getWindow().getGuiScale();
                return new double[]{x * scale, y * scale};
            });
            if (at == null) continue;
            context.getInput().setCursorPos(at[0], at[1]);
            context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            return;
        }
        throw new AssertionError("Could not scroll to " + name);
    }

    private static AbstractSelectionList<?> list(Minecraft minecraft) {
        for (GuiEventListener child : minecraft.screen.children()) {
            if (child instanceof AbstractSelectionList<?> found) return found;
        }
        throw new AssertionError("No rows of settings");
    }

    private static AbstractWidget row(Minecraft minecraft, String name) {
        for (Object entry : list(minecraft).children()) {
            for (GuiEventListener widget : ((ContainerEventHandler) entry).children()) {
                if (widget instanceof AbstractWidget found && found.getMessage().getString().startsWith(name + ":")) return found;
            }
        }
        throw new AssertionError("No row named " + name);
    }

    private static FarConfig copy(FarConfig config) {
        FarConfig copy = new FarConfig();
        copy.impostors = config.impostors;
        copy.impostorEntities = config.impostorEntities;
        copy.impostorPlayers = config.impostorPlayers;
        copy.impostorOctaGrid = config.impostorOctaGrid;
        copy.impostorMobMemory = config.impostorMobMemory;
        copy.impostorMemoryAuto = config.impostorMemoryAuto;
        copy.impostorPlayerMemory = config.impostorPlayerMemory;
        return copy;
    }

    /** Waits for every mob's pictures: as many sheets for three seconds, none waiting, and the count of looks read anew. */
    private static void baked(ClientGameTestContext context) {
        int sheets = -1, same = 0;
        for (int i = 0; i < 120 && same < 6; i++) {
            context.waitTicks(10);
            int now = context.computeOnClient(minecraft -> ImpostorAtlas.waiting() > 0 ? -1 : ImpostorAtlas.sheets());
            same = now > 0 && now == sheets ? same + 1 : 0;
            sheets = now;
        }
        if (same < 6) throw new AssertionError("The mobs' pictures are still not made: " + sheets);
    }

    /** What the images are expected to take with {@code change} made to the settings, which stay as they are. */
    private static CardMemory.Forecast expected(ClientGameTestContext context, Consumer<FarConfig> change) {
        return context.computeOnClient(minecraft -> {
            FarConfig other = copy(FarConfig.get());
            change.accept(other);
            return GraphicsMemory.forecast(new PictureNeed.Settings(other, GraphicsMemory.automatic()));
        });
    }

    private static void near(String what, long expected, long taken) {
        Scene.log("videomemoryleft: with " + what + ", expected " + expected / MB + " MB, taken " + taken / MB + " MB");
        if (Math.abs(expected - taken) > taken / 3) {
            throw new AssertionError("With " + what + " the images take " + taken + " bytes, " + expected + " were expected");
        }
    }

    private static void less(String what, CardMemory.Forecast less, CardMemory.Forecast more) {
        Scene.log("videomemoryleft: with " + what + ", " + less.expected() / MB + " MB rather than " + more.expected() / MB);
        if (less.expected() >= more.expected()) throw new AssertionError("The memory expected does not follow " + what);
    }

    /** The panel is on this screen, above the rows, and stays where it is when they scroll to their end. */
    private void still(ClientGameTestContext context, Supplier<Screen> screen, String name) {
        context.setScreen(screen);
        context.waitTicks(3);
        if (!name.equals("room")) Scene.screenshot(context, this, name);
        for (int end = 0; end < 2; end++) {
            boolean scroll = end == 1;
            context.runOnClient(minecraft -> {
                AbstractSelectionList<?> list = list(minecraft);
                AbstractWidget panel = panel(minecraft);
                if (panel.getBottom() > list.getY()) throw new AssertionError(name + ": the memory is over the rows");
                if (panel.getY() < 32 || panel.getX() < 0) throw new AssertionError(name + ": the memory is over the title");
                if (list.getBottom() - list.getY() < 50) throw new AssertionError(name + ": no room left for the rows");
                list.setScrollAmount(scroll ? 0 : list.maxScrollAmount());
            });
            context.waitTicks(3);
            if (!scroll && name.equals("room")) Scene.screenshot(context, this, "scrolled");
        }
    }

    /** With this card, the panel says {@code words}; a screenshot of it. */
    private void expect(ClientGameTestContext context, String card, CardMemory memory, String words) {
        context.runOnClient(minecraft -> GraphicsMemory.pretend(memory));
        context.waitTicks(3);
        String said = context.computeOnClient(minecraft -> panel(minecraft).getMessage().getString());
        Scene.screenshot(context, this, card);
        Scene.log("videomemoryleft " + card + ": " + said.replace('\n', ' '));
        if (!said.contains(words)) throw new AssertionError("With " + card + " the settings say \"" + said + "\"");
    }

    private static AbstractWidget panel(Minecraft minecraft) {
        for (GuiEventListener child : minecraft.screen.children()) {
            if (child instanceof AbstractWidget widget && widget.getClass().getSimpleName().equals("VideoMemoryPanel")) return widget;
        }
        throw new AssertionError("The settings say nothing of the graphics card's memory");
    }
}
