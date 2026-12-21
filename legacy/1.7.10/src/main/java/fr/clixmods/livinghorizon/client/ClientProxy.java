package fr.clixmods.livinghorizon.client;

import cpw.mods.fml.client.event.ConfigChangedEvent;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.network.FMLNetworkEvent;
import fr.clixmods.livinghorizon.CommonProxy;
import fr.clixmods.livinghorizon.LivingHorizon;
import fr.clixmods.livinghorizon.Network;
import fr.clixmods.livinghorizon.Settings;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.common.MinecraftForge;

/** What only a client does. A dedicated server never loads this class. */
public final class ClientProxy extends CommonProxy {
    private final MobMemory memory = new MobMemory();
    private final SharedPositions shared = new SharedPositions();
    private final FarPlayers players = new FarPlayers(shared);
    private final GhostRenderer renderer = new GhostRenderer(memory, players);
    private final Birds birds = new Birds();

    @Override
    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance().bus().register(this);
        MinecraftForge.EVENT_BUS.register(this);
        Network.channel().register(shared);
        MinecraftForge.EVENT_BUS.register(new OptionsButton());
        Scenario.startIfAsked(this);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        memory.tick();
        players.tick();
        birds.tick();
    }

    @SubscribeEvent
    public void onRenderLast(RenderWorldLastEvent event) {
        renderer.render(event.partialTicks);
        birds.render(event.partialTicks);
    }

    @SubscribeEvent
    public void onLeave(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        memory.forget();
        shared.clear();
        players.clear();
        birds.clear();
    }

    @SubscribeEvent
    public void onConfigChanged(ConfigChangedEvent.OnConfigChangedEvent event) {
        if (!LivingHorizon.MOD_ID.equals(event.modID)) return;
        Settings.config().save();
        Settings.read();
    }

    /** The mob memory, for the debug command and the tests. */
    public MobMemory memory() {
        return memory;
    }

    public FarPlayers players() {
        return players;
    }

    public Birds birds() {
        return birds;
    }

    public GhostRenderer renderer() {
        return renderer;
    }

    @Override
    public String side() {
        return "client";
    }
}
