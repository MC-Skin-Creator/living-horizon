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

import java.util.List;

/**
 * Under the picture memory sliders, what they do to the graphics card's memory, worked out again as
 * they move. Two rows of the list: a bar of the whole card with what is free, then what the
 * simplified images take, or, in its place, the error when the card's memory is used up.
 */
final class VideoMemoryRow extends AbstractWidget {
    private static final int WIDTH = 310, HEIGHT = 20, LINE = 10, BAR = 7;
    private static final int EMPTY = 0xFF303030, OTHERS = 0xFF808080, NOW = 0xFF55FF55;

    private final Font font;
    private final boolean bar;

    private VideoMemoryRow(Font font, boolean bar) {
        super(0, 0, WIDTH, HEIGHT, Component.translatable("livinghorizon.videoMemory.title"));
        this.font = font;
        this.bar = bar;
        if (bar) setTooltip(Tooltip.create(Component.translatable("livinghorizon.videoMemory.tooltip")));
        // Read, never pressed nor stopped at with the keyboard.
        active = false;
    }

    /** The bar, then the text under it. */
    static List<VideoMemoryRow> both(Font font) {
        return List.of(new VideoMemoryRow(font, true), new VideoMemoryRow(font, false));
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
        int color = VideoMemoryText.colorOf(forecast.state());
        if (!bar) {
            List<FormattedCharSequence> lines = font.split(getMessage(), WIDTH);
            for (int i = 0; i < Math.min(2, lines.size()); i++) graphics.drawString(font, lines.get(i), getX(), getY() + i * LINE, color);
            return;
        }
        graphics.drawString(font, getMessage(), getX(), getY() + 1, 0xFFFFFFFF);
        int[] parts = card.bar(forecast, WIDTH);
        if (parts == null) return;
        int x = getX(), top = getY() + LINE + 2, bottom = top + BAR;
        graphics.fill(x, top, x + WIDTH, bottom, EMPTY);
        int[] colors = {OTHERS, NOW, forecast.state().error() || forecast.state() == CardMemory.State.TIGHT ? color : 0xFF2A7A2A};
        for (int i = 0; i < parts.length; i++) {
            graphics.fill(x, top, x + parts[i], bottom, colors[i]);
            x += parts[i];
        }
    }

    /** What it says now, for whoever reads it aloud too. */
    @Override
    public Component getMessage() {
        if (bar) return Component.literal(VideoMemoryText.card(I18n::get, GraphicsMemory.read()));
        CardMemory.Forecast forecast = GraphicsMemory.forecast();
        String warning = VideoMemoryText.warning(I18n::get, forecast);
        return Component.literal(warning != null ? warning : VideoMemoryText.usage(I18n::get, forecast));
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, getMessage());
    }
}
