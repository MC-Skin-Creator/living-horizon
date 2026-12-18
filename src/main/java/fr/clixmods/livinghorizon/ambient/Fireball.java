package fr.clixmods.livinghorizon.ambient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.clixmods.livinghorizon.render.Sink;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;

/**
 * A burning rock's last seconds, for the easter eggs that end with one (27, 31): a bright head
 * streaking down at a slant, a glowing tail behind it, until it bursts into a spray of sparks that
 * fade out. Where it bursts is drawn between far off and high, and much nearer and low over the
 * land ({@link #burstPoint}).
 *
 * <p>It is all light, drawn with {@link SkyGlow}: a few pixels across however far, so seen from
 * hundreds of blocks off.
 */
final class Fireball {
    /** Blocks across from the player it bursts at, nearest and at the far end; the far end's spread. */
    private static final double NEAREST = 120, FARTHEST = 450, FARTHEST_MORE = 350;
    /** Blocks above the player's eye it bursts at, nearest and at the far end; the far end's spread. */
    private static final double LOWEST = 45, HIGHEST = 200, HIGHEST_MORE = 120;
    /** Degrees below level it falls, at least and the spread. */
    private static final double DIP = 18, DIP_MORE = 22;
    /** Blocks per tick it falls, at least and the spread. */
    private static final double SPEED = 5, SPEED_MORE = 3;
    /** Ticks it falls before it bursts, at least and the spread; ticks its tail keeps. */
    static final int FALL = 40, FALL_MORE = 25;
    static final int TAIL = 22;
    /** Sparks it bursts into, at least and the spread; ticks they last, the same; ticks their tails keep. */
    private static final int SPARKS = 7, SPARKS_MORE = 7, SPARK_LIFE = 18, SPARK_MORE = 16, SPARK_TAIL = 7;
    /** Pixels across its head, its halo and the start of its tail; a spark's; its head when first seen far off. */
    private static final double HEAD = 3.5, HALO = 10, TAIL_PIXELS = 4, SPARK = 2.2, FIRST = 1.3;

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

    /** Where it bursts, and the way and speed it comes there at: worked out before it starts. */
    record Path(Vec3 burst, Vec3 velocity, int fall) {
        /** Where it is {@code ticks} before it bursts. */
        Vec3 before(double ticks) {
            return burst.subtract(velocity.scale(ticks));
        }
    }

    private final RandomSource random;
    private final List<Ember> sparks = new ArrayList<>();
    private @Nullable Ember head;

    Fireball(RandomSource random) {
        this.random = random;
    }

    /**
     * Where one may burst, seen from the player, {@code bearing} the way it lies (radians, as the
     * game counts yaw): anywhere between far off and high, and near and low over the land, at
     * random; it comes across the view, one way or the other, and down.
     */
    static Path burstPoint(LocalPlayer self, double bearing, RandomSource random) {
        return burstPoint(self.getX(), self.getEyeY(), self.getZ(), bearing, random);
    }

    /** The same, seen from an eye at {@code (x, eyeY, z)}. */
    static Path burstPoint(double x, double eyeY, double z, double bearing, RandomSource random) {
        double t = random.nextDouble();
        double across = Mth.lerp(t, NEAREST, FARTHEST + random.nextDouble() * FARTHEST_MORE);
        double above = Mth.lerp(t, LOWEST, HIGHEST + random.nextDouble() * HIGHEST_MORE);
        Vec3 burst = new Vec3(x - Math.sin(bearing) * across, eyeY + above, z + Math.cos(bearing) * across);
        int side = random.nextBoolean() ? 1 : -1;
        double way = bearing + side * Math.PI / 2, dip = Math.toRadians(DIP + random.nextDouble() * DIP_MORE);
        double speed = SPEED + random.nextDouble() * SPEED_MORE;
        Vec3 velocity = new Vec3(-Math.sin(way) * Math.cos(dip) * speed, -Math.sin(dip) * speed, Math.cos(way) * Math.cos(dip) * speed);
        return new Path(burst, velocity, FALL + random.nextInt(FALL_MORE));
    }

    /** Sets it falling along {@code path}, from {@code path.fall()} ticks before it bursts. */
    void start(Path path) {
        start(path, null);
    }

    /**
     * The same, its tail already behind it: {@code past.apply(i)} is where it was {@code i} ticks
     * before its fall started (from 1), for one that came there along the same way.
     */
    void start(Path path, @Nullable IntFunction<Vec3> past) {
        sparks.clear();
        Vec3 from = path.before(path.fall());
        Ember made = new Ember(TAIL, from.x, from.y, from.z, path.velocity().x, path.velocity().y, path.velocity().z, path.fall());
        if (past != null) {
            for (int i = 0; i < TAIL; i++) {
                Vec3 was = past.apply(i + 1);
                made.xs[i] = was.x;
                made.ys[i] = was.y;
                made.zs[i] = was.z;
            }
            made.kept = TAIL;
        }
        head = made;
    }

    boolean busy() {
        return head != null || !sparks.isEmpty();
    }

    /** Whether it has burst: only sparks left. */
    boolean burst() {
        return head == null && !sparks.isEmpty();
    }

    /** Where its head is while it falls, where it burst after; null once gone. */
    @Nullable Vec3 position() {
        Ember now = head;
        if (now != null) return new Vec3(now.x, now.y, now.z);
        return sparks.isEmpty() ? null : new Vec3(sparks.get(0).xs[0], sparks.get(0).ys[0], sparks.get(0).zs[0]);
    }

    void clear() {
        head = null;
        sparks.clear();
    }

    /** One tick: the head on its way, bursting at its end; the sparks slowed, fading out. */
    void tick() {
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

    void submit(PoseStack pose, Vec3 camera, Sink collector, float partial) {
        Ember now = head;
        if (now == null && sparks.isEmpty()) return;
        List<Ember> shown = new ArrayList<>(sparks);
        boolean plain = SkyGlow.plain();
        float spark = SkyGlow.pixels(SPARK);
        collector.draw(pose, SkyGlow.type(plain), (at, out) -> {
            if (now != null) {
                double hx = Mth.lerp(partial, now.xs[0], now.x), hy = Mth.lerp(partial, now.ys[0], now.y), hz = Mth.lerp(partial, now.zs[0], now.z);
                if (now.kept == 0) {
                    hx = now.x;
                    hy = now.y;
                    hz = now.z;
                }
                head(at, out, camera, hx, hy, hz, now.xs, now.ys, now.zs, now.kept, 1f, now.age + partial, plain);
            }
            for (Ember one : shown) {
                // Bright as it breaks off, fading out; its tail stays a little after it.
                float left = Math.max(0f, 1f - (one.age + partial) / one.life);
                double sx = Mth.lerp(partial, one.xs[0], one.x), sy = Mth.lerp(partial, one.ys[0], one.y), sz = Mth.lerp(partial, one.zs[0], one.z);
                trail(at, out, camera, one, sx, sy, sz, spark, Math.max(left, 0.4f * (1f - (one.age - one.life) / (float) SPARK_TAIL)), plain);
                if (left > 0) light(at, out, camera, sx, sy, sz, spark * left / 2, 255, 230, 170, Math.round(255 * left), plain);
            }
        });
    }

    /**
     * A burning head at {@code (x, y, z)}, its tail back through where it was ({@code xs}, newest
     * first, {@code kept} of them), {@code grow} of its full size and glow: easter egg 31's rock
     * grows into it as it nears ({@link FarMeteor}), so that it looks the same as its fall starts.
     * {@code t} is a clock for its flicker.
     */
    static void head(PoseStack.Pose at, VertexConsumer out, Vec3 camera, double x, double y, double z,
                     double[] xs, double[] ys, double[] zs, int kept, float grow, float t, boolean plain) {
        float core = SkyGlow.pixels(Mth.lerp(grow, FIRST, HEAD)), halo = SkyGlow.pixels(HALO * grow);
        float tail = SkyGlow.pixels(TAIL_PIXELS * Math.max(grow, 0.3f));
        // It flickers as it burns; pale as a star while far.
        float flicker = 1f - grow * 0.15f + grow * 0.15f * (float) Math.sin(t * 2.1);
        int green = (int) Mth.lerp(grow, 235, 250), blue = (int) Mth.lerp(grow, 255, 235);
        if (kept > 0) trail(at, out, camera, xs, ys, zs, kept, x, y, z, tail, grow, plain);
        if (grow > 0.01f) light(at, out, camera, x, y, z, halo * flicker / 2, 255, 190, 110, Math.round(70 * grow), plain);
        light(at, out, camera, x, y, z, core * flicker / 2, Math.round(Mth.lerp(grow, 225, 255)), green, blue,
                Math.round(Mth.lerp(grow, 190, 255)), plain);
    }

    /** Its tail, from where it is now back along where it went: thinner and redder as it goes. */
    private static void trail(PoseStack.Pose at, VertexConsumer out, Vec3 camera, Ember ember, double x, double y, double z,
                              float size, float strength, boolean plain) {
        trail(at, out, camera, ember.xs, ember.ys, ember.zs, ember.kept, x, y, z, size, strength, plain);
    }

    private static void trail(PoseStack.Pose at, VertexConsumer out, Vec3 camera, double[] xs, double[] ys, double[] zs, int kept,
                              double x, double y, double z, float size, float strength, boolean plain) {
        if (strength <= 0) return;
        double px = x, py = y, pz = z;
        for (int i = 0; i < kept; i++) {
            double qx = xs[i], qy = ys[i], qz = zs[i];
            // A few points between two ticks, so that the tail is one streak however fast it goes.
            for (int k = 0; k < 3; k++) {
                double t = k / 3.0, fade = (i + t) / xs.length;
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
    static void light(PoseStack.Pose at, VertexConsumer out, Vec3 camera, double x, double y, double z, float r,
                      int red, int green, int blue, int alpha, boolean plain) {
        double dx = x - camera.x, dy = y - camera.y, dz = z - camera.z;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double pull = distance > SkyGlow.DRAWN_AT ? SkyGlow.DRAWN_AT / distance : 1;
        SkyGlow.cube(at, out, (float) (dx * pull), (float) (dy * pull), (float) (dz * pull), r, red, green, blue, alpha, plain);
    }
}
