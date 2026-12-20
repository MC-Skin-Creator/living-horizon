package fr.clixmods.livinghorizon.ui;

import fr.clixmods.livinghorizon.FarConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * A word from the author, shown once over the settings the first time a player opens them, with
 * a button to the Discord server. Each message has a number, {@link #MESSAGE}: a release that
 * changes the text of {@code livinghorizon.welcome.*} raises it, and every player sees the new
 * message once more. Which one a player last saw is {@link FarConfig#welcomeSeen}.
 */
public final class WelcomeScreen extends ConfirmScreen {
    /** The message the lang files hold now. */
    public static final int MESSAGE = 1;

    private WelcomeScreen(Screen settings) {
        super(join -> {
                    FarConfig.get().welcomeSeen = MESSAGE;
                    FarConfig.save();
                    Minecraft minecraft = Minecraft.getInstance();
                    if (join) LinkScreen.open(settings, ProjectLink.DISCORD);
                    else minecraft.setScreen(settings);
                },
                Component.translatable("livinghorizon.welcome.title"),
                Component.translatable("livinghorizon.welcome.message"),
                Component.translatable("livinghorizon.options.discord"),
                Component.translatable("gui.continue"));
    }

    /** The settings, with this message in front of them while the player has not read it. */
    public static Screen before(Screen settings) {
        return due(FarConfig.get().welcomeSeen) ? new WelcomeScreen(settings) : settings;
    }

    /** Whether a player who last saw message {@code seen} is shown the current one. */
    public static boolean due(int seen) {
        return seen < MESSAGE;
    }
}
