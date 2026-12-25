package fr.clixmods.livinghorizon;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.event.FMLServerStoppingEvent;
import fr.clixmods.livinghorizon.track.PositionPublisher;
import net.minecraftforge.common.DimensionManager;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * The mod's entry point on Minecraft 1.7.10, loaded on a client and on a dedicated server.
 * Nothing here reaches a client class: what only a client does goes through {@link #proxy}.
 */
@Mod(
        modid = LivingHorizon.MOD_ID,
        name = "Living Horizon",
        version = Tags.VERSION,
        // Everything is drawn on the client: a server without the mod, or with another
        // version of it, is joined all the same.
        acceptableRemoteVersions = "*",
        acceptedMinecraftVersions = "[1.7.10]",
        guiFactory = "fr.clixmods.livinghorizon.client.GuiFactory")
public final class LivingHorizon {
    public static final String MOD_ID = "livinghorizon";
    public static final Logger LOG = LogManager.getLogger("Living Horizon");

    @SidedProxy(
            clientSide = "fr.clixmods.livinghorizon.client.ClientProxy",
            serverSide = "fr.clixmods.livinghorizon.CommonProxy")
    public static CommonProxy proxy;
    /** What this game's server shares, dedicated or inside a client's game. */
    public static final PositionPublisher PUBLISHER = new PositionPublisher();

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        Settings.load(event.getSuggestedConfigurationFile());
        proxy.preInit(event);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        Network.channel();
        FMLCommonHandler.instance().bus().register(PUBLISHER);
        proxy.init(event);
        LOG.info("Living Horizon {} loaded on Minecraft {} ({})", Tags.VERSION, Tags.MC_VERSION, proxy.side());
    }

    @Mod.EventHandler
    public void serverStarted(FMLServerStartedEvent event) {
        PUBLISHER.start(DimensionManager.getCurrentSaveRootDirectory());
        LOG.info("Living Horizon: sharing the positions of this server");
    }

    @Mod.EventHandler
    public void serverStopping(FMLServerStoppingEvent event) {
        PUBLISHER.stop();
    }
}
