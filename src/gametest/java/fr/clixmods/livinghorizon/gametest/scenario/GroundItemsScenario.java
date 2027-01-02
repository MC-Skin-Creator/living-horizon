package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.platform.Network;
import fr.clixmods.livinghorizon.render.GhostRenderer;
import fr.clixmods.livinghorizon.render.GroundItems;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.util.Arrays;
import java.util.Locale;
import java.util.Properties;
import java.util.function.Consumer;

/**
 * Items on the ground past the distance the game stops drawing them at ({@link GroundItems}), with its
 * Entity Distance at 50 % and 100 %: how far they show with the setting off and on, in single player
 * and on a server; the same picture as the game's own of a block and of a flat item; gone at once when
 * removed or picked up; left out behind a wall; and what hundreds of them in a mob farm cost.
 */
public final class GroundItemsScenario implements Scenario {
    /** Blocks between two items of the row, and the farthest one. */
    private static final int STEP = 4, LAST = 112;
    private static final int RENDER_DISTANCE = 8;
    private static final int FARM = 400, ROUNDS = 5, FRAMES = 40;

    @Override
    public String name() {
        return "grounditems";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(RENDER_DISTANCE));
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Consumer<String> command = line -> Scene.command(world, line);
            reach(context, command, "single player");
            samePicture(context, world);
            gone(context, world);
            farm(context, world);
        }
        server(context);
    }

    /** A row of items going away from the player, each a little to the side so that none hides another. */
    private static void row(Consumer<String> command) {
        for (int z = STEP; z <= LAST; z += STEP) item(command, z % 8 - 1.5, z, "diamond_block", 1);
    }

    private static void item(Consumer<String> command, double x, double z, String item, int count) {
        command.accept(String.format(Locale.ROOT, "summon item %.2f -60 %.2f {Item:{id:\"minecraft:%s\",count:%d},"
                + "Age:-32768s,PickupDelay:32767s,Motion:[0d,0d,0d]}", x, z, item, count));
    }

    /** How far the items show at 50 % and 100 %, without the setting and with it, as far as it goes. */
    private static void reach(ClientGameTestContext context, Consumer<String> command, String where) {
        row(command);
        for (double scale : new double[]{0.5, 1.0}) {
            entityDistance(context, scale);
            Scene.configure(context, config -> config.groundItems = false);
            context.waitTicks(40);
            double alone = farthest(context, true), sent = farthest(context, false);
            shot(context, where.replace(' ', '-') + "-" + (int) (scale * 100) + "-off");
            Scene.configure(context, config -> {
                config.groundItems = true;
                config.itemMaxDistance = 64;
            });
            context.waitTicks(10);
            double usual = farthest(context, true);
            shot(context, where.replace(' ', '-') + "-" + (int) (scale * 100) + "-on");
            Scene.configure(context, config -> config.itemMaxDistance = FarConfig.MAX_ITEM_DISTANCE);
            context.waitTicks(10);
            double most = farthest(context, true);
            Scene.log(String.format(Locale.ROOT, "grounditems %s, Entity Distance %.0f %%: the game alone %.0f blocks, sent to %.0f,"
                    + " with the setting %.0f at 64 and %.0f at %d", where, scale * 100, alone, sent, usual, most, FarConfig.MAX_ITEM_DISTANCE));
            if (alone > 16 * scale + 1) throw new AssertionError("The game alone draws items to " + alone);
            if (most < sent) throw new AssertionError("An item sent " + sent + " blocks away is drawn to " + most + " only");
            if (usual < Math.min(60, sent) || usual > 65) throw new AssertionError("Items drawn to " + usual + " at a distance of 64");
            Scene.configure(context, config -> config.itemMaxDistance = 64);
        }
    }

    /** A server apart from this game sends items 96 blocks away whatever this client's Entity Distance. */
    private static void server(ClientGameTestContext context) {
        Network.receiver(data -> {
        });
        Properties properties = new Properties();
        properties.setProperty("view-distance", "10");
        try (TestDedicatedServerContext server = context.worldBuilder().setUseConsistentSettings(true).createServer(properties)) {
            server.runCommand("forceload add -16 -16 16 " + (LAST + 16));
            try (var connection = server.connect()) {
                server.runCommand("tp @a 0 -60 0 0 0");
                context.waitTicks(100);
                reach(context, server::runCommand, "server");
            }
        } finally {
            Network.receiver(data -> Minecraft.getInstance().execute(() -> FarPlayerTracker.get().receive(data)));
        }
    }

    /** A block, a flat item and a stack, past the game's distance with the mod, then drawn by the game alone: the same pixels. */
    private static void samePicture(ClientGameTestContext context, TestSingleplayerContext world) {
        clear(context, world);
        Consumer<String> command = line -> Scene.command(world, line);
        item(command, -2, 20, "diamond_block", 1);
        item(command, 0, 20, "iron_sword", 1);
        item(command, 2, 20, "redstone", 64);
        item(command, 4, 20, "gold_block", 64);
        context.waitTicks(20);
        Scene.command(world, "tick freeze");
        context.runOnClient(minecraft -> minecraft.options.fov().set(30));
        entityDistance(context, 0.5);
        context.waitTicks(20);
        int drawn = count(context, true);
        BufferedImage with = read(shot(context, "closer-with"));
        Scene.configure(context, config -> config.groundItems = false);
        context.waitTicks(10);
        int left = count(context, true);
        BufferedImage without = read(shot(context, "closer-without"));
        entityDistance(context, 5);
        context.waitTicks(10);
        int alone = count(context, true);
        BufferedImage game = read(shot(context, "closer-game"));
        entityDistance(context, 0.5);
        Scene.configure(context, config -> config.groundItems = true);
        context.runOnClient(minecraft -> minecraft.options.fov().set(70));
        Scene.command(world, "tick unfreeze");
        int shown = differing(game, without), off = differing(game, with);
        Scene.log("grounditems closer: " + drawn + " with the mod, " + left + " without, " + alone + " by the game alone; pixels of items "
                + shown + ", differing with the mod " + off);
        if (drawn != 4 || left != 0 || alone != 4) throw new AssertionError("Four items: " + drawn + ", " + left + ", " + alone);
        if (shown < 200) throw new AssertionError("The game's picture shows no items");
        if (off > 0) throw new AssertionError(off + " pixels differ from the game's own drawing");
    }

    /** Killed or taken by a hopper, an item is off the screen as soon as the server says so; behind a wall, left out. */
    private static void gone(ClientGameTestContext context, TestSingleplayerContext world) {
        clear(context, world);
        Consumer<String> command = line -> Scene.command(world, line);
        item(command, -2, 30, "diamond_block", 1);
        item(command, 2, 30, "iron_sword", 1);
        context.waitTicks(20);
        int before = count(context, true);
        Scene.command(world, "kill @e[type=item,x=-3,y=-61,z=29,dx=2,dy=3,dz=2]");
        context.waitTicks(3);
        int killed = count(context, true);
        Scene.command(world, "setblock 1 -61 29 hopper");
        Scene.command(world, "setblock 1 -61 30 hopper");
        Scene.command(world, "setblock 2 -61 29 hopper");
        Scene.command(world, "setblock 2 -61 30 hopper");
        context.waitTicks(20);
        int taken = count(context, true);
        Scene.log("grounditems gone: " + before + " drawn, " + killed + " after one is killed, " + taken + " after a hopper takes the other");
        if (before != 2 || killed != 1 || taken != 0) throw new AssertionError("Items: " + before + ", " + killed + ", " + taken);

        // No hopper left to take what comes next.
        Scene.command(world, "fill 1 -61 29 2 -61 30 grass_block");
        item(command, 0, 30, "diamond_block", 1);
        context.waitTicks(20);
        int open = count(context, true);
        Scene.command(world, "fill -6 -60 20 6 -54 20 stone");
        // One that showed is drawn two seconds more (Sighting.LINGER).
        waitFor(context, 0, "An item behind a wall is drawn");
        Scene.command(world, "fill -6 -60 20 6 -54 20 air");
        waitFor(context, 1, "An item whose wall is gone is not drawn");
        Scene.log("grounditems wall: " + open + " before it, none behind it, back once it is gone");
    }

    private static void waitFor(ClientGameTestContext context, int items, String failure) {
        for (int waited = 0; count(context, true) != items; waited++) {
            if (waited > 200) throw new AssertionError(failure);
            context.waitTick();
        }
    }

    /** Hundreds of items in one place, in view and behind a wall: how many are drawn, and what a frame takes. */
    private static void farm(ClientGameTestContext context, TestSingleplayerContext world) {
        clear(context, world);
        String[] drops = {"rotten_flesh", "bone", "arrow", "gunpowder", "string", "iron_sword", "bow", "diamond_block"};
        for (int i = 0; i < FARM; i++) {
            // Apart, and each of a count of its own, or the game merges them.
            item(line -> Scene.command(world, line), i % 20 - 9.5, 24 + (i / 20) * 0.9, drops[i % drops.length], 40 + i % 24);
        }
        context.waitTicks(60);
        int there = count(context, false);
        measure(context, "in view");
        int drawn = count(context, true);
        shot(context, "farm");
        Scene.command(world, "fill -16 -60 18 16 -50 18 stone");
        context.waitTicks(60);
        int hidden = count(context, true);
        measure(context, "behind a wall");
        Scene.log("grounditems farm: " + there + " items, " + drawn + " drawn in view, " + hidden + " behind a wall");
        if (there < FARM || drawn != GroundItems.MOST) throw new AssertionError(drawn + " items drawn of " + there);
        if (hidden > 0) throw new AssertionError(hidden + " items drawn behind a wall");
    }

    /**
     * What the game's thread works for a tick and its frame, the setting off, on, and on without Skip Hidden
     * Mobs, turn about so that a slow drift cancels out. Its processor time: here a frame waits for the tick.
     */
    private static void measure(ClientGameTestContext context, String where) {
        String[] names = {"off", "on", "on, hidden ones drawn"};
        long[][] spent = new long[names.length][ROUNDS];
        ThreadMXBean threads = ManagementFactory.getThreadMXBean();
        long thread = context.computeOnClient(minecraft -> Thread.currentThread().threadId());
        for (int round = 0; round < ROUNDS; round++) {
            for (int way = 0; way < names.length; way++) {
                int chosen = way;
                Scene.configure(context, config -> {
                    config.groundItems = chosen > 0;
                    config.hideOccludedMobs = chosen < 2;
                });
                context.waitTicks(where.equals("in view") || chosen != 1 ? 5 : 45);
                long started = threads.getThreadCpuTime(thread);
                context.waitTicks(FRAMES);
                spent[way][round] = (threads.getThreadCpuTime(thread) - started) / FRAMES;
            }
        }
        StringBuilder line = new StringBuilder("grounditems farm " + where + ", the game's thread per frame:");
        for (int way = 0; way < names.length; way++) {
            Arrays.sort(spent[way]);
            line.append(String.format(Locale.ROOT, " %s %.2f ms;", names[way], spent[way][ROUNDS / 2] / 1e6));
        }
        long tick = context.computeOnClient(minecraft -> {
            long started = System.nanoTime();
            for (int i = 0; i < 1000; i++) {
                GroundItems.tick(minecraft.level, minecraft.gameRenderer.getMainCamera().position(), FarConfig.get());
            }
            return (System.nanoTime() - started) / 1000;
        });
        Scene.log(line + String.format(Locale.ROOT, " choosing them %.3f ms a tick", tick / 1e6));
        Scene.configure(context, config -> config.groundItems = config.hideOccludedMobs = true);
        context.waitTicks(45);
    }

    private static Path shot(ClientGameTestContext context, String name) {
        context.waitTicks(5);
        Path path = context.takeScreenshot("grounditems-" + name);
        Scene.log("screenshot " + path);
        return path;
    }

    private static void clear(ClientGameTestContext context, TestSingleplayerContext world) {
        Scene.command(world, "kill @e[type=item]");
        context.waitTicks(5);
    }

    private static void entityDistance(ClientGameTestContext context, double scale) {
        context.runOnClient(minecraft -> minecraft.options.entityDistanceScaling().set(scale));
    }

    /** Items the game drew in the last frame, or ({@code drawn} false) that the server sends. */
    private static int count(ClientGameTestContext context, boolean drawn) {
        return context.computeOnClient(minecraft -> {
            int count = 0;
            for (Entity entity : minecraft.level.entitiesForRendering()) {
                if (entity instanceof ItemEntity && (!drawn || GhostRenderer.drawnByGame(entity))) count++;
            }
            return count;
        });
    }

    private static double farthest(ClientGameTestContext context, boolean drawn) {
        return context.computeOnClient(minecraft -> {
            double farthest = 0;
            for (Entity entity : minecraft.level.entitiesForRendering()) {
                if (entity instanceof ItemEntity && (!drawn || GhostRenderer.drawnByGame(entity))) {
                    farthest = Math.max(farthest, entity.distanceTo(minecraft.player));
                }
            }
            return farthest;
        });
    }

    private static BufferedImage read(Path path) {
        try {
            return ImageIO.read(path.toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Pixels that differ by more than the sky and the fog do from one frame to the next, a shade or three. */
    private static int differing(BufferedImage one, BufferedImage other) {
        int count = 0;
        for (int y = 0; y < one.getHeight(); y++) {
            for (int x = 0; x < one.getWidth(); x++) {
                int a = one.getRGB(x, y), b = other.getRGB(x, y);
                for (int shift = 0; shift < 24; shift += 8) {
                    if (Math.abs((a >> shift & 255) - (b >> shift & 255)) > 8) {
                        count++;
                        break;
                    }
                }
            }
        }
        return count;
    }
}
