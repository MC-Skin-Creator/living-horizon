package fr.clixmods.livinghorizon.track;

import com.mojang.authlib.properties.Property;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import fr.clixmods.livinghorizon.LivingHorizon;
import fr.clixmods.livinghorizon.Network;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What a server with the mod shares with the clients with the mod, as the newer versions'
 * publisher does: where every player online is, a few times a second, how they look every few
 * seconds, and where those who logged off were last, every few seconds and as a player joins.
 * The players who logged off are kept in the world, {@code livinghorizon-positions.dat}, in the
 * messages' format. Runs on a dedicated server and on the one inside a client's game.
 */
public final class PositionPublisher {
    /** Ticks between two lists of the players online. */
    private static final int ONLINE_TICKS = 4;
    /** Ticks between two lists of the players who logged off, and two looks. */
    private static final int SLOW_TICKS = 100;
    /** Ticks between two saves of the file, beside the save as the server stops. */
    private static final int SAVE_TICKS = 6000;
    static final String FILE = "livinghorizon-positions.dat";

    /** The players who logged off, by name, where they were last. */
    private final Map<String, PositionsMessage.Player> offline = new LinkedHashMap<String, PositionsMessage.Player>();
    /** Players a test adds to the list as if they were online or had logged off. */
    private volatile List<PositionsMessage.Player> testPlayers = Collections.emptyList();
    private File file;
    private int ticks;
    private boolean changed;

    /** Reads the players who logged off from the world just opened. */
    public void start(File worldFolder) {
        offline.clear();
        file = new File(worldFolder, FILE);
        changed = false;
        if (!file.isFile()) return;
        try {
            PositionsMessage.Saved saved = PositionsMessage.readSaved(Files.readAllBytes(file.toPath()));
            if (saved == null) {
                File bad = new File(worldFolder, FILE + ".bad");
                Files.move(file.toPath(), bad.toPath(), StandardCopyOption.REPLACE_EXISTING);
                LivingHorizon.LOG.warn("Living Horizon: {} did not read, kept as {}", file, bad.getName());
                return;
            }
            for (PositionsMessage.Player player : saved.players()) offline.put(player.name(), player);
        } catch (IOException e) {
            LivingHorizon.LOG.warn("Living Horizon: {} could not be read", file, e);
        }
    }

    public void stop() {
        save();
        offline.clear();
        file = null;
    }

    /** For a test: players shared as if they were there. */
    public void offerTestPlayers(List<PositionsMessage.Player> players) {
        testPlayers = new ArrayList<PositionsMessage.Player>(players);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || file == null) return;
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) return;
        ticks++;
        boolean slow = ticks % SLOW_TICKS == 0;
        List<EntityPlayerMP> players = players(server);
        if (ticks % ONLINE_TICKS == 0 && !players.isEmpty()) {
            List<PositionsMessage.Player> online = new ArrayList<PositionsMessage.Player>();
            for (EntityPlayerMP player : players) online.add(describe(player, true, slow));
            for (PositionsMessage.Player test : testPlayers) if (test.online()) online.add(test);
            byte[] message = PositionsMessage.players(online);
            for (EntityPlayerMP player : players) Network.send(message, player);
        }
        if (slow) for (EntityPlayerMP player : players) sendOffline(player);
        if (ticks % SAVE_TICKS == 0) save();
    }

    @SubscribeEvent
    public void onJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.player instanceof EntityPlayerMP)) return;
        if (offline.remove(event.player.getCommandSenderName()) != null) changed = true;
        sendOffline((EntityPlayerMP) event.player);
    }

    @SubscribeEvent
    public void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.player instanceof EntityPlayerMP)) return;
        PositionsMessage.Player last = describe((EntityPlayerMP) event.player, false, true);
        offline.put(last.name(), last);
        changed = true;
    }

    private void sendOffline(EntityPlayerMP to) {
        List<PositionsMessage.Player> list = new ArrayList<PositionsMessage.Player>(offline.values());
        for (PositionsMessage.Player test : testPlayers) if (!test.online()) list.add(test);
        for (byte[] message : PositionsMessage.offline(list)) Network.send(message, to);
    }

    /** A player as the messages carry them; with how they look when {@code full}. */
    static PositionsMessage.Player describe(EntityPlayerMP player, boolean online, boolean full) {
        PositionsMessage.Look look = null;
        if (full) {
            Property textures = null;
            for (Property property : player.getGameProfile().getProperties().get("textures")) textures = property;
            look = new PositionsMessage.Look(textures == null ? null : textures.getValue(),
                    textures == null ? null : textures.getSignature(), Collections.<String>emptyList());
        }
        return new PositionsMessage.Player(player.getCommandSenderName(), player.posX, player.posY, player.posZ,
                player.rotationYawHead, Dimensions.id(player.dimension), online, player.ridingEntity != null, null,
                null, look, online ? 0 : System.currentTimeMillis(), false, false, 0f);
    }

    @SuppressWarnings("unchecked")
    private static List<EntityPlayerMP> players(MinecraftServer server) {
        return new ArrayList<EntityPlayerMP>(server.getConfigurationManager().playerEntityList);
    }

    private void save() {
        if (file == null || !changed) return;
        try {
            byte[] bytes = PositionsMessage.saved(new ArrayList<PositionsMessage.Player>(offline.values()),
                    Collections.<PositionsMessage.Mob>emptyList());
            File temporary = new File(file.getPath() + ".tmp");
            Files.write(temporary.toPath(), bytes);
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            changed = false;
        } catch (IOException e) {
            LivingHorizon.LOG.warn("Living Horizon: {} could not be written", file, e);
        }
    }

    /** The players who logged off, for a test. */
    List<PositionsMessage.Player> offline() {
        return new ArrayList<PositionsMessage.Player>(offline.values());
    }
}
