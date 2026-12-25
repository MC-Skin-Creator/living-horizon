package fr.clixmods.livinghorizon.ui;

import fr.clixmods.livinghorizon.render.CardMemory;
import fr.clixmods.livinghorizon.render.GraphicsMemory;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * What the settings do to the graphics card's memory, in a frame of its own above the rows of
 * options ({@link SideOptionsScreen#showsVideoMemory}): always in view, however the rows are
 * scrolled, and worked out again as any of them changes. What is free, a bar of the whole card,
 * then what the simplified images take, or, in its place, the error when the memory is used up.
 */
final class VideoMemoryPanel extends AbstractWidget {
    /** Across the text and the bar, as wide as a row of options; from there to the frame's edge. */
    static final int ROOM = 310;
    private static final int PADDING = 5, LINE = 10, BAR = 6;
    /** The text under the bar always has two lines of room, so that nothing moves as it changes. */
    static final int HEIGHT = PADDING + LINE + BAR + 3 + 2 * LINE + PADDING - 1;
    private static final int FILL = 0xFF101010, EDGE = 0xFF6B6B6B;
    private static final int EMPTY = 0xFF303030, OTHERS = 0xFF808080, IMAGES = 0xFF55FF55, AT_MOST = 0xFF2A7A2A;

    private final Font font;

    VideoMemoryPanel(Font font) {
        super(0, 0, ROOM + 2 * PADDING, HEIGHT, Component.translatable("livinghorizon.videoMemory.title"));
        this.font = font;
        setTooltip(Tooltip.create(Component.translatable("livinghorizon.videoMemory.tooltip")));
        // Read, never pressed nor stopped at with the keyboard.
        active = false;
    }

    /** In the middle of a column this wide, its top at {@code y}. */
    void place(int column, int y) {
        setWidth(Math.min(ROOM + 2 * PADDING, column));
        setX((column - getWidth()) / 2);
        setY(y);
    }

    //? if >=26.1 {
    /*@Override
    public void extractWidgetRenderState(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        draw(graphics);
    }
    *///?} else {
    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        draw(graphics);
    }
    //?}

    private void draw(GuiGraphics graphics) {
        CardMemory card = GraphicsMemory.read();
        CardMemory.Forecast forecast = GraphicsMemory.forecast();
        int left = getX(), top = getY(), right = left + getWidth(), bottom = top + getHeight();
        graphics.fill(left, top, right, bottom, forecast.state().error() ? VideoMemoryText.RED : EDGE);
        graphics.fill(left + 1, top + 1, right - 1, bottom - 1, FILL);
        int x = left + PADDING, y = top + PADDING, room = getWidth() - 2 * PADDING;
        graphics.drawString(font, VideoMemoryText.card(I18n::get, card), x, y, 0xFFFFFFFF);
        y += LINE;
        drawBar(graphics, card.bar(forecast, room), forecast.state(), x, y, room);
        y += BAR + 3;
        List<FormattedCharSequence> lines = font.split(Component.literal(images(forecast)), room);
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            graphics.drawString(font, lines.get(i), x, y + i * LINE, VideoMemoryText.colorOf(forecast.state()));
        }
    }

    /** The whole card, empty when it does not say enough: the frame keeps its height. */
    private static void drawBar(GuiGraphics graphics, int @Nullable [] parts, CardMemory.State state, int x, int y, int width) {
        graphics.fill(x, y, x + width, y + BAR, EMPTY);
        if (parts == null) return;
        int most = state.error() || state == CardMemory.State.TIGHT ? VideoMemoryText.colorOf(state) : AT_MOST;
        int[] colors = {OTHERS, IMAGES, most};
        for (int i = 0; i < parts.length; i++) {
            graphics.fill(x, y, x + parts[i], y + BAR, colors[i]);
            x += parts[i];
        }
    }

    /** The error or the warning there is to give, what the images take otherwise. */
    private static String images(CardMemory.Forecast forecast) {
        String warning = VideoMemoryText.warning(I18n::get, forecast);
        return warning != null ? warning : VideoMemoryText.usage(I18n::get, forecast);
    }

    /** What it says now, for whoever has it read aloud. */
    @Override
    public Component getMessage() {
        return Component.literal(VideoMemoryText.card(I18n::get, GraphicsMemory.read()) + "\n" + images(GraphicsMemory.forecast()));
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, getMessage());
    }
}
