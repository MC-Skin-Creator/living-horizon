package fr.clixmods.livinghorizon.ui;

import com.mojang.serialization.Codec;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.QualityPreset;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.render.DistancePreview.Shape;
import fr.clixmods.livinghorizon.render.TargetFps;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The settings, in game: the same list of buttons and sliders as the game's own option
 * screens. Opened from Mod Menu's "Configure" button, the settings key, or
 * {@code /livinghorizon config}. Every change applies at once and is written to
 * {@code config/livinghorizon.json} when the screen closes. Which mobs are shown is
 * chosen on {@link MobTypesScreen}.
 */
public final class FarConfigScreen extends SideOptionsScreen {
    private static final String KEY = "livinghorizon.options.";

    /**
     * Beside the title: one button per {@link ProjectLink}, then the changelog's, only their icon
     * drawn over them, which says what they are.
     */
    private static final int LOGO_BUTTON = 20;
    private static final int LOGO_GAP = 2;
    /** Between the end of the title and the first icon, and from the icons to the column's edge. */
    private static final int MARGIN = 6;

    private final @Nullable Screen parent;
    private final List<Button> links = new ArrayList<>();
    private @Nullable Button changelog;
    private @Nullable StringWidget titleWidget;
    /** How far left the title and the icons were moved to fit a narrow column. */
    private int titleShift;

    public FarConfigScreen(@Nullable Screen parent) {
        super(parent, Minecraft.getInstance().options, Component.translatable(KEY + "title"));
        this.parent = parent;
    }

    /**
     * The settings as a player opens them, from any of the mod's entries: the welcome message
     * first, once ({@link WelcomeScreen}). A screen of the mod reopening them keeps the constructor.
     */
    public static Screen open(@Nullable Screen parent) {
        return WelcomeScreen.before(new FarConfigScreen(parent));
    }

    /** The rows greyed out while Target FPS is on, by the name of their setting. */
    private final java.util.Map<String, OptionInstance<Integer>> adjusted = new java.util.LinkedHashMap<>();

    @Override
    protected void addOptions() {
        if (list == null) return;
        FarConfig c = FarConfig.get();

        header(Component.translatable(KEY + "general"));
        QualityPreset preset = QualityPreset.of(c);
        list.addSmall(
                Button.builder(Component.translatable(KEY + "preset",
                                Component.translatable(KEY + "preset." + (preset == null ? "custom" : preset.id()))), b -> {
                            QualityPreset.next(FarConfig.get()).apply(FarConfig.get());
                            // A fresh screen: rebuildWidgets() would stack a second layout on the first.
                            minecraft.setScreen(new FarConfigScreen(parent));
                        })
                        .tooltip(Tooltip.create(Component.translatable(KEY + "preset.tooltip"))).build(),
                bool("easterEggs", c.easterEggs, v -> c.easterEggs = v).createButton(minecraft.options, 0, 0, 150));
        adjusted.clear();
        // Its frame rate beside it, there only while it is on; what it adjusts is greyed out meanwhile.
        AbstractWidget targetFps = targetFps(c).createButton(minecraft.options, 0, 0, 150);
        OptionsButton.show(targetFps, c.targetFpsOn);
        list.addSmall(OptionInstance.createBoolean(KEY + "targetFpsOn", v -> Tooltip.create(targetFpsTooltip()), c.targetFpsOn, v -> {
            c.targetFpsOn = v;
            OptionsButton.show(targetFps, v);
            showAdjusted();
        }).createButton(minecraft.options, 0, 0, 150), targetFps);
        list.addSmall(
                bool("dissolveMobs", c.dissolveMobs, v -> c.dissolveMobs = v).createButton(minecraft.options, 0, 0, 150),
                Button.builder(Component.translatable(KEY + "debug"), b -> minecraft.setScreen(new DebugScreen(this)))
                        .tooltip(Tooltip.create(Component.translatable(KEY + "debug.tooltip"))).build());

        // Distances take a whole row: their names are long, as the game's own are. Each is drawn
        // in the world behind the screen while it is hovered or changed (distance()).
        header(Component.translatable(KEY + "impostorsSection"));
        subheader(Component.translatable(KEY + "simplification"));
        // A row each: a kind's name and its mode are too long for half a row in most languages.
        list.addBig(mode("impostors", Simplification.ALL, c.impostors, v -> c.impostors = v));
        list.addBig(mode("impostorEntities", Simplification.ALL, c.impostorEntities, v -> c.impostorEntities = v));
        list.addBig(mode("impostorPlayers", Simplification.ALL, c.impostorPlayers, v -> c.impostorPlayers = v));
        list.addBig(mode("impostorBirds", Simplification.FLAT, c.impostorBirds, v -> c.impostorBirds = v));
        list.addSmall(bool("impostorAnimation", c.impostorAnimation, v -> c.impostorAnimation = v),
                bool("impostorPlayerPostures", c.impostorPlayerPostures, v -> c.impostorPlayerPostures = v));
        list.addBig(distance(Shape.AROUND, blocks("impostorDistance", 0, FarConfig.MAX_IMPOSTOR_DISTANCE,
                c.impostorDistance, v -> c.impostorDistance = v)));
        list.addBig(unit("impostorPixels", "pixels", 0, FarConfig.MAX_IMPOSTOR_PIXELS, c.impostorPixels,
                v -> c.impostorPixels = v));
        list.addBig(distance(Shape.AROUND, blocks("impostorAnimationDistance", FarConfig.MIN_ANIMATION_DISTANCE,
                FarConfig.MAX_ANIMATION_DISTANCE, c.impostorAnimationDistance, v -> c.impostorAnimationDistance = v)));
        // Chosen by the mod, or with the two sliders under it, greyed out meanwhile.
        List<OptionInstance<Integer>> memory = List.of(
                unit("impostorMobMemory", "megabytes", FarConfig.MIN_MOB_MEMORY, FarConfig.MAX_MOB_MEMORY,
                        c.impostorMobMemory, v -> c.impostorMobMemory = v),
                unit("impostorPlayerMemory", "megabytes", FarConfig.MIN_PLAYER_MEMORY, FarConfig.MAX_PLAYER_MEMORY,
                        c.impostorPlayerMemory, v -> c.impostorPlayerMemory = v));
        list.addBig(bool("impostorMemoryAuto", c.impostorMemoryAuto, v -> {
            c.impostorMemoryAuto = v;
            enable(memory, !v);
        }));
        memory.forEach(list::addBig);
        enable(memory, !c.impostorMemoryAuto);
        list.addSmall(opens(this, "simplificationAdvanced", SimplificationAdvancedScreen::new),
                Button.builder(Component.translatable(KEY + "impostorOctaSettings"), b -> minecraft.setScreen(new OctahedralScreen(this)))
                        .tooltip(Tooltip.create(Component.translatable(KEY + "impostorOctaSettings.tooltip"))).build());

        header(Component.translatable(KEY + "players"));
        list.addSmall(bool("enabled", c.enabled, v -> c.enabled = v).createButton(minecraft.options, 0, 0, 150), null);
        list.addBig(adjusted("playerMaxDistance", distance(Shape.AROUND, reach("playerMaxDistance", c.playerMaxDistance, v -> c.playerMaxDistance = v))));
        subheader(Component.translatable(KEY + "players.offline"));
        list.addSmall(
                bool("offlinePlayers", c.offlinePlayers, v -> c.offlinePlayers = v),
                adjusted("maxOfflinePlayers", integer("maxOfflinePlayers", 0, FarConfig.MAX_OFFLINE, c.maxOfflinePlayers,
                        v -> c.maxOfflinePlayers = v, FarConfig.UNLIMITED_OFFLINE)),
                bool("offlineLife", c.offlineLife, v -> c.offlineLife = v),
                distance(Shape.AROUND, blocks("offlineRoam", 8, 128, c.offlineRoam, v -> c.offlineRoam = v)));
        list.addSmall(opens(this, "playersAdvanced", PlayersAdvancedScreen::new), null);

        // In three parts, as on Sodium's page: what goes for both, then the mobs, then the other entities.
        header(Component.translatable(KEY + "mobs"));
        subheader(Component.translatable(KEY + "mobs.general"));
        list.addSmall(opens(this, "chooseMobs", MobTypesScreen::new), opens(this, "mobsAdvanced", MobsAdvancedScreen::new));
        subheader(Component.translatable(KEY + "mobs.creatures"));
        // The guessed mobs beside the mobs: Max Mobs and Mob Render Distance count both.
        list.addSmall(
                bool("distantMobs", c.distantMobs, v -> c.distantMobs = v),
                bool("seedMobs", c.seedMobs, v -> c.seedMobs = v));
        list.addSmall(adjusted("maxDistantMobs", integer("maxDistantMobs", 0, FarConfig.MAX_MOBS, c.maxDistantMobs,
                v -> c.maxDistantMobs = v, FarConfig.UNLIMITED_MOBS)));
        list.addBig(adjusted("mobMaxDistance", distance(Shape.AROUND, reach("mobMaxDistance", c.mobMaxDistance, v -> c.mobMaxDistance = v))));
        list.addBig(unit("animationMinPixels", "pixels", 0, 40, c.animationMinPixels, v -> c.animationMinPixels = v));
        list.addBig(distance(Shape.AROUND, reach("animationMaxDistance", c.animationMaxDistance, v -> c.animationMaxDistance = v)));
        subheader(Component.translatable(KEY + "mobs.entities"));
        list.addSmall(
                bool("distantEntities", c.distantEntities, v -> c.distantEntities = v),
                integer("maxDistantEntities", 0, FarConfig.MAX_MOBS, c.maxDistantEntities,
                        v -> c.maxDistantEntities = v, FarConfig.UNLIMITED_MOBS));
        list.addBig(adjusted("entityMaxDistance", distance(Shape.AROUND, reach("entityMaxDistance", c.entityMaxDistance, v -> c.entityMaxDistance = v))));
        list.addSmall(bool("groundItems", c.groundItems, v -> c.groundItems = v).createButton(minecraft.options, 0, 0, 150), null);
        list.addBig(distance(Shape.AROUND, blocks("itemMaxDistance", FarConfig.MIN_ITEM_DISTANCE, FarConfig.MAX_ITEM_DISTANCE,
                c.itemMaxDistance, v -> c.itemMaxDistance = v)));

        header(Component.translatable(KEY + "birds"));
        list.addSmall(
                bool("skyBirds", c.skyBirds, v -> c.skyBirds = v),
                adjusted("birdDensity", unit("birdDensity", "percent", 0, FarConfig.MAX_BIRD_DENSITY, c.birdDensity, v -> c.birdDensity = v)));
        list.addBig(adjusted("birdMaxDistance", distance(Shape.AROUND, blocks("birdMaxDistance", 100, FarConfig.MAX_BIRD_DISTANCE,
                c.birdMaxDistance, v -> c.birdMaxDistance = v))));
        list.addSmall(
                choice("birdStyle", List.of("3d", "2d"), c.birdStyle, v -> c.birdStyle = v).createButton(minecraft.options, 0, 0, 150),
                Button.builder(Component.translatable(KEY + "chooseBirds"), b -> minecraft.setScreen(new BirdTypesScreen(this)))
                        .tooltip(Tooltip.create(Component.translatable(KEY + "chooseBirds.tooltip"))).build());
        list.addSmall(opens(this, "birdsAdvanced", BirdsAdvancedScreen::new), null);
        showAdjusted();
    }

    @Override
    protected boolean showsVideoMemory() {
        return true;
    }

    @Override
    protected void addTitle() {
        super.addTitle();
        links.clear();
        for (ProjectLink link : ProjectLink.values()) {
            links.add(addRenderableWidget(Button.builder(Component.empty(), b -> LinkScreen.open(this, link))
                    .size(LOGO_BUTTON, LOGO_BUTTON)
                    .tooltip(Tooltip.create(Component.translatable(KEY + link.key + ".tooltip"))).build()));
        }
        changelog = addRenderableWidget(Button.builder(Component.empty(), b -> minecraft.setScreen(new ChangelogScreen(this)))
                .size(LOGO_BUTTON, LOGO_BUTTON)
                .tooltip(Tooltip.create(Component.translatable(KEY + "changelog.tooltip"))).build());
        titleWidget = null;
        layout.visitWidgets(widget -> {
            if (widget instanceof StringWidget text && text.getMessage() == title) titleWidget = text;
        });
    }

    /**
     * The icons go where the title ends, in the middle of the header: the links, then the
     * changelog. On a narrow column the title and the icons slide left together to fit.
     */
    @Override
    protected void repositionElements() {
        super.repositionElements();
        if (changelog == null) return;
        List<Button> row = new ArrayList<>(links);
        row.add(changelog);
        int rowWidth = row.size() * LOGO_BUTTON + (row.size() - 1) * LOGO_GAP;
        int start = columnWidth() / 2 + font.width(title) / 2 + MARGIN;
        titleShift = Math.max(0, start + rowWidth + MARGIN - columnWidth());
        if (titleWidget != null) titleWidget.setX(titleWidget.getX() - titleShift);
        int x = start - titleShift;
        for (Button button : row) {
            button.setX(x);
            button.setY((layout.getHeaderHeight() - LOGO_BUTTON) / 2);
            x += LOGO_BUTTON + LOGO_GAP;
        }
    }

    /** The version stays under the title when the title was moved. */
    @Override
    protected int titleCentre() {
        return super.titleCentre() - titleShift;
    }

    @Override
    protected void drawOver(GuiGraphics graphics) {
        ProjectLink[] all = ProjectLink.values();
        for (int i = 0; i < links.size() && i < all.length; i++) {
            Button button = links.get(i);
            Icons.draw(graphics, all[i].icon, button.getX() + (LOGO_BUTTON - Icons.SIZE) / 2,
                    button.getY() + (LOGO_BUTTON - Icons.SIZE) / 2);
        }
        if (changelog != null) {
            Icons.changelog(graphics, changelog.getX() + (LOGO_BUTTON - Icons.SIZE) / 2,
                    changelog.getY() + (LOGO_BUTTON - Icons.SIZE) / 2);
        }
    }

    /** Restore defaults sits beside Done: it is about every setting of the screen, not the birds. */
    @Override
    protected void addFooter() {
        //? if >=1.20.2 {
        LinearLayout row = LinearLayout.horizontal().spacing(8);
        //?} else {
        /*// Before 1.20.2 the row spreads its buttons over its own width: two of 150 and a gap of 8.
        LinearLayout row = new LinearLayout(2 * 150 + 8, 20, LinearLayout.Orientation.HORIZONTAL);
        *///?}
        row.addChild(Button.builder(Component.translatable(KEY + "restoreDefaults"), b -> restoreDefaults())
                .tooltip(Tooltip.create(Component.translatable(KEY + "restoreDefaults.tooltip"))).width(150).build());
        row.addChild(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).width(150).build());
        layout.addToFooter(row);
    }

    @Override
    public void removed() {
        FarConfig.save();
    }

    /** Asks, then puts every setting back to its default and reopens the screen to show them. */
    private void restoreDefaults() {
        minecraft.setScreen(new ConfirmScreen(yes -> {
            if (yes) FarConfig.reset(MobList.all());
            minecraft.setScreen(yes ? new FarConfigScreen(parent) : this);
        }, Component.translatable(KEY + "restoreDefaults"), Component.translatable(KEY + "restoreDefaults.confirm")));
    }

    /** A button named and explained by {@code name}, opening a screen that goes back to {@code from}. */
    static Button opens(Screen from, String name, java.util.function.Function<Screen, Screen> screen) {
        return Button.builder(Component.translatable(KEY + name), b -> {
                    Minecraft minecraft = Minecraft.getInstance();
                    minecraft.setScreen(screen.apply(from));
                })
                .tooltip(Tooltip.create(Component.translatable(KEY + name + ".tooltip"))).build();
    }

    /** A button that forgets something, asking first: what is forgotten does not come back. */
    static Button forgets(Screen from, String name, Runnable action) {
        return Button.builder(Component.translatable(KEY + name), b -> {
                    Minecraft minecraft = Minecraft.getInstance();
                    minecraft.setScreen(new ConfirmScreen(yes -> {
                        if (yes) action.run();
                        minecraft.setScreen(from);
                    }, Component.translatable(KEY + name), Component.translatable(KEY + name + ".confirm")));
                })
                .tooltip(Tooltip.create(Component.translatable(KEY + name + ".tooltip"))).build();
    }

    /** One of the settings Target FPS adjusts ({@code render/AdjustedSettings}), by its name. */
    private OptionInstance<Integer> adjusted(String name, OptionInstance<Integer> setting) {
        adjusted.put(name, setting);
        return setting;
    }

    /** With Target FPS on, those rows greyed out, each at what the mod uses right now; the player's own otherwise. */
    private void showAdjusted() {
        if (list == null) return;
        FarConfig c = FarConfig.get();
        adjusted.forEach((name, setting) -> {
            if (!(list.findOption(setting) instanceof NumberSlider row)) return;
            row.active = !c.targetFpsOn;
            if (!c.targetFpsOn) {
                row.standIn(null);
                return;
            }
            Integer now = TargetFps.now(name);
            // A distance without a limit is kept as 0.
            int shown = now == null ? setting.get() : now <= 0 && name.endsWith("MaxDistance") ? NumberSlider.UNLIMITED : now;
            row.standIn(new NumberSlider.StandIn(shown, now == null ? ChatFormatting.GRAY : TargetFps.colour(),
                    adjustedNote(row.own()).append(Impact.after(Component.translatable(KEY + name + ".tooltip"), name))));
        });
    }

    /** Over a setting's tooltip while Target FPS adjusts it: why it is greyed out, and the player's own, which is kept. */
    static MutableComponent adjustedNote(Component own) {
        return Component.empty().append(Component.translatable(KEY + "targetFps.adjusted").withStyle(ChatFormatting.YELLOW))
                .append("\n").append(own).append("\n\n");
    }

    @Override
    public void tick() {
        super.tick();
        if (FarConfig.get().targetFpsOn) showAdjusted();
    }

    /** The rows of these settings answer, or are greyed out. */
    private void enable(List<OptionInstance<Integer>> settings, boolean on) {
        if (list == null) return;
        for (OptionInstance<Integer> setting : settings) {
            AbstractWidget row = list.findOption(setting);
            if (row != null) row.active = on;
        }
    }

    static OptionInstance<Boolean> bool(String name, boolean value, Consumer<Boolean> set) {
        return OptionInstance.createBoolean(KEY + name, tooltip(name), value, set::accept);
    }

    /**
     * With {@code unlimited} (the value the settings keep for no limit, above {@code max}), one more
     * place past {@code max} is no limit, read as the {@code .max} text, and any number can be typed.
     */
    static OptionInstance<Integer> integer(String name, int min, int max, int value, Consumer<Integer> set,
                                           int unlimited) {
        boolean limitless = unlimited > max;
        int shown = limitless && value >= unlimited ? NumberSlider.UNLIMITED
                : limitless ? Math.max(value, min) : Math.clamp(value, min, max);
        return slider(name, min, max, shown,
                (caption, v) -> v == NumberSlider.UNLIMITED
                        ? Options.genericValueLabel(caption, Component.translatable(KEY + name + ".max"))
                        : v == 0 && min == 0
                        ? Options.genericValueLabel(caption, Component.translatable(KEY + name + ".zero"))
                        : Options.genericValueLabel(caption, v),
                limitless, v -> set.accept(v == NumberSlider.UNLIMITED ? unlimited : v));
    }

    /** A distance in blocks, said so: "512 Blocks"; zero reads as the {@code .zero} text. */
    static OptionInstance<Integer> blocks(String name, int min, int max, int value, Consumer<Integer> set) {
        return unit(name, "blocks", min, max, value, set);
    }

    /**
     * A distance in blocks up to {@link FarConfig#MAX_DISTANCE} along the slider, then no limit at the
     * right end, read as the {@code .zero} text: the settings keep no limit as 0. A farther distance
     * can be typed.
     */
    static OptionInstance<Integer> reach(String name, int value, Consumer<Integer> set) {
        return slider(name, 1, FarConfig.MAX_DISTANCE, value <= 0 ? NumberSlider.UNLIMITED : value,
                (caption, v) -> v == NumberSlider.UNLIMITED
                        ? Options.genericValueLabel(caption, Component.translatable(KEY + name + ".zero"))
                        : Options.genericValueLabel(caption, Component.translatable(KEY + "blocks", v)),
                true, v -> set.accept(v == NumberSlider.UNLIMITED ? 0 : v));
    }

    /** A number in a unit, the way the game writes it ("30s", "6px", "2x", "100%"); zero reads as the {@code .zero} text. */
    static OptionInstance<Integer> unit(String name, String unit, int min, int max, int value, Consumer<Integer> set) {
        return slider(name, min, max, Math.clamp(value, min, max),
                (caption, v) -> v == 0 && min == 0
                        ? Options.genericValueLabel(caption, Component.translatable(KEY + name + ".zero"))
                        : Options.genericValueLabel(caption, Component.translatable(KEY + unit, v)),
                false, set);
    }

    /** The frame rate to hold, in the game's own words. */
    private static OptionInstance<Integer> targetFps(FarConfig c) {
        return slider("targetFps", FarConfig.MIN_TARGET_FPS, FarConfig.MAX_TARGET_FPS, c.targetFps,
                (caption, v) -> Options.genericValueLabel(caption, targetFpsValue(v)), false, v -> c.targetFps = v);
    }

    static Component targetFpsValue(int v) {
        return Component.translatable("options.framerate", v);
    }

    /** What it does, then what it has done to the settings right now. */
    static Component targetFpsTooltip() {
        Component tooltip = Component.translatable(KEY + "targetFpsOn.tooltip"), status = TargetFps.status();
        return status == null ? tooltip : tooltip.copy().append("\n\n").append(status);
    }

    /** A distance in chunks, worded like the game's own render distance ("32 chunks"). */
    static OptionInstance<Integer> chunks(String name, int min, int max, int value, Consumer<Integer> set) {
        return slider(name, min, max, Math.clamp(value, min, max),
                (caption, v) -> Options.genericValueLabel(caption, Component.translatable(KEY + name + ".value", v)),
                false, set);
    }

    /**
     * A slider of whole numbers ({@link NumberSlider}). With {@code unlimited}, its right end is no
     * limit, which the settings named by {@link NumberSlider#asksBeforeUnlimited} keep only once the
     * player says yes, and it takes a typed value, past its last number too.
     */
    private static OptionInstance<Integer> slider(String name, int min, int max, int value,
                                                  OptionInstance.CaptionBasedToString<Integer> label,
                                                  boolean unlimited, Consumer<Integer> set) {
        NumberSlider.Range range = new NumberSlider.Range(Component.translatable(KEY + name), min, max, label, unlimited,
                NumberSlider.asksBeforeUnlimited(name));
        // Only a slider with no limit at its end takes a typed value, and says so.
        Component tooltip = Component.translatable(KEY + name + ".tooltip");
        if (unlimited) {
            tooltip = tooltip.copy().append("\n\n")
                    .append(Component.translatable(KEY + "typeValue").withStyle(ChatFormatting.GRAY));
        }
        return new OptionInstance<>(KEY + name, OptionInstance.cachedConstantTooltip(Impact.after(tooltip, name)), label, range,
                value, set::accept);
    }

    static OptionInstance<String> choice(String name, List<String> values, String value, Consumer<String> set) {
        return new OptionInstance<>(KEY + name, tooltip(name),
                // The cycle button puts the caption in front by itself.
                (caption, v) -> Component.translatable(KEY + name + "." + v),
                new OptionInstance.Enum<>(values, Codec.STRING), values.contains(value) ? value : values.get(0), set::accept);
    }

    /**
     * How a kind of figure is simplified, among {@code modes} (a kind without octahedral pictures
     * offers fewer); every kind's button names the modes alike.
     */
    static OptionInstance<Simplification> mode(String name, Simplification[] modes, Simplification value,
                                               Consumer<Simplification> set) {
        List<Simplification> values = List.of(modes);
        return new OptionInstance<>(KEY + name, OptionInstance.cachedConstantTooltip(Impact.after(modeTooltip(name, modes), name)),
                (caption, v) -> modeName(v),
                new OptionInstance.Enum<>(values, Codec.STRING.xmap(Simplification::valueOf, Simplification::name)),
                values.contains(value) ? value : values.get(values.size() - 1), set::accept);
    }

    /** A mode's name on the buttons of both screens: off in the game's own word. */
    static Component modeName(Simplification mode) {
        return Component.translatable(mode.on() ? KEY + "simplificationMode." + mode.id() : "options.off");
    }

    /** A kind's tooltip, then what its modes are, when it has more than classic pictures. */
    static Component modeTooltip(String name, Simplification[] modes) {
        Component tooltip = Component.translatable(KEY + name + ".tooltip");
        if (modes.length > Simplification.FLAT.length) {
            tooltip = tooltip.copy().append("\n\n").append(Component.translatable(KEY + "simplificationMode.tooltip"));
        }
        return tooltip;
    }

    private static <T> OptionInstance.TooltipSupplier<T> tooltip(String name) {
        return OptionInstance.cachedConstantTooltip(Impact.after(Component.translatable(KEY + name + ".tooltip"), name));
    }
}
