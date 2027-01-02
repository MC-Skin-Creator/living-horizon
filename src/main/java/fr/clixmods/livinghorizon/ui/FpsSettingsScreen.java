package fr.clixmods.livinghorizon.ui;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.render.DistancePreview.Shape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntFunction;

/**
 * What <i>Target FPS</i> may do, behind <i>FPS Settings...</i>: which settings it adjusts, whether it goes past the
 * player's own, and the least and the most it may use ({@code render/AdjustedSettings}). The switch and the frame
 * rate themselves are on {@link FarConfigScreen}.
 */
public final class FpsSettingsScreen extends SideOptionsScreen {
    private static final String KEY = "livinghorizon.options.";

    public FpsSettingsScreen(@Nullable Screen parent) {
        super(parent, Minecraft.getInstance().options, Component.translatable(KEY + "fpsSettings.title"));
    }

    @Override
    protected void addOptions() {
        if (list == null) return;
        FarConfig c = FarConfig.get();
        List<OptionInstance<Integer>> mobs = new ArrayList<>(), entities = new ArrayList<>(), players = new ArrayList<>();

        header(Component.translatable(KEY + "targetAdjusts"));
        list.addSmall(
                adjusts("targetMobs", c.targetMobs, v -> c.targetMobs = v, mobs, "maxDistantMobs", "mobMaxDistance"),
                adjusts("targetEntities", c.targetEntities, v -> c.targetEntities = v, entities, "entityMaxDistance"),
                adjusts("targetPlayers", c.targetPlayers, v -> c.targetPlayers = v, players, "playerMaxDistance", "maxOfflinePlayers"),
                adjusts("targetBirds", c.targetBirds, v -> c.targetBirds = v, List.of(), "birdDensity", "birdMaxDistance"));
        list.addBig(FarConfigScreen.bool("targetOnlyLower", c.targetOnlyLower, v -> c.targetOnlyLower = v));

        header(Component.translatable(KEY + "targetMobs"));
        mobs.addAll(limits("targetMostMobs", "targetLeastMobs", "targetMostMobs", "maxDistantMobs", FarConfig.MAX_MOBS,
                c.targetLeastMobs, c.targetMostMobs,
                v -> v == NumberSlider.UNLIMITED ? Component.translatable(KEY + "maxDistantMobs.max") : Component.literal(String.valueOf(v)),
                v -> c.targetLeastMobs = v, v -> c.targetMostMobs = v));
        mobs.addAll(distances("targetMostMobDistance", "mobMaxDistance", c.targetLeastMobDistance, c.targetMostMobDistance,
                v -> c.targetLeastMobDistance = v, v -> c.targetMostMobDistance = v));
        mobs.forEach(list::addBig);
        header(Component.translatable(KEY + "targetEntities"));
        entities.addAll(distances("targetMostEntityDistance", "entityMaxDistance", c.targetLeastEntityDistance, c.targetMostEntityDistance,
                v -> c.targetLeastEntityDistance = v, v -> c.targetMostEntityDistance = v));
        entities.forEach(list::addBig);
        header(Component.translatable(KEY + "targetPlayers"));
        players.addAll(distances("targetMostPlayerDistance", "playerMaxDistance", c.targetLeastPlayerDistance, c.targetMostPlayerDistance,
                v -> c.targetLeastPlayerDistance = v, v -> c.targetMostPlayerDistance = v));
        players.forEach(list::addBig);
        enable(mobs, c.targetMobs);
        enable(entities, c.targetEntities);
        enable(players, c.targetPlayers);
    }

    /** Whether the target adjusts {@code settings}, named in its tooltip; {@code limits} are greyed out while it does not. */
    private OptionInstance<Boolean> adjusts(String name, boolean value, Consumer<Boolean> set, List<OptionInstance<Integer>> limits,
                                            String... settings) {
        MutableComponent names = Component.empty();
        for (String setting : settings) {
            if (!names.getSiblings().isEmpty()) names.append(", ");
            names.append(Component.translatable(KEY + setting));
        }
        Tooltip tooltip = Tooltip.create(Component.translatable(KEY + "targetAdjusts.tooltip", names));
        return OptionInstance.createBoolean(KEY + name, v -> tooltip, value, v -> {
            set.accept(v);
            enable(limits, v);
        });
    }

    /** The limits of a distance, whose settings keep no limit as 0; {@code mostName} is the field of its most. */
    private List<OptionInstance<Integer>> distances(String mostName, String setting, int least, int most, Consumer<Integer> setLeast,
                                                    Consumer<Integer> setMost) {
        List<OptionInstance<Integer>> limits = limits(mostName, "targetLeastDistance", "targetMostDistance", setting,
                FarConfig.MAX_DISTANCE, least, most <= 0 ? NumberSlider.UNLIMITED : most,
                v -> v == NumberSlider.UNLIMITED ? Component.translatable(KEY + setting + ".zero") : Component.translatable(KEY + "blocks", v),
                setLeast, v -> setMost.accept(v == NumberSlider.UNLIMITED ? 0 : v));
        limits.forEach(limit -> distance(Shape.AROUND, limit));
        return limits;
    }

    /**
     * The least and the most the target may use for {@code setting}. One moved past the other takes it along. No limit
     * is {@link NumberSlider#UNLIMITED} here, on the most alone, and asks first ({@code mostName} is its field).
     */
    private List<OptionInstance<Integer>> limits(String mostName, String leastText, String mostText, String setting,
                                                 int last, int least, int most, IntFunction<Component> said, Consumer<Integer> setLeast,
                                                 Consumer<Integer> setMost) {
        List<OptionInstance<Integer>> pair = new ArrayList<>(2);
        OptionInstance.CaptionBasedToString<Integer> label = (caption, v) -> Options.genericValueLabel(caption, said.apply(v));
        Component name = Component.translatable(KEY + setting);
        pair.add(FarConfigScreen.slider(leastText, leastText, Component.translatable(KEY + "targetLeast.tooltip", name), 1, last, least,
                label, false, v -> {
                    setLeast.accept(v);
                    if (pair.get(1).get() < v) follow(pair.get(1), v);
                }));
        pair.add(FarConfigScreen.slider(mostName, mostText, Component.translatable(KEY + "targetMost.tooltip", name), 1, last, most,
                label, true, v -> {
                    setMost.accept(v);
                    if (pair.get(0).get() > v) follow(pair.get(0), v);
                }));
        return pair;
    }

    private void follow(OptionInstance<Integer> limit, int value) {
        limit.set(value);
        if (list != null && list.findOption(limit) instanceof NumberSlider row) row.refresh();
    }

    @Override
    public void removed() {
        FarConfig.save();
    }
}
