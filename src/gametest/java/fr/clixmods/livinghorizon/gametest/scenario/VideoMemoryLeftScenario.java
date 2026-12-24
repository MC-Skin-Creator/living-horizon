package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.CardMemory;
import fr.clixmods.livinghorizon.render.GraphicsMemory;
import fr.clixmods.livinghorizon.ui.FarConfigScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.resources.language.I18n;

import java.util.ArrayList;
import java.util.List;

/**
 * What the settings say of the graphics card's memory, under the picture memory sliders, on made-up
 * cards: with room, nearly full, without room for what the settings allow, full, and one that says
 * nothing; and the error coming and going as the setting changes. Screenshots
 * {@code videomemoryleft-<card>}. The real card's answer is logged first.
 */
public final class VideoMemoryLeftScenario implements Scenario {
    private static final long MB = 1L << 20;

    @Override
    public String name() {
        return "videomemoryleft";
    }

    @Override
    public void run(ClientGameTestContext context) {
        int mobs = context.computeOnClient(minecraft -> FarConfig.get().impostorMobMemory);
        int players = context.computeOnClient(minecraft -> FarConfig.get().impostorPlayerMemory);
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.log("videomemoryleft: this card " + context.computeOnClient(minecraft -> GraphicsMemory.read()));
            Scene.configure(context, config -> {
                config.impostors = config.impostorPlayers = Simplification.OCTAHEDRAL;
                config.impostorPlayerMemory = 512;
                config.impostorMobMemory = 1024;
            });
            context.setScreen(() -> new FarConfigScreen(null));
            context.waitTicks(5);

            expect(context, "room", CardMemory.of(12_288 * MB, 9000 * MB), "Simplified images:");
            expect(context, "tight", CardMemory.of(8192 * MB, 1700 * MB), "most of the video memory left");
            expect(context, "too-much", CardMemory.of(8192 * MB, 1200 * MB), "Not enough video memory");
            // The same card: asking for less is enough to put it right.
            Scene.configure(context, config -> config.impostorMobMemory = FarConfig.MIN_MOB_MEMORY);
            context.setScreen(() -> new FarConfigScreen(null));
            context.waitTicks(5);
            expect(context, "lowered", CardMemory.of(8192 * MB, 1200 * MB), "Simplified images:");
            expect(context, "full", CardMemory.of(8192 * MB, 0), "Video memory full!");
            expect(context, "free-unknown", CardMemory.of(8192 * MB, -1), "Simplified images:");
            expect(context, "unknown", CardMemory.UNKNOWN, "Simplified images:");
        } finally {
            context.runOnClient(minecraft -> GraphicsMemory.pretend(null));
            Scene.configure(context, config -> {
                config.impostorMobMemory = mobs;
                config.impostorPlayerMemory = players;
            });
            context.setScreen(() -> null);
        }
    }

    /** With this card, the text under the bar holds {@code words}; a screenshot of it. */
    private void expect(ClientGameTestContext context, String card, CardMemory memory, String words) {
        context.runOnClient(minecraft -> GraphicsMemory.pretend(memory));
        List<String> said = new ArrayList<>();
        for (int page = 0; page < 60 && said.size() < 2; page++) {
            context.waitTicks(1);
            said = context.computeOnClient(VideoMemoryLeftScenario::said);
        }
        context.waitTicks(2);
        Scene.screenshot(context, this, card);
        Scene.log("videomemoryleft " + card + ": " + said);
        if (said.size() < 2) throw new AssertionError("The settings say nothing of the graphics card's memory");
        if (!said.get(1).contains(words)) throw new AssertionError("With " + card + " the settings say \"" + said.get(1) + "\"");
    }

    /** The two rows' texts, once both are in view: scrolled towards them until then. */
    private static List<String> said(Minecraft minecraft) {
        AbstractSelectionList<?> list = null;
        for (GuiEventListener child : minecraft.screen.children()) {
            if (child instanceof AbstractSelectionList<?> found) list = found;
        }
        if (list == null) throw new AssertionError("The settings screen has no list");
        List<String> said = new ArrayList<>();
        AbstractWidget slider = null;
        for (AbstractWidget widget : widgets(list, new ArrayList<>())) {
            boolean shown = widget.getY() >= list.getY() && widget.getBottom() <= list.getBottom();
            if (widget.getClass().getSimpleName().equals("VideoMemoryRow") && shown) said.add(widget.getMessage().getString());
            if (widget.getMessage().getString().startsWith(I18n.get("livinghorizon.options.impostorMobMemory")) && shown) slider = widget;
        }
        if (said.size() == 2 && slider != null) return said;
        list.setScrollAmount(list.scrollAmount() + 30 > list.maxScrollAmount() ? 0 : list.scrollAmount() + 30);
        return List.of();
    }

    private static List<AbstractWidget> widgets(ContainerEventHandler parent, List<AbstractWidget> found) {
        for (GuiEventListener child : parent.children()) {
            if (child instanceof AbstractWidget widget) found.add(widget);
            if (child instanceof ContainerEventHandler inner) widgets(inner, found);
        }
        return found;
    }
}
