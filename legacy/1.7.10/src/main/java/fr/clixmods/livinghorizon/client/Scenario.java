package fr.clixmods.livinghorizon.client;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import fr.clixmods.livinghorizon.LivingHorizon;
import fr.clixmods.livinghorizon.Settings;
import fr.clixmods.livinghorizon.track.Dimensions;
import fr.clixmods.livinghorizon.track.PositionsMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.MinecraftForge;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * A scripted check in the real game, for the headless runs of the game-test skill
 * ({@code legacy-1.7.10.sh mobs}): only in a game started with {@code -Dlh.scenario=<name>},
 * otherwise never made. It makes a flat creative world, summons mobs, moves the player away
 * from them, logs {@code LHTEST} lines and saves screenshots ({@code screenshots/lh-*.png}),
 * then closes the game.
 */
public final class Scenario {
    private final String name;
    private final ClientProxy client;
    private final Queue<Runnable> onServer = new ConcurrentLinkedQueue<Runnable>();
    private boolean started;
    private int ticks = -1;

    private Scenario(String name, ClientProxy client) {
        this.name = name;
        this.client = client;
    }

    /** Starts the scenario the game was started with, if any. */
    static void startIfAsked(ClientProxy client) {
        String name = System.getProperty("lh.scenario");
        if (name == null || name.isEmpty()) return;
        Scenario scenario = new Scenario(name, client);
        FMLCommonHandler.instance().bus().register(scenario);
        MinecraftForge.EVENT_BUS.register(scenario);
        LivingHorizon.LOG.info("LHTEST scenario {}", name);
    }

    /** Makes the world once the title screen shows: the game is not ready before. */
    private void start(Minecraft mc) {
        started = true;
        mc.gameSettings.renderDistanceChunks = 6;
        mc.gameSettings.pauseOnLostFocus = false;
        WorldSettings settings = new WorldSettings(4L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT)
                .enableCommands();
        mc.launchIntegratedServer("lhtest-" + System.currentTimeMillis(), "lhtest", settings);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        for (Runnable task; (task = onServer.poll()) != null; ) task.run();
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (event.phase != TickEvent.Phase.END) return;
        if (!started && mc.currentScreen instanceof GuiMainMenu) start(mc);
        if (mc.thePlayer == null || mc.theWorld == null) return;
        ticks++;
        if ("mobs".equals(name)) mobs(mc);
        if ("players".equals(name)) players(mc);
        if ("impostors".equals(name)) impostors(mc);
        if ("birds".equals(name)) birds(mc);
        if ("optionsbutton".equals(name)) optionsButton(mc);
    }

    /** The *Living Horizon...* button on the game's Options screen, and the settings it opens. */
    private void optionsButton(Minecraft mc) {
        switch (ticks) {
            case 20:
                mc.displayGuiScreen(new net.minecraft.client.gui.GuiOptions(null, mc.gameSettings));
                break;
            case 40: {
                net.minecraft.client.gui.GuiButton found = OptionsButton.lastList != null
                        && OptionsButton.lastList.contains(OptionsButton.last) ? OptionsButton.last : null;
                LivingHorizon.LOG.info("LHTEST button={} at={},{}", found == null ? "missing" : found.displayString,
                        found == null ? -1 : found.xPosition, found == null ? -1 : found.yPosition);
                shot(mc, "options");
                if (found != null) {
                    MinecraftForge.EVENT_BUS.post(new net.minecraftforge.client.event.GuiScreenEvent.ActionPerformedEvent.Post(
                            mc.currentScreen, found, OptionsButton.lastList));
                }
                break;
            }
            case 60:
                LivingHorizon.LOG.info("LHTEST opened={}", mc.currentScreen == null ? "none" : mc.currentScreen.getClass().getSimpleName());
                shot(mc, "settings");
                // The cursor on Simplification Distance, for its tooltip.
                org.lwjgl.input.Mouse.setCursorPosition(mc.displayWidth / 2, mc.displayHeight - (32 + 4 + 22 + 16 + 25 + 10) * 2);
                break;
            case 70:
                shot(mc, "tooltip");
                if (mc.currentScreen instanceof ConfigScreen) ((ConfigScreen) mc.currentScreen).scrollBy(20);
                org.lwjgl.input.Mouse.setCursorPosition(0, 0);
                break;
            case 80:
                shot(mc, "scrolled");
                break;
            case 90:
                LivingHorizon.LOG.info("LHTEST done");
                mc.shutdown();
                break;
            default:
        }
    }

    /** Birds: a flock sent from in front of the player, seen coming, then the switch turned off. */
    private void birds(Minecraft mc) {
        switch (ticks) {
            case 20:
                mc.gameSettings.fovSetting = 50;
                onServer.add(placing(0, 12, 0, -90, -45));
                break;
            case 60:
                client.birds().spawn(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ, 0, Birds.reach());
                break;
            case 100:
                shot(mc, "coming");
                break;
            case 220:
                shot(mc, "nearer");
                Settings.skyBirds = false;
                break;
            case 240:
                shot(mc, "off");
                Settings.skyBirds = true;
                mc.gameSettings.fovSetting = 70;
                break;
            case 250:
                LivingHorizon.LOG.info("LHTEST done");
                mc.shutdown();
                break;
            default:
        }
    }

    /** Simplified images: the same remembered mobs as models, then as pictures, seen through a narrow view; the atlas saved. */
    private void impostors(Minecraft mc) {
        switch (ticks) {
            case 20:
                onServer.add(placing(10, 12, 0, -90, 10));
                break;
            case 60:
                onServer.add(summoning());
                break;
            case 100:
                mc.gameSettings.fovSetting = 10;
                Settings.impostors = false;
                Settings.impostorPlayers = false;
                onServer.add(placing(-70, 9, 0, -90, 0));
                break;
            case 180:
                shot(mc, "models");
                Settings.impostors = true;
                Settings.impostorPlayers = true;
                break;
            case 220:
                shot(mc, "pictures");
                saveAtlas(mc);
                break;
            case 230:
                // From the side, the mobs turned every way: the same views as their models.
                Settings.impostors = false;
                onServer.add(placing(-70, 9, 40, -109, 0));
                break;
            case 260:
                shot(mc, "models-side");
                Settings.impostors = true;
                break;
            case 280:
                shot(mc, "pictures-side");
                break;
            case 290:
                mc.gameSettings.fovSetting = 70;
                LivingHorizon.LOG.info("LHTEST done");
                mc.shutdown();
                break;
            default:
        }
    }

    /** The atlas of pictures as a PNG beside the screenshots, its first rows. */
    private void saveAtlas(Minecraft mc) {
        int texture = client.renderer().impostors().texture();
        if (texture < 0) return;
        int size = Impostors.ATLAS, rows = 256;
        java.nio.ByteBuffer pixels = org.lwjgl.BufferUtils.createByteBuffer(size * size * 4);
        org.lwjgl.opengl.GL11.glBindTexture(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, texture);
        org.lwjgl.opengl.GL11.glGetTexImage(org.lwjgl.opengl.GL11.GL_TEXTURE_2D, 0, org.lwjgl.opengl.GL12.GL_BGRA,
                org.lwjgl.opengl.GL11.GL_UNSIGNED_BYTE, pixels);
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(1024, rows,
                java.awt.image.BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < rows; y++) {
            for (int x = 0; x < 1024; x++) image.setRGB(x, rows - 1 - y, pixels.getInt((y * size + x) * 4));
        }
        try {
            java.io.File file = new java.io.File(mc.mcDataDir, "screenshots/lh-" + name + "-atlas.png");
            javax.imageio.ImageIO.write(image, "png", file);
        } catch (java.io.IOException e) {
            LivingHorizon.LOG.warn("LHTEST atlas not saved", e);
        }
    }

    private Runnable summoning() {
        return new Runnable() {
            @Override
            public void run() {
                World world = MinecraftServer.getServer().worldServers[0];
                world.getGameRules().setOrCreateGameRule("doDaylightCycle", "false");
                world.getGameRules().setOrCreateGameRule("doMobSpawning", "false");
                world.setWorldTime(6000);
                for (int i = 0; i < 16; i++) {
                    EntityLiving mob = i % 5 == 0 ? new EntityVillager(world) : i % 5 == 1 ? new EntitySheep(world)
                            : i % 5 == 2 ? new EntityPig(world) : i % 5 == 3 ? new EntityHorse(world) : new EntityCow(world);
                    mob.setLocationAndAngles(40 + (i % 4) * 4, 4, -12 + (i / 4) * 8, 90 * (i % 4), 0);
                    world.spawnEntityInWorld(mob);
                }
            }
        };
    }

    /** Distant and offline players shared by the server: drawn, each switch turning its own off. */
    private void players(Minecraft mc) {
        if (ticks >= 40 && ticks < 230) {
            double z = -20 + (ticks - 40) * 0.2;
            LivingHorizon.PUBLISHER.offerTestPlayers(java.util.Arrays.asList(
                    test("Walker", 120, z, true, 0f), test("Resting", 60, 10, false, 90f),
                    test("FarAway", 260, -10, false, 90f)));
        }
        switch (ticks) {
            case 20:
                mc.gameSettings.fovSetting = 30;
                onServer.add(placing(0, 12, 0, -90, 3));
                break;
            case 120:
                shot(mc, "shown");
                break;
            case 130:
                Settings.offlinePlayers = false;
                break;
            case 160:
                shot(mc, "online-only");
                Settings.enabled = false;
                break;
            case 190:
                shot(mc, "none");
                Settings.enabled = true;
                Settings.offlinePlayers = true;
                mc.gameSettings.fovSetting = 70;
                break;
            case 200:
                mc.displayGuiScreen(new ConfigScreen(null));
                break;
            case 215:
                shot(mc, "settings");
                mc.displayGuiScreen(null);
                break;
            case 240:
                LivingHorizon.PUBLISHER.offerTestPlayers(java.util.Collections.<PositionsMessage.Player>emptyList());
                LivingHorizon.LOG.info("LHTEST done");
                mc.shutdown();
                break;
            default:
        }
    }

    private static PositionsMessage.Player test(String name, double x, double z, boolean online, float yaw) {
        return new PositionsMessage.Player(name, x, 4, z, yaw, Dimensions.id(0), online, false, null, null, null,
                online ? 0 : System.currentTimeMillis(), true);
    }

    /** Distant mobs: remembered as the player leaves them, drawn near and past the game's far plane, the settings screen. */
    private void mobs(Minecraft mc) {
        switch (ticks) {
            case 20:
                // Next to where the mobs will stand, so that their chunks are loaded.
                onServer.add(placing(10, 12, 0, -90, 10));
                break;
            case 60:
                onServer.add(new Runnable() {
                    @Override
                    public void run() {
                        MinecraftServer server = MinecraftServer.getServer();
                        World world = server.worldServers[0];
                        world.getGameRules().setOrCreateGameRule("doDaylightCycle", "false");
                        world.getGameRules().setOrCreateGameRule("doMobSpawning", "false");
                        world.setWorldTime(6000);
                        for (int i = 0; i < 16; i++) {
                            EntityLiving mob = i % 5 == 0 ? new EntityVillager(world) : i % 5 == 1 ? new EntitySheep(world)
                                    : i % 5 == 2 ? new EntityPig(world) : i % 5 == 3 ? new EntityHorse(world) : new EntityCow(world);
                            mob.setLocationAndAngles(40 + (i % 4) * 4, 4, -12 + (i / 4) * 8, 90, 0);
                            world.spawnEntityInWorld(mob);
                        }
                    }
                });
                break;
            case 100:
                shot(mc, "near");
                String merge = client.renderer().farTerrain().check();
                LivingHorizon.LOG.info("LHTEST distanthorizons={} merge-shader={}",
                        fr.clixmods.livinghorizon.client.compat.DistantHorizons.status(), merge == null ? "linked" : merge);
                break;
            case 110:
                // A narrow view, so that mobs a hundred blocks off show in the picture.
                mc.gameSettings.fovSetting = 30;
                onServer.add(placing(-70, 24, 0, -90, 8));
                break;
            case 200:
                shot(mc, "far");
                break;
            case 210:
                onServer.add(placing(-180, 40, 0, -90, 6));
                break;
            case 300:
                shot(mc, "farther");
                break;
            case 310:
                Settings.distantMobs = false;
                break;
            case 330:
                shot(mc, "off");
                Settings.distantMobs = true;
                break;
            case 335:
                mc.gameSettings.fovSetting = 70;
                break;
            case 340:
                mc.displayGuiScreen(new ConfigScreen(null));
                break;
            case 360:
                shot(mc, "settings");
                mc.displayGuiScreen(null);
                break;
            case 380:
                LivingHorizon.LOG.info("LHTEST done");
                mc.shutdown();
                break;
            default:
        }
    }

    private Runnable placing(final double x, final double y, final double z, final float yaw, final float pitch) {
        return new Runnable() {
            @Override
            public void run() {
                place(x, y, z, yaw, pitch);
            }
        };
    }

    private static void place(double x, double y, double z, float yaw, float pitch) {
        EntityPlayerMP player = (EntityPlayerMP) MinecraftServer.getServer().getConfigurationManager().playerEntityList.get(0);
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.playerNetServerHandler.setPlayerLocation(x, y, z, yaw, pitch);
    }

    private void shot(Minecraft mc, String what) {
        LivingHorizon.LOG.info("LHTEST {} copies={} players={} drawn={} pictures={} flocks={} player={},{},{}", what,
                client.memory().copies().size(), client.players().names(), client.renderer().drawn(),
                client.renderer().pictures(), client.birds().flocks() + client.birds().where(), (int) mc.thePlayer.posX, (int) mc.thePlayer.posY, (int) mc.thePlayer.posZ);
        ScreenShotHelper.saveScreenshot(mc.mcDataDir, "lh-" + name + "-" + what + ".png", mc.displayWidth,
                mc.displayHeight, mc.getFramebuffer());
    }
}
