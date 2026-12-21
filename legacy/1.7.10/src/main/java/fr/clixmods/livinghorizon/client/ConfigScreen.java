package fr.clixmods.livinghorizon.client;

import fr.clixmods.livinghorizon.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.List;

/**
 * The mod's settings, laid out as the newer versions' screen ({@code ui/FarConfigScreen}): its
 * sections and their headers, ON/OFF buttons and sliders that say their value, two to a row or a
 * distance across a whole row, a tooltip on each with its performance impact, and *Done* at the
 * bottom. Opened from the game's Options screen ({@link OptionsButton}) and from the mod list.
 * The values live in {@link Settings}, saved as the screen closes.
 */
public final class ConfigScreen extends GuiScreen {
    private static final String KEY = "livinghorizon.options.";
    private static final int TOP = 32, ROW = 25, HEADER = 22, SUBHEADER = 16, DONE = 200;

    private final GuiScreen parent;
    private final List<Row> rows = new ArrayList<Row>();
    private int content;
    private int scroll;

    public ConfigScreen(GuiScreen parent) {
        this.parent = parent;
    }

    /** One line of the list: a header, or one or two settings. */
    private static final class Row {
        final String header;
        final boolean sub;
        final GuiButton[] widgets;
        int y;

        Row(String header, boolean sub, GuiButton... widgets) {
            this.header = header;
            this.sub = sub;
            this.widgets = widgets;
        }

        int height() {
            return header == null ? ROW : sub ? SUBHEADER : HEADER;
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public void initGui() {
        rows.clear();
        buttonList.clear();
        // The order of the newer versions' screen: simplification, players, mobs, birds.
        header("impostorsSection");
        subheader("simplification");
        pair(toggle("impostors", new Flag() {
            public boolean get() { return Settings.impostors; }
            public void set(boolean v) { Settings.impostors = v; }
        }), toggle("impostorPlayers", new Flag() {
            public boolean get() { return Settings.impostorPlayers; }
            public void set(boolean v) { Settings.impostorPlayers = v; }
        }));
        whole(slider("impostorDistance", 0, 512, "blocks", new Whole() {
            public int get() { return Settings.impostorDistance; }
            public void set(int v) { Settings.impostorDistance = v; }
        }));
        whole(slider("impostorPixels", 0, 64, "pixels", new Whole() {
            public int get() { return Settings.impostorPixels; }
            public void set(int v) { Settings.impostorPixels = v; }
        }));

        header("players");
        pair(toggle("enabled", new Flag() {
            public boolean get() { return Settings.enabled; }
            public void set(boolean v) { Settings.enabled = v; }
        }), null);
        whole(slider("playerMaxDistance", 64, 4096, "blocks", new Whole() {
            public int get() { return Settings.playerMaxDistance; }
            public void set(int v) { Settings.playerMaxDistance = v; }
        }));
        subheader("players.offline");
        pair(toggle("offlinePlayers", new Flag() {
            public boolean get() { return Settings.offlinePlayers; }
            public void set(boolean v) { Settings.offlinePlayers = v; }
        }), null);

        header("mobs");
        subheader("mobs.creatures");
        pair(toggle("distantMobs", new Flag() {
            public boolean get() { return Settings.distantMobs; }
            public void set(boolean v) { Settings.distantMobs = v; }
        }), slider("maxDistantMobs", 0, Settings.MAX_MOBS, null, new Whole() {
            public int get() { return Settings.maxDistantMobs; }
            public void set(int v) { Settings.maxDistantMobs = v; }
        }));
        whole(slider("mobMaxDistance", 64, 4096, "blocks", new Whole() {
            public int get() { return Settings.mobMaxDistance; }
            public void set(int v) { Settings.mobMaxDistance = v; }
        }));

        header("birds");
        pair(toggle("skyBirds", new Flag() {
            public boolean get() { return Settings.skyBirds; }
            public void set(boolean v) { Settings.skyBirds = v; }
        }), slider("birdDensity", 0, 400, "percent", new Whole() {
            public int get() { return Settings.birdDensity; }
            public void set(int v) { Settings.birdDensity = v; }
        }));
        whole(slider("birdMaxDistance", 64, 2048, "blocks", new Whole() {
            public int get() { return Settings.birdMaxDistance; }
            public void set(int v) { Settings.birdMaxDistance = v; }
        }));

        int y = 0;
        for (Row row : rows) {
            row.y = y;
            y += row.height();
        }
        content = y + 4;
        buttonList.add(new GuiButton(0, width / 2 - DONE / 2, height - 27, DONE, 20, I18n.format("gui.done")));
        scroll = clampScroll(scroll);
        place();
    }

    private void header(String name) {
        rows.add(new Row(I18n.format(KEY + name), false));
    }

    private void subheader(String name) {
        rows.add(new Row(I18n.format(KEY + name), true));
    }

    /** Two settings side by side, as the game's own options; the second may be left empty. */
    @SuppressWarnings("unchecked")
    private void pair(GuiButton left, GuiButton right) {
        left.width = 150;
        left.xPosition = width / 2 - 155;
        buttonList.add(left);
        if (right != null) {
            right.width = 150;
            right.xPosition = width / 2 + 5;
            buttonList.add(right);
            rows.add(new Row(null, false, left, right));
        } else {
            rows.add(new Row(null, false, left));
        }
    }

    /** A setting across the whole row: a distance, whose name is long. */
    @SuppressWarnings("unchecked")
    private void whole(GuiButton widget) {
        widget.width = 310;
        widget.xPosition = width / 2 - 155;
        buttonList.add(widget);
        rows.add(new Row(null, false, widget));
    }

    private int bottom() {
        return height - 32;
    }

    private int clampScroll(int value) {
        return Math.max(0, Math.min(value, Math.max(0, content - (bottom() - TOP))));
    }

    /** Puts each row's widgets where the scroll leaves them; those not wholly in the list are hidden. */
    private void place() {
        for (Row row : rows) {
            int y = TOP + 4 + row.y - scroll;
            for (GuiButton widget : row.widgets) {
                widget.yPosition = y;
                widget.visible = y >= TOP && y + widget.height <= bottom();
            }
        }
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            scroll = clampScroll(scroll - Integer.signum(wheel) * ROW);
            place();
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 0) {
            mc.displayGuiScreen(parent);
        } else if (button instanceof Toggle) {
            ((Toggle) button).flip();
        }
    }

    @Override
    protected void keyTyped(char character, int key) {
        if (key == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(parent);
            return;
        }
        if (key == Keyboard.KEY_LEFT || key == Keyboard.KEY_RIGHT) {
            Slider slider = hoveredSlider();
            if (slider != null) {
                slider.step(key == Keyboard.KEY_RIGHT,
                        Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT));
            }
        }
    }

    private Slider hoveredSlider() {
        GuiButton hovered = hovered(lastX, lastY);
        return hovered instanceof Slider ? (Slider) hovered : null;
    }

    private int lastX, lastY;

    private GuiButton hovered(int x, int y) {
        if (y < TOP || y >= bottom()) return null;
        for (Row row : rows) {
            for (GuiButton widget : row.widgets) {
                if (widget.visible && x >= widget.xPosition && x < widget.xPosition + widget.width
                        && y >= widget.yPosition && y < widget.yPosition + widget.height) return widget;
            }
        }
        return null;
    }

    @Override
    public void onGuiClosed() {
        Settings.save();
    }

    @Override
    public void drawScreen(int x, int y, float partial) {
        lastX = x;
        lastY = y;
        drawDefaultBackground();
        // The list darker than the screen round it, between two lines, as the newer versions draw it.
        drawRect(0, TOP, width, bottom(), 0x66000000);
        drawRect(0, TOP - 1, width, TOP, 0xFF000000);
        drawRect(0, bottom(), width, bottom() + 1, 0xFF000000);
        drawCenteredString(fontRendererObj, I18n.format(KEY + "title"), width / 2, 13, 0xFFFFFF);
        for (Row row : rows) {
            if (row.header == null) continue;
            int top = TOP + 4 + row.y - scroll;
            int textY = top + (row.height() - fontRendererObj.FONT_HEIGHT) / 2 + (row.sub ? 0 : 1);
            if (textY < TOP || textY + fontRendererObj.FONT_HEIGHT > bottom()) continue;
            String text = row.sub ? row.header : "\u00a7l" + row.header;
            drawCenteredString(fontRendererObj, text, width / 2, textY, row.sub ? 0xA0A0A0 : 0xFFFFFF);
        }
        drawScrollbar();
        super.drawScreen(x, y, partial);
        GuiButton hovered = hovered(x, y);
        if (hovered instanceof Setting) drawTooltip(((Setting) hovered).name(), x, y);
    }

    private void drawScrollbar() {
        int view = bottom() - TOP;
        if (content <= view) return;
        int left = width / 2 + 160;
        int knob = Math.max(16, view * view / content);
        int top = TOP + (view - knob) * scroll / (content - view);
        drawRect(left, TOP, left + 6, bottom(), 0xFF000000);
        drawRect(left, top, left + 6, top + knob, 0xFF808080);
        drawRect(left, top, left + 5, top + knob - 1, 0xFFC0C0C0);
    }

    /** The setting's tooltip, paragraphs apart as in the lang files, wrapped to a third of the screen. */
    @SuppressWarnings("unchecked")
    private void drawTooltip(String name, int x, int y) {
        String text = I18n.format(KEY + name + ".tooltip").replace("\\n", "\n");
        List<String> lines = new ArrayList<String>();
        for (String paragraph : text.split("\n", -1)) {
            if (paragraph.isEmpty()) lines.add("");
            else lines.addAll(fontRendererObj.listFormattedStringToWidth(paragraph, Math.max(200, width / 3)));
        }
        drawHoveringText(lines, x, y, fontRendererObj);
        GL11.glDisable(GL11.GL_LIGHTING);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return true;
    }

    interface Flag {
        boolean get();

        void set(boolean value);
    }

    interface Whole {
        int get();

        void set(int value);
    }

    /** A widget that sets one of the {@link Settings}, named by its {@code livinghorizon.options.<field>} key. */
    interface Setting {
        String name();
    }

    private static int ids = 1;

    private static Toggle toggle(String name, Flag flag) {
        return new Toggle(ids++, name, flag);
    }

    private static Slider slider(String name, int min, int max, String unit, Whole number) {
        return new Slider(ids++, name, min, max, unit, number);
    }

    /** "Name: ON" or "Name: OFF", flipped by a click, in the game's own words. */
    static final class Toggle extends GuiButton implements Setting {
        private final String name;
        private final Flag flag;

        Toggle(int id, String name, Flag flag) {
            super(id, 0, 0, 150, 20, "");
            this.name = name;
            this.flag = flag;
            update();
        }

        public String name() {
            return name;
        }

        void flip() {
            flag.set(!flag.get());
            update();
        }

        private void update() {
            displayString = I18n.format(KEY + name) + ": " + I18n.format(flag.get() ? "options.on" : "options.off");
        }
    }

    /**
     * A slider of whole numbers, drawn as the game's own ({@code GuiOptionSlider}): "Name: value",
     * the value in its unit ({@code blocks}, {@code pixels}, {@code percent}), and 0 read as the
     * setting's {@code .zero} text where the slider starts at 0. The arrow keys move it one step,
     * ten with Shift.
     */
    static final class Slider extends GuiButton implements Setting {
        private final String name, unit;
        private final int min, max;
        private final Whole number;
        private boolean dragging;

        Slider(int id, String name, int min, int max, String unit, Whole number) {
            super(id, 0, 0, 150, 20, "");
            this.name = name;
            this.min = min;
            this.max = max;
            this.unit = unit;
            this.number = number;
            update();
        }

        public String name() {
            return name;
        }

        @Override
        public int getHoverState(boolean over) {
            return 0;
        }

        @Override
        protected void mouseDragged(Minecraft mc, int x, int y) {
            if (!visible) return;
            if (dragging) setFrom(x);
            GL11.glColor4f(1, 1, 1, 1);
            int knob = xPosition + (int) (SliderSteps.fraction(number.get(), min, max) * (width - 8));
            drawTexturedModalRect(knob, yPosition, 0, 66, 4, 20);
            drawTexturedModalRect(knob + 4, yPosition, 196, 66, 4, 20);
        }

        @Override
        public boolean mousePressed(Minecraft mc, int x, int y) {
            if (!super.mousePressed(mc, x, y)) return false;
            setFrom(x);
            dragging = true;
            return true;
        }

        @Override
        public void mouseReleased(int x, int y) {
            dragging = false;
        }

        void step(boolean right, boolean shift) {
            number.set(SliderSteps.step(number.get(), min, max, right, shift));
            update();
        }

        private void setFrom(int x) {
            number.set(SliderSteps.valueAt((float) (x - (xPosition + 4)) / (width - 8), min, max));
            update();
        }

        private void update() {
            int value = number.get();
            String shown = value == 0 && min == 0 ? I18n.format(KEY + name + ".zero")
                    : unit == null ? String.valueOf(value) : I18n.format(KEY + unit, value);
            displayString = I18n.format(KEY + name) + ": " + shown;
        }
    }

    /** Scrolls the list by whole rows, as the mouse wheel does, for a test. */
    void scrollBy(int rowsDown) {
        scroll = clampScroll(scroll + rowsDown * ROW);
        place();
    }
}
