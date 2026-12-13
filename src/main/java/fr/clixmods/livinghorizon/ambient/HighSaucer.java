package fr.clixmods.livinghorizon.ambient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.render.DepthFar;
import fr.clixmods.livinghorizon.compat.shader.ShaderPacks;
import fr.clixmods.livinghorizon.render.Sink;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Easter egg 22: every other night, a while after dusk, the saucer of easter egg 1 comes to a stop
 * somewhere very high in the sky, far off, and stays there, still, a small light glowing under
 * it, until dawn, when it is off. Anywhere around: only a player who looks up the right way,
 * or sweeps the sky with a spyglass, sees it. Only on this screen.
 *
 * <p>It is above the highest block the world can hold, so never in the ground, and no farther
 * across than the terrain is drawn and clear of fog ({@link Sight#reach}). Its light stays a few
 * pixels across however far it is. The {@link EggCalendar} does not pace it ({@link #paced}) and
 * it is never {@link #busy}: it neither waits for the other easter eggs nor holds them back.
 *
 * <p>Secret: nothing a player reads (settings, README, changelog) says what it is.
 */
public final class HighSaucer implements Egg {
    /** Blocks across from the player it stops at, at least and at most, inside the clear terrain. */
    private static final double MIN = 250, MAX = 1200;
    /** Blocks above the highest block the world can hold it hovers at, at least, and the spread above that. */
    private static final double ABOVE_TOP = 30, HIGHER = 120;
    /** Ticks of night before it comes, at least and the spread after that. */
    private static final int EARLIEST = 200, SPREAD = 2400;
    /** Ticks it takes to come to a stop; ticks a show called by day lasts before it is off. */
    private static final int ARRIVE = 200, CALLED_STAY = 2400;
    /** Away at dawn: blocks per tick it gains, up to its speed; blocks it climbs for each it goes out. */
    private static final double AWAY_GAIN = 0.03, AWAY_SPEED = 6, AWAY_RISE = 0.6;
    private static final int AWAY_LONGEST = 3000;
    /**
     * Blocks from the camera it is drawn at, smaller in proportion, the same on screen: out there the
     * game's fog would paint it the colour of the night sky. Whatever stands between is looked for
     * once a second instead ({@link Sight}), as the depth would not hide it.
     */
    private static final double DRAWN_AT = 24;
    /** Ticks between two looks for what stands between it and the player. */
    private static final int LOOK_EVERY = 20;
    //? if >=1.21.11
    private static final RenderType PLAIN = RenderTypes.debugQuads();
    /** Pixels across its light stays at least, its core and its halo; blocks across them up close. */
    private static final float CORE_PIXELS = 3.5f, HALO_PIXELS = 9f, CORE = 1.4f, HALO = 5f;

    private final RandomSource random = RandomSource.create();
    private @Nullable ClientLevel level;
    private boolean active, leaving, called;
    /** The night it came last, counted as the calendar counts days: once a night. */
    private int played = Integer.MIN_VALUE;
    /** For the game tests: it comes tonight, whichever night this is. */
    private boolean anyNight;
    /** Ticks of night left before it comes; -1 until drawn for this night. */
    private int wait = -1;
    /** Ticks since it came; ticks since it left. */
    private int age, away;
    private final EggCalendar calendar;
    /** Where it stops; where it came from; its way off at dawn. */
    private double stopX, stopY, stopZ, fromX, fromY, fromZ, awayX, awayZ, out, speed;
    private double x, y, z, xo, yo, zo;
    private float spin, spinO, tilt, tiltO, heading;
    /** Nothing stands between it and the player, as last looked; counts the looks, so that a late answer is dropped. */
    private volatile boolean clear = true;
    private final AtomicInteger looks = new AtomicInteger();

    HighSaucer(EggCalendar calendar) {
        this.calendar = calendar;
    }

    @Override
    public int number() {
        return 22;
    }

    /** It comes every other night, whatever the others do. */
    @Override
    public boolean paced() {
        return false;
    }

    /** Never: it holds no other easter egg back. */
    @Override
    public boolean busy() {
        return false;
    }

    /** Where it hovers, while it is there. */
    @Override
    public @Nullable Vec3 position() {
        return active ? new Vec3(x, y, z) : null;
    }

    /** For the game tests: whether it is off, on its way away. */
    public boolean leaving() {
        return active && leaving;
    }

    /** For the game tests: it comes in a second tonight, if it has not come yet, whichever night this is. */
    public void soon() {
        wait = 20;
        anyNight = true;
    }

    /**
     * Comes to a stop high in the sky: by chance, anywhere around; or because the player asked
     * ({@code called}: in front of them, at any hour; called again, it starts over). False if
     * the easter eggs are off.
     */
    @Override
    public boolean summon(ClientLevel current, LocalPlayer self, boolean called) {
        if (!FarConfig.get().easterEggs || current.dimension() != Level.OVERWORLD) return false;
        if (active && !called) return true;
        double far = Math.min(MAX, Sight.reach()), close = Math.min(MIN, far * 0.5);
        double angle = called ? Math.toRadians(self.getYRot()) + random.nextGaussian() * 0.1 : random.nextDouble() * Math.PI * 2;
        double across = close + random.nextDouble() * (far - close);
        stopX = self.getX() - Math.sin(angle) * across;
        stopZ = self.getZ() + Math.cos(angle) * across;
        // Above anything the world can hold: never in the ground, nor in a mountain.
        stopY = current.getMinY() + current.getHeight() + ABOVE_TOP + random.nextDouble() * HIGHER;
        // In from farther out, higher still, along the same way.
        double in = random.nextDouble() * Math.PI * 2;
        fromX = stopX + Math.sin(in) * 300;
        fromZ = stopZ + Math.cos(in) * 300;
        fromY = stopY + 120;
        x = xo = fromX;
        y = yo = fromY;
        z = zo = fromZ;
        heading = (float) Math.toDegrees(Math.atan2(-(stopX - fromX), stopZ - fromZ));
        tilt = tiltO = 12f;
        spin = spinO = 0f;
        age = 0;
        out = speed = 0;
        leaving = false;
        this.called = called;
        level = current;
        active = true;
        EggLog.came(22, stopX, stopY, stopZ, self, called);
        return true;
    }

    @Override
    public void tick(ClientLevel current, LocalPlayer self, boolean enabled, boolean quiet) {
        if (active && (!enabled || current != level)) clear();
        if (!enabled) return;
        boolean night = !current.isBrightOutside();
        if (!active) {
            // Once a night, a while after dusk: whatever the other easter eggs do, so not {@code quiet}.
            // One night in two: those of an even count of days, the same whenever the game is opened again.
            if (!night || played == calendar.days() || !anyNight && calendar.days() % 2 != 0) {
                wait = -1;
                return;
            }
            if (wait < 0) wait = EARLIEST + random.nextInt(SPREAD);
            if (--wait > 0) return;
            wait = -1;
            played = calendar.days();
            anyNight = false;
            summon(current, self, false);
            return;
        }
        age++;
        if (age % LOOK_EVERY == 1) look(current, self);
        xo = x;
        yo = y;
        zo = z;
        spinO = spin;
        tiltO = tilt;
        spin += 1.5f;
        if (!leaving && !night && (!called || age > CALLED_STAY)) {
            // Dawn, or a show called by day over: off another way.
            leaving = true;
            double way = random.nextDouble() * Math.PI * 2;
            awayX = Math.sin(way);
            awayZ = Math.cos(way);
            heading = (float) Math.toDegrees(Math.atan2(-awayX, awayZ));
            out = speed = 0;
            away = 0;
            stopX = x;
            stopY = y;
            stopZ = z;
        }
        if (leaving) {
            speed = Math.min(AWAY_SPEED, speed + AWAY_GAIN);
            out += speed;
            x = stopX + awayX * out;
            z = stopZ + awayZ * out;
            y = stopY + out * AWAY_RISE;
            tilt = Math.min(20f, tilt + 0.3f);
            if (Ufo.tiny(self.getEyePosition().distanceTo(new Vec3(x, y, z))) || ++away > AWAY_LONGEST) clear();
            return;
        }
        if (age <= ARRIVE) {
            // Gliding in, slowing to a stop.
            double t = age / (double) ARRIVE, ease = 1 - Math.pow(1 - t, 3);
            x = Mth.lerp(ease, fromX, stopX);
            y = Mth.lerp(ease, fromY, stopY);
            z = Mth.lerp(ease, fromZ, stopZ);
            tilt = (float) (12 * (1 - ease));
        } else {
            // Still, but for a slow sway.
            x = stopX;
            y = stopY + 0.6 * Math.sin(age * 0.03);
            z = stopZ;
            tilt = 0f;
        }
    }

    /** Whether anything, in the loaded blocks or the far world, stands between it and the player's eye. */
    private void look(ClientLevel current, LocalPlayer self) {
        int mine = looks.incrementAndGet();
        Sight.of(current, self, self.getEyePosition(), new double[]{x}, new double[]{y}, new double[]{z})
                .thenAccept(seen -> {
                    if (looks.get() == mine) clear = seen[0];
                });
    }

    /** For the game tests: whether it is drawn, nothing standing between. */
    public boolean inSight() {
        return active && clear;
    }

    private void clear() {
        looks.incrementAndGet();
        clear = true;
        active = leaving = false;
        level = null;
    }

    @Override
    public void submit(PoseStack pose, Vec3 camera, Sink collector, float partial) {
        if (!active || !clear) return;
        Minecraft minecraft = Minecraft.getInstance();
        double px = Mth.lerp(partial, xo, x) - camera.x;
        double py = Mth.lerp(partial, yo, y) - camera.y;
        double pz = Mth.lerp(partial, zo, z) - camera.z;
        double distance = Math.sqrt(px * px + py * py + pz * pz);
        double perPixel = 1.0 / DepthFar.pixelsPerRadian(minecraft);
        float pull = distance > DRAWN_AT ? (float) (DRAWN_AT / distance) : 1f;
        float spinNow = Mth.lerp(partial, spinO, spin), tiltNow = Mth.lerp(partial, tiltO, tilt);
        pose.pushPose();
        pose.translate((float) (px * pull), (float) (py * pull), (float) (pz * pull));
        pose.scale(pull, pull, pull);
        Ufo.saucer(pose, collector, heading, tiltNow, spinNow, (age / 12) % 3);
        // Its light, under the hatch: never smaller than a few pixels, so that it is seen from afar.
        float core = (float) Math.max(CORE, distance * CORE_PIXELS * perPixel);
        float halo = (float) Math.max(HALO, distance * HALO_PIXELS * perPixel);
        float pulse = 0.75f + 0.25f * (float) Math.sin((age + partial) * 0.08);
        pose.translate(0f, -2.4f, 0f);
        boolean plain = plain();
        collector.draw(pose, plain ? lightType() : Ufo.GLOW, (at, out) -> light(at, out, core, halo, pulse, plain));
        pose.popPose();
        if (called) CalledBeam.submit(pose, camera, collector, px + camera.x, py + camera.y, pz + camera.z);
    }

    /**
     * Whether its light is drawn as the game's debug quads, never fogged, which the night's fog
     * would dim to a speck of the sky's colour: from 1.21.11, without a shader pack (Iris gives
     * them no program of the pack, as {@code DistancePreview} found). The glowing type otherwise.
     */
    private static boolean plain() {
        //? if >=1.21.11 {
        return !ShaderPacks.packPrograms();
        //?} else {
        /*return false;
        *///?}
    }

    private static RenderType lightType() {
        //? if >=1.21.11 {
        return PLAIN;
        //?} else {
        /*return Ufo.GLOW;
        *///?}
    }

    /** A pale green light: a bright core in a faint halo, both glowing. */
    private static void light(PoseStack.Pose at, VertexConsumer out, float core, float halo, float pulse, boolean plain) {
        cube(at, out, core / 2, 215, 255, 225, Math.round(235 * pulse), plain);
        cube(at, out, halo / 2, 150, 255, 180, Math.round(55 * pulse), plain);
    }

    /** A cube {@code r} from its middle to each face, glowing; a position and a colour only when {@code plain}. */
    private static void cube(PoseStack.Pose at, VertexConsumer out, float r, int red, int green, int blue, int alpha, boolean plain) {
        if (!plain) {
            Ufo.box(at, out, -r, -r, -r, r, r, r, red, green, blue, alpha, Ufo.BRIGHT);
            return;
        }
        // The six faces, each corner once; no face is culled.
        float[][] faces = {
                {-r, r, -r, -r, r, r, r, r, r, r, r, -r}, {-r, -r, -r, r, -r, -r, r, -r, r, -r, -r, r},
                {-r, -r, -r, -r, r, -r, r, r, -r, r, -r, -r}, {-r, -r, r, r, -r, r, r, r, r, -r, r, r},
                {-r, -r, -r, -r, -r, r, -r, r, r, -r, r, -r}, {r, -r, -r, r, r, -r, r, r, r, r, -r, r}};
        for (float[] f : faces) {
            for (int k = 0; k < 12; k += 3) out.addVertex(at, f[k], f[k + 1], f[k + 2]).setColor(red, green, blue, alpha);
        }
    }
}
