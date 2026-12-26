package fr.clixmods.livinghorizon.ambient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.render.DepthFar;
import fr.clixmods.livinghorizon.render.GhostRenderer;
import fr.clixmods.livinghorizon.render.Sink;
import fr.clixmods.livinghorizon.track.RestingPlayers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/**
 * Easter egg 32: in its season ({@link SleighSeason}), once every night of the game, a sleigh
 * pulled by nine reindeer comes up from the horizon, crosses the sky high in front of the player,
 * its driver waving at them, bells ringing and a trail of gold behind it, and goes down to the
 * other horizon. Only on this screen.
 *
 * <p>Its dates are its own: the {@link EggCalendar} does not pace it ({@link #paced}). It waits
 * for a player who has the sky near them: one deep in a cave as the night falls sees it once out.
 *
 * <p>Secret: nothing a player reads (settings, README, changelog) says what it is.
 */
public final class Sleigh implements Egg {
    /** Half the length of its way, in blocks; blocks a tick it flies. */
    private static final double HALF = 900, SPEED = 1.6;
    /** Blocks across from the player the middle of its way passes, and blocks above their eye: at least, and the spread. */
    private static final double PASS = 70, PASS_MORE = 25, ABOVE = 100, ABOVE_MORE = 15;
    /** The height it stays under, below the clouds, unless the player's eye is above {@link #ALOFT}. */
    private static final double UNDER_CLOUDS = 178, ALOFT = 140;
    /** Blocks it keeps above the ground under its way; blocks between two looks at it. */
    private static final double CLEAR = 30, STEP = 16;
    /** It rises and dips as it goes, each of the train in its turn: blocks, and radians a block. */
    private static final double WAVE = 2.6, WAVES = 0.045;
    /** Blocks over which it grows out of the horizon, and shrinks into it. */
    private static final double GROW = 160;
    /** Degrees it leans towards the player, showing who is aboard. */
    private static final float LEAN = 26f;
    /** Its share of how far the land is clear of fog that it is drawn within, the same on screen from farther. */
    private static final double CLEAR_SHARE = 0.8;
    /** Ticks after dusk before it comes, at least and the spread. */
    private static final int EARLIEST = 100, SPREAD = 700;
    /** The light of the sky at the player's eye from which they are near enough to it to see it pass. */
    private static final int OUTSIDE = 8;
    /** The reindeer: pairs, the blocks between two of them and to the first, how far each is to the side. */
    private static final int PAIRS = 4;
    private static final float FIRST = 3.6f, APART = 2.3f, ASIDE = 0.55f;
    /** The gold it leaves: motes, the blocks between two, before they are gone. */
    private static final int MOTES = 150;
    private static final double MOTE_EVERY = 0.5;
    /** Blocks from the player its bells are heard from, how far off it may be; ticks between two rings. */
    private static final double BELLS_AT = 8, HEARD = 420;
    private static final int RING = 5;
    private final RandomSource random = RandomSource.create();
    private @Nullable ClientLevel level;
    private boolean active, called;
    /** The night it came last: once a night. */
    private long played = SleighSeason.NONE;
    /** For the game tests: it comes whatever the date. */
    private boolean anyDate;
    /** Ticks left before it comes tonight; -1 until drawn. */
    private int wait = -1;
    private int age;
    /** The middle of its way, which way it goes, how high; blocks gone along it, and a tick before. */
    private double x, z, dirX, dirZ, high, gone, goneO;

    @Override
    public int number() {
        return 32;
    }

    /** Its dates are its own. */
    @Override
    public boolean paced() {
        return false;
    }

    @Override
    public boolean busy() {
        return active;
    }

    @Override
    public @Nullable Vec3 position() {
        return active ? at(gone) : null;
    }

    /** For the game tests: it comes in a second, if it has not come tonight, whatever the date. */
    public void soon() {
        wait = 20;
        anyDate = true;
    }

    /**
     * Starts across the sky, the middle of its way in front of the player: by chance, or because
     * they asked ({@code called}: at any date and hour; called again, it starts over). False if
     * the easter eggs are off.
     */
    @Override
    public boolean summon(ClientLevel current, LocalPlayer self, boolean called) {
        if (!FarConfig.get().easterEggs || current.dimension() != Level.OVERWORLD) return false;
        if (active && !called) return true;
        double look = Math.toRadians(self.getYRot()) + random.nextGaussian() * (called ? 0.05 : 0.4);
        double fx = -Math.sin(look), fz = Math.cos(look), pass = PASS + random.nextDouble() * PASS_MORE;
        int side = random.nextBoolean() ? 1 : -1;
        x = self.getX() + fx * pass;
        z = self.getZ() + fz * pass;
        dirX = -fz * side;
        dirZ = fx * side;
        high = self.getEyeY() + ABOVE + random.nextDouble() * ABOVE_MORE;
        if (self.getEyeY() < ALOFT) high = Math.min(high, UNDER_CLOUDS);
        // Over any mountain on its way, as far as the blocks are known here.
        for (double along = 0; along <= HALF * 2; along += STEP) {
            Vec3 at = at(along);
            high = Math.max(high, current.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(at.x), Mth.floor(at.z)) + CLEAR);
        }
        gone = goneO = 0;
        age = 0;
        this.called = called;
        level = current;
        active = true;
        Vec3 middle = at(HALF);
        EggLog.came(32, middle.x, middle.y, middle.z, self, called);
        return true;
    }

    @Override
    public void tick(ClientLevel current, LocalPlayer self, boolean enabled, boolean quiet) {
        if (active && (!enabled || current != level)) clear();
        if (!enabled) return;
        if (!active) {
            waitForNight(current, self);
            return;
        }
        age++;
        goneO = gone;
        gone += SPEED;
        if (gone >= HALF * 2) {
            clear();
            return;
        }
        if (age % RING == 0) ring(current, self);
    }

    /** Every night of its season, once, a while after dusk, as soon as the player is near the sky. */
    private void waitForNight(ClientLevel current, LocalPlayer self) {
        long night = SleighSeason.night(RestingPlayers.dayTime(current));
        if (night == SleighSeason.NONE || night == played || !anyDate && !SleighSeason.on(LocalDate.now())) {
            wait = -1;
            return;
        }
        if (wait < 0) wait = EARLIEST + random.nextInt(SPREAD);
        if (wait > 0) {
            wait--;
            return;
        }
        if (current.getBrightness(LightLayer.SKY, BlockPos.containing(self.getEyePosition())) < OUTSIDE) return;
        if (summon(current, self, false)) {
            played = night;
            wait = -1;
        }
    }

    /** Its bells, from where it is, fainter the farther it is. */
    private void ring(ClientLevel current, LocalPlayer self) {
        Vec3 eye = self.getEyePosition(), way = at(gone).subtract(eye);
        double distance = way.length();
        if (distance > HEARD || distance < 1) return;
        Vec3 from = eye.add(way.scale(BELLS_AT / distance));
        float loud = (float) (0.5 * (1 - distance / HEARD));
        // Two together then one alone, as a harness jingles at a gallop.
        for (int bells = age % (RING * 2) == 0 ? 2 : 1; bells > 0; bells--) {
            current.playLocalSound(from.x, from.y, from.z, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.AMBIENT,
                    loud, 1.6f + random.nextFloat() * 0.4f, false);
        }
    }

    private void clear() {
        active = false;
        level = null;
    }

    /** Where on its way it is after {@code along} blocks. */
    private Vec3 at(double along) {
        return new Vec3(x + dirX * (along - HALF), high + wave(along), z + dirZ * (along - HALF));
    }

    private static double wave(double along) {
        return WAVE * Math.sin(along * WAVES);
    }

    @Override
    public void submit(PoseStack pose, Vec3 camera, Sink collector, float partial) {
        if (!active) return;
        double along = Mth.lerp(partial, goneO, gone);
        Vec3 to = at(along).subtract(camera);
        double distance = to.length();
        // Nearer and smaller in proportion past the clear terrain, the same on screen: never the colour of the fog.
        double reach = Math.min(DepthFar.of(Minecraft.getInstance()) * 0.95, Sight.reach() * CLEAR_SHARE);
        float pull = distance > reach ? (float) (reach / distance) : 1f;
        GhostRenderer.noteDistance(distance * pull + FIRST + APART * PAIRS);
        float grown = (float) Mth.clamp(Math.min(along, HALF * 2 - along) / GROW, 0, 1);
        float t = age + partial;
        // To the player, along +x and +z of a sleigh that faces its way.
        double across = -to.x * dirZ + to.z * dirX, ahead = -to.x * dirX - to.z * dirZ;
        int side = across >= 0 ? 1 : -1;

        pose.pushPose();
        pose.translate((float) (to.x * pull), (float) (to.y * pull), (float) (to.z * pull));
        pose.mulPose(Axis.YP.rotation((float) Math.atan2(dirX, dirZ)));
        pose.scale(pull, pull, pull);
        boolean plain = SkyGlow.plain();
        collector.drawOver(pose, SkyGlow.type(plain), (at, out) -> trail(at, out, along, grown, t, plain));
        pose.scale(grown, grown, grown);
        pose.mulPose(Axis.ZP.rotationDegrees(-side * LEAN));

        pose.pushPose();
        slope(pose, along);
        SleighModel.sleigh(pose, collector, t, side, Mth.clamp((float) Math.toDegrees(Math.atan2(across, ahead)), -80f, 80f), Ufo.BRIGHT);
        pose.popPose();

        float tiedY = SleighModel.TIED_Y, tiedZ = SleighModel.TIED_Z;
        for (int pair = 0; pair <= PAIRS; pair++) {
            // The last alone, in front of them all.
            boolean leads = pair == PAIRS;
            float z = FIRST + pair * APART;
            double there = along + z;
            float y = (float) (wave(there) - wave(along));
            for (int s = -1; s <= 1; s += 2) {
                float aside = s * ASIDE;
                SleighModel.trace(pose, collector, leads ? s * 0.27f : aside, tiedY, tiedZ, y + 1.18f, z, Ufo.BRIGHT);
                if (leads && s > 0) continue;
                pose.pushPose();
                pose.translate(leads ? 0f : aside, y, z);
                slope(pose, there);
                SleighModel.reindeer(pose, collector, t * 0.55f + pair * 0.9f + s * 0.35f, leads, Ufo.BRIGHT);
                pose.popPose();
            }
            tiedY = y + 1.18f;
            tiedZ = z;
        }
        pose.popPose();
        if (called) {
            Vec3 at = to.add(camera);
            CalledBeam.submit(pose, camera, collector, at.x, at.y, at.z);
        }
    }

    /** Turned up or down as its way rises and dips there. */
    private static void slope(PoseStack pose, double along) {
        pose.mulPose(Axis.XP.rotation((float) -Math.atan(WAVE * WAVES * Math.cos(along * WAVES))));
    }

    /** The gold behind it, in blocks from the sleigh: motes that stay where it left them, sink and go out. */
    private static void trail(PoseStack.Pose at, VertexConsumer out, double along, float grown, float t, boolean plain) {
        long newest = (long) Math.floor(along / MOTE_EVERY);
        for (long n = newest; n > newest - MOTES && n >= 0; n--) {
            double left = n * MOTE_EVERY;
            float old = (float) ((along - left) / (MOTES * MOTE_EVERY));
            // Its place round the way, its colour and its twinkle, its own for good.
            float a = scatter(n, 1), b = scatter(n, 2), c = scatter(n, 3);
            float spread = 0.7f + 2.3f * old;
            float px = (a - 0.5f) * 2f * spread, py = (float) (wave(left) - wave(along)) + 0.5f + (b - 0.5f) * spread - 4f * old * old;
            float twinkle = 0.6f + 0.4f * Mth.sin(t * 0.5f + c * 40f);
            float r = grown * (0.2f - 0.13f * old) * (0.6f + 0.7f * c);
            int alpha = Math.round(255 * (1 - old) * twinkle);
            boolean white = c > 0.7f;
            SkyGlow.cube(at, out, px, py, (float) (left - along) - 1.6f, r, 255, white ? 250 : 214, white ? 235 : 110, alpha, plain);
        }
    }

    /** A number from 0 to 1 that is always the same for {@code n} and {@code salt}. */
    private static float scatter(long n, int salt) {
        long h = (n * 0x9E3779B97F4A7C15L) ^ (salt * 0xC2B2AE3D27D4EB4FL);
        h = (h ^ h >>> 31) * 0xBF58476D1CE4E5B9L;
        return ((h ^ h >>> 29) & 0xFFFF) / 65535f;
    }
}
