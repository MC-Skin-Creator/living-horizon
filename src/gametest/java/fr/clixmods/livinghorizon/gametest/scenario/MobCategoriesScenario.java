package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.ui.MobTypesScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import java.util.Set;

/**
 * The list of mobs narrowed to one category (issue #384): with *Water mobs* chosen, only the
 * water mobs are listed, a switch on Still goes on to Hidden, the button under the filter reads *Hide All: Water*, and it hides every
 * one of them, while the others keep their switch. The search, the filter and its two buttons stay
 * above the list, which starts below them. Every button holds its text in every language, the
 * shortcuts named after each category.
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
            config.stillMobTypes.add("minecraft:cod");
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
        // A switch goes on from where it stands: Still, then Hidden (before 1.21.11 it went back to Roaming).
        click(context, (types, unused) -> {
            int[] at = types.switchAt("minecraft:cod");
            return at == null ? null : types.switchButton("minecraft:cod");
        }, false);
        String cod = context.computeOnClient(minecraft -> minecraft.screen instanceof MobTypesScreen types
                ? types.switchText("minecraft:cod") : "");
        String hidden = context.computeOnClient(minecraft -> net.minecraft.network.chat.Component.translatable(KEY + "mode.hidden").getString());
        if (!cod.endsWith(hidden)) throw new AssertionError("mobcategories: the cod's switch went from Still to \"" + cod + "\", not Hidden");
        String hideText = context.computeOnClient(minecraft -> minecraft.screen instanceof MobTypesScreen types
                && types.shortcutButton(false) != null ? types.shortcutButton(false).getMessage().getString() : "");
        String expected = context.computeOnClient(minecraft -> net.minecraft.network.chat.Component.translatable(KEY + "none.group",
                net.minecraft.network.chat.Component.translatable(KEY + "group.water")).getString());
        if (!hideText.equals(expected)) throw new AssertionError("mobcategories: the shortcut reads \"" + hideText + "\", not \"" + expected + "\"");
        String above = context.computeOnClient(minecraft -> {
            if (!(minecraft.screen instanceof MobTypesScreen types)) return "no screen";
            var hide = types.shortcutButton(false);
            var group = types.groupButton();
            var top = types.listTop();
            if (hide == null || group == null) return "no shortcut or filter";
            if (hide.getY() <= group.getY()) return "the shortcuts are not under the filter";
            if (hide.getY() + hide.getHeight() > top) return "the shortcuts overlap the list";
            return "";
        });
        if (!above.isEmpty()) throw new AssertionError("mobcategories: " + above);
        click(context, MobTypesScreen::shortcutButton, false);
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
                    if (!(child instanceof net.minecraft.client.gui.components.AbstractButton button)) continue;
                    int width = minecraft.font.width(button.getMessage());
                    if (width > button.getWidth() - 4) out.append(' ').append(code).append(": \"")
                            .append(button.getMessage().getString()).append("\" is ").append(width).append(" px;");
                }
                // The shortcuts and the filter for every category, not only the one chosen.
                for (String group : new String[]{"all", "hostile", "friendly", "water", "other"}) {
                    var name = net.minecraft.network.chat.Component.translatable(KEY + "group." + group);
                    for (var text : new net.minecraft.network.chat.Component[]{
                            net.minecraft.network.chat.Component.translatable(KEY + "all.group", name),
                            net.minecraft.network.chat.Component.translatable(KEY + "none.group", name),
                            net.minecraft.network.chat.CommonComponents.optionNameValue(
                                    net.minecraft.network.chat.Component.translatable(KEY + "group"), name)}) {
                        int width = minecraft.font.width(text);
                        if (width > 150 - 4) out.append(' ').append(code).append(": \"")
                                .append(text.getString()).append("\" is ").append(width).append(" px;");
                    }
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

    /** Clicks the category button. */
    private static void nextGroup(ClientGameTestContext context) {
        click(context, (types, unused) -> types.groupButton(), false);
    }

    /** Clicks one of the screen's buttons in its middle, the cursor taken off it after. */
    private static void click(ClientGameTestContext context,
                              java.util.function.BiFunction<MobTypesScreen, Boolean, net.minecraft.client.gui.components.AbstractWidget> which,
                              boolean arg) {
        double[] at = context.computeOnClient(minecraft -> {
            var button = minecraft.screen instanceof MobTypesScreen types ? which.apply(types, arg) : null;
            double scale = minecraft.getWindow().getGuiScale();
            return button == null ? null : new double[]{(button.getX() + button.getWidth() / 2.0) * scale,
                    (button.getY() + button.getHeight() / 2.0) * scale};
        });
        if (at == null) throw new AssertionError("mobcategories: the button is not on screen");
        context.getInput().setCursorPos(at[0], at[1]);
        // The left button is 0 up to 26.2 and 1 from 26.3.
        context.getInput().pressMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT);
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
