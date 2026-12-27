package fr.clixmods.livinghorizon.ui;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * A word from the author, shown once over the settings the first time a player opens them: the
 * mod's logo beside the message and its signature, and under it a button in Discord's colours to its server, then
 * Continue. Each message has a number, {@link #MESSAGE}: a release that changes the text of
 * {@code livinghorizon.welcome.*} raises it, and every player sees the new message once more.
 * Which one a player last saw is {@link FarConfig#welcomeSeen}.
 */
public final class WelcomeScreen extends Screen {
    /** The message the lang files hold now. */
    public static final int MESSAGE = 1;

    private static final Identifier LOGO = Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "textures/gui/logo.png");
    /** The logo as drawn, and the size of its texture. */
    private static final int LOGO_SIZE = 64, LOGO_TEXTURE = 128;
    /** The panel at its widest, its padding, and the narrowest it keeps the logo at. */
    private static final int PANEL_MAX = 400, PAD = 10, LOGO_FROM = 260;
    private static final int BUTTON_WIDTH = 150, BUTTON_HEIGHT = 20, BUTTON_GAP = 8;
    /** Between the title and the message, the message and the signature, and from the panel to the buttons. */
    private static final int TITLE_GAP = 6, SIGNATURE_GAP = 4, BELOW_PANEL = 10;
    private static final int LINE = 10;

    /** Discord's own blurple, the background of its logo, then the edges that make it a button. */
    private static final int BLURPLE = 0xFF5665F7, BLURPLE_LIGHT = 0xFF8A95FA, BLURPLE_DARK = 0xFF3C48C4;
    private static final int PANEL = 0xC8000000, PANEL_EDGE = 0x40FFFFFF, TEXT = 0xFFE0E0E0, WHITE = 0xFFFFFFFF;

    private static final String DISCORD = "livinghorizon.options.discord";

    private final Screen settings;
    private @Nullable Button discord;
    private List<FormattedCharSequence> lines = List.of();
    private final Component signature = Component.translatable("livinghorizon.welcome.signature").withStyle(ChatFormatting.ITALIC);
    private int panelX, panelY, panelWidth, panelHeight, textX;
    private boolean logo;

    private WelcomeScreen(Screen settings) {
        super(Component.translatable("livinghorizon.welcome.title").withStyle(ChatFormatting.BOLD));
        this.settings = settings;
    }

    /** The settings, with this message in front of them while the player has not read it. */
    public static Screen before(Screen settings) {
        return due(FarConfig.get().welcomeSeen) ? new WelcomeScreen(settings) : settings;
    }

    /** Whether a player who last saw message {@code seen} is shown the current one. */
    public static boolean due(int seen) {
        return seen < MESSAGE;
    }

    /** The button to the Discord server: it shows no text of its own, which is drawn beside its logo. */
    public @Nullable Button discord() {
        return discord;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(PANEL_MAX, width - 2 * PAD);
        logo = panelWidth >= LOGO_FROM;
        textX = logo ? LOGO_SIZE + 2 * PAD : PAD;
        lines = font.split(Component.translatable("livinghorizon.welcome.message"), panelWidth - textX - PAD);
        int text = font.lineHeight + TITLE_GAP + lines.size() * LINE + SIGNATURE_GAP + font.lineHeight;
        panelHeight = Math.max(logo ? LOGO_SIZE : 0, text) + 2 * PAD;
        int total = panelHeight + BELOW_PANEL + BUTTON_HEIGHT;
        panelX = (width - panelWidth) / 2;
        panelY = Math.max(PAD, (height - total) / 2);
        textX += panelX;

        int buttons = Math.min(BUTTON_WIDTH, (panelWidth - BUTTON_GAP) / 2);
        int left = (width - 2 * buttons - BUTTON_GAP) / 2;
        int y = panelY + panelHeight + BELOW_PANEL;
        discord = addRenderableWidget(Button.builder(Component.empty(), b -> finish(true))
                .bounds(left, y, buttons, BUTTON_HEIGHT)
                .createNarration(narration -> Component.translatable(DISCORD))
                .build());
        addRenderableWidget(Button.builder(Component.translatable("gui.continue"), b -> finish(false))
                .bounds(left + buttons + BUTTON_GAP, y, buttons, BUTTON_HEIGHT)
                .build());
    }

    /** Read: never shown again, then on to the Discord link's question or to the settings. */
    private void finish(boolean join) {
        FarConfig.get().welcomeSeen = MESSAGE;
        FarConfig.save();
        Minecraft minecraft = Minecraft.getInstance();
        if (join) LinkScreen.open(settings, ProjectLink.DISCORD);
        else minecraft.setScreen(settings);
    }

    /** Escape reads the message too, as Continue does. */
    @Override
    public void onClose() {
        finish(false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Before 1.20.2 a screen draws its own background.
        //? if <1.20.2
        /*renderBackground(graphics);*/
        super.render(graphics, mouseX, mouseY, partialTick);

        graphics.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, PANEL);
        outline(graphics, panelX, panelY, panelWidth, panelHeight, PANEL_EDGE);
        if (logo) {
            int x = panelX + PAD, y = panelY + (panelHeight - LOGO_SIZE) / 2;
            outline(graphics, x - 1, y - 1, LOGO_SIZE + 2, LOGO_SIZE + 2, 0xFF000000);
            Icons.draw(graphics, LOGO, x, y, LOGO_SIZE, LOGO_TEXTURE);
        }
        int y = panelY + PAD;
        graphics.drawString(font, title, textX, y, WHITE);
        y += font.lineHeight + TITLE_GAP;
        for (FormattedCharSequence line : lines) {
            graphics.drawString(font, line, textX, y, TEXT);
            y += LINE;
        }
        // The author's name, at the right end of the message.
        graphics.drawString(font, signature, panelX + panelWidth - PAD - font.width(signature), y + SIGNATURE_GAP, WHITE);
        if (discord != null) drawDiscord(graphics, discord);
    }

    /** Over the game's button: Discord's colours, its logo, and the text beside it. */
    private void drawDiscord(GuiGraphics graphics, Button button) {
        int x = button.getX(), y = button.getY(), w = button.getWidth(), h = button.getHeight();
        graphics.fill(x, y, x + w, y + h, BLURPLE);
        graphics.fill(x, y, x + w, y + 1, BLURPLE_LIGHT);
        graphics.fill(x, y + h - 2, x + w, y + h, BLURPLE_DARK);
        if (button.isHovered() || button.isFocused()) outline(graphics, x, y, w, h, WHITE);
        Component text = Component.translatable(DISCORD);
        int content = Icons.SIZE + 4 + font.width(text);
        int left = x + (w - content) / 2;
        Icons.draw(graphics, ProjectLink.DISCORD.icon, left, y + (h - Icons.SIZE) / 2 - 1);
        graphics.drawString(font, text, left + Icons.SIZE + 4, y + (h - font.lineHeight) / 2, WHITE);
    }

    /** A frame one pixel wide round the rectangle. */
    private static void outline(GuiGraphics graphics, int x, int y, int w, int h, int colour) {
        graphics.fill(x, y, x + w, y + 1, colour);
        graphics.fill(x, y + h - 1, x + w, y + h, colour);
        graphics.fill(x, y + 1, x + 1, y + h - 1, colour);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, colour);
    }
}
