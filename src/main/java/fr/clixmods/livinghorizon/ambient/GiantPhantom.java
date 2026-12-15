package fr.clixmods.livinghorizon.ambient;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.render.DepthFar;
import fr.clixmods.livinghorizon.render.Sink;
import fr.clixmods.livinghorizon.track.Puppets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Easter egg 24: now and then, by day or by night, very far off and very high, a phantom the
 * size of a cloud crosses the sky, slowly, from one side of the horizon to the other, its wings
 * beating, rising and falling a little on its way. It stays in sight a long while, then is gone
 * past the far side. It never comes near: gone if the player comes closer. Only on this screen.
 *
 * <p>It is the game's own phantom, drawn by its renderer, {@link #size} times as big, high above
 * the player, a few tens of degrees over the horizon. Its way is a straight line across the land
 * drawn and clear of fog ({@link Sight#reach}), from where the haze ends to where it ends again
 * on the far side, its height included.
 *
 * <p>Secret: nothing a player reads (settings, README, changelog) says what it is.
 */
public final class GiantPhantom implements Egg {
    private static final int NUMBER = 24;
    /** Blocks across from the player the nearest point of its way is, at least and at most; its share of how far the land is drawn. */
    private static final double MIN = 140, MAX = 700, PASS_SHARE = 0.45, PASS_MORE = 0.2;
    /**
     * Degrees above the horizon it flies at its nearest, seen from the player, at least and the
     * spread; blocks above their eye at least; its share of how far the land is drawn at most, for the fog.
     */
    private static final double ELEVATION = 22, ELEVATION_MORE = 14, ABOVE = 90, HIGHEST = 0.8;
    /** Times a phantom's size, at least and the spread. */
    private static final double SCALE = 22, SCALE_MORE = 14;
    /** Blocks per tick it flies, at least; ticks its crossing takes at most, faster on a longer way. */
    private static final double SPEED = 0.45;
    private static final int LONGEST = 3600;
    /** Blocks across within which the player is too close; how far the land is drawn, at least, for it to come. */
    private static final double NEAR = 100, LEAST = 200;
    /** Rare: about once in an hour of play. */
    private static final int IDLE = 6000, CHANCE = 72000;

    private final EggCalendar calendar;
    private final RandomSource random = RandomSource.create();
    private @Nullable ClientLevel level;
    private @Nullable Phantom phantom;
    private boolean called;
    private int age, length, idle;
    /** Where its way starts, its heading in radians as the game counts yaw, its speed and height. */
    private double scale = 1, fromX, fromZ, heading, speed, height, x, y, z;

    GiantPhantom(EggCalendar calendar) {
        this.calendar = calendar;
    }

    @Override
    public int number() {
        return NUMBER;
    }

    @Override
    public boolean busy() {
        return phantom != null;
    }

    @Override
    public @Nullable Vec3 position() {
        return phantom != null ? new Vec3(x, y, z) : null;
    }

    /** For the game tests: times a phantom's size. */
    public double scale() {
        return phantom != null ? scale : 0;
    }

    /** For the game tests: ticks its whole crossing takes. */
    public int crossing() {
        return phantom != null ? length : 0;
    }

    @Override
    public List<? extends Entity> figures() {
        Phantom shown = phantom;
        return shown == null ? List.of() : List.of(shown);
    }

    @Override
    public double size(Entity figure) {
        return scale;
    }

    /**
     * Sets it on its way across the sky, from the haze on one side: by chance its way anywhere
     * around; or because the player asked ({@code called}: across in front of them; called
     * again, it starts over). False if the easter eggs are off or the land is not drawn far enough.
     */
    @Override
    public boolean summon(ClientLevel current, LocalPlayer self, boolean called) {
        if (!FarConfig.get().easterEggs || current.dimension() != Level.OVERWORLD) return false;
        if (busy() && !called) return true;
        clear();
        double far = Sight.reach();
        if (far < LEAST) {
            if (called) EggLog.nowhere(NUMBER);
            return false;
        }
        // Its nearest point, and from there as far as the land is drawn on both sides.
        double pass = Mth.clamp(far * (PASS_SHARE + random.nextDouble() * PASS_MORE), Math.max(MIN, NEAR + 20), MAX);
        double look = Math.toRadians(self.getYRot());
        double bearing = called ? look + (random.nextDouble() * 2 - 1) * 0.3 : random.nextDouble() * Math.PI * 2;
        double mx = self.getX() - Math.sin(bearing) * pass, mz = self.getZ() + Math.cos(bearing) * pass;
        double half = Math.sqrt(Math.max(1, far * far - pass * pass));
        heading = bearing + (random.nextBoolean() ? 1 : -1) * Math.PI / 2;
        fromX = mx + Math.sin(heading) * half;
        fromZ = mz - Math.cos(heading) * half;
        double elevation = Math.toRadians(ELEVATION + random.nextDouble() * ELEVATION_MORE);
        height = self.getEyeY() + Mth.clamp(Math.tan(elevation) * pass, ABOVE, far * HIGHEST);
        speed = Math.max(SPEED, 2 * half / LONGEST);
        length = (int) Math.ceil(2 * half / speed);
        Phantom made = Puppets.create(EntityType.PHANTOM, current);
        if (made == null) return false;
        if (!called) calendar.shown(NUMBER);
        this.called = called;
        level = current;
        phantom = made;
        scale = SCALE + random.nextDouble() * SCALE_MORE;
        age = 0;
        place(made);
        made.setOldPosAndRot();
        made.yBodyRotO = made.yBodyRot;
        made.yHeadRotO = made.yHeadRot;
        EggLog.came(NUMBER, x, y, z, self, called);
        return true;
    }

    @Override
    public void tick(ClientLevel current, LocalPlayer self, boolean enabled, boolean quiet) {
        if (busy() && (!enabled || current != level)) clear();
        if (!enabled) return;
        Phantom made = phantom;
        if (made == null) {
            if (++idle > IDLE && quiet && random.nextInt(CHANCE) == 0) {
                idle = 0;
                summon(current, self, false);
            }
            return;
        }
        // Across to the haze on the far side, or lost in the sky; never near.
        if (++age > length || Math.hypot(x - self.getX(), z - self.getZ()) < NEAR
                || tiny(self.getEyePosition().distanceTo(new Vec3(x, y, z)))) {
            clear();
            return;
        }
        made.setOldPosAndRot();
        made.yBodyRotO = made.yBodyRot;
        made.yHeadRotO = made.yHeadRot;
        place(made);
        made.tickCount++;
    }

    /**
     * On along its way, which bends a little from side to side, rising and falling slowly as it
     * goes. Turned where it flies, its nose up as it rises.
     */
    private void place(Phantom made) {
        double along = age * speed;
        double side = Math.sin(age * 0.003) * 18, rise = Math.sin(age * 0.005) * 10;
        double fx = -Math.sin(heading), fz = Math.cos(heading);
        x = fromX + fx * along + fz * side;
        z = fromZ + fz * along - fx * side;
        y = height + rise;
        // Where it flies this tick: on along its way, and the way its bend takes it.
        double drift = Math.cos(age * 0.003) * 18 * 0.003;
        double vx = fx * speed + fz * drift, vz = fz * speed - fx * drift;
        float yaw = (float) Math.toDegrees(Math.atan2(-vx, vz));
        made.setPos(x, y, z);
        made.setYRot(yaw);
        made.yBodyRot = made.yHeadRot = yaw;
        made.setXRot((float) -Math.toDegrees(Math.atan2(Math.cos(age * 0.005) * 10 * 0.005, speed)));
    }

    /** Its wings, some two phantoms across, under two pixels: lost in the sky. */
    private boolean tiny(double distance) {
        return 2.0 * scale / distance * DepthFar.pixelsPerRadian(Minecraft.getInstance()) < 2;
    }

    private void clear() {
        phantom = null;
        level = null;
    }

    /** It is the game's phantom, drawn with the far figures: nothing of its own to draw. */
    @Override
    public void submit(PoseStack pose, Vec3 camera, Sink collector, float partial) {
        Phantom shown = phantom;
        if (shown != null && called) {
            CalledBeam.submit(pose, camera, collector, Mth.lerp(partial, shown.xo, shown.getX()),
                    Mth.lerp(partial, shown.yo, shown.getY()), Mth.lerp(partial, shown.zo, shown.getZ()));
        }
    }
}
