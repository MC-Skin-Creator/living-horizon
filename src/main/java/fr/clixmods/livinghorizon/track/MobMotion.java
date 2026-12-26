package fr.clixmods.livinghorizon.track;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.compat.mob.MobCompats;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Plays a remembered mob's animation in a loop: the one {@link MobPaths} chose from the
 * blocks around it, out of {@link MobAnimations}. Nothing is decided here; where the mob
 * is, which way it faces, whether it walks or grazes all come from the animation and the
 * clock. Every mob starts its loop at its own moment, drawn from its UUID, so a herd
 * does not move as one.
 *
 * <p>The one thing added to the animation: the mob never jumps. When where it should be
 * changes at once - the server's shared position moved it, or the real mob is sent again and the copy
 * hands over to it - it walks there in a straight line instead. And as the player comes
 * near enough for the real mob to be sent, the copy is called back to the spot where the
 * real one was last seen, so that the hand-over has little left to walk.
 *
 * <p>A mob the single player server still moves ({@link ServerMobs}) plays no animation: it
 * walks where the server has it, at the server's pace, and faces the way the real one faces.
 *
 * <p>Walks, or hops: a slime, a magma cube or a rabbit covers the same way in hops, as its
 * kind does ({@link MobGait}), and waits on the ground between two. A phantom or a ghast
 * flies instead, along its {@link MobFlight}, facing and tilted the way it goes.
 *
 * <p>Headings here are the way the mob faces. The ender dragon's yaw points behind it, so
 * what is read from its yaw and written into it is turned round ({@link MobGait#backwards}).
 */
final class MobMotion {
    /** Degrees a body turns in a tick, at most. */
    private static final float TURN = 18f;
    /** No room to walk: a slow turn on the spot every so many ticks. */
    private static final int TURN_ROUND = 300;
    /** Blocks a tick a flyer covers at most catching up with its flight, and at least. */
    private static final double FLY_FAST = 1.2, FLY_SLOW = 0.7;
    /** Blocks from its real mob past which a copy faces the way it walks, not the way the real one does. */
    private static final double FAR_BEHIND = 1.5;
    /** Degrees a flyer tilts at most, nose up or down. */
    private static final float TILT = 35f;

    private final long seed;
    private final @Nullable MobFlight flight;
    /** Where its flight has it at this tick and the next, from its spot: scratch, on the game's thread. */
    private final double[] flyNow = new double[3], flyNext = new double[3];
    private double x, y, z;
    private float body, head, pitch;
    private boolean placed;
    private MobPaths.@Nullable Choice playing;
    private int started;
    /** Ticks spent still ({@code tiny}): its animation's clock stops meanwhile, and goes on from there after. */
    private int held;
    /** Still and nothing of it changed this tick: until something moves it, {@link #rest} may stand for a tick. */
    private boolean settled;
    private int following;
    /** Started where another copy stood ({@link #takeOver}): it walks to its own place, at its kind's pace. */
    private boolean arriving;
    /** The copy stood on its real mob at the end of the last tick of {@link #follow}. */
    private boolean joined;
    /** How many times its pace it goes to its real mob this tick: 1 but in {@link #follow}. */
    private double hurrying = 1;
    /** Where the server last had a mob it moves, and how fast to walk to reach it by the next answer. */
    private double aimX = Double.NaN, aimZ = Double.NaN, pace;
    private @Nullable MobGait gait;
    /** Degrees from the way it faces to its yaw: 180 for the dragon, 0 for any other. */
    private float backwards;
    /** Ticks since it left the ground in a hop, -1 on the ground. */
    private int air = -1;
    /** Ticks still to wait before the next hop, and hops made so far. */
    private int rest, hops;
    /** Blocks a tick in this hop, and above the ground at this tick. */
    private double hopPace, lift;
    private boolean tookOff, landed, climbing;
    /**
     * The copy {@link #rest} last caught up, by its id, and how fast its legs go: a baby's
     * faster. Read once per copy, not from its synched data again and again.
     */
    private int restedId = Integer.MIN_VALUE;
    private float restedScale;

    /** {@code flight}: how it flies, null for a mob that walks, hops or swims. */
    MobMotion(long seed, @Nullable MobFlight flight) {
        this.seed = seed;
        this.flight = flight;
    }

    /** Where the puppet is drawn: where the animation took it, not where it was remembered. */
    boolean placed() {
        return placed;
    }

    /** Still, where its animation had it, with nothing left to walk or turn: see {@link #rest}. */
    boolean settled() {
        return settled;
    }

    /** Whether it is {@link #settled}, told to the remembered mob too, which the tick reads without coming here. */
    private void settle(MobMemory.Remembered mob, boolean now) {
        settled = now;
        mob.settled = now;
    }

    /**
     * {@code ticks} ticks of a {@link #settled} mob, in place of {@link #tick}: it stays as it is,
     * and its clocks go on. Its idle movements are played at tickCount plus the frame's part of
     * a tick, and its legs at their speed: left alone, both would run a tick's worth and snap
     * back. The ticks it rested untouched are made up all at once, before anything reads it
     * ({@code MobMemory.catchUp}): it stands where it stood, so only its clocks move.
     */
    /**
     * How fast its legs swing for a stride: three times for a baby. Read once per copy: asked every
     * tick of thousands of copies, the synched age behind {@code isBaby} was a tenth of their tick.
     */
    private float legScale(LivingEntity puppet) {
        if (puppet.getId() != restedId) {
            restedId = puppet.getId();
            restedScale = puppet.isBaby() ? 3f : 1f;
        }
        return restedScale;
    }

    /**
     * How far two points are apart across the ground. Not {@code Math.hypot}, whose care for
     * overflow no distance in a world needs: it was a tenth of the copies' tick.
     */
    private static double flat(double dx, double dz) {
        return Math.sqrt(dx * dx + dz * dz);
    }

    void rest(LivingEntity puppet, int ticks) {
        if (ticks <= 0) return;
        held += ticks;
        puppet.setOldPosAndRot();
        puppet.setDeltaMovement(Vec3.ZERO);
        puppet.yBodyRotO = puppet.yBodyRot;
        puppet.yHeadRotO = puppet.yHeadRot;
        float scale = legScale(puppet);
        // The legs slow down by 0.6 a tick: past a few dozen ticks they stand still for good, and
        // one step says all the others would (their last speed is then 0 too).
        int steps = puppet.walkAnimation.speed() == 0f ? 1 : Math.min(ticks, 64);
        for (int i = steps; i > 0; i--) Puppets.walk(puppet, 0f, 0.4f, scale);
        puppet.tickCount += ticks;
        MobCompats.animate(puppet, false);
    }

    double x() {
        return x;
    }

    double y() {
        return y;
    }

    double z() {
        return z;
    }

    /**
     * Straight to where the server has a mob it moves, unseen: a copy not drawn for a while
     * (frozen, with {@link fr.clixmods.livinghorizon.FarConfig#optFreezeHidden}) is where it
     * should be when it shows again, instead of running there.
     */
    void jump(LivingEntity puppet, MobMemory.Remembered mob) {
        settle(mob, false);
        fit(puppet);
        place(mob.x, mob.y, mob.z, mob.yaw, Float.isNaN(mob.head) ? mob.yaw : mob.head);
        stand(puppet);
    }

    /** Drawn where it was just put, as if it had stood there: no step from where it was before. */
    private void stand(LivingEntity puppet) {
        air = -1;
        lift = 0;
        apply(puppet, 0);
        puppet.setOldPosAndRot();
        puppet.setDeltaMovement(Vec3.ZERO);
        puppet.yBodyRotO = body + backwards;
        puppet.yHeadRotO = head + backwards;
        MobGait.moved(puppet);
    }

    /**
     * A copy put where another one of its kind stands, turned as it is, to walk from there to its
     * own place: a guessed mob that turns out to be this one ({@link GuessMeeting}).
     */
    void takeOver(LivingEntity puppet, MobMemory.Remembered mob, MobMotion other, LivingEntity from) {
        settle(mob, false);
        fit(puppet);
        start(from);
        pitch = other.pitch;
        arriving = true;
        stand(puppet);
    }

    /**
     * From where the copy is drawn, at first where its mob was last seen: the single player server may
     * have said since that the mob is farther on, and the copy leapt there at its first tick.
     */
    private void start(LivingEntity puppet) {
        place(puppet.getX(), puppet.getY(), puppet.getZ(), puppet.yBodyRot, puppet.yHeadRot);
    }

    private void place(double x, double y, double z, float bodyYaw, float headYaw) {
        this.x = x;
        this.y = y;
        this.z = z;
        body = faces(bodyYaw);
        head = faces(headYaw);
        placed = true;
    }

    /** What it is drawn as, read once from its first puppet: how it moves and how its yaw is turned. */
    private void fit(LivingEntity puppet) {
        if (gait != null) return;
        gait = MobGait.of(puppet);
        backwards = MobGait.backwards(puppet);
    }

    /** The way a mob faces, from its yaw. */
    private float faces(float yaw) {
        return yaw - backwards;
    }

    /**
     * Held where it stands and turned by something else this tick (easter egg 15, {@link
     * fr.clixmods.livinghorizon.ambient.Herd}): its animation goes on from there once let go,
     * walking and turning to where its loop has got to rather than jumping.
     */
    void held(LivingEntity puppet) {
        fit(puppet);
        start(puppet);
        pitch = puppet.getXRot();
        air = -1;
        lift = 0;
        climbing = false;
    }

    /**
     * How much a mob is called back to its spot, from 0 (far: it plays its animation) to 1
     * (about to be handed over to the real one: it stands where the real one was last seen).
     * Full from a few blocks inside the distance the server starts sending it, nil forty beyond.
     */
    static float home(double distance, double handover) {
        double t = Mth.clamp((handover + 48 - distance) / 40, 0, 1);
        return (float) (t * t * (3 - 2 * t));
    }

    /** How far the head is turned from the body at a tick: a glance, a pause, another glance. */
    static float glance(long seed, int tick) {
        int k = Math.floorDiv(tick, 70);
        float u = Mth.clamp((tick - k * 70) / 20f, 0f, 1f);
        u = u * u * (3 - 2 * u);
        return Mth.lerp(u, look(seed, k - 1), look(seed, k));
    }

    private static float look(long seed, int k) {
        return (Math.floorMod(mix(seed, k), 101L) - 50) * 0.9f;
    }

    /** A well-mixed number from a mob's seed and a counter: the same inputs, the same number. */
    static long mix(long seed, long counter) {
        long z = seed + counter * 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    /**
     * One tick of its animation. {@code choice} is null until the ground around it is
     * read; {@code roam} is off for the mobs shown standing still; {@code tiny} means too
     * small or too far for its animation to be played: it stands where its animation had it
     * and goes on from there once played again (a flyer flies on); {@code home} is how much it
     * is called back to its spot ({@link #home}).
     */
    void tick(LivingEntity puppet, MobMemory.Remembered mob, MobPaths.@Nullable Choice choice, int clock, boolean roam,
              boolean tiny, float home) {
        fit(puppet);
        if (!placed) start(puppet);
        following = 0;
        joined = false;
        hurrying = 1;
        settle(mob, false);
        if (flight != null && roam && !mob.simulated) {
            fly(puppet, mob, flight, clock, home);
            return;
        }
        double wasX = x, wasY = y + lift, wasZ = z;
        float wasBody = body, wasHead = head, wasPitch = pitch;
        // Still: it stands where its animation had it, rather than sliding along it with its legs at rest.
        if (tiny) held++;
        int own = clock - held;
        if (choice != playing) {
            // Read again and the same as it plays already: it goes on rather than starting over.
            if (choice == null || playing == null || !choice.same(playing)) started = own;
            playing = choice;
        }
        int offset = (int) Math.floorMod(seed >> 17, 400L);

        // Where the animation has it now.
        double tx = mob.x, tz = mob.z;
        float facing = faces(mob.yaw);
        boolean walking = false, grazing = false;
        boolean followed = mob.simulated;
        MobAnimations.Animation animation = roam && choice != null && !followed ? choice.animation() : null;
        int t = own - started - (int) Math.floorMod(seed, 200L);
        if (animation != null && t >= 0) {
            MobAnimations.Pose pose = animation.sample(t);
            tx += MobAnimations.worldX(pose.x(), pose.z(), choice.angle(), choice.mirror());
            tz += MobAnimations.worldZ(pose.x(), pose.z(), choice.angle(), choice.mirror());
            facing = MobAnimations.yaw(pose.heading(), choice.angle(), choice.mirror());
            walking = pose.walking();
            grazing = pose.grazing() && puppet instanceof Animal;
        } else if (roam && choice != null && !followed) {
            // Nowhere to walk: a slow turn on the spot now and then, a different one each time.
            int round = Math.floorDiv(own + offset, TURN_ROUND);
            facing = faces(mob.yaw) + (Math.floorMod(mix(seed, round), 5L) - 2) * 35f;
        }
        if (home > 0) {
            // Close to the hand-over: back towards the spot where the real one was last seen.
            tx = Mth.lerp(home, tx, mob.x);
            tz = Mth.lerp(home, tz, mob.z);
            if (home >= 1) facing = faces(mob.yaw);
            grazing &= home < 0.01f;
        }

        // On it, or on the way to it in a straight line when it is not one tick away.
        double dx = tx - x, dz = tz - z, d = flat(dx, dz);
        double reach;
        if (followed) {
            if (tx != aimX || tz != aimZ) {
                pace = followPace(d, Double.isNaN(aimX) ? 0 : flat(tx - aimX, tz - aimZ), walkPace(puppet));
                aimX = tx;
                aimZ = tz;
            }
            reach = pace;
        } else {
            aimX = Double.NaN;
            // Close to its place after a walk from another one's: as any copy, from there.
            if (d < 1) arriving = false;
            reach = arriving ? walkPace(puppet) : Math.max(0.2, Math.min(0.5, d / 40));
        }
        double step = gait.hops() ? hop(d, reach) : Math.min(d, reach);
        double fromX = x, fromZ = z;
        // A hopping mob is always a hop or two behind where it should be: only farther is it catching up.
        boolean catching = d > (gait.hops() ? reach + 2 * gait.length : reach);
        if (d > 1e-6) {
            x += dx / d * step;
            z += dz / d * step;
        }
        double ground = choice == null || followed ? Double.NaN : choice.ground().height(x, z);
        if (arriving && d - step > 1) ground = standAt(puppet.level(), x, y, z);
        if (Double.isNaN(ground) || catching && !arriving) ground = d > 1e-6 ? y + (mob.y - y) * Math.min(1, step / d) : mob.y;
        climbing = Math.abs(ground - y) > 0.05;
        // Up a step in a few ticks, like a hop; down the same.
        y += (ground - y) * 0.4;
        if (Math.abs(ground - y) < 0.01) y = ground;
        land(d - step);
        walking |= air >= 0;

        // Walking back to its spot, or on its way somewhere: facing the way it goes. Followed
        // on the server: facing the way the real one faces, which turns where it walks, unless it
        // has a way to walk before it is there.
        boolean going = followed ? d > FAR_BEHIND
                : catching || air >= 0 || (home > 0 && flat(x - fromX, z - fromZ) > 0.02);
        float turnTo = going ? (float) (Mth.atan2(z - fromZ, x - fromX) * Mth.RAD_TO_DEG) - 90f : facing;
        body = Mth.approachDegrees(body, turnTo, walking || going || followed ? TURN : 4f);
        if (followed) {
            head = Mth.approachDegrees(head, Float.isNaN(mob.head) ? body : faces(mob.head), TURN);
        } else {
            float look = grazing ? 0 : glance(seed, own + offset) * (walking || catching ? 0.3f : 1f) * (1 - home);
            head = Mth.approachDegrees(head, body + look, 8f);
        }
        pitch = Mth.lerp(0.15f, pitch, grazing ? 40f : 0f);
        apply(puppet, flat(x - fromX, z - fromZ));
        settle(mob, tiny && !followed && air < 0 && x == wasX && y + lift == wasY && z == wasZ
                && body == wasBody && head == wasHead && Math.abs(pitch - wasPitch) < 0.01f);
    }

    /**
     * One tick of a flyer's flight, {@link MobFlight}: on its path, or on the way to it
     * through the air when it is not there yet (just remembered, or called back to its spot).
     * It faces where it flies and tilts as it climbs or dives.
     */
    private void fly(LivingEntity puppet, MobMemory.Remembered mob, MobFlight flight, int clock, float home) {
        playing = null;
        // Each one at its own point of its flight.
        double t = clock + Math.floorMod(seed >> 17, 4000L);
        flight.at(seed, t, flyNow);
        flight.at(seed, t + 1, flyNext);
        double tx = mob.x + flyNow[0], ty = mob.y + flyNow[1], tz = mob.z + flyNow[2];
        if (home > 0) {
            // Close to the hand-over: back towards the spot where the real one was last seen.
            tx = Mth.lerp(home, tx, mob.x);
            ty = Mth.lerp(home, ty, mob.y);
            tz = Mth.lerp(home, tz, mob.z);
        }
        double dx = tx - x, dy = ty - y, dz = tz - z, d = Math.sqrt(dx * dx + dy * dy + dz * dz);
        // Its flight never goes faster than the slowest of this: on it, it is where it should be every tick.
        double step = Math.min(d, Mth.clamp(d / 10, FLY_SLOW, FLY_FAST));
        double fromX = x, fromY = y, fromZ = z;
        if (d > 1e-6) {
            x += dx / d * step;
            y += dy / d * step;
            z += dz / d * step;
        }
        double mx = x - fromX, my = y - fromY, mz = z - fromZ, across = flat(mx, mz);
        float turnTo, tiltTo;
        if (across > 1e-3) {
            turnTo = (float) (Mth.atan2(mz, mx) * Mth.RAD_TO_DEG) - 90f;
            tiltTo = (float) (Mth.atan2(my, across) * Mth.RAD_TO_DEG);
        } else if (home >= 1) {
            // Waiting at its spot for the real one: turned as it was seen.
            turnTo = faces(mob.yaw);
            tiltTo = 0f;
        } else {
            // Hanging where its flight has it: the way its flight goes on.
            double nx = flyNext[0] - flyNow[0], nz = flyNext[2] - flyNow[2];
            turnTo = flat(nx, nz) > 1e-6 ? (float) (Mth.atan2(nz, nx) * Mth.RAD_TO_DEG) - 90f : body;
            tiltTo = 0f;
        }
        body = Mth.approachDegrees(body, turnTo, TURN);
        head = Mth.approachDegrees(head, body, TURN);
        pitch = Mth.lerp(0.2f, pitch, Mth.clamp(tiltTo, -TILT, TILT));
        air = -1;
        lift = 0;
        climbing = false;
        apply(puppet, Math.sqrt(mx * mx + my * my + mz * mz));
    }

    /**
     * A step of the copy towards its real mob, sent again, as the game would walk it there: at
     * its kind's walking pace ({@link #walkPace}, times {@code joinPace}), or the real one's if faster, {@code hurry}
     * times that while the player is close ({@code joinHurryDistance}); on the blocks under it
     * ({@link #standAt}, unless {@code joinFollowGround} is off); a hopping mob in hops, waiting less between them when hurried. Faster
     * than that, catching up more the farther it was, it slid across the ground with its legs
     * racing. Done once it stood on the real one, facing its way, for a whole tick: gone the tick
     * it arrived, its last step was never seen, and the real one appeared that step ahead.
     */
    boolean follow(LivingEntity puppet, MobMemory.Remembered mob, Entity real, double hurry, FarConfig config) {
        settle(mob, false);
        fit(puppet);
        if (!placed) start(puppet);
        hurrying = hurry;
        double tx = real.getX(), ty = real.getY(), tz = real.getZ();
        double dx = tx - x, dz = tz - z, d = flat(dx, dz);
        double pace = flat(real.getX() - real.xo, real.getZ() - real.zo);
        double reach = Math.max(walkPace(puppet) * config.joinPace / 100.0 * hurry, pace + 0.01);
        double step = gait.hops() ? hop(d, reach) : Math.min(d, reach);
        double fromX = x, fromZ = z;
        if (d > 1e-4) {
            x += dx / d * step;
            z += dz / d * step;
        }
        // On the blocks under it while it walks; on the real one's feet on the last stretch, or
        // where nothing it can stand on is known.
        double ground = config.joinFollowGround && d - step > 1 ? standAt(puppet.level(), x, y, z) : Double.NaN;
        if (Double.isNaN(ground)) ground = d > 1e-4 ? y + (ty - y) * Math.min(1, step / d) : ty;
        climbing = Math.abs(ground - y) > 0.05;
        // Up a step in a few ticks, like a hop; down the same.
        y += (ground - y) * 0.4;
        if (Math.abs(ground - y) < 0.01) y = ground;
        land(d - step);
        float yaw = faces(real instanceof LivingEntity living ? living.yBodyRot : real.getYRot());
        // Facing the way it walks, and the way the real one faces on the last stretch.
        float turnTo = d > FAR_BEHIND ? (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f : yaw;
        body = Mth.approachDegrees(body, turnTo, TURN);
        float headTo = real instanceof LivingEntity living ? faces(living.yHeadRot) : yaw;
        head = Mth.approachDegrees(head, d > FAR_BEHIND ? body : headTo, 10f);
        pitch = Mth.lerp(0.3f, pitch, real.getXRot());
        apply(puppet, flat(x - fromX, z - fromZ));
        boolean there = air < 0 && flat(tx - x, tz - z) < 0.1 && Math.abs(ty - y) < 0.15
                && Math.abs(Mth.wrapDegrees(body - yaw)) < 15;
        boolean stood = joined;
        joined = there;
        // Not there after joinGiveUpSeconds: the real one takes over where the copy got to.
        return stood && there || ++following > Math.max(1, config.joinGiveUpSeconds) * 20;
    }

    /**
     * Blocks a tick a copy goes at, {@code d} blocks from where the single player server has its mob:
     * there by the next answer, but never faster than the real one went since the last one
     * ({@code moved} blocks) and its kind's walk ({@code walk}) together. A copy that strolled off far
     * away, where the server does not move its mob, ran back at ten blocks a second as it did again.
     */
    static double followPace(double d, double moved, double walk) {
        return Mth.clamp(d / ServerMobs.EVERY, 0.02, Math.min(0.5, moved / ServerMobs.EVERY + walk));
    }

    /**
     * Blocks a tick the game walks a mob of this kind at: its input and its push are both its
     * movement speed, and grass keeps about 1.6 times their product (a cow 0.064, about 1.3
     * blocks a second; a wolf 2.9). Kept between a slow amble and a run.
     */
    static double walkPace(LivingEntity puppet) {
        double speed = puppet.getAttributeValue(Attributes.MOVEMENT_SPEED);
        return Mth.clamp(speed * speed * 1.6, 0.04, 0.35);
    }

    /**
     * Where a mob at {@code x, z} stands, from a step above its feet at {@code y} down to a few
     * blocks below: the top of the first block it cannot walk through. Not known (the chunk is
     * not held, only air or water below, a wall taller than a step) gives NaN.
     */
    private static double standAt(Level level, double x, double y, double z) {
        int bx = Mth.floor(x), bz = Mth.floor(z);
        // Asked of the chunk cache: a client's level says it has every chunk.
        if (!level.getChunkSource().hasChunk(bx >> 4, bz >> 4)) return Double.NaN;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int by = Mth.floor(y + STEP_UP); by >= Mth.floor(y) - 4; by--) {
            pos.set(bx, by, bz);
            if (!level.getFluidState(pos).isEmpty()) return Double.NaN;
            VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (shape.isEmpty()) continue;
            double top = by + shape.max(Direction.Axis.Y);
            return top <= y + STEP_UP ? top : Double.NaN;
        }
        return Double.NaN;
    }

    /** How high a mob walks up without a jump: a block, or a slab on a block. */
    private static final double STEP_UP = 1.2;

    private void apply(LivingEntity puppet, double moved) {
        puppet.setOldPosAndRot();
        puppet.yBodyRotO = puppet.yBodyRot;
        puppet.yHeadRotO = puppet.yHeadRot;
        // Where it already stands, the game would only make it the same box again.
        if (puppet.getX() != x || puppet.getY() != y + lift || puppet.getZ() != z) puppet.setPos(x, y + lift, z);
        // The step just taken as its motion, as a mob the server moves has: GeckoLib 4 plays a
        // mob's walk only when it moves, read there, and a copy walking with none slid in its idle.
        puppet.setDeltaMovement(puppet.getX() - puppet.xo, puppet.getY() - puppet.yo, puppet.getZ() - puppet.zo);
        // A mod that chooses its animations in the tick, which a copy never runs.
        MobCompats.animate(puppet, moved > 0.01);
        puppet.setYRot(body + backwards);
        puppet.setXRot(pitch);
        puppet.yBodyRot = body + backwards;
        puppet.yHeadRot = head + backwards;
        // Legs as it moves, even still: moved by the server or walking back to its spot, a mob
        // with its legs at rest slides. Standing, they are at rest anyway.
        Puppets.walk(puppet, (float) Math.min(moved * 4.0, 1.0), 0.4f, legScale(puppet));
        // Every tick, still or not: the game plays idle movements at tickCount plus the frame's
        // part of a tick, and with tickCount stopped they ran a tick's worth and snapped back,
        // twenty times a second.
        puppet.tickCount++;
        if (gait != null) gait.pose(puppet, tookOff, landed, lift > 0 || climbing);
        tookOff = false;
    }

    /**
     * Blocks a hopping mob covers this tick, {@code d} blocks from where it should be, at
     * most {@code reach} a tick were it walking: nothing while it waits on the ground, then a
     * whole hop's worth over the hop's ticks in the air.
     */
    private double hop(double d, double reach) {
        if (air < 0) {
            if (rest > 0) {
                rest--;
                return 0;
            }
            if (d < 0.3) return 0;
            // A hop's length, or more when it has fallen behind and walking would be faster.
            hopPace = Math.min(d, Math.max(gait.length, reach * gait.air)) / gait.air;
            air = 0;
            tookOff = true;
        }
        return Math.min(d, hopPace);
    }

    /** One tick further through a hop, if in one: lands at its end, and waits for the next. */
    private void land(double ahead) {
        landed = false;
        if (air >= 0 && ++air >= gait.air) {
            air = -1;
            landed = true;
            rest = gait.rest(seed, hops++, ahead);
            // Hurrying to its real mob: shorter waits, the same hops.
            if (hurrying > 1) rest = (int) (rest / hurrying);
        }
        lift = air >= 0 ? gait.lift(air) : 0;
    }
}
