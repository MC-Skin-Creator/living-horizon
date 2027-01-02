//? if sodium {
package fr.clixmods.livinghorizon.ui;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.render.AdjustedSettings;
import fr.clixmods.livinghorizon.render.GraphicsMemory;
import fr.clixmods.livinghorizon.render.TargetFps;
import fr.clixmods.livinghorizon.render.impostor.PictureNeed;
import fr.clixmods.livinghorizon.QualityPreset;
import fr.clixmods.livinghorizon.Simplification;
import net.caffeinemc.mods.sodium.api.config.ConfigEntryPoint;
import net.caffeinemc.mods.sodium.api.config.ConfigState;
import net.caffeinemc.mods.sodium.api.config.StorageEventHandler;
import net.caffeinemc.mods.sodium.api.config.option.ControlValueFormatter;
import net.caffeinemc.mods.sodium.api.config.structure.ConfigBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionBuilder;
import net.caffeinemc.mods.sodium.api.config.structure.OptionPageBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * The settings as pages of Sodium's video settings screen (Sodium 0.8 and later), next to
 * Sodium's own: the same settings, names and tooltips as {@link FarConfigScreen}, and its
 * sub-screens behind buttons. Found by Sodium through the {@code sodium:config_api_user}
 * entry point (Fabric, Quilt) or mod property (NeoForge); never loaded without it.
 *
 * <p>Sodium holds changes until "Apply", then saves each changed option through its binding
 * and calls {@link #afterSave} once. A preset sets other settings: it is applied there, after
 * the sliders, and Sodium's copy of every value is read again so that the page shows it.
 */
public final class SodiumOptions implements ConfigEntryPoint {
    private static final String KEY = "livinghorizon.options.";

    /** The preset chosen on the page, applied once Sodium has saved everything else. */
    private @Nullable Preset chosenPreset;

    private final StorageEventHandler storage = this::afterSave;

    /** Settings set to no limit on the page, kept once the player says yes: {@link #asking}. */
    private final java.util.Map<String, Runnable> held = new java.util.LinkedHashMap<>();

    @Override
    public void registerConfigLate(ConfigBuilder builder) {
        FarConfig defaults = new FarConfig();
        builder.registerOwnModOptions()
                .setColorTheme(builder.createColorTheme().setBaseThemeRGB(0xF28C28))
                .setNonTintedIcon(id("icon.png"))
                .addPage(general(builder, defaults))
                .addPage(impostors(builder, defaults))
                .addPage(players(builder, defaults))
                .addPage(mobs(builder, defaults))
                .addPage(birds(builder, defaults));
    }

    private OptionPageBuilder general(ConfigBuilder b, FarConfig d) {
        return b.createOptionPage().setName(Component.translatable(KEY + "general"))
                .addOptionGroup(b.createOptionGroup()
                        .addOption(b.createEnumOption(id("preset"), Preset.class)
                                .setName(Component.translatable(KEY + "preset.name"))
                                .setTooltip(tooltip("preset"))
                                .setElementNameProvider(p -> Component.translatable(KEY + "preset." + p.id()))
                                .setDefaultValue(Preset.NORMAL)
                                .setStorageHandler(storage)
                                .setBinding(p -> chosenPreset = p, () -> Preset.of(FarConfig.get())))
                        .addOption(bool(b, "targetFpsOn", d.targetFpsOn, v -> FarConfig.get().targetFpsOn = v,
                                () -> FarConfig.get().targetFpsOn, v -> FarConfigScreen.targetFpsTooltip()))
                        .addOption(targetFps(b, d))
                        .addOption(bool(b, "dissolveMobs", d.dissolveMobs, v -> FarConfig.get().dissolveMobs = v,
                                () -> FarConfig.get().dissolveMobs))
                        .addOption(bool(b, "easterEggs", d.easterEggs, v -> FarConfig.get().easterEggs = v,
                                () -> FarConfig.get().easterEggs)))
                .addOptionGroup(b.createOptionGroup()
                        .addOption(opens(b, "debug", DebugScreen::new))
                        // Only Discord here: the store pages and the website stay on the mod's own screen.
                        .addOption(button(b, "discord", parent -> LinkScreen.open(parent, ProjectLink.DISCORD)))
                        .addOption(opens(b, "changelog", ChangelogScreen::new))
                        .addOption(button(b, "restoreDefaults", parent -> confirm(parent, "restoreDefaults", () -> {
                            FarConfig.reset(MobList.all());
                            reload();
                        }))));
    }

    /** Greyed out while it is off, where the mod's own screen hides it: Sodium's pages keep every row. */
    private OptionBuilder targetFps(ConfigBuilder b, FarConfig d) {
        return b.createIntegerOption(id("targetFps"))
                .setName(Component.translatable(KEY + "targetFps"))
                .setTooltip(tooltip("targetFps"))
                .setRange(FarConfig.MIN_TARGET_FPS, FarConfig.MAX_TARGET_FPS, 1)
                .setValueFormatter(FarConfigScreen::targetFpsValue)
                .setDefaultValue(d.targetFps)
                .setStorageHandler(storage)
                .setBinding(v -> FarConfig.get().targetFps = v, () -> FarConfig.get().targetFps)
                .setEnabledProvider(on("targetFpsOn"), id("targetFpsOn"));
    }

    private OptionPageBuilder impostors(ConfigBuilder b, FarConfig d) {
        return b.createOptionPage().setName(Component.translatable(KEY + "impostorsSection"))
                .addOptionGroup(b.createOptionGroup()
                        .addOption(mode(b, "impostors", PictureNeed.Kind.MOB, d.impostors, v -> FarConfig.get().impostors = v,
                                () -> FarConfig.get().impostors))
                        .addOption(mode(b, "impostorEntities", PictureNeed.Kind.ENTITY, d.impostorEntities, v -> FarConfig.get().impostorEntities = v,
                                () -> FarConfig.get().impostorEntities))
                        .addOption(mode(b, "impostorPlayers", PictureNeed.Kind.PLAYER, d.impostorPlayers, v -> FarConfig.get().impostorPlayers = v,
                                () -> FarConfig.get().impostorPlayers))
                        .addOption(impact(b.createEnumOption(id("impostorBirds"), BirdPictures.class)
                                .setName(Component.translatable(KEY + "impostorBirds"))
                                .setTooltip(p -> withMemory(FarConfigScreen.modeTooltip("impostorBirds", Simplification.FLAT),
                                        s -> s.mode(PictureNeed.Kind.BIRD, FarConfig.get().skyBirds && FarConfig.get().birdModels() ? p.mode : Simplification.OFF)))
                                .setElementNameProvider(p -> FarConfigScreen.modeName(p.mode))
                                .setDefaultValue(BirdPictures.of(d.impostorBirds))
                                .setStorageHandler(storage)
                                .setBinding(p -> FarConfig.get().impostorBirds = p.mode,
                                        () -> BirdPictures.of(FarConfig.get().impostorBirds)), "impostorBirds"))
                        .addOption(bool(b, "impostorAnimation", d.impostorAnimation,
                                v -> FarConfig.get().impostorAnimation = v, () -> FarConfig.get().impostorAnimation,
                                v -> withMemory(tooltip("impostorAnimation"), s -> s.animation = v))
                                .setEnabledProvider(any(PICTURED), ids(PICTURED)))
                        .addOption(bool(b, "impostorPlayerPostures", d.impostorPlayerPostures,
                                v -> FarConfig.get().impostorPlayerPostures = v, () -> FarConfig.get().impostorPlayerPostures,
                                v -> withMemory(tooltip("impostorPlayerPostures"), s -> s.postures = v))
                                .setEnabledProvider(pictured("impostorPlayers"), id("impostorPlayers")))
                        .addOption(opens(b, "impostorOctaSettings", OctahedralScreen::new))
                        .addOption(blocks(b, "impostorDistance", 0, FarConfig.MAX_IMPOSTOR_DISTANCE, d.impostorDistance,
                                v -> FarConfig.get().impostorDistance = v, () -> FarConfig.get().impostorDistance)
                                .setEnabledProvider(any(PICTURED), ids(PICTURED)))
                        .addOption(integer(b, "impostorPixels", 0, FarConfig.MAX_IMPOSTOR_PIXELS, d.impostorPixels,
                                v -> FarConfig.get().impostorPixels = v, () -> FarConfig.get().impostorPixels,
                                unit("impostorPixels", "pixels", 0))
                                .setEnabledProvider(any(PICTURED), ids(PICTURED)))
                        .addOption(blocks(b, "impostorAnimationDistance", FarConfig.MIN_ANIMATION_DISTANCE,
                                FarConfig.MAX_ANIMATION_DISTANCE, d.impostorAnimationDistance,
                                v -> FarConfig.get().impostorAnimationDistance = v,
                                () -> FarConfig.get().impostorAnimationDistance)
                                .setEnabledProvider(state -> any(PICTURED).apply(state)
                                        && state.readBooleanOption(id("impostorAnimation")), ids(ANIMATED)))
                        .addOption(bool(b, "impostorMemoryAuto", d.impostorMemoryAuto,
                                v -> FarConfig.get().impostorMemoryAuto = v, () -> FarConfig.get().impostorMemoryAuto,
                                v -> withMemory(tooltip("impostorMemoryAuto"), s -> s.automatic = v))
                                .setEnabledProvider(any(PICTURED), ids(PICTURED)))
                        .addOption(integer(b, "impostorMobMemory", FarConfig.MIN_MOB_MEMORY, FarConfig.MAX_MOB_MEMORY,
                                d.impostorMobMemory, v -> FarConfig.get().impostorMobMemory = v,
                                () -> FarConfig.get().impostorMobMemory,
                                unit("impostorMobMemory", "megabytes", FarConfig.MIN_MOB_MEMORY),
                                v -> withMemory(tooltip("impostorMobMemory"), s -> s.mobMegabytes = v))
                                .setEnabledProvider(chosenByHand(any(NOT_PLAYERS)), ids(CHOSEN_BY_HAND)))
                        .addOption(integer(b, "impostorPlayerMemory", FarConfig.MIN_PLAYER_MEMORY, FarConfig.MAX_PLAYER_MEMORY,
                                d.impostorPlayerMemory, v -> FarConfig.get().impostorPlayerMemory = v,
                                () -> FarConfig.get().impostorPlayerMemory,
                                unit("impostorPlayerMemory", "megabytes", FarConfig.MIN_PLAYER_MEMORY),
                                v -> withMemory(tooltip("impostorPlayerMemory"), s -> s.playerMegabytes = v))
                                .setEnabledProvider(chosenByHand(pictured("impostorPlayers")), id("impostorPlayers"), id("impostorMemoryAuto"))))
                .addOptionGroup(b.createOptionGroup()
                        .addOption(opens(b, "simplificationAdvanced", SimplificationAdvancedScreen::new)));
    }

    private OptionPageBuilder players(ConfigBuilder b, FarConfig d) {
        return b.createOptionPage().setName(Component.translatable(KEY + "players"))
                .addOptionGroup(b.createOptionGroup()
                        .addOption(bool(b, "enabled", d.enabled, v -> FarConfig.get().enabled = v,
                                () -> FarConfig.get().enabled))
                        .addOption(reach(b, "playerMaxDistance", d.playerMaxDistance,
                                v -> FarConfig.get().playerMaxDistance = v, () -> FarConfig.get().playerMaxDistance)
                                .setEnabledProvider(notAdjusted(state -> true), notAdjusted())))
                .addOptionGroup(b.createOptionGroup().setName(Component.translatable(KEY + "players.offline"))
                        .addOption(bool(b, "offlinePlayers", d.offlinePlayers, v -> FarConfig.get().offlinePlayers = v,
                                () -> FarConfig.get().offlinePlayers))
                        .addOption(count(b, "maxOfflinePlayers", FarConfig.MAX_OFFLINE, FarConfig.UNLIMITED_OFFLINE, d.maxOfflinePlayers,
                                v -> FarConfig.get().maxOfflinePlayers = v, () -> FarConfig.get().maxOfflinePlayers)
                                .setEnabledProvider(notAdjusted(on("offlinePlayers")), notAdjusted("offlinePlayers")))
                        .addOption(bool(b, "offlineLife", d.offlineLife, v -> FarConfig.get().offlineLife = v,
                                () -> FarConfig.get().offlineLife)
                                .setEnabledProvider(on("offlinePlayers"), id("offlinePlayers")))
                        .addOption(blocks(b, "offlineRoam", 8, 128, d.offlineRoam, v -> FarConfig.get().offlineRoam = v,
                                () -> FarConfig.get().offlineRoam)
                                .setEnabledProvider(s -> s.readBooleanOption(id("offlinePlayers"))
                                        && s.readBooleanOption(id("offlineLife")), id("offlinePlayers"), id("offlineLife")))
                        .addOption(opens(b, "playersAdvanced", PlayersAdvancedScreen::new)));
    }

    private OptionPageBuilder mobs(ConfigBuilder b, FarConfig d) {
        // In three parts, as on the mod's own screen: what goes for both, the mobs, the other entities.
        return b.createOptionPage().setName(Component.translatable(KEY + "mobs"))
                .addOptionGroup(b.createOptionGroup().setName(Component.translatable(KEY + "mobs.general"))
                        .addOption(opens(b, "chooseMobs", MobTypesScreen::new))
                        .addOption(opens(b, "mobsAdvanced", MobsAdvancedScreen::new)))
                .addOptionGroup(b.createOptionGroup().setName(Component.translatable(KEY + "mobs.creatures"))
                        .addOption(bool(b, "distantMobs", d.distantMobs, v -> FarConfig.get().distantMobs = v,
                                () -> FarConfig.get().distantMobs))
                        .addOption(bool(b, "seedMobs", d.seedMobs,
                                v -> FarConfig.get().seedMobs = v, () -> FarConfig.get().seedMobs))
                        .addOption(count(b, "maxDistantMobs", FarConfig.MAX_MOBS, FarConfig.UNLIMITED_MOBS, d.maxDistantMobs,
                                v -> FarConfig.get().maxDistantMobs = v, () -> FarConfig.get().maxDistantMobs)
                                .setEnabledProvider(notAdjusted(state -> true), notAdjusted()))
                        .addOption(reach(b, "mobMaxDistance", d.mobMaxDistance,
                                v -> FarConfig.get().mobMaxDistance = v, () -> FarConfig.get().mobMaxDistance)
                                .setEnabledProvider(notAdjusted(state -> true), notAdjusted()))
                        .addOption(integer(b, "animationMinPixels", 0, 40, d.animationMinPixels,
                                v -> FarConfig.get().animationMinPixels = v, () -> FarConfig.get().animationMinPixels,
                                unit("animationMinPixels", "pixels", 0)))
                        .addOption(reach(b, "animationMaxDistance", d.animationMaxDistance,
                                v -> FarConfig.get().animationMaxDistance = v, () -> FarConfig.get().animationMaxDistance)))
                .addOptionGroup(b.createOptionGroup().setName(Component.translatable(KEY + "mobs.entities"))
                        .addOption(bool(b, "distantEntities", d.distantEntities, v -> FarConfig.get().distantEntities = v,
                                () -> FarConfig.get().distantEntities))
                        .addOption(count(b, "maxDistantEntities", FarConfig.MAX_MOBS, FarConfig.UNLIMITED_MOBS, d.maxDistantEntities,
                                v -> FarConfig.get().maxDistantEntities = v, () -> FarConfig.get().maxDistantEntities))
                        .addOption(reach(b, "entityMaxDistance", d.entityMaxDistance,
                                v -> FarConfig.get().entityMaxDistance = v, () -> FarConfig.get().entityMaxDistance)
                                .setEnabledProvider(notAdjusted(state -> true), notAdjusted()))
                        .addOption(bool(b, "groundItems", d.groundItems, v -> FarConfig.get().groundItems = v,
                                () -> FarConfig.get().groundItems))
                        .addOption(blocks(b, "itemMaxDistance", FarConfig.MIN_ITEM_DISTANCE, FarConfig.MAX_ITEM_DISTANCE,
                                d.itemMaxDistance, v -> FarConfig.get().itemMaxDistance = v, () -> FarConfig.get().itemMaxDistance)
                                .setEnabledProvider(on("groundItems"), id("groundItems"))));
    }

    private OptionPageBuilder birds(ConfigBuilder b, FarConfig d) {
        Function<ConfigState, Boolean> birds = on("skyBirds");
        return b.createOptionPage().setName(Component.translatable(KEY + "birds"))
                .addOptionGroup(b.createOptionGroup()
                        .addOption(bool(b, "skyBirds", d.skyBirds, v -> FarConfig.get().skyBirds = v,
                                () -> FarConfig.get().skyBirds))
                        .addOption(integer(b, "birdDensity", 0, FarConfig.MAX_BIRD_DENSITY, d.birdDensity,
                                v -> FarConfig.get().birdDensity = v, () -> FarConfig.get().birdDensity,
                                unit("birdDensity", "percent", 0))
                                .setEnabledProvider(notAdjusted(birds), notAdjusted("skyBirds")))
                        .addOption(blocks(b, "birdMaxDistance", 100, FarConfig.MAX_BIRD_DISTANCE, d.birdMaxDistance,
                                v -> FarConfig.get().birdMaxDistance = v, () -> FarConfig.get().birdMaxDistance)
                                .setEnabledProvider(notAdjusted(birds), notAdjusted("skyBirds"))))
                .addOptionGroup(b.createOptionGroup()
                        .addOption(b.createEnumOption(id("birdStyle"), BirdStyle.class)
                                .setName(Component.translatable(KEY + "birdStyle"))
                                .setTooltip(tooltip("birdStyle"))
                                .setElementNameProvider(s -> Component.translatable(KEY + "birdStyle." + s.id))
                                .setDefaultValue(BirdStyle.of(d.birdStyle))
                                .setStorageHandler(storage)
                                .setBinding(s -> FarConfig.get().birdStyle = s.id, () -> BirdStyle.of(FarConfig.get().birdStyle))
                                .setEnabledProvider(birds, id("skyBirds")))
                        .addOption(opens(b, "chooseBirds", BirdTypesScreen::new))
                        .addOption(opens(b, "birdsAdvanced", BirdsAdvancedScreen::new)));
    }

    /** Once Sodium has saved the changed options: the preset on top of them, then the file. */
    private void afterSave() {
        Preset preset = chosenPreset;
        chosenPreset = null;
        if (preset != null && preset.preset != null) {
            preset.preset.apply(FarConfig.get());
            reload();
        }
        FarConfig.save();
        if (!held.isEmpty()) askUnlimited();
    }

    /**
     * The right end of a slider that asks first ({@link NumberSlider#asksBeforeUnlimited}): Sodium's
     * page cannot ask as the slider moves, so the value is held at "Apply" and set only once the
     * player says yes. No puts the page back to what the settings keep.
     */
    private IntConsumer asking(String name, int top, IntConsumer set, IntSupplier shown) {
        if (!NumberSlider.asksBeforeUnlimited(name)) return set;
        return v -> {
            held.remove(name);
            if (v >= top && shown.getAsInt() < top) held.put(name, () -> set.accept(v));
            else set.accept(v);
        };
    }

    private void askUnlimited() {
        java.util.List<Runnable> actions = new java.util.ArrayList<>(held.values());
        net.minecraft.network.chat.MutableComponent names = Component.empty();
        for (String name : held.keySet()) {
            if (!names.getSiblings().isEmpty()) names.append(", ");
            names.append(Component.translatable(KEY + name));
        }
        held.clear();
        Minecraft minecraft = Minecraft.getInstance();
        Screen back = minecraft.screen;
        minecraft.setScreen(new Confirm(yes -> {
            if (yes) {
                actions.forEach(Runnable::run);
                FarConfig.save();
            }
            reload();
            minecraft.setScreen(back);
        }, Component.translatable(KEY + "unlimited", names), Component.translatable(KEY + "unlimited.confirm")));
    }

    /**
     * Sodium's copy of every value read again from the settings, so that the page shows what a
     * preset or "Restore defaults" just set. Sodium's own class, not its API: left as it is when
     * a version of Sodium no longer has it, until the screen is opened again.
     */
    private static void reload() {
        try {
            Object config = Class.forName("net.caffeinemc.mods.sodium.client.config.ConfigManager")
                    .getField("CONFIG").get(null);
            if (config != null) config.getClass().getMethod("resetAllOptionsFromBindings").invoke(config);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LivingHorizonClient.LOGGER.debug("Could not refresh Sodium's options", e);
        }
    }

    private OptionBuilder bool(ConfigBuilder b, String name, boolean fallback, Consumer<Boolean> set,
                               java.util.function.Supplier<Boolean> get) {
        return bool(b, name, fallback, set, get, v -> tooltip(name));
    }

    /** The same, its tooltip saying something of the value chosen. */
    private OptionBuilder bool(ConfigBuilder b, String name, boolean fallback, Consumer<Boolean> set,
                               java.util.function.Supplier<Boolean> get, Function<Boolean, Component> tooltip) {
        return impact(b.createBooleanOption(id(name))
                .setName(Component.translatable(KEY + name))
                .setTooltip(tooltip)
                .setDefaultValue(fallback)
                .setStorageHandler(storage)
                .setBinding(set, get), name);
    }

    /** {@code tooltip}, then what the graphics card has left and what the images would take with the settings {@code changed}. */
    private static Component withMemory(Component tooltip, Consumer<PictureNeed.Settings> changed) {
        PictureNeed.Settings settings = GraphicsMemory.settings();
        changed.accept(settings);
        return VideoMemoryText.after(tooltip, GraphicsMemory.read(), GraphicsMemory.forecast(settings));
    }

    /** How a kind is simplified, every mode offered: named and explained as on the mod's own screen. */
    private OptionBuilder mode(ConfigBuilder b, String name, PictureNeed.Kind kind, Simplification fallback, Consumer<Simplification> set,
                               java.util.function.Supplier<Simplification> get) {
        return impact(b.createEnumOption(id(name), Simplification.class)
                .setName(Component.translatable(KEY + name))
                .setTooltip(m -> withMemory(FarConfigScreen.modeTooltip(name, Simplification.ALL), s -> s.mode(kind, m)))
                .setElementNameProvider(FarConfigScreen::modeName)
                .setDefaultValue(fallback)
                .setStorageHandler(storage)
                .setBinding(set, get), name);
    }

    private OptionBuilder integer(ConfigBuilder b, String name, int min, int max, int fallback, IntConsumer set,
                                  IntSupplier get, ControlValueFormatter format) {
        return integer(b, name, min, max, fallback, set, get, format, v -> tooltip(name));
    }

    /** The same, its tooltip saying something of the value the slider is at. */
    private OptionBuilder integer(ConfigBuilder b, String name, int min, int max, int fallback, IntConsumer set,
                                  IntSupplier get, ControlValueFormatter format, java.util.function.Function<Integer, Component> tooltip) {
        // A value out of range in the file would read as the default: shown at the nearest end instead.
        IntSupplier shown = () -> Math.clamp(get.getAsInt(), min, max);
        return impact(b.createIntegerOption(id(name))
                .setName(Component.translatable(KEY + name))
                .setTooltip(v -> explained(name, tooltip.apply(v), format, shown))
                .setRange(min, max, 1)
                .setControlHiddenWhenDisabled(!AdjustedSettings.follows(name))
                .setValueFormatter(live(name, format, format, shown))
                .setDefaultValue(Math.clamp(fallback, min, max))
                .setStorageHandler(storage)
                .setBinding(asking(name, max, set, shown)::accept, shown::getAsInt), name);
    }

    /**
     * A count from 0 to {@code last}, then no limit at the right end, read as its {@code .max} text,
     * as {@link FarConfigScreen#integer}: the settings keep no limit as {@code unlimited}. A typed
     * number past {@code last}, from the mod's screen, is shown at {@code last} and kept unless moved.
     */
    private OptionBuilder count(ConfigBuilder b, String name, int last, int unlimited, int fallback, IntConsumer set,
                                IntSupplier get) {
        int top = last + 1;
        IntSupplier shown = () -> {
            int value = get.getAsInt();
            return value >= unlimited ? top : Math.clamp(value, 0, last);
        };
        ControlValueFormatter format = v -> v >= top ? Component.translatable(KEY + name + ".max")
                : v == 0 ? Component.translatable(KEY + name + ".zero")
                : Component.literal(String.valueOf(typedPast(v, last, unlimited, get)));
        return impact(b.createIntegerOption(id(name))
                .setName(Component.translatable(KEY + name))
                .setTooltip(v -> explained(name, tooltip(name), format, shown))
                .setRange(0, top, 1)
                .setControlHiddenWhenDisabled(!AdjustedSettings.follows(name))
                .setValueFormatter(live(name, format, now -> now > last ? format.format(now >= unlimited ? top : last) : Component.literal(String.valueOf(now)), shown))
                .setDefaultValue(fallback >= unlimited ? top : Math.clamp(fallback, 0, last))
                .setStorageHandler(storage)
                .setBinding(asking(name, top, beyond(last, unlimited, v -> set.accept(v >= top ? unlimited : v), get), shown)::accept,
                        shown::getAsInt), name);
    }

    /**
     * What a row at its last place reads: the number the settings keep when one was typed past it
     * on the mod's screen, which {@link #beyond} leaves as it is.
     */
    private static int typedPast(int v, int last, int unlimited, IntSupplier get) {
        int kept = get.getAsInt();
        return v == last && kept > last && kept < unlimited ? kept : v;
    }

    /**
     * A number typed past the slider's last one on the mod's screen, which Sodium's row shows at
     * that last place: left as it is when the row is saved still there.
     */
    private static IntConsumer beyond(int last, int unlimited, IntConsumer set, IntSupplier get) {
        return v -> {
            int kept = get.getAsInt();
            if (v == last && kept > last && kept < unlimited) return;
            set.accept(v);
        };
    }

    /** A distance in blocks, "512 Blocks", the zero of a range from 0 read as its {@code .zero} text. */
    private OptionBuilder blocks(ConfigBuilder b, String name, int min, int max, int fallback, IntConsumer set,
                                 IntSupplier get) {
        return integer(b, name, min, max, fallback, set, get, unit(name, "blocks", min));
    }

    /** A distance up to {@link FarConfig#MAX_DISTANCE}, then no limit at the right end, as {@link FarConfigScreen#reach}. */
    private OptionBuilder reach(ConfigBuilder b, String name, int fallback, IntConsumer set, IntSupplier get) {
        int top = FarConfig.MAX_DISTANCE + 1;
        IntSupplier shown = () -> {
            int value = get.getAsInt();
            return value <= 0 ? top : Math.clamp(value, 1, FarConfig.MAX_DISTANCE);
        };
        ControlValueFormatter format = v -> v >= top ? Component.translatable(KEY + name + ".zero")
                : Component.translatable(KEY + "blocks", typedPast(v, FarConfig.MAX_DISTANCE, Integer.MAX_VALUE, get));
        return impact(b.createIntegerOption(id(name))
                .setName(Component.translatable(KEY + name))
                .setTooltip(v -> explained(name, tooltip(name), format, shown))
                .setRange(1, top, 1)
                .setControlHiddenWhenDisabled(!AdjustedSettings.follows(name))
                .setValueFormatter(live(name, format, now -> now <= 0 ? format.format(top) : Component.translatable(KEY + "blocks", now), shown))
                .setDefaultValue(fallback <= 0 ? top : Math.clamp(fallback, 1, FarConfig.MAX_DISTANCE))
                .setStorageHandler(storage)
                .setBinding(asking(name, top, beyond(FarConfig.MAX_DISTANCE, Integer.MAX_VALUE,
                        v -> set.accept(v >= top ? 0 : v), get), shown)::accept, shown::getAsInt), name);
    }

    /** A number in a unit, as {@link FarConfigScreen} writes it ("30s", "6px", "100%"); the zero of a range from 0 as its text. */
    private static ControlValueFormatter unit(String name, String unit, int min) {
        return v -> v == 0 && min == 0 ? Component.translatable(KEY + name + ".zero") : Component.translatable(KEY + unit, v);
    }

    /** A button opening one of the mod's screens, which comes back to Sodium's when closed. */
    private static OptionBuilder button(ConfigBuilder b, String name, Consumer<Screen> open) {
        return b.createExternalButtonOption(id(name))
                .setName(Component.translatable(KEY + name))
                .setTooltip(tooltip(name))
                .setScreenConsumer(open);
    }

    private static OptionBuilder opens(ConfigBuilder b, String name, Function<Screen, Screen> screen) {
        return button(b, name, parent -> {
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.setScreen(screen.apply(parent));
        });
    }

    /** Asks before an action that cannot be undone, then back to Sodium's screen. */
    private static void confirm(Screen parent, String name, Runnable action) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(new Confirm(yes -> {
            if (yes) action.run();
            minecraft.setScreen(parent);
        }, Component.translatable(KEY + name), Component.translatable(KEY + name + ".confirm")));
    }

    /** The game's confirmation, which over Sodium's screen answers "no" to Escape on its release. */
    private static final class Confirm extends ConfirmScreen {
        Confirm(it.unimi.dsi.fastutil.booleans.BooleanConsumer callback, Component title, Component message) {
            super(callback, title, message);
        }

    /** Escape pressed over Sodium's screen: closed when it is released, see {@link SodiumReturn}. */
    private boolean closeOnRelease;

    //? if >=1.21.9 {
    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE && true) {
            closeOnRelease = true;
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(net.minecraft.client.input.KeyEvent event) {
        if (closeOnRelease && event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) {
            closeOnRelease = false;
            callback.accept(false);
            return true;
        }
        return super.keyReleased(event);
    }
    //?} else {
    /*@Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE && true) {
            closeOnRelease = true;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (closeOnRelease && keyCode == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) {
            closeOnRelease = false;
            callback.accept(false);
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }
    *///?}
    }

    private static Function<ConfigState, Boolean> on(String name) {
        return state -> state.readBooleanOption(id(name));
    }

    /** Whether a kind is pictured, in any mode, as the page has it now. */
    private static boolean pictured(ConfigState state, String name) {
        return "impostorBirds".equals(name) ? state.readEnumOption(id(name), BirdPictures.class) != BirdPictures.OFF
                : state.readEnumOption(id(name), Simplification.class).on();
    }

    private static Function<ConfigState, Boolean> pictured(String name) {
        return state -> pictured(state, name);
    }

    /** The kinds' modes: what the pictures' distance and size follow, and the mobs' memory. */
    private static final String[] PICTURED = {"impostors", "impostorEntities", "impostorPlayers", "impostorBirds"};
    private static final String[] NOT_PLAYERS = {"impostors", "impostorEntities", "impostorBirds"};
    /** What the mobs' memory follows: their kinds, and being chosen by the player. */
    private static final String[] CHOSEN_BY_HAND = {"impostors", "impostorEntities", "impostorBirds", "impostorMemoryAuto"};
    /** What animated pictures follow: any figure as a picture, and their movement. */
    private static final String[] ANIMATED = {"impostors", "impostorEntities", "impostorPlayers", "impostorBirds",
            "impostorAnimation"};

    /** On while any of these kinds is pictured. */
    private static Function<ConfigState, Boolean> any(String[] names) {
        return state -> {
            for (String name : names) {
                if (pictured(state, name)) return true;
            }
            return false;
        };
    }

    /** The same, but off while the mod chooses the pictures' memory by itself. */
    private static Function<ConfigState, Boolean> chosenByHand(Function<ConfigState, Boolean> on) {
        return state -> !state.readBooleanOption(id("impostorMemoryAuto")) && on.apply(state);
    }

    /** The same, but off while Target FPS adjusts the setting by itself. */
    private static Function<ConfigState, Boolean> notAdjusted(Function<ConfigState, Boolean> on) {
        return state -> !state.readBooleanOption(id("targetFpsOn")) && on.apply(state);
    }

    /**
     * A row's value as Target FPS has it right now ({@link TargetFps#now}), in its colour, read again every frame:
     * the option itself keeps the player's. Theirs as soon as they move it.
     */
    private static ControlValueFormatter live(String name, ControlValueFormatter own, ControlValueFormatter now, IntSupplier shown) {
        return v -> {
            Integer adjusted = v == shown.getAsInt() ? TargetFps.now(name) : null;
            return adjusted == null ? own.format(v) : now.format(adjusted).copy().withStyle(TargetFps.colour());
        };
    }

    /** A row's tooltip, saying first that Target FPS adjusts it, and what the player's own is, while it does. */
    private static Component explained(String name, Component tooltip, ControlValueFormatter own, IntSupplier shown) {
        if (!FarConfig.get().targetFpsOn || !AdjustedSettings.follows(name)) return tooltip;
        return FarConfigScreen.adjustedNote(Options.genericValueLabel(Component.translatable(KEY + name), own.format(shown.getAsInt()))).append(tooltip);
    }

    /** What such a row follows: these, and Target FPS. */
    private static Identifier[] notAdjusted(String... names) {
        String[] all = java.util.Arrays.copyOf(names, names.length + 1);
        all[names.length] = "targetFpsOn";
        return ids(all);
    }

    private static Identifier[] ids(String[] names) {
        Identifier[] ids = new Identifier[names.length];
        for (int i = 0; i < names.length; i++) ids[i] = id(names[i]);
        return ids;
    }

    /**
     * The row's impact on the frame rate ({@link Impact}), which Sodium says under its tooltip. Left
     * out on a Sodium 0.8 release without it: the row is shown all the same.
     */
    private static <B extends net.caffeinemc.mods.sodium.api.config.structure.StatefulOptionBuilder<?>> B impact(B builder,
                                                                                                            String name) {
        Impact impact = Impact.of(name);
        if (impact == null) return builder;
        try {
            builder.setImpact(net.caffeinemc.mods.sodium.api.config.option.OptionImpact.valueOf(impact.name()));
        } catch (LinkageError | IllegalArgumentException e) {
            LivingHorizonClient.LOGGER.debug("Sodium shows no impact for {}", name, e);
        }
        return builder;
    }

    private static Component tooltip(String name) {
        return Component.translatable(KEY + name + ".tooltip");
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, path.toLowerCase(Locale.ROOT));
    }

    /** {@link QualityPreset}, and the settings that match none of them. */
    public enum Preset {
        POTATO(QualityPreset.POTATO), LOW(QualityPreset.LOW), NORMAL(QualityPreset.NORMAL), HIGH(QualityPreset.HIGH), ULTRA(QualityPreset.ULTRA),
        CUSTOM(null);

        final @Nullable QualityPreset preset;

        Preset(@Nullable QualityPreset preset) {
            this.preset = preset;
        }

        String id() {
            return preset == null ? "custom" : preset.id();
        }

        static Preset of(FarConfig config) {
            QualityPreset current = QualityPreset.of(config);
            for (Preset p : values()) if (p.preset == current) return p;
            return CUSTOM;
        }
    }

    /**
     * {@link FarConfig#impostorBirds}: the modes birds have, classic pictures only. An enum of its own
     * rather than allowed values, which older Sodium 0.8 releases may not offer.
     */
    public enum BirdPictures {
        OFF(Simplification.OFF), CLASSIC(Simplification.CLASSIC);

        final Simplification mode;

        BirdPictures(Simplification mode) {
            this.mode = mode;
        }

        static BirdPictures of(Simplification mode) {
            return mode.on() ? CLASSIC : OFF;
        }
    }

    /** {@link FarConfig#birdStyle}, which the file keeps as text. */
    public enum BirdStyle {
        MODELS("3d"), SPRITES("2d");

        final String id;

        BirdStyle(String id) {
            this.id = id;
        }

        static BirdStyle of(String id) {
            return "2d".equals(id) ? SPRITES : MODELS;
        }
    }
}
//?}
