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

/**
 * Easter egg 31: now and then, a new light shows in the sky, a pale speck among the stars or in
 * the blue of the day, and stays where it is. Over a whole day and night it grows, brighter and
 * warmer, a short tail behind it; then it comes down all at once, a burning rock streaking across
 * the sky, and bursts as easter egg 27 does ({@link Fireball}), far off and high, or much nearer
 * and low over the land. Only on this screen.
 *
 * <p>It comes from very far, straight towards where its fall starts as seen from where the player
 * was when it came, so it stands still in the sky, and grows as it nears: its distance shrinks by
 * about the same share each tick.
 * All of it is light, drawn with {@link SkyGlow}.
 *
 * <p>Secret: nothing a player reads (settings, README, changelog) says what it is.
 */
public final class FarMeteor implements Egg {
    private static final int NUMBER = 31;
    /** Ticks it takes to come near: a whole day and night; called, half a minute. */
    private static final int APPROACH = 24000, APPROACH_CALLED = 600;
    /** Blocks past where its fall starts it is first seen; blocks past it that set how its distance shrinks at the end. */
    private static final double FAR = 40000, LAST_SHARE = 60;
    /** Pixels across its light, when first seen and when it starts to fall; its halo's at the end. */
    private static final double FIRST = 1.4, LAST = 3.2, HALO = 9;
    /** Degrees from where the player looks it bursts, called. */
    private static final double CALLED_CONE = 12;
    /** Rare: about once in many days. */
    private static final int IDLE = 6000, CHANCE = 120000;

    private final EggCalendar calendar;
    private final RandomSource random = RandomSource.create();
    private final Fireball fireball = new Fireball(random);
    private @Nullable ClientLevel level;
    private Fireball.@Nullable Path path;
    private boolean called;
    private int age, approach, idle;
    /** Where its fall starts; the way it comes there from, as seen from the player's eye, a unit. */
    private Vec3 fallStart = Vec3.ZERO, way = Vec3.ZERO;
    /** The way it will fall, a unit: its tail is drawn behind it along that. */
    private Vec3 falling = Vec3.ZERO;

    FarMeteor(EggCalendar calendar) {
        this.calendar = calendar;
    }

    @Override
    public int number() {
        return NUMBER;
    }

    @Override
    public boolean busy() {
        return path != null || fireball.busy();
    }

    /** Where it is: coming near, falling, or where it burst. */
    @Override
    public @Nullable Vec3 position() {
        return approaching() ? at(age) : fireball.position();
    }

    /** For the game tests: whether it is still coming near, before its fall. */
    public boolean approaching() {
        return path != null;
    }

    /** For the game tests: whether it has burst. */
    public boolean burst() {
        return fireball.burst();
    }

    /** For the game tests: how far it has come, from 0 to 1. */
    public double progress() {
        return approaching() ? age / (double) approach : 1;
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
        path = chosen;
        fallStart = chosen.before(chosen.fall());
        falling = chosen.velocity().normalize();
        way = fallStart.subtract(self.getEyePosition()).normalize().reverse();
        approach = called ? APPROACH_CALLED : APPROACH;
        age = 0;
        if (!called) calendar.shown(NUMBER);
        this.called = called;
        level = current;
        Vec3 first = at(0);
        EggLog.came(NUMBER, first.x, first.y, first.z, self, called);
        return true;
    }

    /** Where it is {@code t} ticks into its approach: past where its fall starts, on the line from the eye. */
    private Vec3 at(double t) {
        if (path == null) return Vec3.ZERO;
        double u = Mth.clamp(t / approach, 0, 1);
        // Nearer by about the same share each tick, so that it seems to grow faster and faster; there at the end.
        double off = (FAR + LAST_SHARE) * Math.pow(LAST_SHARE / (FAR + LAST_SHARE), u) - LAST_SHARE;
        return fallStart.subtract(way.scale(Math.max(0, off)));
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
        Fireball.Path chosen = path;
        if (chosen != null && ++age >= approach) {
            // Near: it comes down all at once.
            path = null;
            fireball.start(chosen);
        }
        fireball.tick();
        if (!busy()) clear();
    }

    private void clear() {
        path = null;
        fireball.clear();
        level = null;
    }

    @Override
    public void submit(PoseStack pose, Vec3 camera, Sink collector, float partial) {
        if (approaching()) {
            float u = (float) Mth.clamp((age + partial) / approach, 0, 1);
            Vec3 at = at(age + partial);
            boolean plain = SkyGlow.plain();
            // Pale and small at first, warmer and brighter as it nears, a halo and a tail growing round it.
            float grow = u * u;
            float core = SkyGlow.pixels(Mth.lerp(grow, FIRST, LAST)) / 2, halo = SkyGlow.pixels(HALO * grow) / 2;
            int green = (int) Mth.lerp(grow, 235, 200), blue = (int) Mth.lerp(grow, 255, 120);
            float twinkle = 0.85f + 0.15f * Mth.sin((age + partial) * 0.35f);
            double off = at.distanceTo(camera);
            collector.draw(pose, SkyGlow.type(plain), (p, out) -> {
                if (grow > 0.05f) {
                    for (int k = 1; k <= 6; k++) {
                        // Behind it along the way it will fall, a few degrees long at the end.
                        Vec3 back = at.subtract(falling.scale(off * 0.012 * grow * k));
                        Fireball.light(p, out, camera, back.x, back.y, back.z, core * (1 - k / 7f), 255, (int) (200 - 15 * k),
                                (int) (130 - 15 * k), (int) (150 * grow * (1 - k / 7f)), plain);
                    }
                    Fireball.light(p, out, camera, at.x, at.y, at.z, halo, 255, 190, 110, (int) (70 * grow), plain);
                }
                Fireball.light(p, out, camera, at.x, at.y, at.z, core * twinkle, 255, green, blue, (int) (170 + 85 * grow), plain);
            });
        }
        fireball.submit(pose, camera, collector, partial);
        if (called) {
            Vec3 at = position();
            if (at != null && !approaching()) CalledBeam.submit(pose, camera, collector, at.x, at.y - 40, at.z);
        }
    }
}
