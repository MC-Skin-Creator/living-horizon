package fr.clixmods.livinghorizon.client;

import fr.clixmods.livinghorizon.LivingHorizon;
import fr.clixmods.livinghorizon.Settings;
import fr.clixmods.livinghorizon.track.Choose;
import fr.clixmods.livinghorizon.track.Reach;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityGolem;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.passive.EntityWaterMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The mobs this client remembers once the server stops sending them. Every tick it looks at the
 * mobs the world holds; one gone since the last tick, alive and far enough from the player
 * ({@link Reach}), went out of range: it is saved as the game saves it and a copy is made from
 * that, drawn where it was ({@link GhostRenderer}). A copy is dropped when the server sends its
 * mob again (the same entity id), or when the player comes near where it stood and the server
 * does not send it there: it moved on or died.
 *
 * <p>Animals, villagers, golems and water mobs, never a monster nor a player, as the main
 * tree's "Show Mobs". Kept for the session, per dimension; nothing is written to disk yet.
 */
public final class MobMemory {
    /** Ticks between two looks for copies the server should be sending. */
    private static final int RECONCILE_TICKS = 5;
    /** Looks in a row a copy must be missing near the player before it is forgotten. */
    private static final int MISSING_LOOKS = 3;

    private final Reach reach = new Reach();
    /** The mobs the world held last tick, by entity id: the entity, still readable once removed. */
    private Map<Integer, Entity> live = new HashMap<Integer, Entity>();
    /** The copies, by the entity id of their mob, in the dimension the player is in. */
    private final Map<Integer, Copy> copies = new HashMap<Integer, Copy>();
    private World world;
    private int dimension;
    private int ticks;

    /** A remembered mob: its copy, its kind, and how many looks in a row it was missing near the player. */
    public static final class Copy {
        public final Entity entity;
        final String kind;
        int missing;

        Copy(Entity entity, String kind) {
            this.entity = entity;
            this.kind = kind;
        }
    }

    public Collection<Copy> copies() {
        return Collections.unmodifiableCollection(copies.values());
    }

    public void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        World now = mc.theWorld;
        EntityPlayer self = mc.thePlayer;
        if (now == null) forget();
        if (now == null || self == null || !Settings.distantMobs) return;
        if (now != world) {
            // Another dimension, or another server: what was remembered stood elsewhere.
            if (world == null || now.provider.dimensionId != dimension) forget();
            world = now;
            dimension = now.provider.dimensionId;
            live.clear();
        }
        ticks++;

        Map<Integer, Entity> seen = new HashMap<Integer, Entity>();
        for (Object each : now.loadedEntityList) {
            Entity entity = (Entity) each;
            // Removed this tick (the world takes it out of its list at the next): gone.
            if (entity.isDead || !rememberable(entity)) continue;
            seen.put(entity.getEntityId(), entity);
            reach.seen(kind(entity), across(entity, self));
            // Sent again: the real one takes over.
            copies.remove(entity.getEntityId());
        }
        for (Map.Entry<Integer, Entity> gone : live.entrySet()) {
            if (!seen.containsKey(gone.getKey())) dropped(gone.getKey(), gone.getValue(), self);
        }
        live = seen;
        if (ticks % RECONCILE_TICKS == 0) reconcile(self);
    }

    /** A mob the server stopped sending: remembered if it went out of range, alive. */
    private void dropped(int id, Entity entity, EntityPlayer self) {
        if (!(entity instanceof EntityLiving)) return;
        EntityLiving living = (EntityLiving) entity;
        if (living.getHealth() <= 0 || living.deathTime > 0) return;
        if (entity.riddenByEntity != null || entity.ridingEntity != null) return;
        String kind = kind(entity);
        if (!reach.outOfRange(kind, across(entity, self))) return;
        Entity copy = copy(entity);
        if (copy != null) copies.put(id, new Copy(copy, kind));
    }

    /** A copy of the mob, made from what the game saves of it, standing still where it was. */
    private Entity copy(Entity entity) {
        try {
            NBTTagCompound tag = new NBTTagCompound();
            entity.writeToNBT(tag);
            tag.setString("id", EntityList.getEntityString(entity));
            Entity copy = EntityList.createEntityFromNBT(tag, entity.worldObj);
            if (copy == null) return null;
            Puppets.still(copy, entity);
            return copy;
        } catch (RuntimeException e) {
            LivingHorizon.LOG.warn("Living Horizon: a {} could not be remembered", entity.getClass().getName(), e);
            return null;
        }
    }

    /** Copies near the player that the server does not send there: moved on or died, forgotten. */
    private void reconcile(EntityPlayer self) {
        for (Iterator<Copy> it = copies.values().iterator(); it.hasNext(); ) {
            Copy copy = it.next();
            if (across(copy.entity, self) < reach.nearRange(copy.kind)) {
                if (++copy.missing >= MISSING_LOOKS) it.remove();
            } else {
                copy.missing = 0;
            }
        }
    }

    public void forget() {
        copies.clear();
        live.clear();
        reach.clear();
        world = null;
    }

    /** The copies to draw: within the mob render distance, the nearest first, as many as allowed. */
    public List<Copy> shown(final double x, final double z) {
        List<Copy> within = new ArrayList<Copy>();
        for (Copy copy : copies.values()) {
            if (Math.hypot(copy.entity.posX - x, copy.entity.posZ - z) <= Settings.mobMaxDistance) within.add(copy);
        }
        if (within.size() <= Settings.maxDistantMobs) return within;
        return Choose.nearest(within, Settings.maxDistantMobs,
                copy -> Math.hypot(copy.entity.posX - x, copy.entity.posZ - z));
    }

    /** The ids of the copies, for a test. */
    public Set<Integer> ids() {
        return new HashSet<Integer>(copies.keySet());
    }

    static boolean rememberable(Entity entity) {
        if (entity instanceof EntityPlayer || entity instanceof IMob) return false;
        return entity instanceof EntityAnimal || entity instanceof EntityVillager || entity instanceof EntityGolem
                || entity instanceof EntityWaterMob;
    }

    /** The kind whose reach a mob shares: the server sends them by kind. */
    private static String kind(Entity entity) {
        return entity instanceof EntityWaterMob ? "water" : "creature";
    }

    private static double across(Entity entity, EntityPlayer self) {
        return Math.hypot(entity.posX - self.posX, entity.posZ - self.posZ);
    }
}
