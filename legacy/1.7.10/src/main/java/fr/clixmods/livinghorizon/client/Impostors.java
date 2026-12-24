package fr.clixmods.livinghorizon.client;

import fr.clixmods.livinghorizon.LivingHorizon;
import fr.clixmods.livinghorizon.render.impostor.ImpostorViews;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import org.lwjgl.opengl.GL11;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The simplified images of distant figures on fixed-function OpenGL: one sheet per look (a kind
 * of mob in one appearance, a player in one skin), {@link ImpostorViews#VIEWS} pictures of it
 * seen from every 45 degrees round it, side by side in a row of {@link ImpostorViews#TILE}-pixel
 * tiles of one atlas, a framebuffer the game's own class makes. A look is baked the first time
 * a figure wearing it needs its picture, a few a frame, with an orthographic camera turned round
 * the figure, lit as the game lights an item, at full light: the world's light is put back as
 * the picture is drawn ({@link GhostRenderer}).
 */
public final class Impostors {
    /** Pixels along one side of the atlas. */
    static final int ATLAS = 2048;
    /** Sheets along one side of the atlas: a sheet is a row of eight tiles. */
    static final int SHEETS_ACROSS = ATLAS / (ImpostorViews.TILE * ImpostorViews.VIEWS);
    static final int SHEETS = SHEETS_ACROSS * (ATLAS / ImpostorViews.TILE);
    /** Looks baked in one frame at most. */
    private static final int BAKES_PER_FRAME = 4;
    /** Of a tile's height, under the figure's feet: what reaches below them (a fish, a tail). */
    static final double BELOW = 0.1;
    /** What a figure's save holds that its picture does not show. */
    private static final Set<String> UNSEEN = new HashSet<String>(Arrays.asList("Pos", "Motion", "Rotation",
            "FallDistance", "Fire", "Air", "OnGround", "Dimension", "Invulnerable", "PortalCooldown", "UUIDMost",
            "UUIDLeast", "HealF", "Health", "AbsorptionAmount", "AttackTime", "HurtTime", "DeathTime", "Attributes",
            "ActiveEffects", "Equipment", "DropChances", "PersistenceRequired", "Leashed", "InLove", "ForcedAge",
            "Riches", "Offers", "Willing", "CanPickUpLoot", "EggLayTime", "Temper", "Bred", "EatingHaystack",
            "OwnerUUID", "Owner", "Items", "HealthPoints", "ForgeData", "PersistentIDs", "Career"));

    private Framebuffer atlas;
    private boolean failed;
    /** The sheet of each look, and whether it is baked. */
    private final Map<String, Integer> sheets = new HashMap<String, Integer>();
    private final Set<String> baked = new HashSet<String>();
    private final List<Entity> waiting = new ArrayList<Entity>();
    private final Map<Entity, String> keys = new WeakHashMap<Entity, String>();

    /** The atlas's texture, or -1 when there is none. */
    int texture() {
        return atlas == null ? -1 : atlas.framebufferTexture;
    }

    /** The sheet showing this figure, or -1 while it is not baked yet: asked for, then. */
    int sheet(Entity figure) {
        if (failed) return -1;
        String key = key(figure);
        Integer sheet = sheets.get(key);
        if (sheet != null && baked.contains(key)) return sheet;
        if (sheet == null && sheets.size() < SHEETS) sheets.put(key, sheets.size());
        if (sheets.containsKey(key) && waiting.size() < 64 && !waiting.contains(figure)) waiting.add(figure);
        return -1;
    }

    /** Bakes a few of the looks asked for; called inside a frame, before the figures are drawn. */
    void bake(float partial) {
        if (waiting.isEmpty() || failed) return;
        if (atlas == null && !create()) return;
        Minecraft mc = Minecraft.getMinecraft();
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        try {
            atlas.bindFramebuffer(false);
            mc.entityRenderer.disableLightmap(partial);
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glDisable(GL11.GL_FOG);
            GL11.glDepthMask(true);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            for (int done = 0; done < BAKES_PER_FRAME && !waiting.isEmpty(); done++) {
                Entity figure = waiting.remove(0);
                String key = key(figure);
                Integer sheet = sheets.get(key);
                if (sheet == null || baked.contains(key)) continue;
                bake(figure, sheet, partial);
                baked.add(key);
            }
        } catch (RuntimeException e) {
            failed = true;
            LivingHorizon.LOG.warn("Living Horizon: simplified images turned off, a picture could not be made", e);
        } finally {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            mc.getFramebuffer().bindFramebuffer(true);
            mc.entityRenderer.enableLightmap(partial);
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private boolean create() {
        if (!OpenGlHelper.isFramebufferEnabled()) {
            failed = true;
            LivingHorizon.LOG.info("Living Horizon: no framebuffers in this OpenGL, distant figures keep their models");
            return false;
        }
        atlas = new Framebuffer(ATLAS, ATLAS, true);
        atlas.setFramebufferColor(0, 0, 0, 0);
        atlas.framebufferClear();
        return true;
    }

    /** The eight pictures of one figure, each in its tile: picture k seen from k times 45 degrees round its front. */
    private void bake(Entity figure, int sheet, float partial) {
        double size = ImpostorViews.worldSize(figure.height, figure.width);
        int tile = ImpostorViews.TILE;
        int x0 = (sheet % SHEETS_ACROSS) * tile * ImpostorViews.VIEWS, y0 = (sheet / SHEETS_ACROSS) * tile;
        Stance stance = figure instanceof EntityLivingBase ? new Stance((EntityLivingBase) figure) : null;
        try {
            for (int view = 0; view < ImpostorViews.VIEWS; view++) {
                int x = x0 + view * tile;
                GL11.glViewport(x, y0, tile, tile);
                GL11.glScissor(x, y0, tile, tile);
                GL11.glClearColor(0, 0, 0, 0);
                GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
                GL11.glMatrixMode(GL11.GL_PROJECTION);
                GL11.glLoadIdentity();
                GL11.glOrtho(-size / 2, size / 2, -size * BELOW, size * (1 - BELOW), -size * 4, size * 4);
                GL11.glMatrixMode(GL11.GL_MODELVIEW);
                GL11.glLoadIdentity();
                RenderHelper.enableStandardItemLighting();
                // The camera stands at this yaw from the figure's front: the world turns the other way.
                GL11.glRotatef(view * (360f / ImpostorViews.VIEWS), 0, 1, 0);
                GL11.glColor4f(1, 1, 1, 1);
                RenderManager.instance.renderEntityWithPosYaw(figure, 0, 0, 0, 0, partial);
                RenderHelper.disableStandardItemLighting();
            }
        } finally {
            if (stance != null) stance.restore();
        }
    }

    /** Where a look's sheet starts in the atlas, its first tile's left and top, 0 to 1. */
    static float[] uv(int sheet, int view) {
        float tile = (float) ImpostorViews.TILE / ATLAS;
        float u = ((sheet % SHEETS_ACROSS) * ImpostorViews.VIEWS + view) * tile;
        float v = (sheet / SHEETS_ACROSS) * tile;
        return new float[]{u, v, u + tile, v + tile};
    }

    /** The look of a figure: its kind and what its save says of how it looks, its skin for a player. */
    String key(Entity figure) {
        String key = keys.get(figure);
        if (key != null) return key;
        if (figure instanceof AbstractClientPlayer) {
            key = "player|" + ((AbstractClientPlayer) figure).getLocationSkin();
        } else {
            NBTTagCompound tag = new NBTTagCompound();
            try {
                figure.writeToNBT(tag);
            } catch (RuntimeException e) {
                tag = new NBTTagCompound();
            }
            StringBuilder text = new StringBuilder(String.valueOf(EntityList.getEntityString(figure)));
            for (Object name : new java.util.TreeSet<Object>(tag.func_150296_c())) {
                if (UNSEEN.contains(name)) continue;
                NBTBase value = tag.getTag((String) name);
                // A baby is younger than 0, whatever its age; a grown one 0 or more.
                if ("Age".equals(name)) text.append("|baby=").append(tag.getInteger("Age") < 0);
                else text.append('|').append(name).append('=').append(value);
            }
            key = text.toString();
        }
        // A player's skin arrives after the puppet is made: not kept until it has.
        if (!(figure instanceof AbstractClientPlayer) || ((AbstractClientPlayer) figure).func_152123_o()) keys.put(figure, key);
        return key;
    }

    void clear() {
        sheets.clear();
        baked.clear();
        waiting.clear();
        keys.clear();
        if (atlas != null) atlas.framebufferClear();
    }

    /** A figure turned to face south, standing still, for its pictures, then put back as it was. */
    private static final class Stance {
        private final EntityLivingBase living;
        private final float body, prevBody, head, prevHead, yaw, prevYaw, swing, prevSwing;

        private Stance(EntityLivingBase living) {
            this.living = living;
            body = living.renderYawOffset;
            prevBody = living.prevRenderYawOffset;
            head = living.rotationYawHead;
            prevHead = living.prevRotationYawHead;
            yaw = living.rotationYaw;
            prevYaw = living.prevRotationYaw;
            swing = living.limbSwingAmount;
            prevSwing = living.prevLimbSwingAmount;
            living.renderYawOffset = living.prevRenderYawOffset = 0;
            living.rotationYawHead = living.prevRotationYawHead = 0;
            living.rotationYaw = living.prevRotationYaw = 0;
            living.limbSwingAmount = living.prevLimbSwingAmount = 0;
        }

        void restore() {
            living.renderYawOffset = body;
            living.prevRenderYawOffset = prevBody;
            living.rotationYawHead = head;
            living.prevRotationYawHead = prevHead;
            living.rotationYaw = yaw;
            living.prevRotationYaw = prevYaw;
            living.limbSwingAmount = swing;
            living.prevLimbSwingAmount = prevSwing;
        }
    }
}
