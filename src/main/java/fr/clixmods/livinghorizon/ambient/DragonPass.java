package fr.clixmods.livinghorizon.ambient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.render.GhostRenderer;
import fr.clixmods.livinghorizon.render.Sink;
import fr.clixmods.livinghorizon.track.Puppets;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Easter egg 29: now and then, by day or by night, a dark round gate rimmed with violet light
 * opens high in the sky far off; the ender dragon flies out of it, crosses the sky in front of
 * the player, and dives into a second gate opened ahead of it, which closes behind it. Only on
 * this screen.
 *
 * <p>The dragon is the game's own, drawn by its renderer, its wings beating as its own tick
 * beats them ({@link Puppets#flap}). The gates are drawn here, with {@link SkyGlow}.
 *
 * <p>Secret: nothing a player reads (settings, README, changelog) says what it is.
 */
public final class DragonPass implements Egg {
    private static final int NUMBER = 29;
    /** Blocks across from the player the middle of its way passes, at most, and its share of how far the land is drawn. */
    private static final double PASS = 320, PASS_SHARE = 0.5;
    /** Blocks above the player's eye it flies, at least and the spread. */
    private static final double ABOVE = 55, ABOVE_MORE = 40;
    /** Blocks per tick it flies; blocks it weaves up and down, and to the sides. */
    private static final double SPEED = 0.9, WEAVE_UP = 6, WEAVE_SIDE = 10;
    /** Blocks across a gate, open, from its middle. */
    private static final float GATE = 17;
    /** Ticks a gate takes to open and to close; ticks before the dragon reaches the second it starts to open. */
    private static final int OPEN = 50, CLOSE = 45, AHEAD = 90;
    /** Ticks the light flares as the dragon goes through. */
    private static final int FLARE = 14;
    /** Rare: about once in two hours of play. */
    private static final int IDLE = 6000, CHANCE = 120000;

    private final EggCalendar calendar;
    private final RandomSource random = RandomSource.create();
    private @Nullable ClientLevel level;
    private @Nullable EnderDragon dragon;
    private boolean active, called;
    /** Ticks since the first gate began to open; ticks the dragon flies; ticks it came out at, and went in at, -1 until then. */
    private int age, flight, emerged = -1, entered = -1, idle;
    /** The gates' middles, and the way between them. */
    private double ax, ay, az, bx, by, bz, dx, dy, dz, length;

    DragonPass(EggCalendar calendar) {
        this.calendar = calendar;
    }

    @Override
    public int number() {
        return NUMBER;
    }

    @Override
    public boolean busy() {
        return active;
    }

    /** Where the dragon is while it flies; where the first gate is before. */
    @Override
    public @Nullable Vec3 position() {
        if (!active) return null;
        EnderDragon flying = dragon;
        return flying != null ? flying.position() : new Vec3(ax, ay, az);
    }

    /** For the game tests: whether the dragon is out between the gates. */
    public boolean flying() {
        return active && dragon != null;
    }

    /** For the game tests: whether the dragon went through the second gate. */
    public boolean through() {
        return active && entered >= 0;
    }

    @Override
    public List<? extends Entity> figures() {
        EnderDragon flying = dragon;
        return flying == null ? List.of() : List.of(flying);
    }

    /**
     * Opens the first gate: by chance, the way across anywhere around the player; or because
     * they asked ({@code called}: across in front of them; called again, it starts over). False
     * if the easter eggs are off or nothing is far enough.
     */
    @Override
    public boolean summon(ClientLevel current, LocalPlayer self, boolean called) {
        if (!FarConfig.get().easterEggs || current.dimension() != Level.OVERWORLD) return false;
        if (busy() && !called) return true;
        clear();
        double reach = Sight.reach();
        double pass = Math.min(PASS, reach * PASS_SHARE);
        if (pass < 60) {
            if (called) EggLog.nowhere(NUMBER);
            return false;
        }
        double look = Math.toRadians(self.getYRot());
        double bearing = called ? look + (random.nextDouble() * 2 - 1) * 0.25 : random.nextDouble() * Math.PI * 2;
        double mx = self.getX() - Math.sin(bearing) * pass, mz = self.getZ() + Math.cos(bearing) * pass;
        // Across, square to the line from the player; the gates inside the land drawn.
        int side = random.nextBoolean() ? 1 : -1;
        double way = bearing + side * Math.PI / 2, half = Math.min(pass * 1.1, Math.sqrt(reach * reach - pass * pass) * 0.85);
        double wx = -Math.sin(way), wz = Math.cos(way);
        double high = self.getEyeY() + ABOVE + random.nextDouble() * ABOVE_MORE, drop = (random.nextDouble() * 2 - 1) * 25;
        ax = mx - wx * half;
        az = mz - wz * half;
        ay = high + drop;
        bx = mx + wx * half;
        bz = mz + wz * half;
        by = high - drop;
        length = Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
        dx = (bx - ax) / length;
        dy = (by - ay) / length;
        dz = (bz - az) / length;
        if (!called) calendar.shown(NUMBER);
        this.called = called;
        level = current;
        active = true;
        age = 0;
        emerged = entered = -1;
        EggLog.came(NUMBER, ax, ay, az, self, called);
        return true;
    }

    @Override
    public void tick(ClientLevel current, LocalPlayer self, boolean enabled, boolean quiet) {
        if (active && (!enabled || current != level)) clear();
        if (!enabled) return;
        if (!active) {
            if (++idle > IDLE && quiet && random.nextInt(CHANCE) == 0) {
                idle = 0;
                summon(current, self, false);
            }
            return;
        }
        age++;
        if (emerged < 0 && age >= OPEN) {
            // Out of the first gate, once it is open.
            EnderDragon made = Puppets.create(EntityType.ENDER_DRAGON, current);
            if (made == null) {
                clear();
                return;
            }
            dragon = made;
            emerged = age;
            flight = 0;
            fly(made);
            made.setOldPosAndRot();
            Puppets.placed(made);
        }
        EnderDragon flying = dragon;
        if (flying != null) {
            flight++;
            flying.setOldPosAndRot();
            flying.yBodyRotO = flying.yBodyRot;
            flying.yHeadRotO = flying.yHeadRot;
            fly(flying);
            Puppets.flap(flying);
            flying.tickCount++;
            if (flight * SPEED >= length) {
                // Into the second gate: gone.
                dragon = null;
                entered = age;
            }
        }
        if (entered >= 0 && age > entered + FLARE + CLOSE) clear();
    }

    /**
     * Along its way, weaving a little up and down and to the sides, never off it at the gates;
     * turned along where it goes, its yaw behind it as the game's dragon has it.
     */
    private void fly(EnderDragon made) {
        double along = Math.min(length, flight * SPEED), u = along / length, ends = Math.sin(Math.PI * u);
        double sx = dz, sz = -dx;
        double up = Math.sin(u * Math.PI * 3) * WEAVE_UP * ends, beside = Math.sin(u * Math.PI * 2 + 0.7) * WEAVE_SIDE * ends;
        double x = ax + dx * along + sx * beside, y = ay + dy * along + up, z = az + dz * along + sz * beside;
        double mx = x - made.getX(), mz = z - made.getZ();
        float yaw = flight == 0 || mx * mx + mz * mz < 1e-6 ? (float) Math.toDegrees(Math.atan2(-dx, dz))
                : (float) Math.toDegrees(Math.atan2(-mx, mz));
        made.setPos(x, y, z);
        made.setYRot(yaw + 180f);
        made.yBodyRot = made.yHeadRot = yaw + 180f;
    }

    private void clear() {
        active = false;
        dragon = null;
        level = null;
    }

    @Override
    public void submit(PoseStack pose, Vec3 camera, Sink collector, float partial) {
        if (!active) return;
        float t = age + partial;
        // The first opens, stays while the dragon comes out, closes behind it; the second opens ahead of it.
        float first = emerged < 0 ? open(t / OPEN) : 1f - open((t - emerged - 40) / CLOSE);
        int reaches = (int) Math.ceil(length / SPEED);
        float second = entered >= 0 ? 1f - open((t - entered - FLARE) / CLOSE)
                : emerged < 0 ? 0f : open((t - emerged - (reaches - AHEAD)) / (AHEAD - 20f));
        float flareA = emerged < 0 ? 0f : flare(t - emerged), flareB = entered < 0 ? 0f : flare(t - entered);
        boolean plain = SkyGlow.plain();
        collector.draw(pose, SkyGlow.type(plain), (at, out) -> {
            gate(at, out, camera, ax, ay, az, first, flareA, t, plain);
            gate(at, out, camera, bx, by, bz, second, flareB, t, plain);
        });
        GhostRenderer.noteDistance(Math.max(camera.distanceTo(new Vec3(ax, ay, az)), camera.distanceTo(new Vec3(bx, by, bz))) + GATE);
        if (called) {
            Vec3 at = position();
            if (at != null) CalledBeam.submit(pose, camera, collector, at.x, at.y, at.z);
        }
    }

    /** How open a gate is, {@code t} from 0 to 1 of its opening: quick at first, slow at the end. */
    private static float open(float t) {
        float u = Mth.clamp(t, 0f, 1f);
        return 1f - (1f - u) * (1f - u);
    }

    /** The light flaring as the dragon goes through, {@code t} ticks after. */
    private static float flare(float t) {
        return t < 0 || t > FLARE ? 0f : 1f - t / FLARE;
    }

    /**
     * A gate {@code open} of its full size, square to the dragon's way: a disc of the End's dark,
     * a ring of violet light round it, motes of light turning inside.
     */
    private void gate(PoseStack.Pose at, VertexConsumer out, Vec3 camera, double x, double y, double z,
                      float open, float flare, float t, boolean plain) {
        if (open <= 0.01f) return;
        float cx = (float) (x - camera.x), cy = (float) (y - camera.y), cz = (float) (z - camera.z);
        // Two directions across the gate: level and square to the way, and up.
        float ux = (float) dz, uz = (float) -dx;
        float norm = (float) Math.sqrt(ux * ux + uz * uz);
        ux /= norm;
        uz /= norm;
        float r = GATE * open;
        int sides = 32;
        for (int i = 0; i < sides; i++) {
            double a0 = i * Math.PI * 2 / sides, a1 = (i + 1) * Math.PI * 2 / sides;
            float[] p0 = ring(cx, cy, cz, ux, uz, a0, r), p1 = ring(cx, cy, cz, ux, uz, a1, r);
            float[] q0 = ring(cx, cy, cz, ux, uz, a0, r * 1.12f), q1 = ring(cx, cy, cz, ux, uz, a1, r * 1.12f);
            float[] middle = {cx, cy, cz};
            int dark = (int) (40 * flare);
            SkyGlow.quad(at, out, middle, p0, p1, middle, 12 + dark * 3, 4 + dark, 26 + dark * 4, 240, plain);
            SkyGlow.quad(at, out, p0, q0, q1, p1, 190 + (int) (65 * flare), 90 + (int) (150 * flare), 255, 230, plain);
        }
        // Motes of light, turning slowly round its middle.
        float mote = 0.5f + 0.6f * open;
        for (int k = 0; k < 14; k++) {
            double a = k * 2.399 + t * 0.03 * (k % 2 == 0 ? 1 : -1);
            float d = r * (0.15f + 0.8f * ((k * 37 % 14) / 14f));
            float[] p = ring(cx, cy, cz, ux, uz, a, d);
            SkyGlow.cube(at, out, p[0], p[1], p[2], mote, 230, 180, 255, 220, plain);
        }
    }

    /** The point {@code r} out from the gate's middle at angle {@code a} round it. */
    private static float[] ring(float cx, float cy, float cz, float ux, float uz, double a, float r) {
        float c = (float) Math.cos(a) * r, s = (float) Math.sin(a) * r;
        return new float[]{cx + ux * c, cy + s, cz + uz * c};
    }
}
