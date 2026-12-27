package fr.clixmods.livinghorizon.gametest;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.ServerConfig;
import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorKey;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

/**
 * What the scenarios share: a known starting point, a flat world, mobs in rows,
 * screenshots, and log lines easy to find.
 *
 * <p>The window is 854x480 and the GUI scale 1, so a screenshot shows the world in real
 * pixels. Screenshots land in {@code build/run/clientGameTest/screenshots/}, numbered in
 * the order they are taken.
 */
public final class Scene {
    /** Every line a scenario logs starts with this, to grep the log for. */
    public static final String LOG = "LHTEST ";

    private Scene() {
    }

    /**
     * Runs what a scenario checks, and says how it went before its world closes: with Distant Horizons
     * the game may hang there for good, and what follows (an error, "done") is never written.
     */
    public static void verdict(Scenario scenario, Runnable checks) {
        try {
            checks.run();
        } catch (RuntimeException | Error e) {
            log("scenario " + scenario.name() + " failed: " + e.getMessage());
            throw e;
        }
        log("scenario " + scenario.name() + " passed");
    }

    public static void log(String line) {
        System.out.println(LOG + line);
    }

    /** The interface hidden (F1) or shown, for screenshots of the world alone. From 26.2 the HUD holds it, and only toggles. */
    public static void hideGui(Minecraft minecraft, boolean hide) {
        //? if >=26.2 {
        /*if (minecraft.gui.hud.isHidden() != hide) minecraft.gui.hud.toggle();
        *///?} else
        minecraft.options.hideGui = hide;
    }

    /**
     * Turns on the shader pack named by {@code -Plh.shaderpack=<folder>} (run.sh's
     * {@code --shaders}), when Iris is loaded: copied into Iris's folder, chosen and loaded.
     * Through reflection, Iris being no dependency of the mod. Nothing without the property.
     */
    static void shaderPack(ClientGameTestContext context) {
        String folder = System.getProperty("livinghorizon.shaderpack", "");
        if (folder.isBlank()) return;
        if (!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("iris")) {
            throw new AssertionError("A shader pack was given, but Iris is not loaded");
        }
        context.runOnClient(minecraft -> {
            try {
                java.nio.file.Path source = java.nio.file.Path.of(folder);
                Class<?> iris = Class.forName("net.irisshaders.iris.Iris");
                java.nio.file.Path packs = (java.nio.file.Path) iris.getMethod("getShaderpacksDirectory").invoke(null);
                java.nio.file.Path target = packs.resolve(source.getFileName());
                try (var files = java.nio.file.Files.walk(source)) {
                    for (java.nio.file.Path file : (Iterable<java.nio.file.Path>) files::iterator) {
                        java.nio.file.Path to = target.resolve(source.relativize(file).toString());
                        if (java.nio.file.Files.isDirectory(file)) java.nio.file.Files.createDirectories(to);
                        else java.nio.file.Files.copy(file, to, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    }
                }
                Object config = iris.getMethod("getIrisConfig").invoke(null);
                config.getClass().getMethod("setShaderPackName", String.class).invoke(config, source.getFileName().toString());
                config.getClass().getMethod("setShadersEnabled", boolean.class).invoke(config, true);
                config.getClass().getMethod("save").invoke(config);
                iris.getMethod("reload").invoke(null);
                log("shader pack " + source.getFileName());
            } catch (ReflectiveOperationException | java.io.IOException e) {
                throw new IllegalStateException("Could not load the shader pack " + folder, e);
            }
        });
    }

    /**
     * Turns on the resource packs given by {@code -Plh.resourcepacks=<folder>} (run.sh's
     * {@code --pack}): every zip in it, copied into the game's folder, on top of the others.
     * Nothing without the property.
     */
    static void resourcePacks(ClientGameTestContext context) {
        String folder = System.getProperty("livinghorizon.resourcepacks", "");
        if (folder.isBlank()) return;
        java.util.List<String> ids = context.computeOnClient(minecraft -> {
            java.util.List<String> names = new java.util.ArrayList<>();
            try (var files = java.nio.file.Files.list(java.nio.file.Path.of(folder))) {
                for (java.nio.file.Path zip : files.filter(file -> file.toString().endsWith(".zip")).sorted().toList()) {
                    java.nio.file.Files.copy(zip, minecraft.getResourcePackDirectory().resolve(zip.getFileName().toString()),
                            java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    names.add("file/" + zip.getFileName());
                }
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException("Could not copy the resource packs of " + folder, e);
            }
            return names;
        });
        packs(context, ids, true);
    }

    /**
     * Turns these resource packs on, on top of the others, or off, by their id in the pack
     * list ({@code file/<name>} for one in the game's folder), and waits for the game to read them.
     */
    public static void packs(ClientGameTestContext context, java.util.List<String> ids, boolean on) {
        boolean changed = context.computeOnClient(minecraft -> {
            var repository = minecraft.getResourcePackRepository();
            repository.reload();
            boolean any = false;
            for (String id : ids) {
                if (!repository.isAvailable(id)) {
                    throw new AssertionError("No resource pack " + id + ", there are " + repository.getAvailableIds());
                }
                any |= on ? repository.addPack(id) : repository.removePack(id);
            }
            minecraft.options.updateResourcePacks(repository);
            log("resource packs " + repository.getSelectedIds());
            return any;
        });
        if (!changed) return;
        context.waitFor(minecraft -> minecraft.getOverlay() == null);
        context.waitTicks(5);
    }

    /** Back to the defaults between scenarios: settings, options, no screen. */
    static void reset(ClientGameTestContext context) {
        context.setScreen(() -> null);
        context.runOnClient(minecraft -> {
            minecraft.options.guiScale().set(1);
            minecraft.options.fov().set(70);
            minecraft.options.renderDistance().set(12);
            minecraft.options.entityDistanceScaling().set(1.0);
            // The menus' blur is drawn on the CPU here: frames of the loading screen slow enough
            // with it for a new world to time out before it loads.
            minecraft.options.menuBackgroundBlurriness().set(0);
            FarConfig defaults = new FarConfig();
            FarConfig config = FarConfig.get();
            // Field by field: the config object is the one the mod holds.
            for (var field : FarConfig.class.getFields()) {
                if (java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
                try {
                    field.set(config, field.get(defaults));
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
            // Birds and the easter eggs move on their own: off, so that two screenshots compare.
            config.skyBirds = false;
            config.easterEggs = false;
        });
    }

    /**
     * The distant mobs of these kinds of the game stand still where they were left, for pictures taken one after the
     * other to have them at the same place: past the chunks held, they walk on the far terrain's ground.
     */
    public static void still(FarConfig config, String... kinds) {
        for (String kind : kinds) config.stillMobTypes.add("minecraft:" + kind);
    }

    /** Changes the mod's settings, on the render thread. Nothing is saved. */
    public static void configure(ClientGameTestContext context, Consumer<FarConfig> change) {
        context.runOnClient(minecraft -> change.accept(FarConfig.get()));
    }

    /**
     * A new flat world at noon, still: no day cycle, no weather, no mobs spawning. The
     * player stands at 0, 0 facing south (+z). Close it when done (try-with-resources).
     */
    /**
     * The far terrain's depth and fade left alone or worked on as by default, the distant mobs kept
     * either way: left alone, the ground is drawn as without the mod. Turning the distant mobs off and
     * on again loses them for seconds, and <i>enabled</i> turns the distant players off only.
     */
    public static void farDepth(FarConfig config, boolean on) {
        config.depthOcclusion = config.optDhFade = on;
    }

    public static TestSingleplayerContext flatWorld(ClientGameTestContext context) {
        TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(true).create();
        // The chunks round the player draw slowly without a graphics card.
        context.waitTicks(100);
        // The game rules took ids of their own in 1.21.11; the old names are refused there.
        //? if >=1.21.11 {
        command(world, "gamerule advance_time false");
        command(world, "gamerule spawn_mobs false");
        //?} else {
        /*command(world, "gamerule doDaylightCycle false");
        command(world, "gamerule doMobSpawning false");
        *///?}
        command(world, "weather clear");
        command(world, "time set noon");
        command(world, "tp @a 0 ~ 0 0 0");
        context.waitTicks(5);
        waitForServerChunks(context, world);
        return world;
    }

    /** Chunks along each side of the player the server must tick before a scenario summons anything. */
    private static final int SERVER_CHUNKS = 2;

    /**
     * Waits until the server ticks the chunks round the player, their mobs with them: a mob summoned
     * in a chunk whose mobs it has not loaded is never ticked nor sent to the client, and the scenario
     * looking for it sees nothing. Fails when it never does ({@code ServerTaskTimeMixin}).
     */
    private static void waitForServerChunks(ClientGameTestContext context, TestSingleplayerContext world) {
        for (int waited = 0; ; waited += 5) {
            String missing = world.getServer().computeOnServer(server -> {
                ServerLevel level = server.overworld();
                BlockPos at = server.getPlayerList().getPlayers().get(0).blockPosition();
                for (int dz = -SERVER_CHUNKS; dz <= SERVER_CHUNKS; dz++) {
                    for (int dx = -SERVER_CHUNKS; dx <= SERVER_CHUNKS; dx++) {
                        BlockPos chunk = at.offset(dx * 16, 0, dz * 16);
                        if (!level.isPositionEntityTicking(chunk)) return (chunk.getX() >> 4) + ", " + (chunk.getZ() >> 4);
                    }
                }
                return null;
            });
            if (missing == null) return;
            if (waited >= 400) {
                throw new AssertionError("The server never ticked the chunk " + missing + " round the player: a mob summoned there"
                        + " would never be sent");
            }
            context.waitTicks(5);
        }
    }

    /**
     * Waits until every chunk in view is drawn, for a scenario that compares whole pictures. The test
     * API's own wait for the chunks to arrive never ends here: it wants the whole square of the render
     * distance, and the server sends no corners past a few chunks.
     */
    public static void waitForTerrain(ClientGameTestContext context, TestSingleplayerContext world) {
        context.waitFor(Scene::terrainReceived, 60 * 20);
        //? if >=26.2 {
        /*world.getConnection().waitForChunksRender(false);
        *///?} elif >=26.1 {
        /*world.getClientLevel().waitForChunksRender(false);
        *///?} else
        world.getClientWorld().waitForChunksRender(false);
    }

    /** Whether the client holds every chunk the server sends round the player. */
    private static boolean terrainReceived(Minecraft minecraft) {
        int distance = minecraft.options.getEffectiveRenderDistance();
        int middleX = minecraft.player.getBlockX() >> 4, middleZ = minecraft.player.getBlockZ() >> 4;
        for (int z = middleZ - distance; z <= middleZ + distance; z++) {
            for (int x = middleX - distance; x <= middleX + distance; x++) {
                if (ChunkTrackingView.isWithinDistance(middleX, middleZ, distance, x, z, true)
                        && minecraft.level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false) == null) return false;
            }
        }
        return true;
    }

    public static void command(TestSingleplayerContext world, String command) {
        world.getServer().runCommand(command);
    }

    /**
     * One mob standing still ({@code NoAI}) relative to the player, turned to {@code yaw}
     * (0 faces south, away from a player at the start; 180 faces the player).
     */
    public static void summon(TestSingleplayerContext world, String type, double x, double z, float yaw) {
        command(world, "execute at @p run summon " + type + " ~" + x + " ~ ~" + z
                + " {NoAI:1b,Rotation:[" + yaw + "f,0f]}");
    }

    /**
     * A row of mobs across the view, {@code z} blocks ahead, {@code spacing} apart, each
     * kind {@code each} times, turned 45 degrees more each time.
     */
    public static void row(TestSingleplayerContext world, String[] types, int each, double z, double spacing) {
        int count = types.length * each, i = 0;
        for (String type : types) {
            for (int n = 0; n < each; n++, i++) {
                summon(world, type, (i - (count - 1) / 2.0) * spacing, z, i * 45 % 360);
            }
        }
    }

    /** Takes a screenshot after letting a few frames settle; where it was saved. */
    public static java.nio.file.Path screenshot(ClientGameTestContext context, Scenario scenario, String name) {
        context.waitTicks(5);
        context.runOnClient(minecraft -> readySodium());
        java.nio.file.Path path = context.takeScreenshot(scenario.name() + "-" + name);
        log("screenshot " + path);
        return path;
    }

    /**
     * Has Sodium work out its terrain's uniforms again. From 0.9.4 it does so once a frame, told apart in a
     * step of the game's loop that the frame drawn for a test screenshot goes without: on 26.1 it threw there
     * ("Global terrain uniforms have not been updated"). Nothing to do with a Sodium that has no such step.
     */
    private static void readySodium() {
        try {
            Class<?> renderer = Class.forName("net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer");
            Object drawing = renderer.getMethod("instanceNullable").invoke(null);
            if (drawing == null) return;
            java.lang.reflect.Field field = renderer.getDeclaredField("uniformBufferManager");
            field.setAccessible(true);
            Object uniforms = field.get(drawing);
            if (uniforms != null) uniforms.getClass().getMethod("prepareFrame").invoke(uniforms);
        } catch (ReflectiveOperationException absent) {
            // Without Sodium, or with one that needs none of it.
        }
    }

    /**
     * The last frame the game drew itself, as it is on screen. A test screenshot draws a
     * frame of its own, outside the game's loop, where the debug gizmos (boxes, crosses)
     * cannot be collected: this one has them. Saved next to the other screenshots; where.
     */
    public static java.nio.file.Path screenshotFrame(ClientGameTestContext context, Scenario scenario, String name) {
        context.waitTicks(5);
        //? if >=1.21.11 {
        java.nio.file.Path path = net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir()
                .resolve("screenshots").resolve("frame_" + scenario.name() + "-" + name + ".png");
        java.util.concurrent.CompletableFuture<Void> saved = new java.util.concurrent.CompletableFuture<>();
        //? if >=26.3 {
        /*// With OpenGL, Distant Horizons 3.4.1 leaves the framebuffer the game reads textures with
        // no colour to read: every picture the game takes is black from then on.
        if (context.computeOnClient(minecraft -> straightFromTexture(minecraft.gameRenderer.mainRenderTarget(), path))) {
            log("screenshot " + path);
            return path;
        }
        *///?}
        context.runOnClient(minecraft -> net.minecraft.client.Screenshot.takeScreenshot(minecraft.getMainRenderTarget(),
                image -> {
                    try (image) {
                        java.nio.file.Files.createDirectories(path.getParent());
                        image.writeToFile(path);
                        saved.complete(null);
                    } catch (java.io.IOException e) {
                        saved.completeExceptionally(e);
                    }
                }));
        while (!saved.isDone()) context.waitTick();
        saved.join();
        log("screenshot " + path);
        return path;
        //?} else {
        /*return screenshot(context, scenario, name);
        *///?}
    }

    //? if >=26.3 {
    /*/^* The picture read from its texture with OpenGL, through no framebuffer; false with Vulkan. ^/
    private static boolean straightFromTexture(com.mojang.blaze3d.pipeline.RenderTarget target, java.nio.file.Path path) {
        if (!(target.getColorTexture() instanceof com.mojang.renderpearl.backend.opengl.GlTexture texture)) return false;
        int w = target.width, h = target.height;
        java.nio.ByteBuffer pixels = org.lwjgl.system.MemoryUtil.memAlloc(w * h * 4);
        int bound = org.lwjgl.opengl.GL11C.glGetInteger(org.lwjgl.opengl.GL11C.GL_TEXTURE_BINDING_2D);
        int packed = org.lwjgl.opengl.GL11C.glGetInteger(org.lwjgl.opengl.GL21C.GL_PIXEL_PACK_BUFFER_BINDING);
        int row = org.lwjgl.opengl.GL11C.glGetInteger(org.lwjgl.opengl.GL11C.GL_PACK_ROW_LENGTH);
        try {
            org.lwjgl.opengl.GL15C.glBindBuffer(org.lwjgl.opengl.GL21C.GL_PIXEL_PACK_BUFFER, 0);
            org.lwjgl.opengl.GL11C.glPixelStorei(org.lwjgl.opengl.GL11C.GL_PACK_ROW_LENGTH, 0);
            org.lwjgl.opengl.GL11C.glBindTexture(org.lwjgl.opengl.GL11C.GL_TEXTURE_2D, texture.glId());
            org.lwjgl.opengl.GL11C.glGetTexImage(org.lwjgl.opengl.GL11C.GL_TEXTURE_2D, 0, org.lwjgl.opengl.GL11C.GL_RGBA,
                    org.lwjgl.opengl.GL11C.GL_UNSIGNED_BYTE, pixels);
            java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int at = 4 * ((h - 1 - y) * w + x);
                    image.setRGB(x, y, (pixels.get(at) & 255) << 16 | (pixels.get(at + 1) & 255) << 8 | pixels.get(at + 2) & 255);
                }
            }
            java.nio.file.Files.createDirectories(path.getParent());
            javax.imageio.ImageIO.write(image, "png", path.toFile());
            return true;
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        } finally {
            org.lwjgl.opengl.GL11C.glBindTexture(org.lwjgl.opengl.GL11C.GL_TEXTURE_2D, bound);
            org.lwjgl.opengl.GL11C.glPixelStorei(org.lwjgl.opengl.GL11C.GL_PACK_ROW_LENGTH, row);
            org.lwjgl.opengl.GL15C.glBindBuffer(org.lwjgl.opengl.GL21C.GL_PIXEL_PACK_BUFFER, packed);
            org.lwjgl.system.MemoryUtil.memFree(pixels);
        }
    }
    *///?}

    /** The impostor pages as they are in memory, at half size, side by side; where it was saved. */
    public static java.nio.file.Path screenshotAtlas(ClientGameTestContext context, Scenario scenario) {
        context.setScreen(AtlasScreen::new);
        // A packed page is drawn once read back from the graphics card, frames later from 1.21.5.
        context.waitTicks(1);
        context.waitFor(client -> fr.clixmods.livinghorizon.render.impostor.ImpostorPreview.ready(), 200);
        java.nio.file.Path path = screenshot(context, scenario, "atlas");
        context.setScreen(() -> null);
        return path;
    }

    /**
     * Where one baked sheet is in the atlas screenshot: left, top, width and height in its
     * pixels, laid out as {@link AtlasScreen} draws the pages. Null when the sheet is not baked.
     */
    public static int @Nullable [] atlasRect(ImpostorKey key) {
        ImpostorAtlas.Sheet sheet = ImpostorAtlas.sheet(key);
        if (sheet == null) return null;
        int width = minecraft().getWindow().getGuiScaledWidth();
        int x = 0, y = 0, line = 0;
        for (int number = 0; number < ImpostorAtlas.pages(); number++) {
            int wide = ImpostorAtlas.pageWidth(number), tall = ImpostorAtlas.pageHeight(number);
            if (tall == 0) continue;
            if (x + wide / 2 > width) {
                x = 0;
                y += line + 8;
                line = 0;
            }
            if (number == sheet.page()) {
                int rowHeight = sheet.tile();
                return new int[]{x, y + sheet.row() * rowHeight / 2, wide / 2, rowHeight * sheet.tall() / 2};
            }
            x += wide / 2 + 8;
            line = Math.max(line, tall / 2);
        }
        return null;
    }

    /**
     * Where each frame of a trimmed sheet went in the atlas screenshot ({@link #atlasRect}): left,
     * top, width and height in its pixels, null for a frame that shows nothing; null for a sheet that
     * is not baked or not trimmed.
     */
    public static int @Nullable [][] atlasFrames(ImpostorKey key) {
        ImpostorAtlas.Sheet sheet = ImpostorAtlas.sheet(key);
        int[] strip = atlasRect(key);
        if (sheet == null || strip == null || sheet.rects() == null) return null;
        int[][] frames = new int[sheet.rects().length][];
        for (int frame = 0; frame < frames.length; frame++) {
            int[] rect = fr.clixmods.livinghorizon.render.impostor.TrimmedFrames.rect(sheet.rects()[frame]);
            if (rect != null) frames[frame] = new int[]{strip[0] + rect[4] / 2, strip[1] + rect[5] / 2, rect[2] / 2, rect[3] / 2};
        }
        return frames;
    }

    /** The impostor pages, for {@link #screenshotAtlas}. */
    private static final class AtlasScreen extends Screen {
        AtlasScreen() {
            super(Component.literal("atlas"));
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.fill(0, 0, width, height, 0xFF7090B0);
            int x = 0, y = 0, line = 0;
            for (int number = 0; number < ImpostorAtlas.pages(); number++) {
                int wide = ImpostorAtlas.pageWidth(number), tall = ImpostorAtlas.pageHeight(number);
                if (tall == 0) continue;
                if (x + wide / 2 > width) {
                    x = 0;
                    y += line + 8;
                    line = 0;
                }
                var page = ImpostorAtlas.shownId(number);
                if (page == null) {
                    // Laid out all the same, as atlasRect counts it.
                    x += wide / 2 + 8;
                    line = Math.max(line, tall / 2);
                    continue;
                }
                //? if >=1.21.6 {
                graphics.blit(page, x, y, x + wide / 2, y + tall / 2, 0f, 1f, 0f, 1f);
                //?} else {
                /*graphics.blit(net.minecraft.client.renderer.rendertype.RenderTypes::guiTextured, page, x, y, 0f, 0f, wide / 2, tall / 2, wide, tall, wide, tall);
                *///?}
                x += wide / 2 + 8;
                line = Math.max(line, tall / 2);
            }
        }

        @Override
        public boolean isPauseScreen() {
            return false;
        }
    }

    public static Minecraft minecraft() {
        return Minecraft.getInstance();
    }

    /** Replaces the server's settings, read again while it runs; what they were, null for no file, to put back. */
    public static @Nullable String serverSettings(@Nullable String text) {
        Path settings = Platform.configDir().resolve(ServerConfig.FILE);
        try {
            String before = Files.exists(settings) ? Files.readString(settings) : null;
            if (text == null) Files.deleteIfExists(settings);
            else Files.writeString(settings, text);
            return before;
        } catch (IOException e) {
            throw new AssertionError("could not change " + settings, e);
        }
    }
}
