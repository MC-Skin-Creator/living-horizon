package fr.clixmods.livinghorizon.ambient;

import com.mojang.blaze3d.vertex.PoseStack;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.render.Sink;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Easter egg 27: now and then, at night, a burning rock enters the sky somewhere in front of the
 * player: a bright head streaking down at a slant, a glowing tail behind it, until it bursts into
 * a spray of sparks that fade out, far off and high, or much nearer and low over the land. It
 * lasts a few seconds. Only on this screen. See {@link Fireball}.
 *
 * <p>Secret: nothing a player reads (settings, README, changelog) says what it is.
 */
public final class Meteor implements Egg {
    private static final int NUMBER = 27;
    /** Degrees from where the player looks it bursts, by chance and called. */
    private static final double CHANCE_CONE = 45, CALLED_CONE = 12;
    /** Rare: a few nights in many; never in the first minutes of a night. */
    private static final int IDLE = 3000, CHANCE = 30000;

    private final EggCalendar calendar;
    private final RandomSource random = RandomSource.create();
    private final Fireball fireball = new Fireball(random);
    private @Nullable ClientLevel level;
    private boolean called;
    private int idle;

    Meteor(EggCalendar calendar) {
        this.calendar = calendar;
    }

    @Override
    public int number() {
        return NUMBER;
    }

    @Override
    public boolean busy() {
        return fireball.busy();
    }

    /** Where its head is while it falls, where it burst after. */
    @Override
    public @Nullable Vec3 position() {
        return fireball.position();
    }

    /** For the game tests: whether it has burst. */
    public boolean burst() {
        return fireball.burst();
    }

    /**
     * Comes down in front of the player: by chance at night, under an open sky; or because they
     * asked ({@code called}: at any hour, anywhere; called again, it starts over). False if the
     * easter eggs are off.
     */
    @Override
    public boolean summon(ClientLevel current, LocalPlayer self, boolean called) {
        if (!FarConfig.get().easterEggs || current.dimension() != Level.OVERWORLD) return false;
        if (busy() && !called) return true;
        double bearing = Math.toRadians(self.getYRot()) + Math.toRadians((random.nextDouble() * 2 - 1) * (called ? CALLED_CONE : CHANCE_CONE));
        Fireball.Path path = Fireball.burstPoint(self, bearing, random);
        fireball.start(path);
        if (!called) calendar.shown(NUMBER);
        this.called = called;
        level = current;
        Vec3 from = path.before(path.fall());
        EggLog.came(NUMBER, from.x, from.y, from.z, self, called);
        return true;
    }

    @Override
    public void tick(ClientLevel current, LocalPlayer self, boolean enabled, boolean quiet) {
        if (busy() && (!enabled || current != level)) clear();
        if (!enabled) return;
        if (!busy()) {
            // Only at night, and under the sky: no one sees one from a cave.
            boolean night = !current.isBrightOutside();
            if (!night) {
                idle = 0;
                return;
            }
            if (++idle > IDLE && quiet && random.nextInt(CHANCE) == 0
                    && current.canSeeSky(BlockPos.containing(self.getEyePosition()))) {
                idle = 0;
                summon(current, self, false);
            }
            return;
        }
        fireball.tick();
        if (!busy()) clear();
    }

    private void clear() {
        fireball.clear();
        level = null;
    }

    @Override
    public void submit(PoseStack pose, Vec3 camera, Sink collector, float partial) {
        fireball.submit(pose, camera, collector, partial);
        if (called) {
            Vec3 at = position();
            if (at != null) CalledBeam.submit(pose, camera, collector, at.x, at.y - 40, at.z);
        }
    }
}
