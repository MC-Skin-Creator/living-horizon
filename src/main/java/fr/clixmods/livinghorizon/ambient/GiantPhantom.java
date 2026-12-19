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
 * Easter egg 24: now and then, by day or by night, far off and high, a phantom the size of a
 * cloud flies across the sky and on away from the player, its wings beating, rising and falling a
 * little on its way: it stays in sight a long while, smaller and smaller, and is gone after two
 * minutes, or once it is a speck or lost in the haze. It never comes near: gone if the player
 * comes closer. Only on this screen.
 *
 * <p>It is the game's own phantom, drawn by its renderer, {@link #size} times as big, high above
 * the player, a few tens of degrees over the horizon where it comes. How long it stays in sight
 * depends on how far the land is drawn and clear of fog ({@link Sight#reach}): a minute or two
 * with a far-terrain mod, less without.
 *
 * <p>Secret: nothing a player reads (settings, README, changelog) says what it is.
 */
public final class GiantPhantom implements Egg {
    private static final int NUMBER = 24;
    /** Blocks across from the player it comes at, at least; its share of how far the land is drawn. */
    private static final double MIN = 130, START_SHARE = 0.3, START_MORE = 0.15;
    /**
     * Degrees above the horizon it comes at, seen from the player, at least and the spread;
     * blocks above their eye at least; its share of how far the land is drawn at most, for the fog.
     */
    private static final double ELEVATION = 25, ELEVATION_MORE = 12, ABOVE = 90, HIGHEST = 0.6;
    /** Degrees its way turns out from straight across, away from the player, at least and the spread. */
    private static final double OUTWARD = 10, OUTWARD_MORE = 15;
    /** Times a phantom's size, at least and the spread. */
    private static final double SCALE = 22, SCALE_MORE = 14;
    /**
     * Blocks per tick it flies, per block of how far the land is drawn, and at least and at most:
     * the farther it can be seen, the faster, so that it stays in sight about as long; blocks per tick it climbs.
     */
    private static final double SPEED_SHARE = 0.0025, SPEED_MIN = 0.5, SPEED_MAX = 1.2, CLIMB = 0.08;
    /** Ticks it flies at most: two minutes. */
    private static final int LIFE = 2400;
    /** Blocks across within which the player is too close; how far the land is drawn, at least, for it to come. */
    private static final double NEAR = 100, LEAST = 200;
    /** Rare: about once in an hour of play. */
    private static final int IDLE = 6000, CHANCE = 72000;

    private final EggCalendar calendar;
    private final RandomSource random = RandomSource.create();
    private @Nullable ClientLevel level;
    private @Nullable Phantom phantom;
    private boolean called;
    private int age, idle;
    /** Where its way starts, its heading in radians as the game counts yaw, and its height there. */
    private double scale = 1, fromX, fromZ, heading, height, speed, x, y, z;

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
     * Sets it on its way across the sky and away: by chance anywhere around; or because the
     * player asked ({@code called}: in front of them; called again, it starts over). False if the
     * easter eggs are off or the land is not drawn far enough.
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
        double across = Math.max(Math.max(MIN, NEAR + 20), far * (START_SHARE + random.nextDouble() * START_MORE));
        double look = Math.toRadians(self.getYRot());
        double bearing = called ? look + (random.nextDouble() * 2 - 1) * 0.3 : random.nextDouble() * Math.PI * 2;
        fromX = self.getX() - Math.sin(bearing) * across;
        fromZ = self.getZ() + Math.cos(bearing) * across;
        // Across the view one way or the other, turned out away from the player.
        int side = random.nextBoolean() ? 1 : -1;
        heading = bearing + side * (Math.PI / 2 - Math.toRadians(OUTWARD + random.nextDouble() * OUTWARD_MORE));
        double elevation = Math.toRadians(ELEVATION + random.nextDouble() * ELEVATION_MORE);
        height = self.getEyeY() + Mth.clamp(Math.tan(elevation) * across, ABOVE, far * HIGHEST);
        speed = Mth.clamp(far * SPEED_SHARE, SPEED_MIN, SPEED_MAX);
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
        // Two minutes, a speck, or lost in the haze, which the game lays as a cylinder; never near.
        double across = Math.hypot(x - self.getX(), z - self.getZ());
        if (++age > LIFE || across < NEAR || tiny(self.getEyePosition().distanceTo(new Vec3(x, y, z)))
                || Math.max(across, Math.abs(y - self.getEyeY())) > Sight.reach() * 1.25) {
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
     * On along its way, which bends a little from side to side, climbing slowly and rising and
     * falling a little as it goes. Turned where it flies, its nose up as it rises.
     */
    private void place(Phantom made) {
        double along = age * speed;
        double side = Math.sin(age * 0.003) * 18, rise = Math.sin(age * 0.005) * 10;
        double fx = -Math.sin(heading), fz = Math.cos(heading);
        x = fromX + fx * along + fz * side;
        z = fromZ + fz * along - fx * side;
        y = height + age * CLIMB + rise;
        // Where it flies this tick: on along its way, and the way its bend takes it.
        double drift = Math.cos(age * 0.003) * 18 * 0.003;
        double vx = fx * speed + fz * drift, vz = fz * speed - fx * drift;
        float yaw = (float) Math.toDegrees(Math.atan2(-vx, vz));
        made.setPos(x, y, z);
        made.setYRot(yaw);
        made.yBodyRot = made.yHeadRot = yaw;
        made.setXRot((float) -Math.toDegrees(Math.atan2(CLIMB + Math.cos(age * 0.005) * 10 * 0.005, speed)));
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
