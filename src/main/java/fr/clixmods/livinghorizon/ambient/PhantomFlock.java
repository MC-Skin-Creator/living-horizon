package fr.clixmods.livinghorizon.ambient;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.render.Sink;
import fr.clixmods.livinghorizon.track.Puppets;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Easter egg 25: now and then at night, a flock of phantoms crosses the sky far off, a dozen or
 * so flying together as birds do: one ahead, the others spread behind it, each weaving a little
 * in and out of its place, the whole flock bending its way slowly. It flies over and is gone on
 * the far side. Only on this screen.
 *
 * <p>They are the game's own phantoms, drawn by their renderer, {@link #SCALE} times as big so
 * that they are seen that far, high above the ground under the player.
 *
 * <p>Secret: nothing a player reads (settings, README, changelog) says what it is.
 */
public final class PhantomFlock implements Egg {
    private static final int NUMBER = 25;
    /** Blocks across from the player the middle of its way passes, at least and the spread. */
    private static final double PASS = 120, PASS_MORE = 160;
    /** Blocks above the player's eye it flies, at least and the spread. */
    private static final double ABOVE = 45, ABOVE_MORE = 45;
    /** Phantoms, at least and the spread; times a phantom's size. */
    private static final int LEAST = 8, MORE = 8;
    private static final double SCALE = 3.5;
    /** Blocks per tick the flock flies; radians a tick its way bends at most. */
    private static final double SPEED = 0.6, BEND = 0.0015;
    /** Blocks between two places in the flock, behind and to each side; blocks a phantom weaves about its place. */
    private static final double BEHIND = 5, BESIDE = 4.5, WEAVE = 2.2;
    /** Ticks it flies at most. */
    private static final int LIFE = 2400;
    /** Not too often: a few nights in many. */
    private static final int IDLE = 2400, CHANCE = 24000;

    /** One of the flock: its place in it, and how it weaves about it. */
    private record Member(Phantom phantom, double back, double side, double up, double phase, double rate) {
    }

    private final EggCalendar calendar;
    private final RandomSource random = RandomSource.create();
    private final List<Member> members = new ArrayList<>();
    private @Nullable ClientLevel level;
    private boolean called;
    private int age, idle, length;
    /** Where the one ahead is, and the way it flies, in radians as the game counts yaw. */
    private double x, y, z, heading, bend;

    PhantomFlock(EggCalendar calendar) {
        this.calendar = calendar;
    }

    @Override
    public int number() {
        return NUMBER;
    }

    @Override
    public boolean busy() {
        return !members.isEmpty();
    }

    /** Where the one ahead is. */
    @Override
    public @Nullable Vec3 position() {
        return busy() ? new Vec3(x, y, z) : null;
    }

    @Override
    public List<? extends Entity> figures() {
        List<Phantom> shown = new ArrayList<>(members.size());
        for (Member member : members) shown.add(member.phantom);
        return shown;
    }

    @Override
    public double size(Entity figure) {
        return SCALE;
    }

    /**
     * Sets the flock on its way across the sky: by chance at night, from out of the player's
     * view at one side to the other; or because they asked ({@code called}: across in front of
     * them, at any hour; called again, it starts over). False if the easter eggs are off.
     */
    @Override
    public boolean summon(ClientLevel current, LocalPlayer self, boolean called) {
        if (!FarConfig.get().easterEggs || current.dimension() != Level.OVERWORLD) return false;
        if (busy() && !called) return true;
        clear();
        double reach = Sight.reach();
        double pass = Math.min(PASS + random.nextDouble() * PASS_MORE, reach * 0.6);
        // The middle of its way, in front of the player called, anywhere by chance.
        double look = Math.toRadians(self.getYRot());
        double bearing = called ? look + (random.nextDouble() * 2 - 1) * 0.3 : random.nextDouble() * Math.PI * 2;
        double mx = self.getX() - Math.sin(bearing) * pass, mz = self.getZ() + Math.cos(bearing) * pass;
        // Across, square to the line from the player, starting as far out as the land is drawn.
        int side = random.nextBoolean() ? 1 : -1;
        double way = bearing + side * Math.PI / 2;
        double half = Math.sqrt(Math.max(1, reach * reach - pass * pass)) * 0.9;
        double dx = -Math.sin(way), dz = Math.cos(way);
        x = mx - dx * half;
        z = mz - dz * half;
        y = self.getEyeY() + ABOVE + random.nextDouble() * ABOVE_MORE;
        heading = way;
        bend = (random.nextDouble() * 2 - 1) * BEND;
        length = (int) Math.min(LIFE, 2 * half / SPEED);
        int count = LEAST + random.nextInt(MORE);
        for (int i = 0; i < count; i++) {
            Phantom made = Puppets.create(EntityType.PHANTOM, current);
            if (made == null) {
                clear();
                return false;
            }
            // A wedge: rows behind the one ahead, wider as they go, each a little out of line.
            int row = (int) Math.ceil(Math.sqrt(i + 1)) - 1, inRow = i - row * row;
            double across = (inRow - row) * BESIDE + random.nextGaussian() * 0.8;
            members.add(new Member(made, row * BEHIND + random.nextGaussian() * 1.2, across, random.nextGaussian() * 1.5,
                    random.nextDouble() * Math.PI * 2, 0.03 + random.nextDouble() * 0.03));
            made.tickCount = random.nextInt(100);
        }
        if (!called) calendar.shown(NUMBER);
        this.called = called;
        level = current;
        age = 0;
        place(true);
        EggLog.came(NUMBER, x, y, z, self, called);
        return true;
    }

    @Override
    public void tick(ClientLevel current, LocalPlayer self, boolean enabled, boolean quiet) {
        if (busy() && (!enabled || current != level)) clear();
        if (!enabled) return;
        if (!busy()) {
            if (current.isBrightOutside()) {
                idle = 0;
                return;
            }
            if (++idle > IDLE && quiet && random.nextInt(CHANCE) == 0) {
                idle = 0;
                summon(current, self, false);
            }
            return;
        }
        // Over to the far side, or out past where anything is drawn.
        if (++age > length || Math.hypot(x - self.getX(), z - self.getZ()) > Sight.reach() + 64) {
            clear();
            return;
        }
        heading += bend;
        x += -Math.sin(heading) * SPEED;
        z += Math.cos(heading) * SPEED;
        y += Math.sin(age * 0.01) * 0.05;
        place(false);
    }

    /** Each in its place behind the one ahead, weaving about it, turned along its own way. */
    private void place(boolean first) {
        double fx = -Math.sin(heading), fz = Math.cos(heading), sx = fz, sz = -fx;
        for (Member member : members) {
            Phantom made = member.phantom;
            double t = age * member.rate + member.phase;
            double back = member.back + Math.sin(t * 0.7) * WEAVE * 0.5, beside = member.side + Math.sin(t) * WEAVE;
            double px = x - fx * back + sx * beside, pz = z - fz * back + sz * beside;
            double py = y + member.up + Math.sin(t * 1.3) * WEAVE * 0.6;
            if (!first) {
                made.setOldPosAndRot();
                made.yBodyRotO = made.yBodyRot;
                made.yHeadRotO = made.yHeadRot;
            }
            float yaw = first ? (float) Math.toDegrees(heading)
                    : (float) Math.toDegrees(Math.atan2(-(px - made.getX()), pz - made.getZ()));
            made.setPos(px, py, pz);
            made.setYRot(yaw);
            made.yBodyRot = made.yHeadRot = yaw;
            made.setXRot((float) -Math.toDegrees(Math.atan2(py - made.yo, SPEED)) * (first ? 0 : 1));
            if (first) {
                made.setOldPosAndRot();
                made.yBodyRotO = made.yBodyRot;
                made.yHeadRotO = made.yHeadRot;
            }
            made.tickCount++;
        }
    }

    private void clear() {
        members.clear();
        level = null;
    }

    /** They are the game's phantoms, drawn with the far figures; called, the beam over the one ahead. */
    @Override
    public void submit(PoseStack pose, Vec3 camera, Sink collector, float partial) {
        if (busy() && called) CalledBeam.submit(pose, camera, collector, x, y, z);
    }
}
