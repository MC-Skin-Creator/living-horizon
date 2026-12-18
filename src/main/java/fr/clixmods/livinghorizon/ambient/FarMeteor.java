package fr.clixmods.livinghorizon.ambient;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.render.Sink;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * Easter egg 31: now and then, a new light shows in the sky, a pale speck among the stars or in
 * the blue of the day. Over a whole day and night it grows, brighter and warmer, a tail growing
 * behind it, and drifts across the sky, slowly at first, faster and faster; at the end it streaks
 * down, burning, and bursts as easter egg 27 does ({@link Fireball}), far off and high, or much
 * nearer and low over the land. Only on this screen.
 *
 * <p>It is one rock on one straight way all along: from very far, slowing as it nears down to the
 * speed of its fall ({@link MeteorFlight}), then that fall, so that nothing in its course jumps.
 * Its time is the world's: a pause stops it, and what it is keeps with the world's
 * {@link EggCalendar}, so that it goes on after the game was left, or the player went to another
 * dimension; one that fell meanwhile is gone. All of it is light, drawn with {@link SkyGlow}.
 *
 * <p>Secret: nothing a player reads (settings, README, changelog) says what it is.
 */
public final class FarMeteor implements Egg {
    private static final int NUMBER = 31;
    /** Ticks it takes to come near and fall: a whole day and night; called, half a minute. */
    private static final int APPROACH = 24000, APPROACH_CALLED = 600;
    /** Blocks off its fall's start it is first seen, at least. */
    private static final double FAR = 40000;
    /** Degrees from where the player looks it bursts, called. */
    private static final double CALLED_CONE = 12;
    /** Ticks after its fall's end past which, coming back, it is over. */
    private static final int OVER = 100;
    /** Rare: about once in many days. */
    private static final int IDLE = 6000, CHANCE = 120000;
    /** What it keeps of itself: its layout's version first. */
    private static final String KEPT = "1";

    private final EggCalendar calendar;
    private final RandomSource random = RandomSource.create();
    private final Fireball fireball = new Fireball(random);
    private @Nullable ClientLevel level;
    /** Its way, while it comes near; null once it falls, or when there is none. */
    private Fireball.@Nullable Path path;
    private @Nullable MeteorFlight flight;
    private boolean called;
    private int idle;
    /** The world's time it came at; the world's time of the last tick it moved at. */
    private long start, moved = Long.MIN_VALUE;
    /** Where its fall starts; the way it goes, a unit. */
    private Vec3 fallStart = Vec3.ZERO, way = Vec3.ZERO;

    FarMeteor(EggCalendar calendar) {
        this.calendar = calendar;
    }

    @Override
    public int number() {
        return NUMBER;
    }

    @Override
    public boolean busy() {
        return flight != null || fireball.busy();
    }

    /** Where it is: coming near, falling, or where it burst. */
    @Override
    public @Nullable Vec3 position() {
        return approaching() ? at(ticksIn()) : fireball.position();
    }

    /** For the game tests: whether it is still coming near, before its fall. */
    public boolean approaching() {
        return flight != null;
    }

    /** For the game tests: whether it has burst. */
    public boolean burst() {
        return fireball.burst();
    }

    /** For the game tests: how far it has come, from 0 to 1. */
    public double progress() {
        MeteorFlight now = flight;
        return now == null ? 1 : Mth.clamp(ticksIn() / now.ticks(), 0, 1);
    }

    /** For the game tests: where it will burst, while it comes near; null otherwise. */
    public @Nullable Vec3 burstPoint() {
        Fireball.Path chosen = path;
        return chosen == null ? null : chosen.burst();
    }

    /** For the game tests: as if the game was left and opened again, it reads back what it kept. */
    public void reopen() {
        level = null;
        path = null;
        flight = null;
        fireball.clear();
    }

    /**
     * A light comes to stand in the sky: by chance anywhere around, at any hour, to come down a
     * day and a night later; or because the player asked ({@code called}: in front of them, half a
     * minute later; called again, it starts over). False if the easter eggs are off.
     */
    @Override
    public boolean summon(ClientLevel current, LocalPlayer self, boolean called) {
        if (!FarConfig.get().easterEggs || current.dimension() != Level.OVERWORLD) return false;
        if (busy() && !called) return true;
        fireball.clear();
        double bearing = called ? Math.toRadians(self.getYRot()) + Math.toRadians((random.nextDouble() * 2 - 1) * CALLED_CONE)
                : random.nextDouble() * Math.PI * 2;
        Fireball.Path chosen = Fireball.burstPoint(self, bearing, random);
        double ticks = (called ? APPROACH_CALLED : APPROACH) - chosen.fall(), speed = chosen.velocity().length();
        begin(chosen, new MeteorFlight(MeteorFlight.farFor(FAR, speed, ticks), speed, ticks), current.getGameTime(), called);
        level = current;
        moved = current.getGameTime();
        if (!called) calendar.shown(NUMBER);
        calendar.hold(NUMBER, keep());
        Vec3 first = at(0);
        EggLog.came(NUMBER, first.x, first.y, first.z, self, called);
        return true;
    }

    private void begin(Fireball.Path chosen, MeteorFlight made, long at, boolean byCall) {
        path = chosen;
        flight = made;
        start = at;
        called = byCall;
        fallStart = chosen.before(chosen.fall());
        way = chosen.velocity().normalize();
    }

    /** Ticks since it came, as the world counts them. */
    private double ticksIn() {
        ClientLevel current = level;
        return current == null ? 0 : current.getGameTime() - start;
    }

    /** Where it is {@code t} ticks after it came, before its fall: back along its way from where the fall starts. */
    private Vec3 at(double t) {
        MeteorFlight now = flight;
        if (now == null) return fallStart;
        return fallStart.subtract(way.scale(now.left(t)));
    }

    @Override
    public void tick(ClientLevel current, LocalPlayer self, boolean enabled, boolean quiet) {
        if (!FarConfig.get().easterEggs) {
            // The easter eggs turned off: it is forgotten.
            if (busy() || calendar.held(NUMBER) != null) forget();
            return;
        }
        if (!enabled) {
            // Another dimension: it goes on there, and is taken up again on the way back.
            level = null;
            return;
        }
        if (current != level) {
            // This world opened, or this dimension again: on from what it kept.
            reopen();
            level = current;
            resume(current.getGameTime());
        }
        if (!busy()) {
            if (++idle > IDLE && quiet && random.nextInt(CHANCE) == 0) {
                idle = 0;
                summon(current, self, false);
            }
            return;
        }
        long now = current.getGameTime();
        // Paused: nothing moves.
        if (now == moved) return;
        moved = now;
        MeteorFlight going = flight;
        Fireball.Path chosen = path;
        if (going != null && chosen != null && now - start >= going.ticks()) {
            // There: it goes on falling, its tail behind it along the way it came.
            int into = (int) (now - start - going.ticks());
            flight = null;
            path = null;
            calendar.hold(NUMBER, null);
            if (into < chosen.fall() + OVER) {
                double end = going.ticks();
                fireball.start(chosen, i -> fallStart.subtract(way.scale(going.left(end - i))));
                for (int i = 0; i < into; i++) fireball.tick();
            }
            return;
        }
        fireball.tick();
    }

    /** Reads back what it kept, the world's time now {@code now}; one whose fall is long over is forgotten. */
    private void resume(long now) {
        String kept = calendar.held(NUMBER);
        if (kept == null) return;
        try {
            String[] parts = kept.split(";");
            if (!KEPT.equals(parts[0])) throw new IllegalArgumentException("layout " + parts[0]);
            double[] n = new double[parts.length];
            for (int i = 1; i < parts.length; i++) n[i] = Double.parseDouble(parts[i]);
            Fireball.Path chosen = new Fireball.Path(new Vec3(n[1], n[2], n[3]), new Vec3(n[4], n[5], n[6]), (int) n[7]);
            MeteorFlight made = new MeteorFlight(n[9], chosen.velocity().length(), n[8]);
            long at = Long.parseLong(parts[10]);
            if (now - at > made.ticks() + chosen.fall() + OVER) {
                calendar.hold(NUMBER, null);
                return;
            }
            begin(chosen, made, at, "1".equals(parts[11]));
            moved = now;
        } catch (RuntimeException e) {
            calendar.hold(NUMBER, null);
        }
    }

    /** What it keeps of itself: its way, its flight and when it came. */
    private String keep() {
        Fireball.Path chosen = path;
        MeteorFlight made = flight;
        if (chosen == null || made == null) return null;
        Vec3 b = chosen.burst(), v = chosen.velocity();
        return String.join(";", KEPT, num(b.x), num(b.y), num(b.z), num(v.x), num(v.y), num(v.z), String.valueOf(chosen.fall()),
                num(made.ticks()), num(made.far()), String.valueOf(start), called ? "1" : "0");
    }

    private static String num(double value) {
        return String.format(Locale.ROOT, "%.4f", value);
    }

    private void forget() {
        reopen();
        calendar.hold(NUMBER, null);
    }

    @Override
    public void submit(PoseStack pose, Vec3 camera, Sink collector, float partial) {
        MeteorFlight going = flight;
        if (going != null) {
            double t = ticksIn() + partial;
            Vec3 at = at(t);
            // From a pale speck to its full glow as its fall starts: the same then as falling.
            float u = (float) Mth.clamp(t / going.ticks(), 0, 1), grow = u * u;
            int kept = Fireball.TAIL;
            double[] xs = new double[kept], ys = new double[kept], zs = new double[kept];
            for (int i = 0; i < kept; i++) {
                Vec3 was = at(Math.max(0, t - i - 1));
                xs[i] = was.x;
                ys[i] = was.y;
                zs[i] = was.z;
            }
            boolean plain = SkyGlow.plain();
            collector.draw(pose, SkyGlow.type(plain), (p, out) ->
                    Fireball.head(p, out, camera, at.x, at.y, at.z, xs, ys, zs, kept, grow, (float) t, plain));
        }
        fireball.submit(pose, camera, collector, partial);
        if (called && !approaching()) {
            Vec3 at = position();
            if (at != null) CalledBeam.submit(pose, camera, collector, at.x, at.y - 40, at.z);
        }
    }
}
