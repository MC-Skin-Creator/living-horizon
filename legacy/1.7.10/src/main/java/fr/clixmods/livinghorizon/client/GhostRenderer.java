package fr.clixmods.livinghorizon.client;

import fr.clixmods.livinghorizon.LivingHorizon;
import fr.clixmods.livinghorizon.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.Vec3;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws the remembered mobs ({@link MobMemory}) as their models, at the end of the world's frame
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
 */
public final class GhostRenderer {
    /** The game's far plane is used up to this part of it; past it the projection is pushed out. */
    private static final double NEAR_PART = 0.95;
    /** Full sky light, no block light: an unloaded chunk would read dark. */
    private static final float SKY = 240f;

    private final MobMemory memory;
    private final FloatBuffer matrix = BufferUtils.createFloatBuffer(16);
    private final float[] game = new float[16];
    private int drawn, failed;

    public GhostRenderer(MobMemory memory) {
        this.memory = memory;
    }

    /** How many copies were drawn in the last frame. */
    public int drawn() {
        return drawn;
    }

    public void render(float partial) {
        drawn = 0;
        if (!Settings.distantMobs) return;
        Minecraft mc = Minecraft.getMinecraft();
        EntityLivingBase view = mc.renderViewEntity;
        if (view == null || mc.theWorld == null) return;
        double camX = view.lastTickPosX + (view.posX - view.lastTickPosX) * partial;
        double camY = view.lastTickPosY + (view.posY - view.lastTickPosY) * partial;
        double camZ = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * partial;
        List<MobMemory.Copy> shown = memory.shown(camX, camZ);
        if (shown.isEmpty()) return;

        // In front of the camera only, with a wide margin: the game's own frustum ends at its far plane.
        Vec3 look = view.getLook(partial);
        double facing = mc.gameSettings.thirdPersonView == 2 ? -1 : 1;
        List<MobMemory.Copy> near = new ArrayList<MobMemory.Copy>(), far = new ArrayList<MobMemory.Copy>();
        readProjection();
        double gameFar = Depth.far(game), gameNear = Depth.near(game);
        for (MobMemory.Copy copy : shown) {
            Entity e = copy.entity;
            double dx = e.posX - camX, dy = e.posY + e.height / 2 - camY, dz = e.posZ - camZ;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            double ahead = facing * (dx * look.xCoord + dy * look.yCoord + dz * look.zCoord);
            if (ahead < distance * 0.3 - e.width - e.height) continue;
            (distance < gameFar * NEAR_PART ? near : far).add(copy);
        }
        if (near.isEmpty() && far.isEmpty()) return;

        float fogStart = GL11.glGetFloat(GL11.GL_FOG_START), fogEnd = GL11.glGetFloat(GL11.GL_FOG_END);
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        try {
            GL11.glEnable(GL11.GL_FOG);
            GL11.glFogi(GL11.GL_FOG_MODE, GL11.GL_LINEAR);
            GL11.glFogf(GL11.GL_FOG_START, fogStart);
            GL11.glFogf(GL11.GL_FOG_END, Math.max(fogEnd, (float) fogReach(far.isEmpty() ? near : far, camX, camZ)));
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(true);
            RenderHelper.enableStandardItemLighting();
            mc.entityRenderer.enableLightmap(partial);
            draw(near, camX, camY, camZ, partial);
            if (!far.isEmpty()) {
                double reach = 0;
                for (MobMemory.Copy copy : far) {
                    reach = Math.max(reach, Math.hypot(copy.entity.posX - camX, copy.entity.posZ - camZ) + 64);
                }
                GL11.glMatrixMode(GL11.GL_PROJECTION);
                GL11.glPushMatrix();
                // Its own near plane just before them, to spread the little depth range it has.
                load(Depth.withPlanes(game, gameFar * NEAR_PART * 0.9, reach));
                GL11.glDepthRange(Depth.behindTerrain(gameNear, gameFar), 1);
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
            mc.entityRenderer.disableLightmap(partial);
            RenderHelper.disableStandardItemLighting();
        } finally {
            GL11.glPopAttrib();
        }
    }

    /** The farthest copy drawn, for the fog's end. */
    private static double fogReach(List<MobMemory.Copy> copies, double x, double z) {
        double reach = 0;
        for (MobMemory.Copy copy : copies) reach = Math.max(reach, Math.hypot(copy.entity.posX - x, copy.entity.posZ - z));
        return reach * 2;
    }

    private void draw(List<MobMemory.Copy> copies, double camX, double camY, double camZ, float partial) {
        for (MobMemory.Copy copy : copies) {
            Entity e = copy.entity;
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 0, SKY);
            GL11.glColor4f(1, 1, 1, 1);
            try {
                RenderManager.instance.renderEntityWithPosYaw(e, e.posX - camX, e.posY - camY, e.posZ - camZ,
                        e.rotationYaw, partial);
                drawn++;
            } catch (RuntimeException ex) {
                if (failed++ == 0) LivingHorizon.LOG.warn("Living Horizon: a distant {} could not be drawn", e.getClass().getName(), ex);
            }
        }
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
