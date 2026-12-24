package fr.clixmods.livinghorizon.ui;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.debug.DebugHud;
import fr.clixmods.livinghorizon.ambient.BirdFigure;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorKey;
import fr.clixmods.livinghorizon.render.impostor.ImpostorViews;
import fr.clixmods.livinghorizon.render.impostor.ImpostorWalk;
import fr.clixmods.livinghorizon.track.LastSeen;
import fr.clixmods.livinghorizon.track.MobKinds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
//? if >=1.21.9
import net.minecraft.client.input.MouseButtonEvent;
//? if <1.21.2
//import com.mojang.blaze3d.systems.RenderSystem;
//? if >=1.21.2 && <1.21.6
//import net.minecraft.client.renderer.rendertype.RenderTypes;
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
 * The simplified images, as cards side by side in a row that scrolls across: each figure baked so
 * far turning round on itself (and walking, when its pictures walk), drawn the way it is drawn far
 * away, and under it its name, whether its pictures are octahedral or classic, whether they walk,
 * and where they come from (shared from disk, new and saved, not saved), when and in which world.
 * A click on a card shows the whole sheet baked for it, every view or frame as the atlas holds
 * them, to see what went wrong in a picture; a second click goes back. Three tabs, the mobs', the
 * other entities' (boats, vehicles, mannequins) and the players' (riders with what they ride
 * included), each with the video memory its pictures take and the most the settings let them
 * take. A button throws every picture away and bakes them again. Opened from the settings, or
 * {@code /livinghorizon impostors}.
 */
public final class ImpostorScreen extends Screen {
    private static final String KEY = "livinghorizon.impostors.";

    private static final int TOP = 82, GAP = 6, LINE = 10, CARD = 104, FIGURE = 64;
    /** A sky behind the pictures, as they are seen in the world. */
    private static final int SKY = 0xFF9DB8E8, NAME_COLOR = 0xFFFFFFFF, DIM = 0xFFA0A0A0, OVER = 0xFFFF6060;
    /** Where the pictures come from: shared from disk, new and saved, not saved. */
    private static final int SHARED_COLOR = 0xFF60E060, SAVED_COLOR = 0xFFFFE060;
    /** A figure whose pictures walk, and one standing still. */
    private static final int ANIMATED_COLOR = 0xFF70C8FF;
    /** Octahedral pictures. */
    private static final int OCTAHEDRAL_COLOR = 0xFFE0A0FF;
    /** Milliseconds each step of a walk is shown for: a stride about as long as a strolling mob's. */
    private static final long STEP = 240;
    /** Milliseconds a figure takes to turn once round on its card. */
    private static final long TURN = 4000;
    /** For the game tests: every figure standing still, facing the front, so two screenshots compare. */
    private static boolean still;

    /** Stops, or lets go again, every figure turning and walking on its card: for the game tests. */
    public static void still(boolean on) {
        still = on;
    }

    /** The key whose whole sheet is shown, null for the cards: for the game tests. */
    public @Nullable ImpostorKey opened() {
        return opened;
    }

    /** Pixels the cards are scrolled across: for the game tests. */
    public double scrolled() {
        return scroll;
    }

    /** Shows the whole sheet of {@code key}, or the cards again (null): for the game tests. */
    public void open(@Nullable ImpostorKey key) {
        opened = key;
    }

    /** The pictures a tab shows. */
    public enum Tab { MOBS, ENTITIES, PLAYERS }

    /** The tab shown. Kept while the game runs. */
    private static Tab tab = Tab.MOBS;
    private final java.util.EnumMap<Tab, Button> tabs = new java.util.EnumMap<>(Tab.class);

    private final @Nullable Screen parent;
    private List<ImpostorAtlas.Baked> rows = List.of();
    /**
     * The pictures of each figure's walk, by its resting key, 1 to {@link ImpostorWalk#FRAMES}; a
     * figure missing from it stands still. Its pictures are not cards of their own.
     */
    private final Map<ImpostorKey, ImpostorAtlas.Sheet[]> walks = new HashMap<>();
    /** Pixels the row is scrolled across. */
    private double scroll;
    private boolean dragging;
    private static final int BAR_HEIGHT = 6;
    /** The figure whose whole sheet is shown, by its key; null for the row of cards. */
    private @Nullable ImpostorKey opened;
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

    @Override
    protected void init() {
        int x = width / 2 - 152;
        for (Tab each : Tab.values()) {
            String name = each.name().toLowerCase(Locale.ROOT);
            tabs.put(each, addRenderableWidget(Button.builder(Component.translatable(KEY + "tab." + name), b -> show(each))
                    .bounds(x, 20, 100, 20).build()));
            x += 102;
        }
        show(tab);
        int y = height - 26;
        addRenderableWidget(Button.builder(Component.translatable(KEY + "regenerate"), b -> {
                    ImpostorAtlas.regenerate();
                    scroll = 0;
                    opened = null;
                })
                .tooltip(Tooltip.create(Component.translatable(KEY + "regenerate.tooltip")))
                .bounds(width / 2 - 154, y, 150, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(width / 2 + 4, y, 150, 20).build());
    }

    /** Shows one tab, its button pressed down. */
    private void show(Tab shown) {
        if (tab != shown) {
            scroll = 0;
            opened = null;
        }
        tab = shown;
        tabs.forEach((each, button) -> button.active = each != shown);
    }

    /**
     * The tab a picture is under: a player's (or a rider's), a mob's or a bird's, or one of the
     * other entities, which the list of mobs puts under its own Entities tab, blocks among them.
     */
    public static Tab tabOf(ImpostorKey key) {
        if (ImpostorAtlas.player(key)) return Tab.PLAYERS;
        if (key.type().startsWith(MobKinds.BLOCK)) return Tab.ENTITIES;
        return BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.tryParse(key.type()))
                .filter(type -> !MobKinds.creature(type)).map(type -> Tab.ENTITIES).orElse(Tab.MOBS);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    /** Escape pressed over Sodium's screen: closed when it is released, see {@link SodiumReturn}. */
    private boolean closeOnRelease;

    //? if >=1.21.9 {
    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        // Escape over a sheet goes back to the cards.
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE && opened != null) {
            opened = null;
            return true;
        }
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE && SodiumReturn.below(parent)) {
            closeOnRelease = true;
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean keyReleased(net.minecraft.client.input.KeyEvent event) {
        if (closeOnRelease && event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) {
            closeOnRelease = false;
            onClose();
            return true;
        }
        return super.keyReleased(event);
    }
    //?} else {
    /*@Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE && opened != null) {
            opened = null;
            return true;
        }
        if (keyCode == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE && SodiumReturn.below(parent)) {
            closeOnRelease = true;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (closeOnRelease && keyCode == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) {
            closeOnRelease = false;
            onClose();
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }
    *///?}

    /** Where the cards are: their top, and the top of the scroll bar under them. */
    private int cardTop() {
        return TOP + 4;
    }

    private int cardHeight() {
        return FIGURE + 6 * LINE + 8;
    }

    /** Where the scroll bar is, from the top of the screen: for the game tests too. */
    public int barY() {
        return cardTop() + cardHeight() + 4;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Before 1.20.2 a screen draws its own background.
        //? if <1.20.2
        /*renderBackground(graphics);*/
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 8, NAME_COLOR);

        // A copy to sort: before 1.21.9 the atlas hands out List.of(), which refuses sort.
        rows = new ArrayList<>(ImpostorAtlas.baked());
        walks(rows);
        rows.removeIf(row -> tabOf(row.key()) != tab || ImpostorKey.walk(ImpostorKey.classic(row.key())) != null);
        boolean players = tab == Tab.PLAYERS;
        boolean over = ImpostorAtlas.loaded(players) > ImpostorAtlas.memoryLimit(players);
        graphics.drawCenteredString(font, status(rows.size()), width / 2, 44, over ? OVER : DIM);
        if (!rows.isEmpty()) {
            Component line = origins(rows);
            long animated = rows.stream().filter(row -> walks.containsKey(row.key())).count();
            if (animated > 0) {
                // How many walk, and what their walks take: Animated Pictures costs video memory.
                // Each step's rows once: two looks may share a step's pixels.
                long bytes = 0;
                java.util.Set<Integer> counted = new java.util.HashSet<>();
                for (ImpostorAtlas.Baked row : rows) {
                    ImpostorAtlas.Sheet[] steps = walks.get(row.key());
                    if (steps == null) continue;
                    for (ImpostorAtlas.Sheet step : steps) if (counted.add(step.index())) bytes += ImpostorAtlas.bytes(step);
                }
                line = line.copy().append("  ·  ").append(Component.translatable(KEY + "animatedCount", animated,
                        megabytes(bytes)).withStyle(style -> style.withColor(ANIMATED_COLOR & 0xFFFFFF)));
            }
            graphics.drawCenteredString(font, line, width / 2, 56, DIM);
        }
        graphics.drawCenteredString(font, DebugHud.liveLine(), width / 2, 68, DIM);
        rows.sort(ORDER);
        scroll = Mth.clamp(scroll, 0, maxScroll());

        if (rows.isEmpty()) {
            graphics.drawCenteredString(font, Component.translatable(KEY + "empty"), width / 2, TOP + 20, DIM);
            return;
        }
        ImpostorAtlas.Baked open = opened == null ? null : rows.stream().filter(row -> row.key().equals(opened)).findFirst().orElse(null);
        if (open != null) {
            drawSheet(graphics, open);
            return;
        }
        opened = null;
        graphics.enableScissor(0, cardTop(), width, barY());
        int x = 10 - (int) scroll;
        for (ImpostorAtlas.Baked row : rows) {
            if (x + CARD > 0 && x < width) drawCard(graphics, row, x, cardTop(), mouseX, mouseY);
            x += CARD + GAP;
        }
        graphics.disableScissor();
        drawScrollBar(graphics);
        graphics.drawCenteredString(font, Component.translatable(KEY + "hint"), width / 2, barY() + BAR_HEIGHT + 6, DIM);
    }

    private int maxScroll() {
        return Math.max(0, rows.size() * (CARD + GAP) + 20 - width);
    }

    private int barWidth() {
        int track = width - 20;
        return Mth.clamp(track * width / Math.max(width, rows.size() * (CARD + GAP) + 20), 20, track);
    }

    private int barLeft() {
        int free = width - 20 - barWidth();
        return 10 + (maxScroll() == 0 ? 0 : (int) (free * scroll / maxScroll()));
    }

    private void drawScrollBar(GuiGraphics graphics) {
        if (maxScroll() == 0) return;
        int y = barY();
        graphics.fill(10, y, width - 10, y + BAR_HEIGHT, 0x80000000);
        graphics.fill(barLeft(), y, barLeft() + barWidth(), y + BAR_HEIGHT, dragging ? 0xFFFFFFFF : 0xFFA0A0A0);
    }

    /** Puts the bar's middle at the pointer, so that a click on the track jumps there and a drag follows. */
    private void scrollTo(double mouseX) {
        int free = width - 20 - barWidth();
        if (free <= 0) return;
        scroll = Mth.clamp((mouseX - 10 - barWidth() / 2.0) / free, 0, 1) * maxScroll();
    }

    private boolean onBar(double mouseX, double mouseY) {
        return maxScroll() > 0 && opened == null && mouseY >= barY() - 2 && mouseY < barY() + BAR_HEIGHT + 2;
    }

    /** The card under the pointer, null for none. */
    private ImpostorAtlas.@Nullable Baked cardAt(double mouseX, double mouseY) {
        if (mouseY < cardTop() || mouseY >= cardTop() + cardHeight()) return null;
        double along = mouseX - 10 + scroll;
        int index = (int) Math.floor(along / (CARD + GAP));
        if (index < 0 || index >= rows.size() || along - index * (CARD + GAP) > CARD) return null;
        return rows.get(index);
    }

    /** A click: the scroll bar, a card to open, or anywhere to close the sheet shown. */
    private boolean clicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;
        if (opened != null) {
            if (mouseY < height - 30) {
                opened = null;
                return true;
            }
            return false;
        }
        if (onBar(mouseX, mouseY)) {
            dragging = true;
            scrollTo(mouseX);
            return true;
        }
        ImpostorAtlas.Baked card = cardAt(mouseX, mouseY);
        if (card != null) {
            opened = card.key();
            return true;
        }
        return false;
    }

    //? if >=1.21.9 {
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (clicked(event.x(), event.y(), event.button())) return true;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (dragging) {
            scrollTo(event.x());
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        return super.mouseReleased(event);
    }
    //?} else {
    /*@Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (clicked(mouseX, mouseY, button)) return true;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragging) {
            scrollTo(mouseX);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        dragging = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }
    *///?}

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

    /** The sheet a card shows now: its resting one, or the step its walk is at. */
    private ImpostorAtlas.Sheet shown(ImpostorAtlas.Baked row) {
        ImpostorAtlas.Sheet[] steps = walks.get(row.key());
        if (steps == null || still) return row.sheet();
        int frame = ImpostorWalk.frame((int) (System.currentTimeMillis() / STEP % ImpostorWalk.PHASES));
        return frame == 0 ? row.sheet() : steps[frame - 1];
    }

    /**
     * The picture a figure turning round on its card shows now: one of the eight views of a classic
     * sheet, or one of the frames on the horizon of an octahedral one, in the order they go round.
     */
    private static int turning(ImpostorAtlas.Sheet sheet) {
        double share = still ? 0 : System.currentTimeMillis() % TURN / (double) TURN;
        if (!sheet.octahedral()) return (int) (share * ImpostorViews.VIEWS) % ImpostorViews.VIEWS;
        int[] ring = ring(sheet.grid());
        return ring[(int) (share * ring.length) % ring.length];
    }

    /** The frames on the horizon of an octahedral grid, in the order a camera going round meets them. */
    private static final Map<Integer, int[]> RINGS = new HashMap<>();

    private static int[] ring(int grid) {
        return RINGS.computeIfAbsent(grid, size -> {
            List<Integer> frames = new ArrayList<>();
            for (int frame = 0; frame < ImpostorViews.frames(size); frame++) {
                if (Math.abs(ImpostorViews.frameElevation(frame, size)) < 1e-3) frames.add(frame);
            }
            frames.sort(Comparator.comparingDouble(frame -> Math.floorMod((int) Math.round(ImpostorViews.frameAround(frame, size) * 100), 36000)));
            return frames.stream().mapToInt(Integer::intValue).toArray();
        });
    }

    /** A card: the figure turning round, then its name and what its pictures are. */
    private void drawCard(GuiGraphics graphics, ImpostorAtlas.Baked row, int x, int y, int mouseX, int mouseY) {
        boolean hovered = mouseX >= x && mouseX < x + CARD && mouseY >= y && mouseY < y + cardHeight();
        graphics.fill(x, y, x + CARD, y + cardHeight(), hovered ? 0x60FFFFFF : 0x40000000);
        int figureX = x + (CARD - FIGURE) / 2, figureY = y + 4;
        graphics.fill(figureX, figureY, figureX + FIGURE, figureY + FIGURE, SKY);
        ImpostorAtlas.Sheet sheet = shown(row);
        blitPicture(graphics, sheet, turning(sheet), figureX, figureY, FIGURE);

        ImpostorAtlas.Origin origin = row.origin();
        List<Component> lines = new ArrayList<>(6);
        List<Integer> colors = new ArrayList<>(6);
        lines.add(name(row));
        colors.add(NAME_COLOR);
        lines.add(Component.translatable(KEY + (row.sheet().octahedral() ? "mode.octahedral" : "mode.classic")));
        colors.add(row.sheet().octahedral() ? OCTAHEDRAL_COLOR : DIM);
        if (!row.key().type().startsWith(BirdFigure.KEY)) {
            // Moving pictures, or one standing still: the setting off, past its distance, or not baked yet.
            // The 3D birds beat their wings from one picture to the next, a card each.
            boolean animated = walks.containsKey(row.key());
            lines.add(Component.translatable(KEY + (animated ? "animated" : "still")));
            colors.add(animated ? ANIMATED_COLOR : DIM);
        }
        if (origin != null) {
            lines.add(Component.translatable(KEY + "origin." + origin.source().name().toLowerCase(Locale.ROOT)));
            colors.add(color(origin.source()));
            String date = LastSeen.format(origin.bakedAt(), minecraft.getLanguageManager().getSelected(),
                    ZoneId.systemDefault(), FormatStyle.SHORT);
            lines.add(date == null ? Component.translatable(KEY + "baked.unknown") : Component.literal(date));
            colors.add(DIM);
            if (!origin.world().isEmpty()) {
                lines.add(Component.literal(origin.world()));
                colors.add(DIM);
            }
        }
        int top = figureY + FIGURE + 4;
        for (int i = 0; i < lines.size(); i++) {
            String text = font.plainSubstrByWidth(lines.get(i).getString(), CARD - 6);
            graphics.drawCenteredString(font, text, x + CARD / 2, top + i * LINE, colors.get(i));
        }
    }

    /**
     * The whole sheet baked for a figure: the eight views of a classic one side by side, the frames
     * of an octahedral one a tile each, eight a row (a packed one's laid out again, untrimmed).
     */
    private void drawSheet(GuiGraphics graphics, ImpostorAtlas.Baked row) {
        ImpostorAtlas.Sheet sheet = shown(row);
        // Its frames a tile each, a packed sheet's trimmed ones laid out again as baked.
        int rows = sheet.octahedral() ? ImpostorViews.tall(sheet.grid()) : sheet.tall();
        int wide = ImpostorViews.TILE * ImpostorViews.VIEWS, tall = ImpostorViews.TILE * rows;
        int room = width - 20, roomTall = height - 32 - TOP - 3 * LINE;
        float scale = Math.min(1f, Math.min(room / (float) wide, roomTall / (float) tall));
        int w = Math.round(wide * scale), h = Math.round(tall * scale);
        int x = (width - w) / 2, y = TOP + 2 * LINE;
        Component caption = name(row).copy().append("  ·  ").append(Component.translatable(KEY
                + (sheet.octahedral() ? "mode.octahedral" : "mode.classic")));
        if (sheet.octahedral()) caption = caption.copy().append("  ·  ").append(Component.translatable(
                "livinghorizon.options.impostorOctaGrid.value", sheet.grid()));
        graphics.drawCenteredString(font, caption, width / 2, TOP, NAME_COLOR);
        graphics.fill(x, y, x + w, y + h, SKY);
        // Every tile row it takes: an octahedral sheet's eight.
        blitRegion(graphics, sheet, 0, 0, wide, tall, x, y, w, h);
        graphics.drawCenteredString(font, Component.translatable(KEY + "back"), width / 2, y + h + 6, DIM);
    }

    private static int color(ImpostorAtlas.Source source) {
        return switch (source) {
            case DISK -> SHARED_COLOR;
            case SAVED -> SAVED_COLOR;
            case TEMPORARY -> DIM;
        };
    }

    /** How many of the tab's pictures come from disk, were baked and saved in this game, are not saved. */
    private static Component origins(List<ImpostorAtlas.Baked> rows) {
        Map<ImpostorAtlas.Source, Integer> counts = new EnumMap<>(ImpostorAtlas.Source.class);
        for (ImpostorAtlas.Source source : ImpostorAtlas.Source.values()) counts.put(source, 0);
        for (ImpostorAtlas.Baked row : rows) {
            if (row.origin() != null) counts.merge(row.origin().source(), 1, Integer::sum);
        }
        return Component.translatable(KEY + "origins", counts.get(ImpostorAtlas.Source.DISK),
                counts.get(ImpostorAtlas.Source.SAVED), counts.get(ImpostorAtlas.Source.TEMPORARY));
    }

    /** One view of a classic sheet, or one frame of an octahedral one, {@code size} pixels square. */
    private static void blitPicture(GuiGraphics graphics, ImpostorAtlas.Sheet sheet, int view, int x, int y, int size) {
        if (sheet.octahedral()) {
            blitRegion(graphics, sheet, ImpostorViews.frameX(view), ImpostorViews.frameY(view), ImpostorViews.FRAME,
                    ImpostorViews.FRAME, x, y, size, size);
        } else {
            blitRegion(graphics, sheet, view * ImpostorViews.TILE, 0, ImpostorViews.TILE, ImpostorViews.TILE, x, y, size, size);
        }
    }

    /**
     * Part of a sheet, from ({@code px}, {@code py}) in its own pixels, its frames a tile each,
     * {@code pw} by {@code ph} of them, drawn {@code w} by {@code h}.
     */
    private static void blitRegion(GuiGraphics graphics, ImpostorAtlas.Sheet sheet, int px, int py, int pw, int ph,
                                   int x, int y, int w, int h) {
        // A packed sheet is shown as its colours, once read back: nothing for the first frames.
        ImpostorAtlas.Shown shown = ImpostorAtlas.shown(sheet);
        if (shown == null) return;
        Identifier page = shown.id();
        //? if >=1.21.6 {
        float u = px / (float) shown.width(), v = (shown.top() + py) / (float) shown.height();
        float uSpan = pw / (float) shown.width(), vSpan = ph / (float) shown.height();
        graphics.blit(page, x, y, x + w, y + h, u, u + uSpan, v, v + vSpan);
        //?} else {
        /*// In pixels of the texture before 1.21.6.
        int wide = shown.width(), tall = shown.height(), pu = px, pv = shown.top() + py;
        //? if >=1.21.2 {
        graphics.blit(RenderTypes::guiTextured, page, x, y, pu, pv, w, h, pw, ph, wide, tall);
        //?} else {
        /^// Blended, as the newer versions draw it: the pictures' edges are see-through.
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        graphics.blit(page, x, y, w, h, pu, pv, pw, ph, wide, tall);
        RenderSystem.disableBlend();
        ^///?}
        *///?}
    }

    private static Component name(ImpostorAtlas.Baked row) {
        String type = row.key().type();
        // A 3D bird: one sheet per pose and height, named after its species.
        if (type.startsWith(BirdFigure.KEY)) {
            return Component.translatable(KEY + "bird." + type.substring(BirdFigure.KEY.length()));
        }
        if (type.startsWith(MobKinds.BLOCK)) {
            return BuiltInRegistries.BLOCK.getOptional(Identifier.tryParse(type.substring(MobKinds.BLOCK.length())))
                    .map(block -> (Component) block.getName()).orElse(Component.literal(type));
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

    /** Bytes as megabytes, a decimal below ten: "4.7 MB", "512 MB". */
    private static Component megabytes(long bytes) {
        double value = bytes / (1024.0 * 1024.0);
        String text = value < 10 ? String.format(Locale.ROOT, "%.1f", value) : String.valueOf(Math.round(value));
        return Component.translatable("livinghorizon.options.megabytes", text);
    }

    @Override
    //? if >=1.20.2 {
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
    //?} else
    /*public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {*/
        scroll -= scrollY * (CARD + GAP);
        return true;
    }
}
