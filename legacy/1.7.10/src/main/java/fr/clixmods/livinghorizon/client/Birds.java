package fr.clixmods.livinghorizon.client;

import fr.clixmods.livinghorizon.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.EntityLivingBase;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Flocks of birds crossing the sky, drawn on this client alone (no entity, no server): now and
 * then a flock comes in from the edge of *Bird Distance*, flies across in a V or a loose cloud,
 * wings beating, and leaves. Without a far-terrain mod they stay within the render distance, past
 * which the game's fog hides them. A first part of the newer versions' birds: no species, no
 * perching, no bats.
 */
public final class Birds {
    /** Flocks a minute at 100% *Bird Density*. */
    private static final double PER_MINUTE = 1.5;
    /** Blocks a tick a flock flies. */
    private static final double SPEED = 0.45;
    /** A bird's wingspan, in blocks. */
    private static final float SPAN = 0.9f;

    private final Random random = new Random();
    private final List<Flock> flocks = new ArrayList<Flock>();

    private static final class Flock {
        double x, y, z;
        final double dx, dz;
        final double[][] offsets;
        int age;

        Flock(double x, double y, double z, double dx, double dz, double[][] offsets) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.dx = dx;
            this.dz = dz;
            this.offsets = offsets;
        }
    }

    public int flocks() {
        return flocks.size();
    }

    /** Where each flock is, for a test. */
    public String where() {
        StringBuilder text = new StringBuilder();
        for (Flock flock : flocks) text.append(String.format("(%.0f %.0f %.0f)", flock.x, flock.y, flock.z));
        return text.toString();
    }

    public void clear() {
        flocks.clear();
    }

    /** How far birds fly: *Bird Distance*, within where the game's fog starts (three quarters of the render distance). */
    static double reach() {
        return Math.min(Settings.birdMaxDistance, Minecraft.getMinecraft().gameSettings.renderDistanceChunks * 16 * 0.75);
    }

    public void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        EntityLivingBase self = mc.renderViewEntity;
        if (self == null || mc.theWorld == null || !Settings.skyBirds || mc.theWorld.provider.hasNoSky) {
            flocks.clear();
            return;
        }
        double reach = reach();
        if (random.nextDouble() < PER_MINUTE * Settings.birdDensity / 100.0 / 1200) {
            spawn(self.posX, self.posY, self.posZ, random.nextDouble() * Math.PI * 2, reach);
        }
        for (Iterator<Flock> it = flocks.iterator(); it.hasNext(); ) {
            Flock flock = it.next();
            flock.x += flock.dx * SPEED;
            flock.z += flock.dz * SPEED;
            flock.age++;
            double across = Math.hypot(flock.x - self.posX, flock.z - self.posZ);
            boolean leaving = (flock.x - self.posX) * flock.dx + (flock.z - self.posZ) * flock.dz > 0;
            if (leaving && across > reach || flock.age > 20 * 120) it.remove();
        }
    }

    /** A flock coming in from {@code angle} round the player, as far as birds fly. */
    void spawn(double px, double py, double pz, double angle, double reach) {
        FlockPath path = FlockPath.across(reach, angle, random.nextDouble() * 2 - 1);
        int count = 5 + random.nextInt(8);
        boolean vee = random.nextBoolean();
        double[][] offsets = new double[count][3];
        for (int i = 0; i < count; i++) {
            if (vee) {
                int side = i % 2 == 0 ? 1 : -1, rank = (i + 1) / 2;
                // Behind the leader, to its left and right.
                offsets[i] = new double[]{-path.dx * rank * 1.6 + -path.dz * side * rank * 1.4,
                        random.nextDouble() * 0.4, -path.dz * rank * 1.6 + path.dx * side * rank * 1.4};
            } else {
                offsets[i] = new double[]{random.nextGaussian() * 3, random.nextGaussian(), random.nextGaussian() * 3};
            }
        }
        double height = Math.max(py + 25 + random.nextDouble() * 35, 80);
        flocks.add(new Flock(px + path.x, height, pz + path.z, path.dx, path.dz, offsets));
    }

    /** Draws every flock: dark birds of three boxes, wings beating, in the game's fog. */
    public void render(float partial) {
        if (flocks.isEmpty() || !Settings.skyBirds) return;
        Minecraft mc = Minecraft.getMinecraft();
        EntityLivingBase view = mc.renderViewEntity;
        if (view == null) return;
        double camX = view.lastTickPosX + (view.posX - view.lastTickPosX) * partial;
        double camY = view.lastTickPosY + (view.posY - view.lastTickPosY) * partial;
        double camZ = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * partial;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT);
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_FOG);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            mc.entityRenderer.disableLightmap(partial);
            float light = mc.theWorld.getSunBrightness(partial);
            Tessellator t = Tessellator.instance;
            t.startDrawingQuads();
            for (Flock flock : flocks) {
                double fx = flock.x + flock.dx * SPEED * partial - camX, fy = flock.y - camY;
                double fz = flock.z + flock.dz * SPEED * partial - camZ;
                for (int i = 0; i < flock.offsets.length; i++) {
                    double[] o = flock.offsets[i];
                    double beat = Math.sin((flock.age + partial) * 0.55 + i * 1.7);
                    bird(t, fx + o[0], fy + o[1] + beat * 0.08, fz + o[2], flock.dx, flock.dz, beat, light);
                }
            }
            t.draw();
            mc.entityRenderer.enableLightmap(partial);
        } finally {
            GL11.glPopAttrib();
        }
    }

    /** One bird: a body along its way, two wings raised or lowered by {@code beat}, -1 to 1. */
    private static void bird(Tessellator t, double x, double y, double z, double dx, double dz, double beat, float light) {
        double sx = -dz, sz = dx;
        float body = 0.16f * light, wing = 0.22f * light;
        t.setColorOpaque_F(body, body, body);
        double len = 0.3, w = 0.06;
        // Body: a thin cross of two quads along the way it flies.
        quad(t, x - dx * len - sx * w, y, z - dz * len - sz * w, x + dx * len - sx * w, y, z + dz * len - sz * w,
                x + dx * len + sx * w, y, z + dz * len + sz * w, x - dx * len + sx * w, y, z - dz * len + sz * w);
        quad(t, x - dx * len, y - w, z - dz * len, x + dx * len, y - w, z + dz * len,
                x + dx * len, y + w, z + dz * len, x - dx * len, y + w, z - dz * len);
        t.setColorOpaque_F(wing, wing, wing);
        double half = SPAN / 2, lift = beat * half * 0.6, chord = 0.14;
        for (int side = -1; side <= 1; side += 2) {
            double tipX = x + sx * side * half, tipZ = z + sz * side * half, tipY = y + lift;
            quad(t, x - dx * chord, y, z - dz * chord, x + dx * chord, y, z + dz * chord,
                    tipX + dx * chord * 0.5, tipY, tipZ + dz * chord * 0.5, tipX - dx * chord * 0.5, tipY, tipZ - dz * chord * 0.5);
        }
    }

    private static void quad(Tessellator t, double x0, double y0, double z0, double x1, double y1, double z1,
                             double x2, double y2, double z2, double x3, double y3, double z3) {
        t.addVertex(x0, y0, z0);
        t.addVertex(x1, y1, z1);
        t.addVertex(x2, y2, z2);
        t.addVertex(x3, y3, z3);
    }
}
