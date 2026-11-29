package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.ui.MobTypesScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import java.util.Set;

/**
 * The list of mobs narrowed to one category (issue #384): with *Water mobs* chosen, only the
 * water mobs are listed, and *None* hides every one of them, while the others keep their switch;
 * the filter and the buttons under the list hold their text in every language.
 */
public final class MobCategoriesScenario implements Scenario {
    private static final String KEY = "livinghorizon.options.mobTypes.";

    @Override
    public String name() {
        return "mobcategories";
    }

    @Override
    public void run(ClientGameTestContext context) {
        Scene.configure(context, config -> {
            config.setMobShown("minecraft:cod", true);
            config.setMobShown("minecraft:cow", true);
        });
        context.setScreen(() -> new MobTypesScreen(null));
        context.waitTicks(2);
        Set<String> all = listed(context);
        if (!all.contains("minecraft:cow") || !all.contains("minecraft:cod")) {
            throw new AssertionError("mobcategories: every mob is not listed at first: " + all);
        }
        // All, Hostile, Friendly, then Water.
        for (int i = 0; i < 3; i++) nextGroup(context);
        Set<String> water = listed(context);
        Scene.log("mobcategories water=" + water);
        Scene.screenshot(context, this, "water");
        for (String id : new String[]{"minecraft:cod", "minecraft:salmon", "minecraft:squid", "minecraft:axolotl"}) {
            if (!water.contains(id)) throw new AssertionError("mobcategories: " + id + " is not among the water mobs");
        }
        if (water.contains("minecraft:cow") || water.contains("minecraft:zombie")) {
            throw new AssertionError("mobcategories: a mob of another category among the water mobs: " + water);
        }
        context.clickScreenButton(KEY + "none");
        context.waitTicks(2);
        String wrong = context.computeOnClient(minecraft -> {
            FarConfig config = FarConfig.get();
            StringBuilder out = new StringBuilder();
            for (String id : water) if (config.mobTypes.contains(id)) out.append(' ').append(id).append(" still shown;");
            if (!config.mobTypes.contains("minecraft:cow")) out.append(" the cow was hidden too;");
            return out.toString();
        });
        Scene.screenshot(context, this, "water-none");
        // In every language: the filter and the buttons under the list hold their text. French shown.
        StringBuilder tooWide = new StringBuilder();
        for (String code : context.computeOnClient(MobCategoriesScenario::languages)) {
            context.setScreen(() -> null);
            setLanguage(context, code);
            context.setScreen(() -> new MobTypesScreen(null));
            context.waitTicks(3);
            String wide = context.computeOnClient(minecraft -> {
                StringBuilder out = new StringBuilder();
                for (var child : minecraft.screen.children()) {
                    if (!(child instanceof net.minecraft.client.gui.components.Button button)) continue;
                    int width = minecraft.font.width(button.getMessage());
                    if (width > button.getWidth() - 4) out.append(' ').append(code).append(": \"")
                            .append(button.getMessage().getString()).append("\" is ").append(width).append(" px;");
                }
                return out.toString();
            });
            tooWide.append(wide);
            if (code.equals("fr_fr")) Scene.screenshot(context, this, "water-fr");
        }
        context.setScreen(() -> null);
        setLanguage(context, "en_us");
        if (!tooWide.isEmpty()) throw new AssertionError("mobcategories: too wide:" + tooWide);
        context.setScreen(() -> new MobTypesScreen(null));
        context.waitTicks(2);
        // Back to every mob for the scenarios after this one.
        nextGroup(context);
        nextGroup(context);
        context.setScreen(() -> null);
        if (!wrong.isEmpty()) throw new AssertionError("mobcategories:" + wrong);
    }

    /** Clicks the category button, inside the list where the screen's own search for buttons does not look. */
    private static void nextGroup(ClientGameTestContext context) {
        double[] at = context.computeOnClient(minecraft -> {
            int[] middle = minecraft.screen instanceof MobTypesScreen types ? types.groupAt() : null;
            double scale = minecraft.getWindow().getGuiScale();
            return middle == null ? null : new double[]{middle[0] * scale, middle[1] * scale};
        });
        if (at == null) throw new AssertionError("mobcategories: the category button is not on screen");
        context.getInput().setCursorPos(at[0], at[1]);
        context.getInput().pressMouse(0);
        // Off the button, or its tooltip covers the list in the screenshots.
        context.getInput().setCursorPos(4, 4);
        context.waitTicks(2);
    }

    /** Switches the game's language and waits for it to be read. */
    private static void setLanguage(ClientGameTestContext context, String code) {
        context.runOnClient(minecraft -> {
            minecraft.getLanguageManager().setSelected(code);
            minecraft.options.languageCode = code;
            minecraft.reloadResourcePacks();
        });
        context.waitFor(minecraft -> minecraft.getOverlay() == null);
        context.waitTicks(5);
    }

    /** The languages the mod has a file for. */
    private static java.util.List<String> languages(net.minecraft.client.Minecraft minecraft) {
        return minecraft.getResourceManager()
                .listResources("lang", id -> id.getNamespace().equals("livinghorizon") && id.getPath().endsWith(".json"))
                .keySet().stream()
                .map(id -> id.getPath().substring("lang/".length(), id.getPath().length() - ".json".length()))
                .sorted().toList();
    }

    private static Set<String> listed(ClientGameTestContext context) {
        return context.computeOnClient(minecraft -> minecraft.screen instanceof MobTypesScreen types
                ? Set.copyOf(types.listedKinds()) : Set.of());
    }
}
