package fr.clixmods.livinghorizon.ambient;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.render.GhostRenderer;
import fr.clixmods.livinghorizon.render.Sink;
import fr.clixmods.livinghorizon.track.Puppets;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Easter eggs 29 and 30: now and then, by day or by night, a round gate opens high in the sky
 * far off; a creature of another dimension flies out of it, crosses the sky in front of the
 * player, and goes into a second gate opened ahead of it, which closes behind it. Only on this
 * screen. Easter egg 29 is the ender dragon, through gates of the End portal's starry dark;
 * easter egg 30 a ghast, through gates of the Nether portal's swirling violet, framed in obsidian.
 *
 * <p>The creature is the game's own, drawn by its renderer; the dragon's wings beat as its own
 * tick beats them ({@link Puppets#flap}). The gates are drawn here: the End's with the game's End
 * portal shader, the Nether's with the Nether portal's own animated texture.
 *
 * <p>Secret: nothing a player reads (settings, README, changelog) says what it is.
 */
public final class GatePass implements Egg {
    /** What comes through, and the gates it comes through. */
    public enum Kind {
        /** The ender dragon, its yaw behind it as the game has it, through End gates. */
        END(29, 0.9, 17, 180f, 120000),
        /** A ghast, slower, through smaller Nether gates. */
        NETHER(30, 0.45, 11, 0f, 90000);

        final int number;
        /** Blocks per tick it flies; blocks across a gate, open, from its middle. */
        final double speed;
        final float gate;
        /** Degrees from the way it faces to its yaw. */
        final float backwards;
        /** One chance in this many each tick, once idle long enough. */
        final int chance;

        Kind(int number, double speed, float gate, float backwards, int chance) {
            this.number = number;
            this.speed = speed;
            this.gate = gate;
            this.backwards = backwards;
            this.chance = chance;
        }
    }

    /** Blocks across from the player the middle of its way passes, at most, and its share of how far the land is drawn. */
    private static final double PASS = 320, PASS_SHARE = 0.5;
    /** Blocks above the player's eye it flies, at least and the spread. */
    private static final double ABOVE = 55, ABOVE_MORE = 40;
    /** Blocks it weaves up and down, and to the sides. */
    private static final double WEAVE_UP = 6, WEAVE_SIDE = 10;
    /** Ticks a gate takes to open and to close; ticks before the creature reaches the second it starts to open. */
    private static final int OPEN = 50, CLOSE = 45, AHEAD = 90;
    /** Ticks the light flares as the creature goes through. */
    private static final int FLARE = 14;
    /** Ticks idle before it may come. */
    private static final int IDLE = 6000;
    /** The Nether portal's texture: a strip of frames, one a tick. */
    private static final Identifier NETHER_PORTAL = Identifier.fromNamespaceAndPath("minecraft", "textures/block/nether_portal.png");
    private static final int NETHER_FRAMES = 32;
    private static final RenderType NETHER_TYPE = RenderTypes.entityTranslucentEmissive(NETHER_PORTAL);
    /** Blocks across one tile of the Nether portal's texture in a gate. */
    private static final float NETHER_TILE = 2.5f;

    private final EggCalendar calendar;
    private final Kind kind;
    private final RandomSource random = RandomSource.create();
    private @Nullable ClientLevel level;
    private @Nullable LivingEntity creature;
    private boolean active, called;
    /** Ticks since the first gate began to open; ticks the creature flies; ticks it came out at, and went in at, -1 until then. */
    private int age, flight, emerged = -1, entered = -1, idle;
    /** The gates' middles, and the way between them. */
    private double ax, ay, az, bx, by, bz, dx, dy, dz, length;

    GatePass(EggCalendar calendar, Kind kind) {
        this.calendar = calendar;
        this.kind = kind;
    }

    @Override
    public int number() {
        return kind.number;
    }

    @Override
    public boolean busy() {
        return active;
    }

    /** Where the creature is while it flies; where the first gate is before, the second after. */
    @Override
    public @Nullable Vec3 position() {
        if (!active) return null;
        LivingEntity flying = creature;
        if (flying != null) return flying.position();
        return entered >= 0 ? new Vec3(bx, by, bz) : new Vec3(ax, ay, az);
    }

    /** For the game tests: whether the creature is out between the gates. */
    public boolean flying() {
        return active && creature != null;
    }

    /** For the game tests: whether the creature went through the second gate. */
    public boolean through() {
        return active && entered >= 0;
    }

    @Override
    public List<? extends Entity> figures() {
        LivingEntity flying = creature;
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
            if (called) EggLog.nowhere(kind.number);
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
        if (!called) calendar.shown(kind.number);
        this.called = called;
        level = current;
        active = true;
        age = 0;
        emerged = entered = -1;
        EggLog.came(kind.number, ax, ay, az, self, called);
        return true;
    }

    @Override
    public void tick(ClientLevel current, LocalPlayer self, boolean enabled, boolean quiet) {
        if (active && (!enabled || current != level)) clear();
        if (!enabled) return;
        if (!active) {
            if (++idle > IDLE && quiet && random.nextInt(kind.chance) == 0) {
                idle = 0;
                summon(current, self, false);
            }
            return;
        }
        age++;
        if (emerged < 0 && age >= OPEN) {
            // Out of the first gate, once it is open.
            LivingEntity made = kind == Kind.END ? Puppets.create(EntityType.ENDER_DRAGON, current) : Puppets.create(EntityType.GHAST, current);
            if (made == null) {
                clear();
                return;
            }
            creature = made;
            emerged = age;
            flight = 0;
            fly(made);
            made.setOldPosAndRot();
            Puppets.placed(made);
        }
        LivingEntity flying = creature;
        if (flying != null) {
            flight++;
            flying.setOldPosAndRot();
            flying.yBodyRotO = flying.yBodyRot;
            flying.yHeadRotO = flying.yHeadRot;
            fly(flying);
            Puppets.flap(flying);
            flying.tickCount++;
            if (flight * kind.speed >= length) {
                // Into the second gate: gone.
                creature = null;
                entered = age;
            }
        }
        if (entered >= 0 && age > entered + FLARE + CLOSE) clear();
    }

    /**
     * Along its way, weaving a little up and down and to the sides, never off it at the gates;
     * turned along where it goes.
     */
    private void fly(LivingEntity made) {
        double along = Math.min(length, flight * kind.speed), u = along / length, ends = Math.sin(Math.PI * u);
        double sx = dz, sz = -dx;
        double up = Math.sin(u * Math.PI * 3) * WEAVE_UP * ends, beside = Math.sin(u * Math.PI * 2 + 0.7) * WEAVE_SIDE * ends;
        double x = ax + dx * along + sx * beside, y = ay + dy * along + up, z = az + dz * along + sz * beside;
        double mx = x - made.getX(), mz = z - made.getZ();
        float yaw = flight == 0 || mx * mx + mz * mz < 1e-6 ? (float) Math.toDegrees(Math.atan2(-dx, dz))
                : (float) Math.toDegrees(Math.atan2(-mx, mz));
        made.setPos(x, y, z);
        made.setYRot(yaw + kind.backwards);
        made.yBodyRot = made.yHeadRot = yaw + kind.backwards;
    }

    private void clear() {
        active = false;
        creature = null;
        level = null;
    }

    @Override
    public void submit(PoseStack pose, Vec3 camera, Sink collector, float partial) {
        if (!active) return;
        float t = age + partial;
        // The first opens, stays while the creature comes out, closes behind it; the second opens ahead of it.
        float first = emerged < 0 ? open(t / OPEN) : 1f - open((t - emerged - 40) / CLOSE);
        int reaches = (int) Math.ceil(length / kind.speed);
        float second = entered >= 0 ? 1f - open((t - entered - FLARE) / CLOSE)
                : emerged < 0 ? 0f : open((t - emerged - (reaches - AHEAD)) / (AHEAD - 20f));
        float flareA = emerged < 0 ? 0f : flare(t - emerged), flareB = entered < 0 ? 0f : flare(t - entered);
        if (kind == Kind.END) {
            collector.draw(pose, RenderTypes.endPortal(), (at, out) -> {
                endGate(at, out, camera, ax, ay, az, first);
                endGate(at, out, camera, bx, by, bz, second);
            });
        } else {
            int frame = Math.floorMod(age, NETHER_FRAMES);
            collector.draw(pose, NETHER_TYPE, (at, out) -> {
                netherGate(at, out, camera, ax, ay, az, first, frame);
                netherGate(at, out, camera, bx, by, bz, second, frame);
            });
        }
        // A rim of light round each, flaring as the creature goes through.
        boolean plain = SkyGlow.plain();
        collector.draw(pose, SkyGlow.type(plain), (at, out) -> {
            rim(at, out, camera, ax, ay, az, first, flareA, t, plain);
            rim(at, out, camera, bx, by, bz, second, flareB, t, plain);
        });
        GhostRenderer.noteDistance(Math.max(camera.distanceTo(new Vec3(ax, ay, az)), camera.distanceTo(new Vec3(bx, by, bz))) + kind.gate);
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

    /** The light flaring as the creature goes through, {@code t} ticks after. */
    private static float flare(float t) {
        return t < 0 || t > FLARE ? 0f : 1f - t / FLARE;
    }

    /** Two directions across a gate, square to the way: level, and up. The level one, in x and z. */
    private float[] across() {
        float ux = (float) dz, uz = (float) -dx;
        float norm = (float) Math.sqrt(ux * ux + uz * uz);
        return new float[]{ux / norm, uz / norm};
    }

    /** An End gate: a disc of the End portal's starry dark, as the game's shader draws it, seen from both sides. */
    private void endGate(PoseStack.Pose at, VertexConsumer out, Vec3 camera, double x, double y, double z, float open) {
        if (open <= 0.01f) return;
        float cx = (float) (x - camera.x), cy = (float) (y - camera.y), cz = (float) (z - camera.z);
        float[] u = across();
        float r = kind.gate * open;
        int sides = 32;
        for (int i = 0; i < sides; i++) {
            float[] p0 = ring(cx, cy, cz, u[0], u[1], i * Math.PI * 2 / sides, r);
            float[] p1 = ring(cx, cy, cz, u[0], u[1], (i + 1) * Math.PI * 2 / sides, r);
            float[][] corners = {{cx, cy, cz}, p0, p1, {cx, cy, cz}};
            for (int k = 0; k < 4; k++) out.addVertex(at, corners[k][0], corners[k][1], corners[k][2]);
            for (int k = 3; k >= 0; k--) out.addVertex(at, corners[k][0], corners[k][1], corners[k][2]);
        }
    }

    /**
     * A Nether gate: the Nether portal's texture, animated as the game animates it, in tiles
     * across a disc, those inside it whole; seen from both sides.
     */
    private void netherGate(PoseStack.Pose at, VertexConsumer out, Vec3 camera, double x, double y, double z,
                            float open, int frame) {
        if (open <= 0.01f) return;
        float cx = (float) (x - camera.x), cy = (float) (y - camera.y), cz = (float) (z - camera.z);
        float[] u = across();
        float r = kind.gate * open, tile = NETHER_TILE * Math.max(0.3f, open);
        float v0 = frame / (float) NETHER_FRAMES, v1 = (frame + 1) / (float) NETHER_FRAMES;
        int n = (int) Math.ceil(r / tile);
        for (int i = -n; i < n; i++) {
            for (int j = -n; j < n; j++) {
                float a0 = i * tile, a1 = a0 + tile, b0 = j * tile, b1 = b0 + tile;
                // Whole tiles, those whose middle is inside the disc: a gate with the stepped edge of a portal of blocks.
                float ma = (a0 + a1) / 2, mb = (b0 + b1) / 2;
                if (ma * ma + mb * mb > r * r) continue;
                float[][] corners = {
                        {cx + u[0] * a0, cy + b0, cz + u[1] * a0, 0, v1}, {cx + u[0] * a1, cy + b0, cz + u[1] * a1, 1, v1},
                        {cx + u[0] * a1, cy + b1, cz + u[1] * a1, 1, v0}, {cx + u[0] * a0, cy + b1, cz + u[1] * a0, 0, v0}};
                for (int k = 0; k < 4; k++) portalVertex(at, out, corners[k]);
                for (int k = 3; k >= 0; k--) portalVertex(at, out, corners[k]);
            }
        }
    }

    private static void portalVertex(PoseStack.Pose at, VertexConsumer out, float[] p) {
        out.addVertex(at, p[0], p[1], p[2])
                .setColor(255, 255, 255, 205)
                .setUv(p[3], p[4])
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(Ufo.BRIGHT)
                .setNormal(at, 0, 1, 0);
    }

    /**
     * A ring round a gate: the End's a thin violet glow; the Nether's the dark of obsidian, a
     * few motes of violet light drifting round it.
     */
    private void rim(PoseStack.Pose at, VertexConsumer out, Vec3 camera, double x, double y, double z,
                     float open, float flare, float t, boolean plain) {
        if (open <= 0.01f) return;
        float cx = (float) (x - camera.x), cy = (float) (y - camera.y), cz = (float) (z - camera.z);
        float[] u = across();
        float r = kind.gate * open;
        boolean end = kind == Kind.END;
        float width = end ? 1.08f : 1.2f;
        int sides = 32;
        for (int i = 0; i < sides; i++) {
            double a0 = i * Math.PI * 2 / sides, a1 = (i + 1) * Math.PI * 2 / sides;
            float[] p0 = ring(cx, cy, cz, u[0], u[1], a0, r), p1 = ring(cx, cy, cz, u[0], u[1], a1, r);
            float[] q0 = ring(cx, cy, cz, u[0], u[1], a0, r * width), q1 = ring(cx, cy, cz, u[0], u[1], a1, r * width);
            if (end) {
                SkyGlow.quad(at, out, p0, q0, q1, p1, 120 + (int) (135 * flare), 90 + (int) (160 * flare), 200 + (int) (55 * flare), 200, plain);
            } else {
                SkyGlow.quad(at, out, p0, q0, q1, p1, 22 + (int) (150 * flare), 12 + (int) (60 * flare), 34 + (int) (200 * flare), 245, plain);
            }
        }
        if (end) return;
        // Motes of the portal's light, drifting round its edge as the Nether portal's do.
        for (int k = 0; k < 18; k++) {
            double a = k * 2.399 + t * 0.02 * (k % 2 == 0 ? 1 : -1);
            float d = r * (1.05f + 0.25f * Mth.sin(t * 0.05f + k));
            float[] p = ring(cx, cy, cz, u[0], u[1], a, d);
            SkyGlow.cube(at, out, p[0], p[1], p[2], 0.35f + 0.25f * open, 170, 70, 255, 200, plain);
        }
    }

    /** The point {@code r} out from a gate's middle at angle {@code a} round it. */
    private static float[] ring(float cx, float cy, float cz, float ux, float uz, double a, float r) {
        float c = (float) Math.cos(a) * r, s = (float) Math.sin(a) * r;
        return new float[]{cx + ux * c, cy + s, cz + uz * c};
    }
}
