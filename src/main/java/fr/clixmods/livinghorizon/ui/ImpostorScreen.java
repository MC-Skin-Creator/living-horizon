package fr.clixmods.livinghorizon.ui;

import com.mojang.blaze3d.platform.InputConstants;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.ambient.BirdFigure;
import fr.clixmods.livinghorizon.debug.DebugPages;
import fr.clixmods.livinghorizon.render.GraphicsMemory;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorKey;
import fr.clixmods.livinghorizon.render.impostor.ImpostorViews;
import fr.clixmods.livinghorizon.render.impostor.ImpostorWalk;
import fr.clixmods.livinghorizon.render.impostor.LiveTiles;
import fr.clixmods.livinghorizon.render.impostor.OrbitCamera;
import fr.clixmods.livinghorizon.render.impostor.SheetLayer;
import fr.clixmods.livinghorizon.track.LastSeen;
import fr.clixmods.livinghorizon.track.CreatureTypes;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
//? if >=1.21.9
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import org.jspecify.annotations.Nullable;

import java.time.ZoneId;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The simplified images and everything they are made of. On the left, the figures made so far, in
 * three tabs (the mobs, the other entities, the players and what they ride), found by name. On the
 * right, the one chosen, in one of four views:
 *
 * <ul>
 *   <li>{@link View#FIGURE}: seen from a camera the mouse turns round it, beside a map of its
 *       pictures that shows which one that is, and which three the octahedral shader blends;</li>
 *   <li>{@link View#SHEET}: every picture baked for it, numbered, with the side each was taken from;</li>
 *   <li>{@link View#PAGE}: the texture they are in, as the graphics card holds it, their place outlined;</li>
 *   <li>{@link View#LIVE}: the texture the figures are drawn from under a shader pack.</li>
 * </ul>
 *
 * Each shows the colours or another layer ({@link SheetLayer}), and a walk plays or stops at one of
 * its steps. The two textures and the sheet are zoomed with the wheel and moved with the mouse. A
 * button throws every picture away and bakes them again. Opened from the settings, from
 * <i>Debug Options</i> and with {@code /livinghorizon impostors}.
 */
public final class ImpostorScreen extends Screen {
    private static final String KEY = "livinghorizon.impostors.";

    private static final int TABS_TOP = 18, STATUS_TOP = 40, TOP = 52, EDGE = 8, GAP = 6, LINE = 10, ROW = 24, THUMB = 20, BAR = 4;
    /** The lines under the picture, and the buttons over it: two rows. */
    private static final int LINES = 3, CONTROL = 16;
    /** A sky behind the pictures, as they are seen in the world, and what the other layers are read best on. */
    private static final int SKY = 0xFF9DB8E8, DARK = 0xFF202020, NAME_COLOR = 0xFFFFFFFF, DIM = 0xFFA0A0A0, OVER = 0xFFFF6060;
    private static final int OCTAHEDRAL_COLOR = 0xFFE0A0FF, ANIMATED_COLOR = 0xFF70C8FF;
    /** The picture shown, those blended with it, and the lines between pictures. */
    private static final int NEAREST = 0xFFFFE060, BLENDED = 0xFF40E0FF, GRID = 0x50000000;
    /** Milliseconds each step of a walk is shown for: a stride about as long as a strolling mob's. */
    private static final long STEP = 240;
    /** Milliseconds a figure takes to turn once round. */
    private static final long TURN = 8000;
    /** For the game tests: nothing turns nor walks, so two screenshots compare. */
    private static boolean still;

    /** What the right side shows. */
    public enum View { FIGURE, SHEET, PAGE, LIVE }

    /** Which of a page's textures {@link View#PAGE} shows: its colours, its texels as stored, its normal map, its glow layer. */
    private enum PageTexture { COLOURS, STORED, NORMALS, GLOW }

    /** The pictures a tab shows. */
    public enum Tab { MOBS, ENTITIES, PLAYERS }

    // Kept while the game runs, so that the screen opens again where it was closed.
    private static Tab tab = Tab.MOBS;
    private static View view = View.FIGURE;
    private static SheetLayer layer = SheetLayer.COLOURS;
    private static @Nullable ImpostorKey selected;
    private static String search = "";

    private final @Nullable Screen parent;
    private final Map<Tab, Button> tabs = new EnumMap<>(Tab.class);
    private final Map<View, Button> views = new EnumMap<>(View.class);
    private @Nullable Button layerButton, stepButton;
    private Button rebuildButton;
    private @Nullable Component origins;
    private List<ImpostorAtlas.Baked> rows = List.of();
    /**
     * The pictures of each figure's walk, by its resting key, 1 to {@link ImpostorWalk#FRAMES}; a
     * figure missing from it stands still. Its pictures are not rows of their own.
     */
    private final Map<ImpostorKey, ImpostorAtlas.Sheet[]> walks = new HashMap<>();
    /** Pixels the list is scrolled down. */
    private double scroll;
    /** What the mouse drags: the list's bar, or the picture. */
    private enum Drag { NONE, BAR, PICTURE }

    private Drag drag = Drag.NONE;
    /** How far the mouse went since it was pressed on the picture: a click stays put. */
    private double dragged;
    private OrbitCamera camera = new OrbitCamera(0, 0);
    /** Whether the figure turns by itself, until the mouse turns it. */
    private boolean turning = true;
    private long turnedAt = System.currentTimeMillis();
    /** The step of the walk shown: -1 plays it, 0 stands still, then each step. */
    private int step = -1;
    private PageTexture texture = PageTexture.COLOURS;
    /** The page shown, -1 for the chosen figure's. */
    private int page = -1;
    private final PanZoom pan = new PanZoom();

    /**
     * By name, then by key: the atlas hands its figures out in order of last use, which the
     * world changes every frame, so two figures with one name would swap places every frame.
     */
    private static final Comparator<ImpostorAtlas.Baked> ORDER = Comparator
            .comparing((ImpostorAtlas.Baked row) -> name(row).getString().toLowerCase(Locale.ROOT))
            .thenComparing(row -> ImpostorKey.octahedral(row.key()) != null)
            .thenComparing(row -> row.key().type())
            .thenComparingLong(row -> row.key().appearance());

    public ImpostorScreen(@Nullable Screen parent) {
        super(Component.translatable(KEY + "title"));
        this.parent = parent;
    }

    // --- For the game tests ------------------------------------------------------------------

    /** Stops, or lets go again, every figure turning and walking. */
    public static void still(boolean on) {
        still = on;
    }

    /** The figure chosen, null when none was made. */
    public @Nullable ImpostorKey selected() {
        return selected;
    }

    /** Chooses {@code key}, under its tab, in {@code shown}. */
    public void open(ImpostorKey key, View shown) {
        show(tabOf(key));
        select(key);
        show(shown);
    }

    /** The layer shown, where the figure has it. */
    public void show(SheetLayer shown) {
        layer = shown;
    }

    /** Where the row of the {@code index}th figure is, and the list's bar, from the top left of the screen. */
    public int[] rowAt(int index) {
        return new int[]{EDGE + listWidth() / 2, listTop() + index * ROW + ROW / 2 - (int) scroll};
    }

    public int[] barAt() {
        return new int[]{EDGE + listWidth() - BAR / 2, barTop() + barHeight() / 2};
    }

    /** The middle of the picture, from the top left of the screen. */
    public int[] pictureAt() {
        return new int[]{paneLeft() + paneWidth() / 4, canvasTop() + canvasHeight() / 2};
    }

    public double scrolled() {
        return scroll;
    }

    public OrbitCamera camera() {
        return camera;
    }

    // --- Where everything is -----------------------------------------------------------------

    private int listWidth() {
        return Mth.clamp(width * 3 / 10, 90, 180);
    }

    private int listTop() {
        return TOP + CONTROL + 2;
    }

    private int bottom() {
        return height - 28;
    }

    private int listHeight() {
        return Math.max(ROW, bottom() - listTop());
    }

    private int paneLeft() {
        return EDGE + listWidth() + GAP;
    }

    private int paneWidth() {
        return width - EDGE - paneLeft();
    }

    private int canvasTop() {
        return TOP + 2 * (CONTROL + 2);
    }

    private int canvasHeight() {
        return Math.max(32, bottom() - LINES * LINE - 2 - canvasTop());
    }

    // --- Widgets -----------------------------------------------------------------------------

    @Override
    protected void init() {
        int tabWidth = Math.min(100, (width - 2 * EDGE - 4) / Tab.values().length), x = width / 2 - (tabWidth * 3 + 4) / 2;
        for (Tab each : Tab.values()) {
            tabs.put(each, addRenderableWidget(Button.builder(Component.translatable(KEY + "tab." + id(each)), b -> show(each))
                    .bounds(x, TABS_TOP, tabWidth, 18).build()));
            x += tabWidth + 2;
        }
        Component hint = Component.translatable(KEY + "search");
        EditBox field = new EditBox(font, EDGE, TOP, listWidth(), CONTROL, hint);
        field.setHint(hint.copy().withStyle(style -> style.withColor(DIM & 0xFFFFFF)));
        field.setValue(search);
        field.setResponder(text -> {
            search = text;
            scroll = 0;
        });
        addRenderableWidget(field);
        int count = View.values().length, each = (paneWidth() - 2 * (count - 1)) / count;
        x = paneLeft();
        for (View shown : View.values()) {
            views.put(shown, addRenderableWidget(Button.builder(Component.translatable(KEY + "view." + id(shown)), b -> show(shown))
                    .tooltip(Tooltip.create(Component.translatable(KEY + "view." + id(shown) + ".tooltip")))
                    .bounds(x, TOP, each, CONTROL).build()));
            x += each + 2;
        }
        int half = (paneWidth() - 2) / 2, second = TOP + CONTROL + 2;
        layerButton = addRenderableWidget(Button.builder(Component.empty(), b -> nextLayer()).bounds(paneLeft(), second, half, CONTROL).build());
        stepButton = addRenderableWidget(Button.builder(Component.empty(), b -> nextStep())
                .bounds(paneLeft() + half + 2, second, half, CONTROL).build());
        origins = null;
        rebuildButton = addRenderableWidget(Button.builder(Component.translatable(KEY + "regenerate"), b -> {
                    ImpostorAtlas.regenerate();
                    scroll = 0;
                })
                .bounds(width / 2 - 154, height - 24, 150, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(width / 2 + 4, height - 24, 150, 20).build());
        show(tab);
        show(view);
    }

    private static String id(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    /** Shows one tab, its button pressed down. */
    private void show(Tab shown) {
        if (tab != shown) scroll = 0;
        tab = shown;
        tabs.forEach((each, button) -> button.active = each != shown);
    }

    private void show(View shown) {
        view = shown;
        page = -1;
        pan.forget();
        views.forEach((each, button) -> button.active = each != shown);
    }

    private void select(ImpostorKey key) {
        if (key.equals(selected)) return;
        selected = key;
        step = -1;
        page = -1;
        pan.forget();
    }

    private void nextLayer() {
        if (view == View.PAGE) {
            List<PageTexture> there = textures(shownPage());
            texture = there.get((there.indexOf(texture) + 1) % there.size());
            return;
        }
        ImpostorAtlas.Baked row = chosen();
        if (row == null) return;
        List<SheetLayer> there = new ArrayList<>(ImpostorAtlas.layers(row.sheet()));
        layer = there.get((there.indexOf(layer) + 1) % there.size());
    }

    private void nextStep() {
        if (view == View.PAGE) {
            // The next page in use, round and round.
            int from = shownPage();
            for (int i = 1; i <= ImpostorAtlas.pages(); i++) {
                int next = (from + i) % ImpostorAtlas.pages();
                if (ImpostorAtlas.pageWidth(next) == 0) continue;
                page = next;
                break;
            }
            pan.forget();
            return;
        }
        step = step == ImpostorWalk.FRAMES ? -1 : step + 1;
    }

    /** What the two buttons over the picture say, and whether they do anything there. */
    private void label(ImpostorAtlas.@Nullable Baked row) {
        if (layerButton == null || stepButton == null) return;
        boolean paged = view == View.PAGE && shownPage() >= 0;
        String shown = paged ? id(texture) : id(layer);
        layerButton.setMessage(Component.translatable(KEY + "layer", Component.translatable(KEY + "layer." + shown)));
        layerButton.active = paged ? textures(shownPage()).size() > 1 : view != View.LIVE && row != null;
        if (paged) {
            stepButton.setMessage(Component.translatable(KEY + "page", shownPage() + 1, ImpostorAtlas.pages()));
            stepButton.active = ImpostorAtlas.pages() > 1;
            return;
        }
        boolean walking = row != null && walks.containsKey(row.key());
        Component what = !walking ? Component.translatable(KEY + "still") : step < 0 ? Component.translatable(KEY + "walk.play")
                : step == 0 ? Component.translatable(KEY + "walk.rest") : Component.literal(step + " / " + ImpostorWalk.FRAMES);
        stepButton.setMessage(Component.translatable(KEY + "walk", what));
        stepButton.active = walking && view != View.LIVE;
    }

    /**
     * The tab a picture is under: a player's (or a rider's), a mob's or a bird's, or one of the
     * other entities, which the list of mobs puts under its own Entities tab.
     */
    public static Tab tabOf(ImpostorKey key) {
        if (ImpostorAtlas.player(key)) return Tab.PLAYERS;
        return BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.tryParse(key.type()))
                .filter(type -> !CreatureTypes.is(type)).map(type -> Tab.ENTITIES).orElse(Tab.MOBS);
    }

    // --- Drawing -----------------------------------------------------------------------------

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        gather();
        ImpostorAtlas.Baked row = chosen();
        if (row != null && !ImpostorAtlas.layers(row.sheet()).contains(layer)) layer = SheetLayer.COLOURS;
        if (view == View.PAGE && !textures(shownPage()).contains(texture)) texture = PageTexture.COLOURS;
        label(row);
        // Before 1.20.2 a screen draws its own background.
        //? if <1.20.2
        /*renderBackground(graphics);*/
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 6, NAME_COLOR);
        drawStatus(graphics);
        drawList(graphics, mouseX, mouseY);
        int x = paneLeft(), y = canvasTop(), w = paneWidth(), h = canvasHeight();
        List<Component> lines = new ArrayList<>(LINES);
        // The world and the hotbar show through the screen, which would tell on the picture and the lines.
        graphics.fill(x, y, x + w, y + h, 0x90000000);
        graphics.fill(x, y + h, x + w, y + h + 2 + LINES * LINE, 0xB0000000);
        graphics.enableScissor(x, y, x + w, y + h);
        switch (view) {
            case FIGURE -> {
                if (row != null) drawFigure(graphics, row, x, y, w, h, mouseX, mouseY, lines);
            }
            case SHEET -> {
                if (row != null) drawSheet(graphics, row, x, y, w, h, mouseX, mouseY, lines);
            }
            case PAGE -> drawPage(graphics, row, x, y, w, h, lines);
            case LIVE -> drawLive(graphics, x, y, w, h, lines);
        }
        graphics.disableScissor();
        if (row != null && view != View.LIVE) lines.addAll(about(row));
        if (rows.isEmpty() && (view == View.FIGURE || view == View.SHEET)) drawEmpty(graphics, x, y, w);
        for (int i = 0; i < Math.min(LINES, lines.size()); i++) {
            graphics.drawString(font, font.plainSubstrByWidth(lines.get(i).getString(), w - 4), x + 2, y + h + 2 + i * LINE,
                    i == 0 ? NAME_COLOR : DIM);
        }
    }

    /** The figures of the tab whose name is searched for, in a steady order, and their walks. */
    private void gather() {
        // A copy to sort: before 1.21.9 the atlas hands out List.of(), which refuses sort.
        rows = new ArrayList<>(ImpostorAtlas.baked());
        walks(rows);
        String wanted = search.strip().toLowerCase(Locale.ROOT);
        rows.removeIf(row -> tabOf(row.key()) != tab || ImpostorKey.walk(ImpostorKey.classic(row.key())) != null
                || !wanted.isEmpty() && !name(row).getString().toLowerCase(Locale.ROOT).contains(wanted) && !row.key().type().contains(wanted));
        rows.sort(ORDER);
        scroll = Mth.clamp(scroll, 0, maxScroll());
        if (!rows.isEmpty() && rows.stream().noneMatch(row -> row.key().equals(selected))) select(rows.get(0).key());
        tellOrigins();
    }

    /** The rebuild button's tooltip: what it does, and how many of the listed pictures come from where. */
    private void tellOrigins() {
        Component now = origins(rows);
        if (now.equals(origins)) return;
        origins = now;
        rebuildButton.setTooltip(Tooltip.create(Component.translatable(KEY + "regenerate.tooltip").append("\n\n").append(now)));
    }

    /** How many of these pictures come from disk, were baked and saved in this game, are not saved. */
    private static Component origins(List<ImpostorAtlas.Baked> rows) {
        Map<ImpostorAtlas.Source, Integer> counts = new EnumMap<>(ImpostorAtlas.Source.class);
        for (ImpostorAtlas.Baked row : rows) {
            if (row.origin() != null) counts.merge(row.origin().source(), 1, Integer::sum);
        }
        return Component.translatable(KEY + "origins", counts.getOrDefault(ImpostorAtlas.Source.DISK, 0),
                counts.getOrDefault(ImpostorAtlas.Source.SAVED, 0), counts.getOrDefault(ImpostorAtlas.Source.TEMPORARY, 0));
    }

    private ImpostorAtlas.@Nullable Baked chosen() {
        for (ImpostorAtlas.Baked row : rows) if (row.key().equals(selected)) return row;
        return null;
    }

    /** The pictures' video memory, then the card's where there is room for both; without it, the card's alone once it is an error. */
    private void drawStatus(GuiGraphics graphics) {
        boolean players = tab == Tab.PLAYERS;
        int color = ImpostorAtlas.loaded(players) > ImpostorAtlas.memoryLimit(players) ? OVER : DIM;
        Component status = status(rows.size());
        String card = VideoMemoryText.card(I18n::get, GraphicsMemory.read()), after = "  ·  " + card;
        boolean error = GraphicsMemory.forecast().state().error();
        int own = font.width(status), all = own + font.width(after);
        if (all <= width - 2 * EDGE) {
            int x = (width - all) / 2;
            graphics.drawString(font, after, x + own, STATUS_TOP, error ? OVER : DIM);
            graphics.drawString(font, status, x, STATUS_TOP, color);
        } else if (error) {
            graphics.drawCenteredString(font, card, width / 2, STATUS_TOP, OVER);
        } else {
            graphics.drawCenteredString(font, status, width / 2, STATUS_TOP, color);
        }
    }

    private void drawEmpty(GuiGraphics graphics, int x, int y, int w) {
        Component why = Component.translatable(KEY + (search.isBlank() ? "empty" : "noMatch"));
        int line = 0;
        for (var part : font.split(why, w - 12)) graphics.drawString(font, part, x + 6, y + 6 + LINE * line++, DIM);
    }

    private int maxScroll() {
        return Math.max(0, rows.size() * ROW - listHeight());
    }

    private int barHeight() {
        return Mth.clamp(listHeight() * listHeight() / Math.max(1, rows.size() * ROW), 12, listHeight());
    }

    private int barTop() {
        return listTop() + (maxScroll() == 0 ? 0 : (int) ((listHeight() - barHeight()) * scroll / maxScroll()));
    }

    private void drawList(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = EDGE, y = listTop(), w = listWidth(), h = listHeight();
        graphics.fill(x, y, x + w, y + h, 0x60000000);
        graphics.enableScissor(x, y, x + w, y + h);
        int first = (int) scroll / ROW;
        for (int i = first; i < rows.size() && i * ROW - scroll < h; i++) {
            ImpostorAtlas.Baked row = rows.get(i);
            int top = y + i * ROW - (int) scroll;
            boolean chosen = row.key().equals(selected);
            if (chosen || rowUnder(mouseX, mouseY) == row) graphics.fill(x, top, x + w, top + ROW, chosen ? 0x60FFFFFF : 0x28FFFFFF);
            graphics.fill(x + 2, top + 2, x + 2 + THUMB, top + 2 + THUMB, SKY);
            SheetDrawing.picture(graphics, row.sheet(), SheetLayer.COLOURS, front(row.sheet()), x + 2, top + 2, THUMB);
            int room = w - THUMB - 8 - (maxScroll() > 0 ? BAR : 0);
            graphics.drawString(font, font.plainSubstrByWidth(name(row).getString(), room), x + THUMB + 5, top + 3, NAME_COLOR);
            String kind = I18n.get(KEY + (row.sheet().octahedral() ? "mode.octahedral" : "mode.classic"));
            boolean walking = walks.containsKey(row.key());
            graphics.drawString(font, font.plainSubstrByWidth(kind, room - (walking ? 8 : 0)), x + THUMB + 5, top + 13,
                    row.sheet().octahedral() ? OCTAHEDRAL_COLOR : DIM);
            // A square for the figures whose pictures walk: the word does not fit.
            if (walking) graphics.fill(x + THUMB + 5 + room - 5, top + 15, x + THUMB + 5 + room, top + 20, ANIMATED_COLOR);
        }
        graphics.disableScissor();
        if (maxScroll() > 0) {
            graphics.fill(x + w - BAR, y, x + w, y + h, 0x80000000);
            graphics.fill(x + w - BAR, barTop(), x + w, barTop() + barHeight(), drag == Drag.BAR ? 0xFFFFFFFF : 0xFFA0A0A0);
        }
    }

    /** The picture of a figure seen from in front. */
    private static int front(ImpostorAtlas.Sheet sheet) {
        return sheet.octahedral() ? new OrbitCamera(0, 0).pick(sheet.grid()).nearest() : 0;
    }

    /** The sheet of a figure now: its resting one, the step chosen, or the one its walk is at. */
    private ImpostorAtlas.Sheet sheet(ImpostorAtlas.Baked row) {
        ImpostorAtlas.Sheet[] steps = walks.get(row.key());
        if (steps == null || step == 0 || step < 0 && still) return row.sheet();
        int frame = step > 0 ? step : ImpostorWalk.frame((int) (System.currentTimeMillis() / STEP % ImpostorWalk.PHASES));
        return frame == 0 ? row.sheet() : steps[frame - 1];
    }

    private int back() {
        return layer == SheetLayer.COLOURS ? SKY : DARK;
    }

    /** The figure from the camera's side, and the map of its pictures beside it. */
    private void drawFigure(GuiGraphics graphics, ImpostorAtlas.Baked row, int x, int y, int w, int h, int mouseX, int mouseY,
                            List<Component> lines) {
        long now = System.currentTimeMillis();
        if (turning && !still) camera = new OrbitCamera(camera.around() + (now - turnedAt) * 360.0 / TURN, camera.above());
        turnedAt = now;
        ImpostorAtlas.Sheet sheet = sheet(row);
        int size = Math.min(h, (w - GAP) / 2), left = x + ((w - GAP) / 2 - size) / 2, top = y + (h - size) / 2;
        graphics.fill(left, top, left + size, top + size, back());
        OrbitCamera.Pick pick = sheet.octahedral() ? camera.pick(sheet.grid()) : null;
        int shown = pick == null ? camera.view() : pick.nearest();
        if (!SheetDrawing.picture(graphics, sheet, layer, shown, left, top, size)) {
            graphics.drawCenteredString(font, Component.translatable(KEY + "reading"), left + size / 2, top + size / 2 - 4, DIM);
        }
        int[] map = mapBox(x, y, w, h);
        graphics.fill(map[0], map[1], map[0] + map[2], map[1] + map[2], back());
        int count = sheet.octahedral() ? ImpostorViews.frames(sheet.grid()) : ImpostorViews.VIEWS;
        for (int picture = 0; picture < count; picture++) {
            int[] cell = cell(picture, sheet.grid(), map);
            SheetDrawing.picture(graphics, sheet, layer, picture, cell[0], cell[1], cell[2]);
        }
        if (pick != null) {
            for (int i = 0; i < 3; i++) if (pick.weights()[i] > 0.005) frame(graphics, cell(pick.blended()[i], sheet.grid(), map), BLENDED);
        }
        frame(graphics, cell(shown, sheet.grid(), map), NEAREST);
        if (pick != null) {
            // The camera itself, between the frames it is blended from.
            double side = map[2] / (double) sheet.grid();
            int cx = map[0] + (int) ((pick.column() + 0.5) * side), cy = map[1] + (int) ((pick.row() + 0.5) * side);
            graphics.fill(cx - 2, cy - 2, cx + 2, cy + 2, 0xFF000000);
            graphics.fill(cx - 1, cy - 1, cx + 1, cy + 1, 0xFFFF4040);
        }
        int under = pictureUnder(mouseX, mouseY, sheet.grid(), map);
        lines.add(under >= 0 ? taken(under, sheet.grid()) : pick == null ? taken(shown, 0) : blended(pick));
    }

    private static void frame(GuiGraphics graphics, int[] cell, int argb) {
        SheetDrawing.outline(graphics, cell[0], cell[1], cell[2], cell[2], argb);
    }

    /** The map's left and top edges and its side: a square on the right half. */
    private int[] mapBox(int x, int y, int w, int h) {
        int half = (w - GAP) / 2, size = Math.min(h, half);
        return new int[]{x + half + GAP + (half - size) / 2, y + (h - size) / 2, size};
    }

    /**
     * Where a picture is on the map, its left and top edges and its side: a frame of an octahedral
     * grid in its place on it, the middle seen from above and the edge from the horizon; a classic
     * view on a circle round the figure, which faces down.
     */
    private static int[] cell(int picture, int grid, int[] map) {
        if (grid > 0) {
            int left = map[0] + picture % grid * map[2] / grid, top = map[1] + picture / grid * map[2] / grid;
            return new int[]{left, top, map[2] / grid};
        }
        int side = map[2] / 4;
        double turn = Math.toRadians(picture * (360.0 / ImpostorViews.VIEWS)), radius = (map[2] - side) / 2.0;
        return new int[]{(int) Math.round(map[0] + radius + Math.sin(turn) * radius), (int) Math.round(map[1] + radius + Math.cos(turn) * radius), side};
    }

    private static int pictureUnder(double mouseX, double mouseY, int grid, int[] map) {
        int count = grid > 0 ? ImpostorViews.frames(grid) : ImpostorViews.VIEWS;
        for (int picture = 0; picture < count; picture++) {
            int[] cell = cell(picture, grid, map);
            if (mouseX >= cell[0] && mouseX < cell[0] + cell[2] && mouseY >= cell[1] && mouseY < cell[1] + cell[2]) return picture;
        }
        return -1;
    }

    /** From which side a picture was taken, in words. */
    private static Component taken(int picture, int grid) {
        OrbitCamera from = OrbitCamera.of(picture, grid);
        return Component.translatable(KEY + "picture", picture, Math.round(from.around()) % 360, Math.round(from.above()));
    }

    private static Component blended(OrbitCamera.Pick pick) {
        StringBuilder parts = new StringBuilder();
        for (int i = 0; i < 3; i++) {
            if (pick.weights()[i] <= 0.005) continue;
            if (!parts.isEmpty()) parts.append(", ");
            parts.append(pick.blended()[i]).append(" (").append(Math.round(pick.weights()[i] * 100)).append(" %)");
        }
        return Component.translatable(KEY + "blend", pick.nearest(), parts.toString());
    }

    /** The whole sheet, a tile a picture, each numbered once it is large enough. */
    private void drawSheet(GuiGraphics graphics, ImpostorAtlas.Baked row, int x, int y, int w, int h, int mouseX, int mouseY,
                           List<Component> lines) {
        ImpostorAtlas.Sheet sheet = sheet(row);
        int tile = ImpostorViews.TILE, wide = tile * ImpostorViews.VIEWS;
        int tall = tile * (sheet.octahedral() ? ImpostorViews.tall(sheet.grid()) : sheet.tall());
        pan.fit(x, y, w, h, wide, tall, false, 0);
        int left = pan.screenX(0), top = pan.screenY(0), right = pan.screenX(wide), bottom = pan.screenY(tall);
        graphics.fill(left, top, right, bottom, back());
        if (!SheetDrawing.region(graphics, sheet, layer, 0, 0, wide, tall, left, top, right - left, bottom - top)) {
            graphics.drawCenteredString(font, Component.translatable(KEY + "reading"), x + w / 2, y + h / 2 - 4, DIM);
        }
        int count = sheet.octahedral() ? ImpostorViews.frames(sheet.grid()) : ImpostorViews.VIEWS;
        int under = tileUnder(mouseX, mouseY, count);
        double side = tile * pan.scale();
        for (int picture = 0; picture < count; picture++) {
            int tx = pan.screenX(picture % ImpostorViews.VIEWS * tile), ty = pan.screenY(picture / ImpostorViews.VIEWS * tile);
            int tr = pan.screenX((picture % ImpostorViews.VIEWS + 1) * tile), tb = pan.screenY((picture / ImpostorViews.VIEWS + 1) * tile);
            if (side >= 8) SheetDrawing.outline(graphics, tx, ty, tr - tx, tb - ty, picture == under ? NEAREST : GRID);
            if (side >= 24) graphics.drawString(font, String.valueOf(picture), tx + 2, ty + 2, picture == under ? NEAREST : NAME_COLOR);
        }
        lines.add(under >= 0 ? taken(under, sheet.grid()) : Component.translatable(KEY + "hint.sheet"));
    }

    private int tileUnder(double mouseX, double mouseY, int count) {
        if (!pan.over(mouseX, mouseY)) return -1;
        int picture = (int) (pan.contentY(mouseY) / ImpostorViews.TILE) * ImpostorViews.VIEWS + (int) (pan.contentX(mouseX) / ImpostorViews.TILE);
        return picture < count ? picture : -1;
    }

    /** The page shown: the one asked for, or the chosen figure's; -1 when there is none. */
    private int shownPage() {
        if (page >= 0 && ImpostorAtlas.pageWidth(page) > 0) return page;
        ImpostorAtlas.Baked row = chosen();
        return row == null ? -1 : row.sheet().page();
    }

    private static List<PageTexture> textures(int number) {
        List<PageTexture> there = new ArrayList<>(List.of(PageTexture.COLOURS));
        if (number < 0) return there;
        if (ImpostorAtlas.packed(number)) there.add(PageTexture.STORED);
        if (ImpostorAtlas.hasNormals(number)) there.add(PageTexture.NORMALS);
        if (ImpostorAtlas.hasGlow(number)) there.add(PageTexture.GLOW);
        return there;
    }

    /** A page of the atlas as it is in video memory, the rows of the chosen figure outlined. */
    private void drawPage(GuiGraphics graphics, ImpostorAtlas.@Nullable Baked row, int x, int y, int w, int h, List<Component> lines) {
        int number = shownPage();
        if (number < 0) {
            drawEmpty(graphics, x, y, w);
            return;
        }
        ImpostorAtlas.Sheet sheet = row == null ? null : sheet(row);
        int wide = ImpostorAtlas.pageWidth(number), tall = ImpostorAtlas.pageHeight(number), tile = ImpostorViews.TILE;
        boolean here = sheet != null && sheet.page() == number;
        pan.fit(x, y, w, h, wide, tall, true, here ? sheet.row() * tile : 0);
        int left = pan.screenX(0), top = pan.screenY(0), right = pan.screenX(wide), bottom = pan.screenY(tall);
        graphics.fill(left, top, right, bottom, texture == PageTexture.COLOURS ? SKY : DARK);
        Identifier id = switch (texture) {
            case COLOURS -> ImpostorAtlas.shownId(number);
            case STORED -> ImpostorAtlas.id(number);
            case NORMALS -> ImpostorAtlas.normalsId(number);
            case GLOW -> ImpostorAtlas.glowId(number);
        };
        if (id == null) {
            graphics.drawCenteredString(font, Component.translatable(KEY + "reading"), x + w / 2, y + h / 2 - 4, DIM);
        } else {
            SheetDrawing.texture(graphics, id, wide, tall, 0, 0, wide, tall, left, top, right - left, bottom - top);
        }
        if (here) {
            int from = pan.screenY(sheet.row() * tile);
            SheetDrawing.outline(graphics, left, from, right - left, pan.screenY((sheet.row() + sheet.tall()) * tile) - from, NEAREST);
        }
        lines.add(Component.translatable(KEY + "hint.page", wide, tall));
    }

    /** The live texture, the figures upright; opened on the part that holds some. */
    private void drawLive(GuiGraphics graphics, int x, int y, int w, int h, List<Component> lines) {
        int side = LiveTiles.size();
        lines.add(Component.literal(DebugPages.live(I18n::get, side, LiveTiles.used())));
        if (side == 0) {
            int line = 0;
            for (var part : font.split(Component.translatable(KEY + "live.why"), w - 12)) {
                graphics.drawString(font, part, x + 6, y + 6 + LINE * line++, DIM);
            }
            return;
        }
        if (pan.fit(x, y, w, h, side, side, false, 0)) pan.enlarge(side / (double) Math.max(1, LiveTiles.reach()));
        int left = pan.screenX(0), top = pan.screenY(0), size = pan.screenX(side) - left;
        graphics.fill(left, top, left + size, top + size, SKY);
        boolean flipped = LiveTiles.flipped();
        SheetDrawing.texture(graphics, LiveTiles.ID, side, side, 0, flipped ? side : 0, side, flipped ? -side : side, left, top, size, size);
    }

    /** What a figure's pictures are and where they are, then where they come from. */
    private List<Component> about(ImpostorAtlas.Baked row) {
        ImpostorAtlas.Sheet sheet = sheet(row);
        List<Component> lines = new ArrayList<>(2);
        Component kind = sheet.octahedral()
                ? Component.translatable(KEY + "mode.octahedral").append(" ").append(Component.translatable("livinghorizon.options.impostorOctaGrid.value", sheet.grid()))
                : Component.translatable(KEY + "mode.classic");
        lines.add(Component.empty().append(kind).append("  ·  ").append(megabytes(ImpostorAtlas.bytes(sheet))).append("  ·  ")
                .append(Component.translatable(KEY + "where", sheet.page() + 1, sheet.row() + 1, sheet.row() + sheet.tall())));
        ImpostorAtlas.Origin origin = row.origin();
        if (origin != null) {
            String date = LastSeen.format(origin.bakedAt(), minecraft.getLanguageManager().getSelected(), ZoneId.systemDefault(), FormatStyle.SHORT);
            var from = Component.empty().append(Component.translatable(KEY + "origin." + id(origin.source()))).append("  ·  ")
                    .append(date == null ? Component.translatable(KEY + "baked.unknown") : Component.literal(date));
            if (!origin.world().isEmpty()) from.append("  ·  " + origin.world());
            lines.add(from);
        }
        return lines;
    }

    /**
     * Gathers the pictures of each figure's walk, from every picture baked: one shared with
     * another's (the same pixels) is that one's sheet. Only a walk with every picture counts. An
     * octahedral figure's walk is the octahedral pictures of its classic walk.
     */
    private void walks(List<ImpostorAtlas.Baked> all) {
        walks.clear();
        Map<ImpostorKey, ImpostorAtlas.Sheet> sheets = new HashMap<>();
        for (ImpostorAtlas.Baked row : all) sheets.put(row.key(), row.sheet());
        for (ImpostorAtlas.Baked row : all) {
            ImpostorKey classic = ImpostorKey.classic(row.key());
            if (ImpostorKey.walk(classic) != null) continue;
            ImpostorKey.Octahedral octa = ImpostorKey.octahedral(row.key());
            ImpostorAtlas.Sheet[] steps = new ImpostorAtlas.Sheet[ImpostorWalk.FRAMES];
            boolean whole = true;
            for (int frame = 1; frame <= ImpostorWalk.FRAMES && whole; frame++) {
                ImpostorKey key = ImpostorKey.frameKey(classic, frame);
                if (octa != null) key = ImpostorKey.octahedral(key, octa.grid(), octa.shader(), octa.normals());
                ImpostorKey shared = ImpostorAtlas.aliasOf(key);
                steps[frame - 1] = sheets.get(shared != null ? shared : key);
                whole = steps[frame - 1] != null;
            }
            if (whole) walks.put(row.key(), steps);
        }
    }

    private static Component name(ImpostorAtlas.Baked row) {
        String type = row.key().type();
        // A 3D bird: one sheet per pose and height, named after its species.
        if (type.startsWith(BirdFigure.KEY)) {
            return Component.translatable(KEY + "bird." + type.substring(BirdFigure.KEY.length()));
        }
        return BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.tryParse(type)).map(EntityType::getDescription)
                .orElse(Component.literal(type));
    }

    /**
     * The video memory the tab's pictures take, out of the most they may take (red past it,
     * when the setting was lowered below what is in use: pictures give way as new ones come),
     * how many there are, and how many of all wait to be made.
     */
    private Component status(int pictures) {
        FarConfig config = FarConfig.get();
        if (!config.anyImpostors()) return Component.translatable(KEY + "off");
        if (ImpostorAtlas.failed()) return Component.translatable("livinghorizon.debug.f3.impostorsFailed");
        boolean players = tab == Tab.PLAYERS;
        return Component.translatable(KEY + "memory", megabytes(ImpostorAtlas.loaded(players)),
                megabytes(ImpostorAtlas.memoryLimit(players)), pictures, ImpostorAtlas.waiting());
    }

    private static Component megabytes(long bytes) {
        return Component.translatable("livinghorizon.options.megabytes", VideoMemoryText.megabytes(bytes));
    }

    // --- Mouse and keys ----------------------------------------------------------------------

    private ImpostorAtlas.@Nullable Baked rowUnder(double mouseX, double mouseY) {
        if (mouseX < EDGE || mouseX >= EDGE + listWidth() - (maxScroll() > 0 ? BAR : 0) || mouseY < listTop() || mouseY >= listTop() + listHeight()) return null;
        int index = (int) ((mouseY - listTop() + scroll) / ROW);
        return index >= 0 && index < rows.size() ? rows.get(index) : null;
    }

    private boolean onCanvas(double mouseX, double mouseY) {
        return mouseX >= paneLeft() && mouseX < paneLeft() + paneWidth() && mouseY >= canvasTop() && mouseY < canvasTop() + canvasHeight();
    }

    /** Puts the bar's middle at the pointer, so that a click on the track jumps there and a drag follows. */
    private void scrollTo(double mouseY) {
        int free = listHeight() - barHeight();
        if (free > 0) scroll = Mth.clamp((mouseY - listTop() - barHeight() / 2.0) / free, 0, 1) * maxScroll();
    }

    private boolean pressed(double mouseX, double mouseY, int button) {
        if (button != InputConstants.MOUSE_BUTTON_LEFT) return false;
        if (maxScroll() > 0 && mouseX >= EDGE + listWidth() - BAR - 1 && mouseX < EDGE + listWidth() + 2
                && mouseY >= listTop() && mouseY < listTop() + listHeight()) {
            drag = Drag.BAR;
            scrollTo(mouseY);
            return true;
        }
        ImpostorAtlas.Baked row = rowUnder(mouseX, mouseY);
        if (row != null) {
            select(row.key());
            return true;
        }
        if (!onCanvas(mouseX, mouseY)) return false;
        drag = Drag.PICTURE;
        dragged = 0;
        return true;
    }

    private boolean moved(double mouseY, double dx, double dy) {
        if (drag == Drag.NONE) return false;
        if (drag == Drag.BAR) {
            scrollTo(mouseY);
            return true;
        }
        dragged += Math.abs(dx) + Math.abs(dy);
        if (view == View.FIGURE) {
            turning = false;
            camera = camera.dragged(dx, dy);
        } else {
            pan.pan(dx, dy);
        }
        return true;
    }

    /** The mouse let go: without a move it was a click, on a picture to look from its side, or on the figure to let it turn again. */
    private void released(double mouseX, double mouseY) {
        boolean click = drag == Drag.PICTURE && dragged < 2;
        drag = Drag.NONE;
        ImpostorAtlas.Baked row = chosen();
        if (!click || row == null || view != View.FIGURE && view != View.SHEET) return;
        int grid = row.sheet().grid(), picture = view == View.SHEET
                ? tileUnder(mouseX, mouseY, grid > 0 ? ImpostorViews.frames(grid) : ImpostorViews.VIEWS)
                : pictureUnder(mouseX, mouseY, grid, mapBox(paneLeft(), canvasTop(), paneWidth(), canvasHeight()));
        if (picture >= 0) {
            camera = OrbitCamera.of(picture, grid);
            turning = false;
            if (view == View.SHEET) show(View.FIGURE);
        } else if (view == View.FIGURE) {
            turning = !turning;
        }
    }

    /** The figure above or below the one chosen, kept in view. */
    private void step(int by) {
        ImpostorAtlas.Baked row = chosen();
        if (row == null) return;
        int index = Mth.clamp(rows.indexOf(row) + by, 0, rows.size() - 1);
        select(rows.get(index).key());
        scroll = Mth.clamp(scroll, (index + 1) * ROW - listHeight(), index * ROW);
    }

    /** Escape pressed over Sodium's screen: closed when it is released, see {@link SodiumReturn}. */
    private boolean closeOnRelease;

    private boolean key(int key) {
        if (key == InputConstants.KEY_ESCAPE && SodiumReturn.below(parent)) {
            closeOnRelease = true;
            return true;
        }
        if (key != InputConstants.KEY_UP && key != InputConstants.KEY_DOWN) return false;
        step(key == InputConstants.KEY_UP ? -1 : 1);
        return true;
    }

    private boolean keyUp(int key) {
        if (!closeOnRelease || key != InputConstants.KEY_ESCAPE) return false;
        closeOnRelease = false;
        onClose();
        return true;
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    //? if >=1.21.9 {
    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        return key(event.key()) || super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(net.minecraft.client.input.KeyEvent event) {
        return keyUp(event.key()) || super.keyReleased(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return pressed(event.x(), event.y(), event.button()) || super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return moved(event.y(), dragX, dragY) || super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        released(event.x(), event.y());
        return super.mouseReleased(event);
    }
    //?} else {
    /*@Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return key(keyCode) || super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        return keyUp(keyCode) || super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return pressed(mouseX, mouseY, button) || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return moved(mouseY, dragX, dragY) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        released(mouseX, mouseY);
        return super.mouseReleased(mouseX, mouseY, button);
    }
    *///?}

    /** The wheel scrolls the list, turns nothing, and zooms the picture under the pointer. */
    private boolean wheel(double mouseX, double mouseY, double by) {
        if (mouseX < EDGE + listWidth()) scroll = Mth.clamp(scroll - by * ROW, 0, maxScroll());
        else if (onCanvas(mouseX, mouseY) && view != View.FIGURE) pan.zoom(by, mouseX, mouseY);
        return true;
    }

    @Override
    //? if >=1.20.2 {
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
    //?} else
    /*public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {*/
        return wheel(mouseX, mouseY, scrollY);
    }
}
