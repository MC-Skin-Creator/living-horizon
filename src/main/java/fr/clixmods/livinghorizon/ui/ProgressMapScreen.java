package fr.clixmods.livinghorizon.ui;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.render.DistancePreview;
import fr.clixmods.livinghorizon.render.DistancePreview.Shape;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.Foresight;
import fr.clixmods.livinghorizon.track.MobScan;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

import static fr.clixmods.livinghorizon.ui.FarConfigScreen.chunks;

/**
 * <i>Guess Nearby Mobs</i> or <i>Scan Nearby Mobs</i>, drawn in the world behind the screen as a
 * distance is ({@link DistancePreview#showChunks}): an orange fence along its radius, a green one
 * along the edge of the chunks done, moving out as it goes, and how far it has come at the top right.
 * The column holds the button that starts it (greyed while it runs, or when every chunk within the
 * radius is guessed already), the one that stops it, and the radius; the screen stays open while it runs.
 */
public final class ProgressMapScreen extends SideOptionsScreen {
    private static final String KEY = "livinghorizon.progress.";
    /** The legend's colours: those of the fences drawn in the world ({@link DistancePreview#showChunks}). */
    private static final int DONE = 0xFF46DC50, LEFT = 0xFFFF8C14;

    /** Which of the two it shows. */
    public enum Kind { GUESS, SCAN }

    private final Kind kind;
    private @Nullable Button start, stop;
    private int ticks;
    /** Chunks within the radius round the player guessed already, and how many there are: once a second. */
    private int guessedAround = -1, aroundTotal;

    public ProgressMapScreen(@Nullable Screen parent, Kind kind) {
        super(parent, Minecraft.getInstance().options, Component.translatable(
                "livinghorizon.options." + (kind == Kind.GUESS ? "foreseeMobs" : "scanMobs")));
        this.kind = kind;
    }

    @Override
    protected void addOptions() {
        if (list == null) return;
        FarConfig c = FarConfig.get();
        start = Button.builder(Component.translatable(KEY + "start"), b -> startJob()).build();
        stop = Button.builder(Component.translatable(KEY + "stop"), b -> stopJob()).build();
        list.addSmall(start, stop);
        list.addSmall(kind == Kind.GUESS
                ? distanceButton(Shape.CHUNKS, chunks("foreseeRadius", Foresight.MIN_RADIUS, Foresight.MAX_RADIUS,
                        c.foreseeRadius, v -> {
                            c.foreseeRadius = v;
                            guessedAround = -1;
                        }), 150)
                : distanceButton(Shape.CHUNKS, chunks("scanRadius", MobScan.MIN_RADIUS, MobScan.MAX_RADIUS,
                        c.scanRadius, v -> c.scanRadius = v), 150), null);
        refresh();
    }

    // --- What it does ------------------------------------------------------------------------

    private boolean available() {
        return kind == Kind.GUESS ? FarPlayerTracker.get().mobs().foresight().available(minecraft)
                : MobScan.available(minecraft);
    }

    /** Whether one is under way. */
    public boolean running() {
        if (kind == Kind.GUESS) return FarPlayerTracker.get().mobs().foresight().scanning();
        MobScan.Progress progress = MobScan.progress();
        return progress != null && progress.running();
    }

    /** Whether the button that starts one is active: available, none under way, something left to guess. */
    public boolean canStart() {
        if (!available() || running()) return false;
        return kind != Kind.GUESS || !everyChunkGuessed();
    }

    private boolean everyChunkGuessed() {
        return guessedAround >= 0 && guessedAround >= aroundTotal;
    }

    /** Starts it, the screen left open. */
    public void startJob() {
        if (!canStart()) return;
        FarConfig.save();
        if (kind == Kind.GUESS) FarPlayerTracker.get().mobs().foresight().start(minecraft, FarConfig.get().foreseeRadius);
        else MobScan.start(minecraft, FarConfig.get().scanRadius);
        refresh();
    }

    /** Stops the one under way. */
    public void stopJob() {
        if (kind == Kind.GUESS) FarPlayerTracker.get().mobs().foresight().stop();
        else MobScan.stop();
        refresh();
    }

    @Override
    public void tick() {
        super.tick();
        if (++ticks % 5 == 0) refresh();
    }

    /** The buttons' state and tooltips, and once a second the count of chunks guessed round the player. */
    private void refresh() {
        if (kind == Kind.GUESS && minecraft.player != null && (guessedAround < 0 || ticks % 20 == 0)) {
            int r = Mth.clamp(FarConfig.get().foreseeRadius, Foresight.MIN_RADIUS, Foresight.MAX_RADIUS);
            guessedAround = FarPlayerTracker.get().mobs().foresight()
                    .guessedWithin(minecraft.player.getBlockX() >> 4, minecraft.player.getBlockZ() >> 4, r);
            aroundTotal = Foresight.chunksWithin(r);
        }
        boolean running = running();
        if (start != null) {
            start.active = canStart();
            String why = !available() ? (kind == Kind.GUESS ? "livinghorizon.options.foreseeMobs.unavailable"
                    : "livinghorizon.options.scanMobs.unavailable")
                    : running ? KEY + "start.running"
                    : kind == Kind.GUESS && everyChunkGuessed() ? KEY + "start.complete"
                    : "livinghorizon.options." + (kind == Kind.GUESS ? "foreseeMobs" : "scanMobs") + ".tooltip";
            start.setTooltip(Tooltip.create(Component.translatable(why)));
        }
        if (stop != null) stop.active = running;
    }

    // --- The map -------------------------------------------------------------------------------

    /** What the map shows: its middle and radius in chunks, and which chunks are done. */
    private record Area(int centerX, int centerZ, int radius, Done done) {
    }

    private interface Done {
        boolean at(int cx, int cz);
    }

    private @Nullable Area area() {
        if (minecraft.player == null) return null;
        int px = minecraft.player.getBlockX() >> 4, pz = minecraft.player.getBlockZ() >> 4;
        if (kind == Kind.GUESS) {
            Foresight foresight = FarPlayerTracker.get().mobs().foresight();
            Foresight.ScanView view = foresight.scanView();
            Done done = foresight::guessed;
            if (view != null && view.running()) return new Area(view.centerX(), view.centerZ(), view.radius(), done);
            return new Area(px, pz, Mth.clamp(FarConfig.get().foreseeRadius, Foresight.MIN_RADIUS, Foresight.MAX_RADIUS), done);
        }
        MobScan.Progress progress = MobScan.progress();
        String here = minecraft.level == null ? "" : minecraft.level.dimension().identifier().toString();
        if (progress != null && progress.dimension.equals(here)) {
            return new Area(progress.centerX, progress.centerZ, progress.radius, progress::read);
        }
        return new Area(px, pz, Mth.clamp(FarConfig.get().scanRadius, MobScan.MIN_RADIUS, MobScan.MAX_RADIUS), (x, z) -> false);
    }

    @Override
    protected void drawOver(GuiGraphics graphics) {
        // What it says, at the top right; the chunks themselves are drawn in the world, over the player.
        int textX = columnWidth() + 12;
        graphics.drawString(font, status(), textX, 14, 0xFFFFFFFF);
        int legendY = 26;
        graphics.fill(textX, legendY, textX + 8, legendY + 8, DONE);
        Component doneLabel = Component.translatable(KEY + (kind == Kind.GUESS ? "legend.guessed" : "legend.read"));
        graphics.drawString(font, doneLabel, textX + 12, legendY, 0xFFDDDDDD);
        int next = textX + 24 + font.width(doneLabel);
        graphics.fill(next, legendY, next + 8, legendY + 8, LEFT);
        graphics.drawString(font, Component.translatable(KEY + "legend.radius"), next + 12, legendY, 0xFFDDDDDD);
        Area area = area();
        if (area != null) DistancePreview.showChunks(area.centerX(), area.centerZ(), area.radius(), area.done()::at);
    }

    /** One line: how far it has come, or what is guessed already round the player. */
    private Component status() {
        if (!available()) {
            return Component.translatable(kind == Kind.GUESS ? "livinghorizon.foresee.unavailable" : "livinghorizon.scan.unavailable");
        }
        if (kind == Kind.GUESS) {
            Foresight.ScanView view = FarPlayerTracker.get().mobs().foresight().scanView();
            int r = Mth.clamp(FarConfig.get().foreseeRadius, Foresight.MIN_RADIUS, Foresight.MAX_RADIUS);
            if (view != null && view.running()) return line("running", view.done(), view.chunks(), view.mobs());
            // Stopped here, at this radius: where it stopped. Elsewhere, what is guessed round the player.
            if (view != null && view.stopped() && view.radius() == r && minecraft.player != null
                    && view.centerX() == minecraft.player.getBlockX() >> 4 && view.centerZ() == minecraft.player.getBlockZ() >> 4
                    && !everyChunkGuessed()) {
                return line("stopped", view.done(), view.chunks(), view.mobs());
            }
            if (everyChunkGuessed()) return Component.translatable(KEY + "guess.complete", r);
            int percent = aroundTotal == 0 ? 0 : (int) Math.floor(100.0 * Math.max(0, guessedAround) / aroundTotal);
            return Component.translatable(KEY + "guess.idle", percent, r);
        }
        MobScan.Progress progress = MobScan.progress();
        if (progress == null) return Component.translatable(KEY + "scan.idle");
        if (progress.running()) return line("running", progress.done(), progress.chunks(), -1);
        if (progress.stopped()) return line("stopped", progress.done(), progress.chunks(), -1);
        return line("done", progress.done(), progress.chunks(), Math.max(0, progress.found()));
    }

    /** "{percent}% — {done} of {chunks} chunks", and the mobs found when known. */
    private static Component line(String state, int done, int chunks, int mobs) {
        int percent = chunks == 0 ? 100 : (int) Math.floor(100.0 * done / chunks);
        String key = KEY + state + (mobs >= 0 ? ".mobs" : "");
        return mobs >= 0 ? Component.translatable(key, percent, number(done), number(chunks), number(mobs))
                : Component.translatable(key, percent, number(done), number(chunks));
    }

    private static String number(int value) {
        return String.format(Locale.ROOT, "%,d", value).replace(',', ' ');
    }

    @Override
    protected boolean showsVersion() {
        return false;
    }

    @Override
    public void removed() {
        FarConfig.save();
    }
}
