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
 * size of a cloud circles slowly in the sky, its wings beating now and then, gliding in between;
 * after a few minutes it climbs away and is gone. It never comes near: gone if the player
 * comes closer. Only on this screen.
 *
 * <p>It is the game's own phantom, drawn by its renderer, {@link #size} times as big, high above
 * the player, a few tens of degrees over the horizon: no farther, its height included, than the
 * terrain is drawn and clear of fog ({@link Sight#reach}).
 *
 * <p>Secret: nothing a player reads (settings, README, changelog) says what it is.
 */
public final class GiantPhantom implements Egg {
    private static final int NUMBER = 24;
    /** Blocks across from the player the middle of its circle is, at least and at most. */
    private static final double MIN = 350, MAX = 1100;
    /** Blocks across its circle, from its middle, at least and the spread. */
    private static final double RADIUS = 50, RADIUS_MORE = 60;
    /**
     * Degrees above the horizon it circles, seen from the player, at least and the spread; blocks
     * above their eye at least; its share of how far the land is drawn at most, for the fog.
     */
    private static final double ELEVATION = 22, ELEVATION_MORE = 16, ABOVE = 90, HIGHEST = 0.8;
    /** Times a phantom's size, at least and the spread. */
    private static final double SCALE = 22, SCALE_MORE = 14;
    /** Blocks per tick it flies; blocks per tick it climbs as it leaves. */
    private static final double SPEED = 0.55, CLIMB = 0.35;
    /** Blocks across within which the player is too close. */
    private static final double NEAR = 160;
    /** Ticks it circles, at least and the spread; the most it may take to leave. */
    private static final int CIRCLE = 2400, CIRCLE_MORE = 2400, LEAVING = 1600;
    /** Rare: about once in an hour of play. */
    private static final int IDLE = 6000, CHANCE = 72000;

    private final EggCalendar calendar;
    private final RandomSource random = RandomSource.create();
    private @Nullable ClientLevel level;
    private @Nullable Phantom phantom;
    private boolean called, leaving;
    private int age, circle, idle, side = 1;
    private double scale = 1, cx, cz, radius, height, angle, x, y, z;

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

    /** For the game tests: whether it climbs away. */
    public boolean leaving() {
        return phantom != null && leaving;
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
     * Comes to circle high and far: by chance anywhere around, out of the player's view; or
     * because they asked ({@code called}: in front of them; called again, it starts over).
     * False if the easter eggs are off or nothing is far enough.
     */
    @Override
    public boolean summon(ClientLevel current, LocalPlayer self, boolean called) {
        if (!FarConfig.get().easterEggs || current.dimension() != Level.OVERWORLD) return false;
        if (busy() && !called) return true;
        clear();
        // No farther than the terrain is drawn and clear of fog, its circle included; never near.
        double far = Math.min(MAX, Sight.reach());
        if (far < NEAR + RADIUS * 2) {
            if (called) EggLog.nowhere(NUMBER);
            return false;
        }
        radius = Math.min(RADIUS + random.nextDouble() * RADIUS_MORE, (far - NEAR) / 2);
        double close = Math.max(NEAR + radius, Math.min(MIN, far * 0.6)), farthest = far - radius;
        double look = Math.toRadians(self.getYRot());
        // By chance, where the player is not looking: it is simply there the next time they turn.
        for (int tries = 0; tries < 16; tries++) {
            double bearing = called ? look + (random.nextDouble() * 2 - 1) * 0.35 : random.nextDouble() * Math.PI * 2;
            double across = close + random.nextDouble() * Math.max(0, farthest - close);
            double elevation = Math.toRadians(ELEVATION + random.nextDouble() * ELEVATION_MORE);
            height = self.getEyeY() + Mth.clamp(Math.tan(elevation) * across, ABOVE, far * HIGHEST);
            cx = self.getX() - Math.sin(bearing) * across;
            cz = self.getZ() + Math.cos(bearing) * across;
            if (called || !Statue.onScreen(self, new Vec3(cx, height, cz))) break;
            if (tries == 15) return false;
        }
        Phantom made = Puppets.create(EntityType.PHANTOM, current);
        if (made == null) return false;
        if (!called) calendar.shown(NUMBER);
        this.called = called;
        level = current;
        phantom = made;
        scale = SCALE + random.nextDouble() * SCALE_MORE;
        side = random.nextBoolean() ? 1 : -1;
        angle = random.nextDouble() * Math.PI * 2;
        age = 0;
        circle = CIRCLE + random.nextInt(CIRCLE_MORE);
        leaving = false;
        place(made, false);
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
        age++;
        if (Math.hypot(x - self.getX(), z - self.getZ()) < NEAR
                || leaving && (age > circle + LEAVING || tiny(self.getEyePosition().distanceTo(new Vec3(x, y, z))))) {
            clear();
            return;
        }
        if (!leaving && age > circle) leaving = true;
        made.setOldPosAndRot();
        made.yBodyRotO = made.yBodyRot;
        made.yHeadRotO = made.yHeadRot;
        place(made, leaving);
        made.tickCount++;
    }

    /**
     * On along its circle, rising and falling a little; leaving, the circle opens out and it
     * climbs. Turned along its way, its nose up as it climbs.
     */
    private void place(Phantom made, boolean away) {
        if (away) {
            radius += SPEED * 0.6;
            height += CLIMB;
        }
        angle += side * SPEED / radius;
        x = cx + Math.cos(angle) * radius;
        z = cz + Math.sin(angle) * radius;
        double sway = Math.sin(age * 0.004) * 12;
        y = height + sway;
        // Along the circle: the way it goes is square to the line from its middle.
        double dx = -Math.sin(angle) * side, dz = Math.cos(angle) * side;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        made.setPos(x, y, z);
        made.setYRot(yaw);
        made.yBodyRot = made.yHeadRot = yaw;
        double rise = away ? CLIMB : Math.cos(age * 0.004) * 12 * 0.004;
        made.setXRot((float) -Math.toDegrees(Math.atan2(rise, SPEED)));
    }

    /** Its wings, some two phantoms across, under two pixels: lost in the sky. */
    private boolean tiny(double distance) {
        return 2.0 * scale / distance * DepthFar.pixelsPerRadian(Minecraft.getInstance()) < 2;
    }

    private void clear() {
        phantom = null;
        level = null;
        leaving = false;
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
