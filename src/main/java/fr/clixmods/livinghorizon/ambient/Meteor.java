package fr.clixmods.livinghorizon.ambient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.render.Sink;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Easter egg 27: now and then, at night, a burning rock enters the sky very high and far off,
 * somewhere in front of the player: a bright head streaking down at a slant, a glowing tail
 * behind it, until, still high above the land, it bursts into a spray of sparks that fade out.
 * It lasts a few seconds. Only on this screen.
 *
 * <p>It is all light, drawn with {@link SkyGlow}: a few pixels across however far, so seen from
 * hundreds of blocks off.
 *
 * <p>Secret: nothing a player reads (settings, README, changelog) says what it is.
 */
public final class Meteor implements Egg {
    private static final int NUMBER = 27;
    /** Blocks out it comes in, at least and the spread above that. */
    private static final double FAR = 450, FARTHER = 350;
    /** Degrees above the horizon it starts, at least and the spread; degrees below level it falls, the same. */
    private static final double RISE = 28, RISE_MORE = 18, DIP = 18, DIP_MORE = 22;
    /** Degrees from where the player looks it comes, by chance and called. */
    private static final double CHANCE_CONE = 45, CALLED_CONE = 12;
    /** Blocks per tick it falls, at least and the spread. */
    private static final double SPEED = 5, SPEED_MORE = 3;
    /** Ticks it falls before it bursts, at least and the spread; ticks its tail keeps. */
    private static final int FALL = 40, FALL_MORE = 25, TAIL = 22;
    /** Sparks it bursts into, at least and the spread; ticks they last, the same; ticks their tails keep. */
    private static final int SPARKS = 7, SPARKS_MORE = 7, SPARK_LIFE = 18, SPARK_MORE = 16, SPARK_TAIL = 7;
    /** Pixels across its head, its halo and the start of its tail; a spark's. */
    private static final double HEAD = 3.5, HALO = 10, TAIL_PIXELS = 4, SPARK = 2.2;
    /** Rare: a few nights in many; never in the first minutes of a night. */
    private static final int IDLE = 3000, CHANCE = 30000;

    /** One glowing point and its way: the head, or a spark. */
    private static final class Ember {
        final double[] xs, ys, zs;
        double x, y, z, vx, vy, vz;
        int age, life, kept;

        Ember(int tail, double x, double y, double z, double vx, double vy, double vz, int life) {
            xs = new double[tail];
            ys = new double[tail];
            zs = new double[tail];
            this.x = x;
            this.y = y;
            this.z = z;
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.life = life;
        }

        /** One tick: where it was goes into its tail; air slows a spark. */
        void move(double drag, double fall) {
            for (int i = xs.length - 1; i > 0; i--) {
                xs[i] = xs[i - 1];
                ys[i] = ys[i - 1];
                zs[i] = zs[i - 1];
            }
            xs[0] = x;
            ys[0] = y;
            zs[0] = z;
            kept = Math.min(xs.length, kept + 1);
            x += vx;
            y += vy;
            z += vz;
            vx *= drag;
            vy = vy * drag - fall;
            vz *= drag;
            age++;
        }
    }

    private final EggCalendar calendar;
    private final RandomSource random = RandomSource.create();
    private final List<Ember> sparks = new ArrayList<>();
    private @Nullable ClientLevel level;
    private @Nullable Ember head;
    private boolean called;
    private int idle;

    Meteor(EggCalendar calendar) {
        this.calendar = calendar;
    }

    @Override
    public int number() {
        return NUMBER;
    }

    @Override
    public boolean busy() {
        return head != null || !sparks.isEmpty();
    }

    /** Where its head is while it falls, where it burst after. */
    @Override
    public @Nullable Vec3 position() {
        Ember now = head;
        if (now != null) return new Vec3(now.x, now.y, now.z);
        return sparks.isEmpty() ? null : new Vec3(sparks.get(0).xs[0], sparks.get(0).ys[0], sparks.get(0).zs[0]);
    }

    /** For the game tests: whether it has burst. */
    public boolean burst() {
        return head == null && !sparks.isEmpty();
    }

    /**
     * Comes in high and far off in front of the player: by chance at night, under an open sky;
     * or because they asked ({@code called}: at any hour, anywhere; called again, it starts
     * over). False if the easter eggs are off.
     */
    @Override
    public boolean summon(ClientLevel current, LocalPlayer self, boolean called) {
        if (!FarConfig.get().easterEggs || current.dimension() != Level.OVERWORLD) return false;
        if (busy() && !called) return true;
        sparks.clear();
        double bearing = Math.toRadians(self.getYRot()) + Math.toRadians((random.nextDouble() * 2 - 1) * (called ? CALLED_CONE : CHANCE_CONE));
        double out = FAR + random.nextDouble() * FARTHER;
        double rise = Math.toRadians(RISE + random.nextDouble() * RISE_MORE);
        double x = self.getX() - Math.sin(bearing) * out, z = self.getZ() + Math.cos(bearing) * out;
        double y = self.getEyeY() + Math.tan(rise) * out;
        // Across the view, one way or the other, and down.
        int side = random.nextBoolean() ? 1 : -1;
        double across = bearing + side * Math.PI / 2, dip = Math.toRadians(DIP + random.nextDouble() * DIP_MORE);
        double speed = SPEED + random.nextDouble() * SPEED_MORE;
        double vx = -Math.sin(across) * Math.cos(dip) * speed, vz = Math.cos(across) * Math.cos(dip) * speed;
        double vy = -Math.sin(dip) * speed;
        Ember made = new Ember(TAIL, x, y, z, vx, vy, vz, FALL + random.nextInt(FALL_MORE));
        if (!called) calendar.shown(NUMBER);
        this.called = called;
        level = current;
        head = made;
        EggLog.came(NUMBER, x, y, z, self, called);
        return true;
    }

    @Override
    public void tick(ClientLevel current, LocalPlayer self, boolean enabled, boolean quiet) {
        if (busy() && (!enabled || current != level)) clear();
        if (!enabled) return;
        if (!busy()) {
            // Only at night, and under the sky: no one sees one from a cave.
            boolean night = !current.isBrightOutside();
            if (!night) {
                idle = 0;
                return;
            }
            if (++idle > IDLE && quiet && random.nextInt(CHANCE) == 0
                    && current.canSeeSky(BlockPos.containing(self.getEyePosition()))) {
                idle = 0;
                summon(current, self, false);
            }
            return;
        }
        Ember now = head;
        if (now != null) {
            now.move(1.0, 0);
            if (now.age >= now.life) burst(now);
        }
        for (int i = sparks.size() - 1; i >= 0; i--) {
            Ember spark = sparks.get(i);
            spark.move(0.93, 0.02);
            if (spark.age >= spark.life + SPARK_TAIL) sparks.remove(i);
        }
        if (!busy()) clear();
    }

    /** Breaks apart where it is: sparks thrown on along its way and out, slowed by the air. */
    private void burst(Ember from) {
        head = null;
        double speed = Math.sqrt(from.vx * from.vx + from.vy * from.vy + from.vz * from.vz);
        int count = SPARKS + random.nextInt(SPARKS_MORE);
        for (int i = 0; i < count; i++) {
            double on = 0.35 + random.nextDouble() * 0.4, spread = speed * (0.12 + random.nextDouble() * 0.18);
            sparks.add(new Ember(SPARK_TAIL, from.x, from.y, from.z,
                    from.vx * on + random.nextGaussian() * spread, from.vy * on + random.nextGaussian() * spread,
                    from.vz * on + random.nextGaussian() * spread, SPARK_LIFE + random.nextInt(SPARK_MORE)));
        }
    }

    private void clear() {
        head = null;
        sparks.clear();
        level = null;
    }

    @Override
    public void submit(PoseStack pose, Vec3 camera, Sink collector, float partial) {
        Ember now = head;
        if (now == null && sparks.isEmpty()) return;
        List<Ember> shown = new ArrayList<>(sparks);
        boolean plain = SkyGlow.plain();
        float core = SkyGlow.pixels(HEAD), halo = SkyGlow.pixels(HALO), tail = SkyGlow.pixels(TAIL_PIXELS), spark = SkyGlow.pixels(SPARK);
        collector.draw(pose, SkyGlow.type(plain), (at, out) -> {
            if (now != null) {
                double hx = Mth.lerp(partial, now.xs[0], now.x), hy = Mth.lerp(partial, now.ys[0], now.y), hz = Mth.lerp(partial, now.zs[0], now.z);
                if (now.kept == 0) {
                    hx = now.x;
                    hy = now.y;
                    hz = now.z;
                }
                // It flickers as it burns.
                float flicker = 0.85f + 0.15f * (float) Math.sin((now.age + partial) * 2.1);
                trail(at, out, camera, now, hx, hy, hz, tail, 1f, plain);
                light(at, out, camera, hx, hy, hz, halo * flicker / 2, 255, 190, 110, 70, plain);
                light(at, out, camera, hx, hy, hz, core * flicker / 2, 255, 250, 235, 255, plain);
            }
            for (Ember one : shown) {
                // Bright as it breaks off, fading out; its tail stays a little after it.
                float left = Math.max(0f, 1f - (one.age + partial) / one.life);
                double sx = Mth.lerp(partial, one.xs[0], one.x), sy = Mth.lerp(partial, one.ys[0], one.y), sz = Mth.lerp(partial, one.zs[0], one.z);
                trail(at, out, camera, one, sx, sy, sz, spark, Math.max(left, 0.4f * (1f - (one.age - one.life) / (float) SPARK_TAIL)), plain);
                if (left > 0) light(at, out, camera, sx, sy, sz, spark * left / 2, 255, 230, 170, Math.round(255 * left), plain);
            }
        });
        if (called) {
            Vec3 at = position();
            if (at != null) CalledBeam.submit(pose, camera, collector, at.x, at.y - 40, at.z);
        }
    }

    /** Its tail, from where it is now back along where it went: thinner and redder as it goes. */
    private static void trail(PoseStack.Pose at, VertexConsumer out, Vec3 camera, Ember ember, double x, double y, double z,
                              float size, float strength, boolean plain) {
        if (strength <= 0) return;
        double px = x, py = y, pz = z;
        int steps = ember.kept;
        for (int i = 0; i < steps; i++) {
            double qx = ember.xs[i], qy = ember.ys[i], qz = ember.zs[i];
            // A few points between two ticks, so that the tail is one streak however fast it goes.
            for (int k = 0; k < 3; k++) {
                double t = k / 3.0, fade = (i + t) / ember.xs.length;
                float r = (float) (size * (1 - fade * 0.85)) / 2;
                int alpha = (int) (200 * strength * (1 - fade));
                if (alpha <= 2) continue;
                light(at, out, camera, Mth.lerp(t, px, qx), Mth.lerp(t, py, qy), Mth.lerp(t, pz, qz), r,
                        255, (int) (220 - 140 * fade), (int) (150 - 120 * fade), alpha, plain);
            }
            px = qx;
            py = qy;
            pz = qz;
        }
    }

    /** A glowing cube {@code r} across at its pixels' size, at {@code (x, y, z)} pulled in to {@link SkyGlow#DRAWN_AT}. */
    private static void light(PoseStack.Pose at, VertexConsumer out, Vec3 camera, double x, double y, double z, float r,
                              int red, int green, int blue, int alpha, boolean plain) {
        double dx = x - camera.x, dy = y - camera.y, dz = z - camera.z;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double pull = distance > SkyGlow.DRAWN_AT ? SkyGlow.DRAWN_AT / distance : 1;
        SkyGlow.cube(at, out, (float) (dx * pull), (float) (dy * pull), (float) (dz * pull), r, red, green, blue, alpha, plain);
    }
}
