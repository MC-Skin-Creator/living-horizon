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
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * The welcome message: in front of the settings the first time they are opened, in every
 * language, its buttons on the screen and their text inside them, the Discord one lit when
 * hovered; Continue goes on to the settings and it is not shown again, not even after Restore
 * Defaults; the Discord button asks the game's question about that link, which comes back to
 * the settings.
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
            hover(context);
            Scene.screenshot(context, this, "discord-hovered");
            // Its only button without a text of its own: the text is drawn beside the logo.
            press(context, "");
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
        for (String key : List.of("livinghorizon.welcome.title", "livinghorizon.welcome.message", "livinghorizon.welcome.signature")) {
            if (!net.minecraft.locale.Language.getInstance().has(key)) problems.add(language + ": " + key + " is not translated");
        }
        int buttons = 0;
        for (GuiEventListener child : screen.children()) {
            // The title and the message are widgets too, from 1.21.6: the buttons alone.
            if (!(child instanceof AbstractButton widget)) continue;
            buttons++;
            if (widget.getX() < 0 || widget.getY() < 0 || widget.getX() + widget.getWidth() > screen.width
                    || widget.getY() + widget.getHeight() > screen.height) {
                problems.add(language + ": button " + buttons + " reaches past the screen");
            }
            boolean discord = widget == screen.discord();
            Component label = discord ? Component.translatable("livinghorizon.options.discord") : widget.getMessage();
            // The Discord button draws its logo before its text.
            int text = minecraft.font.width(label) + (discord ? 20 : 0);
            if (text > widget.getWidth() - 8) problems.add(language + ": " + label.getString() + " is wider than its button");
        }
        if (buttons != 2) problems.add(language + ": " + buttons + " buttons instead of 2");
        return problems;
    }

    /** The mouse over the Discord button, which lights up. */
    private static void hover(ClientGameTestContext context) {
        int[] at = context.computeOnClient(minecraft -> {
            Button button = ((WelcomeScreen) minecraft.screen).discord();
            double scale = minecraft.getWindow().getGuiScale();
            return new int[]{(int) ((button.getX() + button.getWidth() / 2) * scale), (int) ((button.getY() + button.getHeight() / 2) * scale)};
        });
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(3);
    }

    /** Presses the button whose text is the translation of {@code key} ("" for one without text), and lets the screen change. */
    private static void press(ClientGameTestContext context, String key) {
        LinksScenario.click(context, key, 0);
        context.waitTicks(5);
    }

    private static void expect(ClientGameTestContext context, java.util.function.Predicate<Minecraft> test, String failure) {
        if (!context.computeOnClient(test::test)) throw new AssertionError(failure);
    }
}
