package fr.clixmods.livinghorizon.ambient;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.render.Sink;
import fr.clixmods.livinghorizon.track.Puppets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Easter egg 28: now and then, by day or by night, far out at sea or on a wide lake, giant arms rise slowly out of
 * the water, tall as a tower: they sway, open and close for a while, then sink back and are gone.
 * Gone at once if the player comes near. Only on this screen.
 *
 * <p>It is the game's own squid, upside down, drawn by its renderer {@link #size} times as big:
 * its tentacles stand out of the water and its body stays under it. Its spot is open water, read in
 * the loaded chunks or the far world ({@link Columns}), in sight ({@link Sight}).
 *
 * <p>Secret: nothing a player reads (settings, README, changelog) says what it is.
 */
public final class Kraken implements Egg {
    private static final int NUMBER = 28;
    /** How far off it may come, in blocks across; blocks across under which it is gone. */
    private static final double MIN = 140, MAX = 650, NEAR = 90;
    /** Blocks off its spot where open sea is read, on four sides. */
    private static final int AROUND = 24;
    /** Spots tried; ticks a search may take. */
    private static final int SPOTS = 64, SEARCH = 400;
    /** Times a squid's size, at least and the spread. */
    private static final double SCALE = 18, SCALE_MORE = 10;
    /**
     * Where its feet are under the water, in squid heights: upside down, its body reaches from a
     * fifth of one to 1.2 above them and its arms to 2.25, so risen its body is just under the
     * water; sunk, all of it.
     */
    private static final double RISEN = 1.12, SUNK = 2.35;
    /** Ticks it rises, its arms waving at the least and the spread, it sinks. */
    private static final int RISE = 160, WAVE = 500, WAVE_MORE = 400, SINK = 200;
    /** Rare: about once in an hour of play. */
    private static final int IDLE = 6000, CHANCE = 60000;

    private final EggCalendar calendar;
    private final RandomSource random = RandomSource.create();
    /** Counts the searches: a read that comes back for one given up or replaced is dropped. */
    private final AtomicInteger generation = new AtomicInteger();
    private @Nullable ClientLevel level;
    private @Nullable Squid squid;
    private boolean searching, called;
    private int age, wave, idle, searchAge;
    private double scale = 1, x, z, surface;
    /** Where its slow sway starts, so that no two look the same. */
    private float phase;

    Kraken(EggCalendar calendar) {
        this.calendar = calendar;
    }

    @Override
    public int number() {
        return NUMBER;
    }

    @Override
    public boolean busy() {
        return searching || squid != null;
    }

    /** Where its arms rise out of the water. */
    @Override
    public @Nullable Vec3 position() {
        return squid != null ? new Vec3(x, surface, z) : null;
    }

    /** For the game tests: times a squid's size. */
    public double scale() {
        return squid != null ? scale : 0;
    }

    /** For the game tests: blocks its arms reach above the water now. */
    public double above() {
        Squid shown = squid;
        return shown == null ? 0 : shown.getY() + 2.25 * scale - surface;
    }

    @Override
    public List<? extends Entity> figures() {
        Squid shown = squid;
        return shown == null ? List.of() : List.of(shown);
    }

    @Override
    public double size(Entity figure) {
        return scale;
    }

    /**
     * Looks for open water far off and rises there once it is read: by chance anywhere around; or
     * because the player asked ({@code called}: in front of them; called again, it starts over).
     * False if the easter eggs are off or nothing is far enough.
     */
    @Override
    public boolean summon(ClientLevel current, LocalPlayer self, boolean called) {
        if (!FarConfig.get().easterEggs || current.dimension() != Level.OVERWORLD) return false;
        if (busy() && !called) return true;
        clear();
        double far = Math.min(MAX, Sight.reach());
        if (far <= MIN) {
            if (called) EggLog.nowhere(NUMBER);
            return false;
        }
        double size = SCALE + random.nextDouble() * SCALE_MORE;
        double look = Math.toRadians(self.getYRot());
        int[][] around = {{0, 0}, {AROUND, 0}, {-AROUND, 0}, {0, AROUND}, {0, -AROUND}};
        int per = around.length;
        double[] xs = new double[SPOTS * per], zs = new double[xs.length];
        for (int s = 0; s < SPOTS; s++) {
            double bearing = called ? look + random.nextGaussian() * 0.4 : random.nextDouble() * Math.PI * 2;
            double distance = MIN + random.nextDouble() * (far - MIN);
            double cx = Mth.floor(self.getX() - Math.sin(bearing) * distance) + 0.5;
            double cz = Mth.floor(self.getZ() + Math.cos(bearing) * distance) + 0.5;
            for (int k = 0; k < per; k++) {
                xs[s * per + k] = cx + around[k][0];
                zs[s * per + k] = cz + around[k][1];
            }
        }
        this.called = called;
        level = current;
        searching = true;
        searchAge = 0;
        int mine = generation.get();
        Executor game = Minecraft.getInstance();
        Vec3 eye = self.getEyePosition();
        Columns.read(current, xs, zs).thenAcceptAsync(columns -> {
            if (generation.get() != mine) return;
            // Open water all round: the sea, or a lake as wide.
            List<Columns.Column> open = new ArrayList<>();
            for (int s = 0; s < SPOTS; s++) {
                boolean ok = true;
                for (int k = 0; k < per && ok; k++) ok = columns[s * per + k].known() && columns[s * per + k].water();
                if (ok) open.add(columns[s * per]);
            }
            // Its arms, halfway up, seen from the player's eye.
            double[] hx = new double[open.size()], hy = new double[open.size()], hz = new double[open.size()];
            for (int i = 0; i < open.size(); i++) {
                hx[i] = open.get(i).x();
                hy[i] = open.get(i).y() + size * 0.6;
                hz[i] = open.get(i).z();
            }
            Sight.of(current, self, eye, hx, hy, hz).thenAcceptAsync(seen -> {
                if (generation.get() != mine) return;
                searching = false;
                List<Columns.Column> clear = new ArrayList<>();
                for (int i = 0; i < seen.length; i++) if (seen[i]) clear.add(open.get(i));
                Columns.Column spot = Sight.any(clear, random);
                if (spot == null) {
                    if (called) EggLog.nowhere(NUMBER);
                    return;
                }
                begin(current, self, spot, size);
            }, game);
        }, game);
        return true;
    }

    private void begin(ClientLevel current, LocalPlayer self, Columns.Column spot, double size) {
        Squid made = Puppets.create(EntityType.SQUID, current);
        if (made == null) return;
        if (!called) calendar.shown(NUMBER);
        squid = made;
        scale = size;
        x = spot.x();
        z = spot.z();
        // The top of the water block, a little under the column's top.
        surface = spot.y() - 0.12;
        phase = random.nextFloat() * 100f;
        age = 0;
        wave = WAVE + random.nextInt(WAVE_MORE);
        Puppets.inWater(made);
        made.setYRot(random.nextFloat() * 360f);
        pose(made);
        made.setOldPosAndRot();
        keepPose(made);
        EggLog.came(NUMBER, x, surface, z, self, called);
    }

    @Override
    public void tick(ClientLevel current, LocalPlayer self, boolean enabled, boolean quiet) {
        if (busy() && (!enabled || current != level)) clear();
        if (!enabled) return;
        if (!busy()) {
            if (++idle > IDLE && quiet && random.nextInt(CHANCE) == 0) {
                idle = 0;
                summon(current, self, false);
            }
            return;
        }
        if (searching) {
            if (++searchAge > SEARCH) clear();
            return;
        }
        Squid made = squid;
        if (made == null) {
            clear();
            return;
        }
        if (++age > RISE + wave + SINK || Math.hypot(x - self.getX(), z - self.getZ()) < NEAR) {
            clear();
            return;
        }
        made.setOldPosAndRot();
        keepPose(made);
        pose(made);
        made.tickCount++;
    }

    /**
     * Where it is in its rise and fall, its arms opening and closing slowly, its body swaying
     * and turning a little: as heavy as it is, nothing moves fast.
     */
    private void pose(Squid made) {
        double out;
        if (age < RISE) {
            out = smooth(age / (double) RISE);
        } else if (age < RISE + wave) {
            // Risen, rising and falling a little with its arms.
            out = 1 - 0.06 * (0.5 - 0.5 * Math.cos((age - RISE) * 0.02));
        } else {
            out = 1 - smooth((age - RISE - wave) / (double) SINK);
        }
        double under = Mth.lerp(out, SUNK, RISEN);
        made.setPos(x, surface - under * scale, z);
        float t = age + phase;
        made.setYRot(made.getYRot() + 0.12f);
        made.yBodyRot = made.yHeadRot = made.getYRot();
        made.xBodyRot = 180f + 7f * Mth.sin(t * 0.011f);
        made.zBodyRot = 9f * Mth.sin(t * 0.008f + 1.3f);
        // Wide open at the top of each sway, nearly closed at the bottom.
        made.tentacleAngle = (float) (Math.PI * (0.12 + 0.16 * (0.5 + 0.5 * Mth.sin(t * 0.035f))));
    }

    /** What its renderer lerps from: last tick's pose. */
    private static void keepPose(Squid made) {
        made.yBodyRotO = made.yBodyRot;
        made.yHeadRotO = made.yHeadRot;
        made.xBodyRotO = made.xBodyRot;
        made.zBodyRotO = made.zBodyRot;
        made.oldTentacleAngle = made.tentacleAngle;
    }

    /** Slow at both ends. */
    private static double smooth(double t) {
        double u = Mth.clamp(t, 0, 1);
        return u * u * (3 - 2 * u);
    }

    private void clear() {
        generation.incrementAndGet();
        searching = false;
        squid = null;
        level = null;
    }

    /** It is the game's squid, drawn with the far figures: nothing of its own to draw. */
    @Override
    public void submit(PoseStack pose, Vec3 camera, Sink collector, float partial) {
        if (squid != null && called) CalledBeam.submit(pose, camera, collector, x, surface, z);
    }
}
