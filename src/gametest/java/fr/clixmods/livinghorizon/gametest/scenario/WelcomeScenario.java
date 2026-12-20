package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.ui.FarConfigScreen;
import fr.clixmods.livinghorizon.ui.LinkScreen;
import fr.clixmods.livinghorizon.ui.MobList;
import fr.clixmods.livinghorizon.ui.ProjectLink;
import fr.clixmods.livinghorizon.ui.WelcomeScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.ArrayList;
import java.util.List;

/**
 * The welcome message: in front of the settings the first time they are opened, in every
 * language, its buttons on the screen; Continue goes on to the settings and it is not shown
 * again, not even after Restore Defaults; the Discord button asks the game's question about
 * that link, which comes back to the settings.
 */
public final class WelcomeScenario implements Scenario {
    @Override
    public String name() {
        return "welcome";
    }

    @Override
    public void run(ClientGameTestContext context) {
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            List<String> problems = new ArrayList<>();
            try {
                for (String language : context.computeOnClient(OptionsScreenScenario::languages)) {
                    OptionsScreenScenario.setLanguage(context, language);
                    Scene.configure(context, config -> config.welcomeSeen = 0);
                    context.setScreen(() -> FarConfigScreen.open(null));
                    context.waitTicks(5);
                    problems.addAll(context.computeOnClient(minecraft -> check(minecraft, language)));
                    Scene.screenshot(context, this, language);
                }
            } finally {
                OptionsScreenScenario.setLanguage(context, "en_us");
            }
            problems.forEach(problem -> Scene.log("welcome: " + problem));
            if (!problems.isEmpty()) throw new AssertionError(problems.size() + " problems on the welcome screen");

            // Continue: on to the settings, and never again.
            Scene.configure(context, config -> config.welcomeSeen = 0);
            context.setScreen(() -> FarConfigScreen.open(null));
            context.waitTicks(5);
            press(context, "gui.continue");
            expect(context, minecraft -> minecraft.screen instanceof FarConfigScreen, "Continue did not open the settings");
            expect(context, minecraft -> FarConfig.get().welcomeSeen == WelcomeScreen.MESSAGE, "Continue did not mark the message as read");
            context.setScreen(() -> FarConfigScreen.open(null));
            context.waitTicks(5);
            expect(context, minecraft -> minecraft.screen instanceof FarConfigScreen, "the message came back once read");
            context.runOnClient(minecraft -> FarConfig.reset(MobList.all()));
            expect(context, minecraft -> FarConfig.get().welcomeSeen == WelcomeScreen.MESSAGE, "Restore Defaults showed the message again");

            // The Discord button: the game's question about the link, then the settings.
            Scene.configure(context, config -> config.welcomeSeen = 0);
            context.setScreen(() -> FarConfigScreen.open(null));
            context.waitTicks(5);
            press(context, "livinghorizon.options.discord");
            expect(context, minecraft -> minecraft.screen instanceof LinkScreen link && link.link() == ProjectLink.DISCORD,
                    "the Discord button did not ask about the Discord link");
            expect(context, minecraft -> FarConfig.get().welcomeSeen == WelcomeScreen.MESSAGE, "the Discord button did not mark the message as read");
            press(context, "gui.cancel");
            expect(context, minecraft -> minecraft.screen instanceof FarConfigScreen, "cancelling the link did not come back to the settings");
            Scene.log("welcome: shown once, then the settings");
            context.setScreen(() -> null);
        }
    }

    /** The two buttons of the welcome screen inside the screen, their text inside them, and its texts translated. */
    private static List<String> check(Minecraft minecraft, String language) {
        List<String> problems = new ArrayList<>();
        if (!(minecraft.screen instanceof WelcomeScreen screen)) {
            problems.add(language + ": the settings opened without the welcome message, on " + minecraft.screen);
            return problems;
        }
        for (String key : List.of("livinghorizon.welcome.title", "livinghorizon.welcome.message")) {
            if (!net.minecraft.locale.Language.getInstance().has(key)) problems.add(language + ": " + key + " is not translated");
        }
        int buttons = 0;
        for (GuiEventListener child : screen.children()) {
            // The title and the message are widgets too, from 1.21.6: the buttons alone.
            if (!(child instanceof net.minecraft.client.gui.components.AbstractButton widget)) continue;
            buttons++;
            if (widget.getX() < 0 || widget.getY() < 0 || widget.getX() + widget.getWidth() > screen.width
                    || widget.getY() + widget.getHeight() > screen.height) {
                problems.add(language + ": " + widget.getMessage().getString() + " reaches past the screen");
            }
            int text = minecraft.font.width(widget.getMessage());
            if (text > widget.getWidth() - 8) problems.add(language + ": " + widget.getMessage().getString() + " is wider than its button");
        }
        if (buttons != 2) problems.add(language + ": " + buttons + " buttons instead of 2");
        return problems;
    }

    /** Presses the button whose text is the translation of {@code key}, with the real mouse. */
    private static void press(ClientGameTestContext context, String key) {
        int[] at = context.computeOnClient(minecraft -> {
            double scale = minecraft.getWindow().getGuiScale();
            for (GuiEventListener child : minecraft.screen.children()) {
                if (child instanceof AbstractWidget widget && widget.getMessage().getContents() instanceof TranslatableContents t
                        && t.getKey().equals(key)) {
                    return new int[]{(int) ((widget.getX() + widget.getWidth() / 2) * scale),
                            (int) ((widget.getY() + widget.getHeight() / 2) * scale)};
                }
            }
            throw new AssertionError("no button " + key + " on " + minecraft.screen);
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(2);
        context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
    }

    private static void expect(ClientGameTestContext context, java.util.function.Predicate<Minecraft> test, String failure) {
        if (!context.computeOnClient(test::test)) throw new AssertionError(failure);
    }
}
