package fr.clixmods.livinghorizon.client;

import fr.clixmods.livinghorizon.LivingHorizon;
import fr.clixmods.livinghorizon.Settings;
import fr.clixmods.livinghorizon.client.compat.DepthMerge;
import fr.clixmods.livinghorizon.render.impostor.ImpostorThreshold;
import fr.clixmods.livinghorizon.render.impostor.ImpostorViews;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.Vec3;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Draws the remembered mobs ({@link MobMemory}) and the far players ({@link FarPlayers}) as their models, at the end of the world's frame
 * (Forge's {@code RenderWorldLastEvent}), with fixed-function OpenGL.
 *
 * <p>The game draws up to twice its render distance ({@code farPlaneDistance * 2}, its far
 * plane): a copy nearer than that is drawn with the game's own projection and depth, hidden by
 * the terrain in front of it. A copy past it is drawn with the same projection pushed out to the
 * mob render distance, into the back of the depth range ({@link Depth#behindTerrain}): behind
 * all of the game's terrain, which never reaches that far, over the sky only. That range is
 * narrow, but a mob past twice the render distance is a pixel or two tall: the order of its parts
 * and of the copies among themselves cannot be seen there. The fog starts where the game's does and ends at the
 * twice the farthest copy, so that a far mob fades into the sky instead of vanishing at the edge.
 *
 * <p>With Distant Horizons, its terrain is put into the game's depth for each pass and taken out
 * after ({@link DepthMerge}), so that its hills hide the figures behind them.
 */
public final class GhostRenderer {
    /** The game's far plane is used up to this part of it; past it the projection is pushed out. */
    private static final double NEAR_PART = 0.95;
    /** Full sky light, no block light: an unloaded chunk would read dark. */
    private static final float SKY = 240f;
    /** Past this fog end, another mod (Distant Horizons) pushed the game's fog out of the way. */
    private static final float FOG_PUSHED_OUT = 1 << 20;
    /** The same, as the tessellator takes it: sky light 15, block light 0. */
    private static final int FULL_SKY = 15 << 20;

    private final MobMemory memory;
    private final FarPlayers players;
    private final Impostors impostors = new Impostors();
    /** Distant Horizons' terrain in the game's depth while the figures are drawn. */
    private final DepthMerge farTerrain = new DepthMerge();
    /** The figures shown as pictures last frame, and the picture each showed. */
    private final Map<Entity, Integer> pictured = new WeakHashMap<Entity, Integer>();
    private double pixelsPerRadian;
    private int pictures;
    private final FloatBuffer matrix = BufferUtils.createFloatBuffer(16);
    private final float[] game = new float[16];
    private int drawn, failed;

    public GhostRenderer(MobMemory memory, FarPlayers players) {
        this.memory = memory;
        this.players = players;
    }

    /** How many figures were drawn in the last frame, models and pictures. */
    public int drawn() {
        return drawn;
    }

    /** How many of them were pictures. */
    public int pictures() {
        return pictures;
    }

    public DepthMerge farTerrain() {
        return farTerrain;
    }

    public Impostors impostors() {
        return impostors;
    }

    public void render(float partial) {
        drawn = 0;
        pictures = 0;
        Minecraft mc = Minecraft.getMinecraft();
        EntityLivingBase view = mc.renderViewEntity;
        if (view == null || mc.theWorld == null) return;
        double camX = view.lastTickPosX + (view.posX - view.lastTickPosX) * partial;
        double camY = view.lastTickPosY + (view.posY - view.lastTickPosY) * partial;
        double camZ = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * partial;
        List<Entity> shown = players.shown(camX, camZ);
        if (Settings.distantMobs) for (MobMemory.Copy copy : memory.shown(camX, camZ)) shown.add(copy.entity);
        if (shown.isEmpty()) return;

        // In front of the camera only, with a wide margin: the game's own frustum ends at its far plane.
        Vec3 look = view.getLook(partial);
        double facing = mc.gameSettings.thirdPersonView == 2 ? -1 : 1;
        List<Entity> near = new ArrayList<Entity>(), far = new ArrayList<Entity>();
        readProjection();
        double gameFar = Depth.far(game), gameNear = Depth.near(game);
        pixelsPerRadian = mc.displayHeight / 2.0 * game[5];
        for (Entity e : shown) {
            double dx = e.posX - camX, dy = e.posY + e.height / 2 - camY, dz = e.posZ - camZ;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            double ahead = facing * (dx * look.xCoord + dy * look.yCoord + dz * look.zCoord);
            if (ahead < distance * 0.3 - e.width - e.height) continue;
            (distance < gameFar * NEAR_PART ? near : far).add(e);
        }
        if (near.isEmpty() && far.isEmpty()) return;

        float fogStart = GL11.glGetFloat(GL11.GL_FOG_START), fogEnd = GL11.glGetFloat(GL11.GL_FOG_END);
        if (fogEnd > FOG_PUSHED_OUT) {
            // Distant Horizons pushed the game's fog out and fogs its terrain itself: from the render distance.
            fogStart = mc.gameSettings.renderDistanceChunks * 16;
            fogEnd = fogStart * 2;
        }
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        try {
            GL11.glEnable(GL11.GL_FOG);
            GL11.glFogi(GL11.GL_FOG_MODE, GL11.GL_LINEAR);
            GL11.glFogf(GL11.GL_FOG_START, fogStart);
            GL11.glFogf(GL11.GL_FOG_END, Math.max(fogEnd, (float) fogReach(far.isEmpty() ? near : far, camX, camZ)));
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(true);
            impostors.bake(partial);
            RenderHelper.enableStandardItemLighting();
            mc.entityRenderer.enableLightmap(partial);
            boolean merged = farTerrain.begin();
            if (merged) farTerrain.merge(game[10], game[14], 0, 1);
            draw(near, camX, camY, camZ, partial);
            if (!far.isEmpty()) {
                double reach = 0;
                for (Entity e : far) reach = Math.max(reach, Math.hypot(e.posX - camX, e.posZ - camZ) + 64);
                GL11.glMatrixMode(GL11.GL_PROJECTION);
                GL11.glPushMatrix();
                // Its own near plane just before them, to spread the little depth range it has.
                float[] farProjection = Depth.withPlanes(game, gameFar * NEAR_PART * 0.9, reach);
                double edge = Depth.behindTerrain(gameNear, gameFar);
                if (merged) farTerrain.merge(farProjection[10], farProjection[14], edge, 1);
                load(farProjection);
                GL11.glDepthRange(edge, 1);
                GL11.glMatrixMode(GL11.GL_MODELVIEW);
                try {
                    draw(far, camX, camY, camZ, partial);
                } finally {
                    GL11.glDepthRange(0, 1);
                    GL11.glMatrixMode(GL11.GL_PROJECTION);
                    GL11.glPopMatrix();
                    GL11.glMatrixMode(GL11.GL_MODELVIEW);
                }
            }
            if (merged) farTerrain.end();
            mc.entityRenderer.disableLightmap(partial);
            RenderHelper.disableStandardItemLighting();
        } finally {
            GL11.glPopAttrib();
        }
    }

    /** The farthest copy drawn, for the fog's end. */
    private static double fogReach(List<Entity> figures, double x, double z) {
        double reach = 0;
        for (Entity e : figures) reach = Math.max(reach, Math.hypot(e.posX - x, e.posZ - z));
        return reach * 2;
    }

    private void draw(List<Entity> figures, double camX, double camY, double camZ, float partial) {
        List<Entity> asPictures = new ArrayList<Entity>();
        for (Entity e : figures) {
            double x = e.lastTickPosX + (e.posX - e.lastTickPosX) * partial - camX;
            double y = e.lastTickPosY + (e.posY - e.lastTickPosY) * partial - camY;
            double z = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * partial - camZ;
            if (picture(e, x, y, z)) {
                asPictures.add(e);
                continue;
            }
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 0, SKY);
            GL11.glColor4f(1, 1, 1, 1);
            try {
                RenderManager.instance.renderEntityWithPosYaw(e, x, y, z, e.rotationYaw, partial);
                drawn++;
            } catch (RuntimeException ex) {
                if (failed++ == 0) LivingHorizon.LOG.warn("Living Horizon: a distant {} could not be drawn", e.getClass().getName(), ex);
            }
        }
        if (!asPictures.isEmpty()) drawPictures(asPictures, camX, camY, camZ, partial);
    }

    /** Whether this figure is drawn as its picture, a baked one: until it is, its model. */
    private boolean picture(Entity e, double x, double y, double z) {
        boolean player = e instanceof EntityPlayer;
        if (!(player ? Settings.impostorPlayers : Settings.impostors)) return false;
        double distance = Math.sqrt(x * x + y * y + z * z);
        double pixels = Math.max(e.height, e.width) / Math.max(distance, 1e-3) * pixelsPerRadian;
        boolean was = pictured.containsKey(e);
        if (!ImpostorThreshold.pictured(distance, pixels, was, Settings.impostorDistance, Settings.impostorPixels)) {
            pictured.remove(e);
            return false;
        }
        return impostors.sheet(e) >= 0;
    }

    /** The pictures, each a quad standing up and turned to the camera, in the world's light. */
    private void drawPictures(List<Entity> figures, double camX, double camY, double camZ, float partial) {
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_TEXTURE_BIT);
        try {
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glAlphaFunc(GL11.GL_GREATER, 0.1f);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, impostors.texture());
            Tessellator t = Tessellator.instance;
            t.startDrawingQuads();
            t.setBrightness(FULL_SKY);
            t.setColorOpaque_F(1, 1, 1);
            for (Entity e : figures) {
                double x = e.lastTickPosX + (e.posX - e.lastTickPosX) * partial - camX;
                double y = e.lastTickPosY + (e.posY - e.lastTickPosY) * partial - camY;
                double z = e.lastTickPosZ + (e.posZ - e.lastTickPosZ) * partial - camZ;
                Integer previous = pictured.get(e);
                int view = ImpostorViews.view(yaw(e, partial), -x, -z, previous == null ? -1 : previous);
                pictured.put(e, view);
                float[] uv = Impostors.uv(impostors.sheet(e), view);
                double size = ImpostorViews.worldSize(e.height, e.width);
                double across = Math.hypot(x, z);
                // To the camera's right, flat on the ground: the pictures were taken with the same right.
                double rx = across < 1e-6 ? 1 : -z / across * size / 2, rz = across < 1e-6 ? 0 : x / across * size / 2;
                double bottom = y - size * Impostors.BELOW, top = y + size * (1 - Impostors.BELOW);
                t.addVertexWithUV(x - rx, bottom, z - rz, uv[0], uv[1]);
                t.addVertexWithUV(x + rx, bottom, z + rz, uv[2], uv[1]);
                t.addVertexWithUV(x + rx, top, z + rz, uv[2], uv[3]);
                t.addVertexWithUV(x - rx, top, z - rz, uv[0], uv[3]);
                drawn++;
                pictures++;
            }
            t.draw();
        } finally {
            GL11.glPopAttrib();
        }
    }

    /** The way a figure's body faces, as its model is drawn. */
    private static double yaw(Entity e, float partial) {
        if (e instanceof EntityLivingBase) {
            EntityLivingBase living = (EntityLivingBase) e;
            return living.prevRenderYawOffset + (living.renderYawOffset - living.prevRenderYawOffset) * partial;
        }
        return e.rotationYaw;
    }

    private void readProjection() {
        matrix.clear();
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, matrix);
        matrix.get(game);
    }

    private void load(float[] values) {
        matrix.clear();
        matrix.put(values).flip();
        GL11.glLoadMatrix(matrix);
    }
}
