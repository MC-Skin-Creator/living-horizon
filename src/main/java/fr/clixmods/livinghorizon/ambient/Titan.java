package fr.clixmods.livinghorizon.ambient;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.compat.terrain.world.LodWorld;
import fr.clixmods.livinghorizon.render.Sink;
import fr.clixmods.livinghorizon.track.Puppets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Easter egg 23: now and then, by day or by night, very far off, a creeper the size of a
 * mountain walks slowly across the land behind a ridge or a cliff, or wades through the sea,
 * only its upper half showing; halfway it turns its head to the player, then walks on and is
 * gone behind the hills. It never comes near: too far to be reached, and gone if the player
 * comes closer. Only on this screen.
 *
 * <p>Where it walks is read in the loaded chunks or the far world ({@link Columns}); a place on
 * land is taken only where something stands between the player and its lower half while its
 * head shows over it - the loaded blocks or the far terrain ({@link LodWorld#blocked}). It is
 * the game's own creeper, drawn by its renderer, {@link #size} times as big.
 *
 * <p>Secret: nothing a player reads (settings, README, changelog) says what it is.
 */
public final class Titan implements Egg {
    private static final int NUMBER = 23;
    /** Blocks across from the player it walks at, at least: farther than one can reach; at most. */
    private static final double MIN = 300, MAX = 1500;
    /** Times a creeper's size, at least and at most; a creeper's height, in blocks. */
    private static final double SCALE_MIN = 30, SCALE_MAX = 45, HEIGHT = 1.7;
    /** Parts of its height: hidden at least, on land; seen above, its head; in the water, under it. */
    private static final double HIDDEN = 0.35, HEAD = 0.9, WADING = 0.3;
    /** Spots tried in one search; ticks a search may take. */
    private static final int SPOTS = 32, SEARCH = 400;
    /** Blocks per tick it walks; how fast its legs swing. */
    private static final double SPEED = 0.45;
    private static final float STRIDE = 0.4f;
    /** Ticks it walks before it leaves, at least and the spread above that; the most it may take to leave. */
    private static final int WALK = 1000, WALK_MORE = 600, LEAVING = 1200;
    /** Blocks across within which the player is too close: it is gone once out of their view; at once within the nearest. */
    private static final double NEAR = 180, NEAREST = 80;
    /** Ticks between two reads of the ground ahead of it and of what it is seen through; blocks ahead it looks. */
    private static final int LOOK_EVERY = 20;
    private static final double AHEAD = 30;
    /** Ticks a turn back takes; ticks after one before another; blocks per tick it sinks behind the hills as it leaves. */
    private static final int TURN = 90, TURNS_APART = 300;
    private static final double SINK = 0.15;
    /** Rare: about once in an hour of play, by day or by night. */
    private static final int IDLE = 6000, CHANCE = 72000;

    private final EggCalendar calendar;
    private final RandomSource random = RandomSource.create();
    /** Counts the searches and the reads: one that comes back for another is dropped. */
    private final AtomicInteger generation = new AtomicInteger();
    private @Nullable ClientLevel level;
    private @Nullable Creeper creeper;
    private boolean searching, active, called, leaving, wading;
    private int age, walk, idle, searchAge, turning, lastTurn;
    private double scale = 1, x, y, z, groundY, dirX, dirZ;
    /** Which way round the player it walks: 1 or -1. */
    private int side = 1;
    /** Whether its head showed, as last looked. */
    private volatile boolean headSeen = true;
    private volatile double readGround = Double.NaN;
    /** Its lower half would show a little farther on: it turns back, or leaves. */
    private volatile boolean showsAhead;

    Titan(EggCalendar calendar) {
        this.calendar = calendar;
    }

    @Override
    public int number() {
        return NUMBER;
    }

    @Override
    public boolean busy() {
        return searching || active;
    }

    /** Where its feet are, while it is there. */
    @Override
    public @Nullable Vec3 position() {
        return active ? new Vec3(x, y, z) : null;
    }

    /** For the game tests: times a creeper's size. */
    public double scale() {
        return active ? scale : 0;
    }

    /** For the game tests: whether it is in water. */
    public boolean wading() {
        return active && wading;
    }

    @Override
    public List<? extends Entity> figures() {
        return active && creeper != null ? List.of(creeper) : List.of();
    }

    @Override
    public double size(Entity figure) {
        return scale;
    }

    /**
     * Looks far off for where it may walk behind a ridge or in the sea: by chance anywhere
     * around and out of the player's view, or because they asked ({@code called}: in front of
     * them; called again, it starts over). False if the easter eggs are off or nothing is far enough.
     */
    @Override
    public boolean summon(ClientLevel current, LocalPlayer self, boolean called) {
        if (!FarConfig.get().easterEggs || current.dimension() != Level.OVERWORLD) return false;
        if (busy() && !called) return true;
        clear();
        // No farther than the terrain is drawn and clear of fog; never near.
        double far = Math.min(MAX, Sight.reach()), close = Math.min(MIN, far * 0.55);
        if (far < NEAR) {
            if (called) EggLog.nowhere(NUMBER);
            return false;
        }
        double size = SCALE_MIN + random.nextDouble() * (SCALE_MAX - SCALE_MIN), tall = HEIGHT * size;
        double look = Math.toRadians(self.getYRot());
        double[] xs = new double[SPOTS], zs = new double[SPOTS];
        for (int i = 0; i < SPOTS; i++) {
            double bearing = called ? look + (random.nextDouble() * 2 - 1) * 0.5 : random.nextDouble() * Math.PI * 2;
            double distance = close + random.nextDouble() * (far - close);
            xs[i] = self.getX() - Math.sin(bearing) * distance;
            zs[i] = self.getZ() + Math.cos(bearing) * distance;
        }
        this.called = called;
        level = current;
        searching = true;
        searchAge = 0;
        int mine = generation.get();
        Executor game = Minecraft.getInstance();
        Columns.read(current, xs, zs).thenAcceptAsync(columns -> {
            if (generation.get() != mine) return;
            List<Columns.Column> spots = new ArrayList<>();
            for (Columns.Column column : columns) {
                if (!column.known() || column.canopy()) continue;
                // By chance it is simply there the first time the player turns that way.
                if (!called && Statue.onScreen(self, new Vec3(column.x(), feet(column, tall) + tall * HEAD, column.z()))) continue;
                spots.add(column);
            }
            // For each spot, its lower half and its head.
            int n = spots.size();
            double[] px = new double[n * 2], py = new double[n * 2], pz = new double[n * 2];
            for (int i = 0; i < n; i++) {
                Columns.Column spot = spots.get(i);
                double base = feet(spot, tall);
                px[i] = px[n + i] = spot.x();
                pz[i] = pz[n + i] = spot.z();
                py[i] = base + tall * HIDDEN;
                py[n + i] = base + tall * HEAD;
            }
            seen(current, self, px, py, pz).thenAcceptAsync(seen -> {
                if (generation.get() != mine) return;
                searching = false;
                List<Columns.Column> behind = new ArrayList<>(), sea = new ArrayList<>();
                for (int i = 0; i < n; i++) {
                    if (!seen[n + i]) continue;
                    Columns.Column spot = spots.get(i);
                    if (spot.water()) sea.add(spot);
                    else if (!seen[i]) behind.add(spot);
                }
                Columns.Column spot = Sight.any(behind.isEmpty() ? sea : behind, random);
                if (spot == null) {
                    if (called) EggLog.nowhere(NUMBER);
                    return;
                }
                begin(current, self, spot, size);
            }, game);
        }, game);
        return true;
    }

    /** Where its feet are on this spot: on the ground, or under the water up to its knees. */
    private static double feet(Columns.Column spot, double tall) {
        return spot.water() ? spot.y() - 1 - tall * WADING : spot.y();
    }

    /**
     * For each point, whether it shows from the player's eye: nothing on the line in the loaded
     * blocks (read now, on the game's thread) nor in the far terrain (off it).
     */
    private static CompletableFuture<boolean[]> seen(ClientLevel current, LocalPlayer self, double[] xs, double[] ys, double[] zs) {
        Vec3 eye = self.getEyePosition();
        boolean[] seen = new boolean[xs.length];
        for (int i = 0; i < xs.length; i++) seen[i] = Ghosts.inSight(current, self, eye, xs[i], ys[i], zs[i]);
        return LodWorld.blocked(eye, xs, ys, zs, 2.0).handle((blocked, error) -> {
            if (blocked != null) {
                for (int i = 0; i < seen.length && i < blocked.length; i++) seen[i] &= !blocked[i];
            }
            return seen;
        });
    }

    private void begin(ClientLevel current, LocalPlayer self, Columns.Column spot, double size) {
        Creeper made = Puppets.create(EntityType.CREEPER, current);
        if (made == null) return;
        if (!called) calendar.shown(NUMBER);
        creeper = made;
        scale = size;
        wading = spot.water();
        x = spot.x();
        z = spot.z();
        y = groundY = feet(spot, HEIGHT * size);
        readGround = Double.NaN;
        showsAhead = false;
        turning = 0;
        lastTurn = -TURNS_APART;
        // Across the player's view, one way or the other, round them: never nearer.
        side = random.nextBoolean() ? 1 : -1;
        heading(self);
        float yaw = (float) Math.toDegrees(Math.atan2(-dirX, dirZ));
        made.setPos(x, y, z);
        made.setYRot(yaw);
        made.yBodyRot = made.yBodyRotO = made.yHeadRot = made.yHeadRotO = yaw;
        made.setOldPosAndRot();
        Puppets.stand(made, true);
        age = 0;
        walk = WALK + random.nextInt(WALK_MORE);
        leaving = false;
        headSeen = true;
        active = true;
        EggLog.came(NUMBER, x, y, z, self, called);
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
        Creeper made = creeper;
        if (made == null) {
            clear();
            return;
        }
        age++;
        double across = Math.hypot(x - self.getX(), z - self.getZ());
        Vec3 head = new Vec3(x, y + HEIGHT * scale * HEAD, z);
        boolean inView = Statue.onScreen(self, head);
        // Never near: gone once out of view, at once if the player is nearly there.
        if (across < NEAREST || across < NEAR && !inView) {
            clear();
            return;
        }
        if (!leaving && age > walk) leaving = true;
        if (leaving && (!inView || !headSeen && age % LOOK_EVERY == 0 || age > walk + LEAVING)) {
            clear();
            return;
        }
        if (age % LOOK_EVERY == 1) look(current, self, head);
        // Its legs would show farther on: back the way it came, slowly; twice in a row, it leaves.
        if (showsAhead && turning == 0 && !leaving) {
            showsAhead = false;
            if (age - lastTurn < TURNS_APART) leaving = true;
            else turning = TURN;
        }

        made.setOldPosAndRot();
        made.yBodyRotO = made.yBodyRot;
        made.yHeadRotO = made.yHeadRot;
        if (turning > 0) {
            // On the spot, a half turn.
            made.yBodyRot += 180f / TURN;
            made.setYRot(made.yBodyRot);
            if (--turning == 0) {
                side = -side;
                heading(self);
                lastTurn = age;
                showsAhead = false;
                made.yBodyRot = (float) Math.toDegrees(Math.atan2(-dirX, dirZ));
                made.setYRot(made.yBodyRot);
            }
        } else {
            heading(self);
            x += dirX * SPEED;
            z += dirZ * SPEED;
            float yaw = (float) Math.toDegrees(Math.atan2(-dirX, dirZ));
            made.yBodyRot += Mth.wrapDegrees(yaw - made.yBodyRot) * 0.1f;
            made.setYRot(made.yBodyRot);
        }
        double ground = readGround;
        if (!Double.isNaN(ground) && !leaving) groundY = ground;
        // Slowly up and down the land it walks on, as heavy as it is; leaving, down behind the hills.
        if (leaving) groundY -= SINK;
        y += (groundY - y) * 0.03;
        made.setPos(x, y, z);
        // Halfway, it turns its head to the player a while.
        float body = made.yBodyRot, turned = body;
        if (age > walk * 0.4 && age < walk * 0.6) {
            float toPlayer = (float) Math.toDegrees(Math.atan2(-(self.getX() - x), self.getZ() - z));
            turned = body + Mth.clamp(Mth.wrapDegrees(toPlayer - body), -70f, 70f);
        }
        made.yHeadRot += Mth.wrapDegrees(turned - made.yHeadRot) * 0.04f;
        Puppets.walk(made, STRIDE, 1f, 1f);
        made.tickCount++;
    }

    /** Its way: square to the line from the player, on its side; round them, at the same distance. */
    private void heading(LocalPlayer self) {
        double toward = Math.atan2(x - self.getX(), z - self.getZ()) + side * Math.PI / 2;
        dirX = Math.sin(toward);
        dirZ = Math.cos(toward);
    }

    /**
     * Reads the ground a little ahead of it, whether its head still shows, and whether its lower
     * half would show there, out of the water: for the next ticks.
     */
    private void look(ClientLevel current, LocalPlayer self, Vec3 head) {
        int mine = generation.get();
        double tall = HEIGHT * scale, ax = x + dirX * AHEAD, az = z + dirZ * AHEAD;
        boolean turningNow = turning > 0;
        Executor game = Minecraft.getInstance();
        Columns.read(current, new double[]{ax}, new double[]{az}).thenAcceptAsync(columns -> {
            if (generation.get() != mine || columns.length == 0) return;
            Columns.Column ahead = columns[0];
            if (ahead.known() && !leaving) readGround = feet(ahead, tall);
            double low = (ahead.known() ? feet(ahead, tall) : groundY) + tall * HIDDEN;
            seen(current, self, new double[]{head.x, ax}, new double[]{head.y, low}, new double[]{head.z, az}).thenAccept(seen -> {
                if (generation.get() != mine) return;
                headSeen = seen[0];
                // Farther on, nothing known, or open ground in sight: not that way.
                if (!leaving && !turningNow && (!ahead.known() || !ahead.water() && seen[1])) showsAhead = true;
            });
        }, game);
    }

    private void clear() {
        generation.incrementAndGet();
        searching = active = leaving = false;
        creeper = null;
        level = null;
    }

    /** It is the game's creeper, drawn with the far figures: nothing of its own to draw. */
    @Override
    public void submit(PoseStack pose, Vec3 camera, Sink collector, float partial) {
        if (active && called) CalledBeam.submit(pose, camera, collector, x, y, z);
    }
}
