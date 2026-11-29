package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.ui.MobTypesScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import java.util.Set;

/**
 * The list of mobs narrowed to one category (issue #384): with *Water mobs* chosen, only the
 * water mobs are listed, and *None* hides every one of them, while the others keep their switch.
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
        for (String group : new String[]{"all", "hostile", "friendly"}) {
            context.clickScreenButton(KEY + "group." + group);
            context.waitTicks(2);
        }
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
        // Back to every mob for the scenarios after this one.
        for (String group : new String[]{"water", "other"}) {
            context.clickScreenButton(KEY + "group." + group);
            context.waitTicks(2);
        }
        context.setScreen(() -> null);
        if (!wrong.isEmpty()) throw new AssertionError("mobcategories:" + wrong);
    }

    private static Set<String> listed(ClientGameTestContext context) {
        return context.computeOnClient(minecraft -> minecraft.screen instanceof MobTypesScreen types
                ? Set.copyOf(types.listedKinds()) : Set.of());
    }
}
