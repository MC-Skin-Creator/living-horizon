package fr.clixmods.livinghorizon.client;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import fr.clixmods.livinghorizon.Settings;
import fr.clixmods.livinghorizon.track.Dimensions;
import fr.clixmods.livinghorizon.track.PositionsMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The other players this client draws where the game does not ({@link SharedPositions}): those
 * online past where the server sends them, walking to where the server says they are, and
 * those who logged off, standing where they were last. One puppet each, a player entity that
 * is never added to the world, wearing their skin when the server shares it.
 */
public final class FarPlayers {
    /** Past this, in blocks, a puppet jumps to its player rather than walking there. */
    private static final double TELEPORT = 32;

    private final SharedPositions shared;
    private final Map<String, Puppet> puppets = new HashMap<String, Puppet>();
    private World world;

    static final class Puppet {
        final EntityOtherPlayerMP entity;
        final String textures;
        PositionsMessage.Player player;

        Puppet(EntityOtherPlayerMP entity, String textures) {
            this.entity = entity;
            this.textures = textures;
        }
    }

    public FarPlayers(SharedPositions shared) {
        this.shared = shared;
    }

    public void tick() {
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer self = mc.thePlayer;
        if (mc.theWorld != world) {
            puppets.clear();
            world = mc.theWorld;
        }
        if (world == null || self == null || !Settings.enabled) {
            puppets.clear();
            return;
        }
        String dimension = Dimensions.id(world.provider.dimensionId);
        Set<String> present = new HashSet<String>();
        for (Object each : world.playerEntities) present.add(((EntityPlayer) each).getCommandSenderName());

        Map<String, PositionsMessage.Player> wanted = new HashMap<String, PositionsMessage.Player>();
        for (PositionsMessage.Player player : shared.online()) {
            if (player.dimension().equals(dimension) && !present.contains(player.name())) wanted.put(player.name(), player);
        }
        if (Settings.offlinePlayers) {
            for (PositionsMessage.Player player : shared.offline()) {
                // Back online, or here: the game or the online list draws them.
                if (player.dimension().equals(dimension) && !present.contains(player.name())
                        && !wanted.containsKey(player.name()) && !online(player.name())) {
                    wanted.put(player.name(), player);
                }
            }
        }
        wanted.remove(self.getCommandSenderName());

        for (Iterator<Map.Entry<String, Puppet>> it = puppets.entrySet().iterator(); it.hasNext(); ) {
            if (!wanted.containsKey(it.next().getKey())) it.remove();
        }
        for (PositionsMessage.Player player : wanted.values()) {
            String textures = player.look() == null ? null : player.look().textures();
            Puppet puppet = puppets.get(player.name());
            if (puppet == null || textures != null && !textures.equals(puppet.textures)) {
                if (puppet != null && textures == null) textures = puppet.textures;
                puppet = new Puppet(make(player, textures, player.look() == null ? null : player.look().signature()),
                        textures);
                puppets.put(player.name(), puppet);
                place(puppet.entity, player, true);
            } else {
                place(puppet.entity, player, false);
            }
            puppet.player = player;
        }
    }

    private boolean online(String name) {
        for (PositionsMessage.Player player : shared.online()) if (player.name().equals(name)) return true;
        return false;
    }

    private EntityOtherPlayerMP make(PositionsMessage.Player player, String textures, String signature) {
        UUID id = UUID.nameUUIDFromBytes(("OfflinePlayer:" + player.name()).getBytes(StandardCharsets.UTF_8));
        GameProfile profile = new GameProfile(id, player.name());
        if (textures != null) profile.getProperties().put("textures", new Property("textures", textures, signature));
        return new EntityOtherPlayerMP(world, profile);
    }

    /** Moves a puppet a step towards where its player is, its legs following its pace; there at once when new or far. */
    static void place(EntityOtherPlayerMP entity, PositionsMessage.Player player, boolean at) {
        double dx = player.x() - entity.posX, dy = player.y() - entity.posY, dz = player.z() - entity.posZ;
        entity.prevPosX = entity.lastTickPosX = entity.posX;
        entity.prevPosY = entity.lastTickPosY = entity.posY;
        entity.prevPosZ = entity.lastTickPosZ = entity.posZ;
        entity.prevRotationYaw = entity.rotationYaw;
        entity.prevRotationYawHead = entity.rotationYawHead;
        entity.prevRenderYawOffset = entity.renderYawOffset;
        entity.prevLimbSwingAmount = entity.limbSwingAmount;
        entity.prevSwingProgress = entity.swingProgress;
        if (at || dx * dx + dy * dy + dz * dz > TELEPORT * TELEPORT) {
            entity.setPosition(player.x(), player.y(), player.z());
            entity.prevPosX = entity.lastTickPosX = player.x();
            entity.prevPosY = entity.lastTickPosY = player.y();
            entity.prevPosZ = entity.lastTickPosZ = player.z();
            entity.rotationYaw = entity.prevRotationYaw = player.yaw();
            entity.rotationYawHead = entity.prevRotationYawHead = player.yaw();
            entity.renderYawOffset = entity.prevRenderYawOffset = player.yaw();
            entity.limbSwingAmount = entity.prevLimbSwingAmount = 0;
            return;
        }
        // The server sends a few positions a second: half the way each tick, as the game moves a player it is sent.
        entity.setPosition(entity.posX + dx / 2, entity.posY + dy / 2, entity.posZ + dz / 2);
        entity.rotationYaw = player.yaw();
        entity.rotationYawHead = player.yaw();
        entity.renderYawOffset += Walk.turn(entity.renderYawOffset, player.yaw()) / 2;
        double moved = Math.hypot(dx / 2, dz / 2);
        entity.limbSwingAmount += (Walk.legs(moved) - entity.limbSwingAmount) * 0.4f;
        entity.limbSwing += entity.limbSwingAmount;
        entity.ticksExisted++;
    }

    /** The puppets to draw, within the player render distance. */
    public List<Entity> shown(double x, double z) {
        List<Entity> shown = new ArrayList<Entity>();
        for (Puppet puppet : puppets.values()) {
            Entity e = puppet.entity;
            if (Math.hypot(e.posX - x, e.posZ - z) <= Settings.playerMaxDistance) shown.add(e);
        }
        return shown;
    }

    /** The names of the puppets, for a test. */
    public Set<String> names() {
        return new HashSet<String>(puppets.keySet());
    }

    public void clear() {
        puppets.clear();
    }
}
