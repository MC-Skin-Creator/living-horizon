package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.DepthFar;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.PolygonStats;
import fr.clixmods.livinghorizon.ui.ImpostorScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL15C;
import org.lwjgl.opengl.GL45C;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The video memory F3 says the simplified images take ({@link ImpostorAtlas#videoMemory}) against
 * what OpenGL says their textures and buffers take, level by level: every texture the mod names under
 * {@code livinghorizon:impostors/} (pages, normal maps, glow layers, tables, previews), the targets the views are
 * drawn in and the picture thread's own, and under a shader pack the live tiles' texture. Taken with mobs
 * pictured, with the impostor screen open (its previews), once it closed, and after Normal Map was turned
 * off (pages of another layout). With the game on OpenGL only. Screenshot {@code videomemory-f3}: the line in F3 (the mod's panel before 1.21.9).
 */
public final class VideoMemoryScenario implements Scenario {
    /** The spider's eyes glow: its page gets a glow layer, counted with the pages. */
    private static final String[] MOBS = {"cow", "pig", "villager", "sheep", "horse", "spider"};

    @Override
    public String name() {
        return "videomemory";
    }

    @Override
    public void run(ClientGameTestContext context) {
        Scene.configure(context, config -> {
            defaults(config);
            config.impostorOctaNormals = true;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            double ground = context.computeOnClient(minecraft -> minecraft.player.getY());
            // The spider stays.
            Scene.command(world, "difficulty easy");
            for (int i = 0; i < MOBS.length; i++) {
                Scene.command(world, String.format(Locale.ROOT, "summon %s %.1f %.2f 24 {NoAI:1b,PersistenceRequired:1b,Rotation:[160f,0f]}",
                        MOBS[i], (i - MOBS.length / 2) * 2.5, ground));
            }
            Scene.command(world, String.format(Locale.ROOT, "tp @p 0.5 %.2f 4.5 0 10", ground));
            waitForPictures(context);
            compare(context, "pictured");
            if (context.computeOnClient(VideoMemoryScenario::glowLayers) == 0) {
                throw new AssertionError("The spider's page has no glow layer to count");
            }

            context.runOnClient(minecraft -> minecraft.setScreen(new ImpostorScreen(null)));
            context.waitTicks(60);
            long previews = compare(context, "screen open")[2];
            if (previews == 0) throw new AssertionError("The impostor screen showed no preview to count");
            context.runOnClient(minecraft -> minecraft.setScreen(null));
            // Previews are kept 5 s once no screen asks for them.
            context.waitTicks(140);
            if (compare(context, "screen closed")[2] != 0) throw new AssertionError("Previews still counted once thrown away");

            Scene.configure(context, config -> {
                defaults(config);
                config.impostorOctaNormals = false;
            });
            waitForPictures(context);
            compare(context, "normal map off");

            context.runOnClient(minecraft -> showF3(minecraft, true));
            context.waitTicks(10);
            Scene.screenshot(context, this, "f3");
            //? if >=1.21.9 {
            // The mod's F3 line is on from the start, a first game with no file of F3's lines too.
            if (!context.computeOnClient(minecraft -> minecraft.debugEntries.isCurrentlyEnabled(
                    fr.clixmods.livinghorizon.debug.DebugHudEntry.of(
                            fr.clixmods.livinghorizon.debug.DebugTopic.IMPOSTORS).id))) {
                throw new AssertionError("The mod's F3 line is not shown by default");
            }
            //?}
            context.runOnClient(minecraft -> showF3(minecraft, false));
        } finally {
            Scene.configure(context, VideoMemoryScenario::defaults);
        }
    }

    /** F3 shown or hidden; before 1.21.9, the mod's panel, which F3 does not show. */
    private static void showF3(Minecraft minecraft, boolean shown) {
        //? if >=1.21.11 {
        minecraft.debugEntries.setOverlayVisible(shown);
        //?} elif >=1.21.9 {
        /*minecraft.debugEntries.setF3Visible(shown);
        *///?} else {
        /*FarConfig.get().debugHud = shown;
        *///?}
    }

    /** Waits until every mob is drawn as a picture and nothing waits, at most 30 s. */
    private static void waitForPictures(ClientGameTestContext context) {
        for (int waited = 0; waited < 600; waited += 20) {
            context.waitTicks(20);
            if (context.computeOnClient(minecraft -> PolygonStats.impostors()) == MOBS.length
                    && context.computeOnClient(minecraft -> ImpostorAtlas.waiting()) == 0) break;
        }
        // The read-back buffers of the last bakes closed.
        context.waitTicks(20);
    }

    /**
     * What the mod counts against what OpenGL says, logged; fails when they differ. The mod's pages,
     * previews and baking, in bytes.
     */
    private static long[] compare(ClientGameTestContext context, String when) {
        return context.computeOnClient(minecraft -> {
            ImpostorAtlas.VideoMemory memory = ImpostorAtlas.videoMemory();
            long buffers = liveBuffers();
            Census census = census(minecraft);
            long pages = memory.mobs() + memory.players(), baking = memory.baking() - buffers;
            Scene.log(String.format(Locale.ROOT,
                    "videomemory %s: F3 %.2f MB (pages %.2f, previews %.2f, baking %.2f with %.2f of read-back buffers),"
                            + " OpenGL %.2f MB (pages %.2f, previews %.2f, baking %.2f), budget count %.2f MB, %d sheets",
                    when, mb(memory.total()), mb(pages), mb(memory.previews()), mb(memory.baking()), mb(buffers),
                    mb(census.total()), mb(census.pages), mb(census.previews), mb(census.baking),
                    mb(ImpostorAtlas.memory(false) + ImpostorAtlas.memory(true)), ImpostorAtlas.sheets()));
            // With Vulkan (from 26.2) there is no OpenGL to ask: the count is logged, not compared.
            if (DepthFar.openGl() && (census.pages != pages || census.previews != memory.previews() || census.baking != baking)) {
                throw new AssertionError("Video memory counted wrong " + when + ": pages " + pages + " vs " + census.pages
                        + ", previews " + memory.previews() + " vs " + census.previews + ", baking " + baking + " vs " + census.baking);
            }
            return new long[]{pages, memory.mobs(), memory.previews(), baking};
        });
    }

    private record Census(long pages, long previews, long baking) {
        long total() {
            return pages + previews + baking;
        }
    }

    /** What OpenGL says the mod's textures and buffers for the simplified images take. */
    private static Census census(Minecraft minecraft) {
        Set<Integer> seen = new HashSet<>();
        long pages = 0, previews = 0, baking = 0;
        for (Map.Entry<?, ?> entry : registered(minecraft).entrySet()) {
            String name = entry.getKey().toString();
            if (!name.startsWith(LivingHorizonClient.MOD_ID + ":impostors/")) continue;
            // From 26.4 the manager files an entry of its own, which holds the texture its provider served,
            // or none yet for a texture nothing drew (a preview scrolled out of the screen): then the
            // texture the provider holds.
            Object texture = entry.getValue(), served = field(texture.getClass(), texture, "current");
            Object provider = served == null ? field(texture.getClass(), texture, "provider") : null;
            if (provider != null) served = field(provider.getClass(), provider, "handle");
            int id = glId(served != null ? served : texture);
            if (id == 0 || !seen.add(id)) continue;
            if (name.endsWith("_preview")) previews += textureBytes(id);
            // The live tiles' texture, under a shader pack: drawn into each frame, counted with the baking.
            else if (name.equals(fr.clixmods.livinghorizon.render.impostor.LiveTiles.ID.toString())) baking += textureBytes(id);
            else pages += textureBytes(id);
        }
        // The targets views are drawn in, colour and depth, kept by the backend.
        Object backend = field(ImpostorAtlas.class, null, "BACKEND");
        Object targets = backend == null ? null : field(backend.getClass(), backend, "targets");
        if (targets instanceof Map<?, ?> map) {
            for (Object target : map.values()) {
                for (String part : new String[]{"color", "depth"}) {
                    int id = glIdOf(targetPart(target, part));
                    if (id != 0 && seen.add(id)) baking += textureBytes(id);
                }
            }
        }
        // The picture thread's target and vertex buffer, in a context sharing the game's objects.
        try {
            Class<?> thread = Class.forName("fr.clixmods.livinghorizon.render.impostor.BakeThread");
            for (String part : new String[]{"colour", "depthTexture"}) {
                Object id = field(thread, null, part);
                if (id instanceof Integer name && name != 0 && seen.add(name)) baking += textureBytes(name);
            }
            if (field(thread, null, "vertexBuffer") instanceof Integer buffer && buffer != 0 && GL15C.glIsBuffer(buffer)) {
                baking += GL45C.glGetNamedBufferParameteri(buffer, GL15C.GL_BUFFER_SIZE);
            }
        } catch (ClassNotFoundException e) {
            // No picture thread on this version.
        }
        return new Census(pages, previews, baking);
    }

    /** Bytes OpenGL holds for a texture: each level's width, height and texel size. */
    private static long textureBytes(int id) {
        if (!GL11C.glIsTexture(id)) return 0;
        long bytes = 0;
        for (int level = 0; level < 16; level++) {
            int width = GL45C.glGetTextureLevelParameteri(id, level, GL11C.GL_TEXTURE_WIDTH);
            int height = GL45C.glGetTextureLevelParameteri(id, level, GL11C.GL_TEXTURE_HEIGHT);
            if (width == 0 || height == 0) break;
            bytes += (long) width * height * texelBytes(GL45C.glGetTextureLevelParameteri(id, level, GL11C.GL_TEXTURE_INTERNAL_FORMAT));
        }
        return bytes;
    }

    /** Bytes of a texel of the formats the mod's textures have. */
    private static int texelBytes(int format) {
        return switch (format) {
            // RGBA8, RGBA, the depth formats of 32 bits (and 24 with stencil).
            case 0x8058, 0x1908, 0x81A7, 0x8CAC, 0x88F0, 0x1902, 0x81A6 -> 4;
            default -> throw new AssertionError("A texture of format 0x" + Integer.toHexString(format) + " not known to the test");
        };
    }

    /** The read-back buffers the backend has not closed: counted by the mod, not by OpenGL's textures. */
    private static long liveBuffers() {
        Object backend = field(ImpostorAtlas.class, null, "BACKEND");
        Object buffers = backend == null ? null : field(backend.getClass(), backend, "buffers");
        if (buffers == null) return 0;
        try {
            Method bytes = buffers.getClass().getDeclaredMethod("bytes");
            bytes.setAccessible(true);
            return (long) bytes.invoke(buffers);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("The backend's read-back buffers could not be counted", e);
        }
    }

    /** The pages' glow layers the mod has registered. */
    private static int glowLayers(Minecraft minecraft) {
        int layers = 0;
        for (Object name : registered(minecraft).keySet()) {
            if (name.toString().startsWith(LivingHorizonClient.MOD_ID + ":impostors/") && name.toString().endsWith("_glow")) layers++;
        }
        return layers;
    }

    @SuppressWarnings("unchecked")
    private static Map<?, ?> registered(Minecraft minecraft) {
        return (Map<?, ?>) field(minecraft.getTextureManager().getClass(), minecraft.getTextureManager(), "byPath");
    }

    /** The OpenGL name of a texture: its GPU texture's from 1.21.5, its own before. */
    private static int glId(Object texture) {
        try {
            Method gpu = texture.getClass().getMethod("getTexture");
            return glIdOf(gpu.invoke(texture));
        } catch (NoSuchMethodException e) {
            try {
                return (int) texture.getClass().getMethod("getId").invoke(texture);
            } catch (ReflectiveOperationException none) {
                return 0;
            }
        } catch (ReflectiveOperationException e) {
            return 0;
        }
    }

    /**
     * A target's colour or depth texture: the field of OverrideBake's from 1.21.6, else the game's
     * render target's getter (a GPU texture on 1.21.5, an OpenGL name before).
     */
    private static Object targetPart(Object target, String part) {
        Object texture = field(target.getClass(), target, part);
        if (texture != null) return texture;
        String getter = part.equals("color") ? "getColorTexture" : "getDepthTexture";
        for (String name : new String[]{getter, getter + "Id"}) {
            try {
                return target.getClass().getMethod(name).invoke(target);
            } catch (ReflectiveOperationException e) {
                // Another version's name.
            }
        }
        return null;
    }

    private static int glIdOf(Object texture) {
        if (texture == null) return 0;
        if (texture instanceof Integer name) return name;
        try {
            return (int) texture.getClass().getMethod("glId").invoke(texture);
        } catch (ReflectiveOperationException e) {
            return 0;
        }
    }

    /** A field of {@code owner} (static when null), or of a class above it. */
    private static Object field(Class<?> type, Object owner, String name) {
        for (Class<?> each = type; each != null; each = each.getSuperclass()) {
            try {
                Field field = each.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(owner);
            } catch (NoSuchFieldException e) {
                // Above.
            } catch (IllegalAccessException e) {
                return null;
            }
        }
        return null;
    }

    private static double mb(long bytes) {
        return bytes / 1048576.0;
    }

    private static void defaults(FarConfig config) {
        config.impostors = Simplification.OCTAHEDRAL;
        config.picturesIn(Simplification.OCTAHEDRAL);
        config.impostorOctaGrid = 8;
        config.impostorOctaNormals = true;
        config.debugAllPictured = true;
        config.impostorDistance = 0;
        config.impostorPixels = 0;
        config.hideOccludedMobs = false;
    }
}
