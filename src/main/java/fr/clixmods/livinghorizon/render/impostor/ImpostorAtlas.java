package fr.clixmods.livinghorizon.render.impostor;

//? if >=1.21.9 {
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.state.CameraRenderState;
//?} else
//import net.minecraft.client.renderer.MultiBufferSource;
//? if <1.21.6
//import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.vertex.PoseStack;
import fr.clixmods.livinghorizon.compat.shader.ShaderPacks;
import fr.clixmods.livinghorizon.compat.mob.MobCompats;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.track.MobKinds;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.render.CardMemory;
import fr.clixmods.livinghorizon.render.GhostRenderer;
import fr.clixmods.livinghorizon.render.GraphicsMemory;
import fr.clixmods.livinghorizon.render.Posture;
import fr.clixmods.livinghorizon.render.Sink;
import fr.clixmods.livinghorizon.track.Puppets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
//? if >=1.21.2
import net.minecraft.client.renderer.entity.state.BoatRenderState;
//? if >=1.21.2
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
//? if <1.21.2
/*import net.minecraft.world.entity.item.ItemEntity;*/
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * The pictures of the impostors, baked by the game's own renderers.
 *
 * <p>A <em>sheet</em> is one figure turned through {@link ImpostorViews#VIEWS} angles. Each
 * view is drawn the way the inventory draws a player (an orthographic picture of the
 * entity through its own renderer, so skins, armour, resource packs and other mods'
 * models are all followed), twice as large as a tile, into a small target.
 *
 * <p>The pictures are then read back and their mip levels worked out on the CPU
 * ({@link ImpostorPixels}), and written into a page that has real mip levels: the
 * graphics card picks and blends them as it does for any texture, so a figure a few pixels
 * tall is an average of its picture instead of a few pixels picked out of it, which would
 * flicker as it moves. The game's texture-to-texture copy cannot be used: it only copies
 * right at the corner of a texture, and stretches anything written anywhere else.
 *
 * <p>Baking is queued and done a little each frame: from 1.21.6 in the GUI pass, where the
 * game itself renders entities to textures, and the read back lands a frame or two later;
 * before, at the start of the frame, into a target of our own that the game takes for its
 * main one while a figure is drawn, and before 1.21.5 the eight views are drawn side by side
 * and read back at once ({@link BakeBackend}, one per range of versions). Everything here runs
 * on the render thread. Resource reloads throw the sheets away; they are read back from disk
 * when the packs are the same, baked again from the figures at hand otherwise.
 *
 * <p>Every kind of figure shares the pages, a sheet a run of tile rows, the first run free
 * that is tall enough ({@link SheetAllocator}). The mobs keep their sheets, from one world to the next, and on disk
 * from one game to the next ({@link ImpostorDisk}); the players' are thrown away once unused.
 *
 * <p>Besides entities, the mod's own figures are baked the same way ({@link ImpostorFigure}:
 * the 3D birds), drawn by the mod instead of an entity renderer, seen from the height the
 * figure asks for, and kept on disk as the mobs' sheets are.
 */
public final class ImpostorAtlas {
    /**
     * Mip levels of a page: tiles of 64, 32, 16 and 8 pixels. A smaller level would blend
     * a figure with the views next to it in the page; smaller than that, a figure is a
     * couple of pixels anyway.
     */
    public static final int MIPS = 4;

    /**
     * The feet stand this far down a tile, as a fraction of its height: above the strip
     * {@link ImpostorRenderer} leaves out at the bottom of a tile, so they are not cut off.
     */
    public static final float FEET = 0.9f;

    /**
     * A flying mob pictured from a height ({@link ImpostorKey#seenFrom}) is turned round its
     * middle, which stands in the middle of its tiles: half its height above its feet.
     */
    public static final float MIDDLE = 0.5f;

    /** Blocks from a flying mob's feet to the middle it is pictured round, from a height. */
    public static double middle(Entity entity) {
        return ItemFigure.height(entity) / 2;
    }

    /** Blocks from a mount's feet to the middle it and its rider are pictured round, from a height. */
    public static double middle(Entity mount, @Nullable Rider rider) {
        if (rider == null) return middle(mount);
        return Math.max(mount.getBbHeight(), rider.seat().y + rider.entity().getBbHeight()) / 2;
    }

    /** How far down a tile the origin of an entity's pictures is: its feet, or its middle when seen from a height. */
    private static float feet(ImpostorKey key) {
        return Float.isNaN(ImpostorKey.elevation(key)) ? FEET : MIDDLE;
    }

    /** Each view is drawn this many times larger than a tile, then averaged down. */
    private static final int SUPERSAMPLE = 2;
    /** Pixels along a side of the target a view is drawn in. */
    static final int RENDER = ImpostorViews.TILE * SUPERSAMPLE;

    /**
     * Pixels across a page: one sheet, its views side by side. Every tile is
     * {@link ImpostorViews#TILE} pixels: a figure larger than its box (a horse's muzzle) is drawn
     * smaller in its tile instead (see {@link Request}). At a hundred blocks a figure is a dozen
     * pixels tall, and tiles twice as large took four times the memory for nothing to see.
     */
    public static final int PAGE_WIDTH = ImpostorViews.TILE * ImpostorViews.VIEWS;

    /** The bytes of a pixel, in the pages and in the pictures read back. */
    static final int PIXEL_BYTES = 4;
    /** Bytes of video memory a row takes: a strip of 512 by 64 pixels and its mip levels. */
    private static final long ROW_BYTES = rowBytes();
    /**
     * Tile rows the pages of the mobs may hold, set by the game tests in place of what the settings
     * allow; 0 for the settings.
     */
    private static int mobRowsForTests;

    /**
     * Bytes of video memory the pages of the mobs, or of the players, may take in all: what the
     * settings allow each ({@link GraphicsMemory#budget}: a share of what the graphics card has free,
     * or the numbers the player chose), taken only as pages are needed. Each has its own: the players never take the mobs'
     * room, nor the mobs the players'. The mobs keep theirs: a world has only so many looks, met
     * again from one world to the next, and a server of endless variations stays bounded. The
     * players come and go: theirs are thrown away once unused for {@link SheetAllocator#PLAYER_KEEP},
     * or when their pages are full. Every player has a look of its own, and a rider one more with
     * what it rides: a crowded server, or hundreds of players who logged off, need them all.
     */
    private static long budget(boolean players) {
        if (!players && mobRowsForTests > 0) return mobRowsForTests * rowBytesNow();
        CardMemory.Budget budget = GraphicsMemory.budget();
        return ((long) (players ? budget.players() : budget.mobs()) << 20) - glowBytes(players);
    }

    /** Bytes of video memory the glow layers of the players' pages, or of the mobs', take: they come after the page. */
    private static long glowBytes(boolean players) {
        long bytes = 0;
        for (int number : GLOWS.keySet()) {
            if (ALLOCATOR.players(number) == players) bytes += textureBytes(ALLOCATOR.pageWidth(number), ALLOCATOR.pageHeight(number), MIPS);
        }
        return bytes;
    }

    /** Bytes of video memory a row takes, with its normal map's while {@link #relief}. */
    private static long rowBytesNow() {
        return normalMaps() ? 2 * ROW_BYTES : ROW_BYTES;
    }

    /** Bytes of video memory a tile row of a page of {@code layout} takes, its normal map's or table's included. */
    private static long tileBytes(int layout) {
        return switch (layout) {
            case NORMAL_MAPPED -> 2 * ROW_BYTES;
            default -> ROW_BYTES + TABLE_ROW_BYTES;
        };
    }

    /**
     * How a page stores its texels: the colours alone; the colours and a normal map beside them, as
     * large ({@link #normalsPage}); or one texel holding a colour's place in a palette, a normal, an
     * alpha and a depth ({@link PackedTexels}), the palette beside each of the sheet's tile rows
     * ({@link #TABLES}): half the memory of the colours and a normal map. Each layout has pages of
     * its own ({@link SheetAllocator}). Whatever the layout, an octahedral sheet's frames are trimmed
     * ({@link TrimmedFrames}), and where each went is in its table: the row beside its tile rows on a
     * plain or packed page, the normal map's alpha on a page with one ({@link TrimmedFrames#inAlpha}).
     */
    public static final int PLAIN = 0, NORMAL_MAPPED = 1, PACKED = 2;

    /** Bytes of video memory a table row takes, one beside each tile row of a plain or packed page. */
    private static final long TABLE_ROW_BYTES = (long) TrimmedFrames.ROW * PIXEL_BYTES;

    /**
     * Octahedral looks for the mod's shader whose colours do not fit a palette ({@link PackedTexels#palette}:
     * a see-through layer blended over others, a skin of many shades, a resource pack's painted
     * textures), or that have a glow layer, which the shader draws with the depth and normals beside
     * its own colours: their colours and normal map are kept apart, exact, and trimmed all the same.
     */
    private static final Set<ImpostorKey> MANY_COLOURS = new HashSet<>();

    /** How the sheet of {@code key} stores its texels. */
    static int layout(ImpostorKey key) {
        if (!normalMaps(key)) return PLAIN;
        ImpostorKey.Octahedral octa = ImpostorKey.octahedral(key);
        return octa != null && octa.shader() && !MANY_COLOURS.contains(key) ? PACKED : NORMAL_MAPPED;
    }

    /** Tile rows a sheet's levels take: one, several for an octahedral sheet, fewer once trimmed. */
    static int rows(int[][] levels) {
        return Math.max(1, levels[0].length / (ImpostorViews.TILE * ImpostorViews.VIEWS * ImpostorViews.TILE));
    }

    /** How levels worked out or read from disk are laid out: {@link TrimmedFrames#layout}. */
    static int layout(int[][] levels) {
        return TrimmedFrames.layout(levels);
    }

    /**
     * Bytes of video memory a tile row counts against the budget now, its normal map's included: a
     * classic sheet's, an octahedral one taking several ({@link #bytes(Sheet)} for a sheet's own).
     */
    public static long sheetBytes() {
        return rowBytesNow();
    }

    /**
     * The figure whose sheet {@code key} shares, its pixels being the same, or null for none.
     * Does not count as a use: for the impostor screen.
     */
    public static @Nullable ImpostorKey aliasOf(ImpostorKey key) {
        return ALIASES.get(key);
    }

    /** Bytes of video memory the pages of the players, or of the mobs, take now. */
    public static long memory(boolean players) {
        return ALLOCATOR.taken(players);
    }

    /**
     * Bytes of video memory the pages of the players, or of the mobs, may take at most, their glow layers
     * included. Left to the mod, never less than they hold: when the limit comes down, what is in use stays.
     */
    public static long memoryLimit(boolean players) {
        long limit = budget(players) + glowBytes(players);
        return FarConfig.get().impostorMemoryAuto ? Math.max(limit, loaded(players)) : limit;
    }

    /** Nanoseconds the count of the looks met is kept: thousands of sheets are gone through for it. */
    private static final long MET_KEPT = 1_000_000_000L;
    private static PictureNeed.@Nullable Met met;
    private static long metAt;

    /**
     * The looks pictured so far or waiting to be, and how their sheets turned out: what
     * {@link PictureNeed} works out other settings from. A second old at most, on the render thread.
     */
    public static PictureNeed.Met met() {
        long now = System.nanoTime();
        if (met != null && now - metAt < MET_KEPT) return met;
        metAt = now;
        Map<PictureNeed.Kind, Set<ImpostorKey>> all = new java.util.EnumMap<>(PictureNeed.Kind.class);
        Set<ImpostorKey> walking = new HashSet<>(), flying = new HashSet<>();
        java.util.function.Consumer<ImpostorKey> count = key -> {
            ImpostorKey.Figure figure = ImpostorKey.figure(key);
            all.computeIfAbsent(kind(figure.key()), k -> new HashSet<>()).add(figure.key());
            if (figure.walking()) walking.add(figure.key());
            if (figure.flying()) flying.add(figure.key());
        };
        ALLOCATOR.forEach((key, sheet) -> count.accept(key));
        QUEUED.forEach(count);
        Map<PictureNeed.Kind, PictureNeed.Looks> looks = new java.util.EnumMap<>(PictureNeed.Kind.class);
        all.forEach((kind, keys) -> looks.put(kind, new PictureNeed.Looks(keys.size(),
                (int) keys.stream().filter(walking::contains).count(), (int) keys.stream().filter(flying::contains).count())));
        return met = new PictureNeed.Met(looks, measured(false), measured(true), octahedralShaderWanted, BACKEND.readsDepth(),
                BACKEND.reliefs() && ShaderPacks.readsNormalMaps(), tileBytes(PLAIN), tileBytes(NORMAL_MAPPED));
    }

    private static PictureNeed.Kind kind(ImpostorKey figure) {
        return FIGURES.contains(figure) ? PictureNeed.Kind.BIRD
                : player(figure) ? PictureNeed.Kind.PLAYER
                : MobKinds.creature(figure.type()) ? PictureNeed.Kind.MOB : PictureNeed.Kind.ENTITY;
    }

    /** How the sheets of the players, or of the mobs, turned out: see {@link PictureNeed.Measured}. */
    private static PictureNeed.Measured measured(boolean players) {
        // Rows of every sheet, those of a page with a glow layer; of the octahedral ones, as baked and
        // once trimmed; of those with normal maps, all and the ones with it apart.
        long[] rows = new long[6];
        ALLOCATOR.forEach((key, sheet) -> {
            if (player(key) != players) return;
            int run = ALLOCATOR.run(sheet.index());
            rows[0] += run;
            if (GLOWS.containsKey(sheet.page())) rows[1] += run;
            ImpostorKey.Octahedral octa = ImpostorKey.octahedral(key);
            if (octa == null) return;
            rows[2] += ImpostorViews.tall(octa.grid());
            rows[3] += run;
            if (!octa.normals()) return;
            rows[4] += run;
            if (sheet.layout() == NORMAL_MAPPED) rows[5] += run;
        });
        PictureNeed.Measured usual = PictureNeed.Measured.USUAL;
        return new PictureNeed.Measured(rows[2] == 0 ? usual.trimmed() : (double) rows[3] / rows[2],
                rows[4] == 0 ? usual.apart() : (double) rows[5] / rows[4],
                rows[0] == 0 ? usual.glowing() : (double) rows[1] / rows[0]);
    }

    /**
     * The video memory the simplified images take now, in bytes: the pages of the mobs and of the
     * players with their normal maps and tables ({@link #loaded}), the previews the screens showed
     * lately, and what is kept to draw and read back views (the targets, the read-back buffers not
     * closed yet, the picture thread's) and to draw the octahedral figures under a shader pack (the
     * live tiles' texture, {@link LiveTiles}). Worked out from the textures and buffers that exist, never
     * from the settings: what {@link #memory} counts against the budget may differ (a page's normal
     * map counted before it is made), and the budget leaves out the previews and the baking.
     */
    public record VideoMemory(long mobs, long players, long previews, long baking) {
        public long total() {
            return mobs + players + previews + baking;
        }
    }

    /** What the simplified images take in video memory now. On the render thread. */
    public static VideoMemory videoMemory() {
        return new VideoMemory(loaded(false), loaded(true), ImpostorPreview.bytes(),
                BACKEND.memory() + BakeThread.memory() + LiveTiles.memory());
    }

    /**
     * Bytes of video memory the pages of the players, or of the mobs, take now: each page made,
     * with its normal map and its glow layer once made, and its table. On the render thread.
     */
    public static long loaded(boolean players) {
        long bytes = 0;
        for (int number = 0; number < ALLOCATOR.pages(); number++) {
            int width = ALLOCATOR.pageWidth(number), height = ALLOCATOR.pageHeight(number);
            if (width == 0 || ALLOCATOR.players(number) != players) continue;
            bytes += textureBytes(width, height, MIPS);
            if (NORMALS.containsKey(number)) bytes += textureBytes(width, height, MIPS);
            if (GLOWS.containsKey(number)) bytes += textureBytes(width, height, MIPS);
            if (TABLES.containsKey(number)) bytes += textureBytes(TrimmedFrames.ROW, height / ImpostorViews.TILE, 1);
        }
        return bytes;
    }

    /**
     * Bytes of video memory a sheet's rows take on its page: its colours, and its normal map's, glow
     * layer's and table's rows when its page has them.
     */
    public static long bytes(Sheet sheet) {
        int number = sheet.page(), rows = ALLOCATOR.run(sheet.index());
        long bytes = rows * ROW_BYTES;
        if (NORMALS.containsKey(number)) bytes += rows * ROW_BYTES;
        if (GLOWS.containsKey(number)) bytes += rows * ROW_BYTES;
        if (TABLES.containsKey(number)) bytes += rows * TABLE_ROW_BYTES;
        return bytes;
    }

    /** Whether a sheet is filed with the players' (players, riders with what they ride), not the mobs'. */
    public static boolean player(ImpostorKey key) {
        return ImpostorKey.PLAYER.equals(key.type());
    }

    /** Full block and sky light: the pictures carry their shading, the world adds its light. */
    private static final int FULL_BRIGHT = 15728880;

    /**
     * Nanoseconds a frame may spend baking: no limit, every figure waiting is baked in the frame
     * that finds it, so that the pictures are all there as soon as possible.
     */
    private static final long BUDGET = Long.MAX_VALUE;

    /** When baking from {@code start} stops, never past the end of time. */
    private static long until(long start) {
        return start > Long.MAX_VALUE - BUDGET ? Long.MAX_VALUE : start + BUDGET;
    }

    /**
     * The game's light in the world, as the picture is drawn: the drawing turns the figure
     * over (see {@link #pose}), and its normals with it, so the light is turned over too.
     * The pictures are then shaded like a model in the world, not like one in the inventory.
     */
    static final Vector3f LIGHT_0 = new Vector3f(0.2f, 1f, -0.7f).normalize().negate();
    static final Vector3f LIGHT_1 = new Vector3f(-0.2f, 1f, 0.7f).normalize().negate();

    /**
     * The light of pictures a shader pack lights itself ({@link #relief()}): the same on every
     * side, so that the pack does not shade a side the picture already shades. The game adds
     * each light's part along the normal, never below 0, and caps the sum at full: two lights
     * this strong, opposite each other, light any side fully but one seen exactly edge on.
     */
    static final Vector3f EVEN_0 = new Vector3f(1000f, 1700f, 1300f), EVEN_1 = new Vector3f(EVEN_0).negate();

    /**
     * Where a figure's pictures are: which page and first tile row of it ({@code index}, see
     * {@link SheetAllocator}), how many tile rows the page has, how big a tile is in blocks, how
     * far down a tile the figure's origin is ({@link #FEET} for an entity's feet), the grid of an
     * octahedral sheet (0 for a classic one), how many tile rows the sheet takes, how its page
     * stores its texels ({@link #PLAIN}, {@link #NORMAL_MAPPED}, {@link #PACKED}) and, for an
     * octahedral sheet, where its frames went once trimmed (a texel of {@link TrimmedFrames#rect} per
     * frame; null for a classic sheet) and whether it was baked for the octahedral shader rather than
     * for a shader pack, which reads it through the game's sampler ({@link TrimmedFrames#MARGIN}).
     */
    public record Sheet(int index, int tiles, double worldSize, float feet, int grid, int tall, int layout, int @Nullable [] rects,
                        boolean forShader) {
        /** A classic sheet: one row of {@link ImpostorViews#VIEWS} views. */
        public Sheet(int index, int tiles, double worldSize, float feet) {
            this(index, tiles, worldSize, feet, 0, 1, PLAIN, null, false);
        }

        /** Whether its frames are trimmed ({@link TrimmedFrames}): every octahedral sheet's are. */
        public boolean trimmed() {
            return rects != null;
        }

        /** Whether it is octahedral: {@code grid * grid} frames over the half sphere above the figure. */
        public boolean octahedral() {
            return grid > 0;
        }

        /** The left edge of an octahedral frame, as a fraction of the page's width. */
        public float frameU(int frame) {
            return ImpostorViews.frameX(frame) / (float) pageWidth();
        }

        /** The top edge of an octahedral frame, as a fraction of the page's height. */
        public float frameV(int frame) {
            return v() + ImpostorViews.frameY(frame) / (float) pageHeight();
        }

        /** An octahedral frame's width, as a fraction of the page's. */
        public float frameUSpan() {
            return ImpostorViews.FRAME / (float) pageWidth();
        }

        /** An octahedral frame's height, as a fraction of the page's. */
        public float frameVSpan() {
            return ImpostorViews.FRAME / (float) pageHeight();
        }

        /** The number of its page. */
        public int page() {
            return index / SheetAllocator.STRIDE;
        }

        /** Its first tile row on its page. */
        public int row() {
            return index % SheetAllocator.STRIDE;
        }

        /** Pixels along a side of one of its pictures: a classic view's or an octahedral frame's, a tile each. */
        public int tile() {
            return ImpostorViews.TILE;
        }

        /** The left edge of a view's tile, as a fraction of the page's width. */
        public float u(int view) {
            return view / (float) ImpostorViews.VIEWS;
        }

        /** The top edge of its tiles, as a fraction of the page's height. */
        public float v() {
            return row() / (float) tiles;
        }

        /** A tile's width, as a fraction of the page's. */
        public float uSpan() {
            return 1f / ImpostorViews.VIEWS;
        }

        /** A tile's height, as a fraction of the page's. */
        public float vSpan() {
            return 1f / tiles;
        }

        /** Pixels across its page. */
        public int pageWidth() {
            return ImpostorViews.TILE * ImpostorViews.VIEWS;
        }

        /** Pixels down its page. */
        public int pageHeight() {
            return tiles * ImpostorViews.TILE;
        }
    }

    /**
     * A figure on a mount, baked on it in one picture: its feet {@code seat} blocks from the
     * mount's in the mount's own frame, turned {@code yaw} degrees from it.
     */
    public record Rider(Entity entity, Vec3 seat, float yaw) {
    }

    /** A sheet read from disk, to upload; no sheet when it could not be read, to bake instead. */
    private record Loaded(ImpostorKey key, @Nullable Entity puppet, @Nullable ImpostorFigure figure,
                          ImpostorDisk.@Nullable Stored stored, int generation) {
        /** What to bake when the sheet could not be read back. */
        Request bake() {
            return figure != null ? Request.of(key, figure) : Request.of(key, puppet, grown(key));
        }
    }

    /**
     * A figure to bake, its picture covering {@code grow} times what {@link #size} gives: a
     * figure longer than its box (a horse's muzzle, a sniffer) is baked again with more round
     * it, drawn smaller in a tile of the same pixels. A figure pictured round its middle stands
     * {@code centred} down its tiles once moved there ({@link #CENTRED}), NaN until then.
     */
    record Request(ImpostorKey key, @Nullable Entity puppet, @Nullable ImpostorFigure figure, double grow,
                   @Nullable Rider rider, float centred, int walk, boolean again, int grid) {
        static Request of(ImpostorKey key, Entity puppet, double grow) {
            return of(key, puppet, grow, null);
        }

        static Request of(ImpostorKey key, Entity puppet, double grow, @Nullable Rider rider) {
            // A picture of a movement stands in its tiles where its resting picture was moved to.
            // An octahedral key is the picture of a classic one, whose walk it shares.
            ImpostorKey.Octahedral octa = ImpostorKey.octahedral(key);
            ImpostorKey.Walk walk = ImpostorKey.walk(ImpostorKey.classic(key));
            float centred = octa != null ? Float.NaN
                    : CENTRED.getOrDefault(key, walk == null ? Float.NaN : CENTRED.getOrDefault(walk.rest(), Float.NaN));
            return new Request(key, puppet, null, grow, rider, centred, walk == null ? 0 : walk.frame(), false,
                    octa == null ? 0 : octa.grid());
        }

        /** One of the mod's own figures: its tile is the size it asks for, never grown, never octahedral. */
        static Request of(ImpostorKey key, ImpostorFigure figure) {
            return new Request(key, null, figure, 1.0, null, Float.NaN, 0, false, 0);
        }

        /** Whether it is baked into an octahedral sheet, {@code grid} frames a side. */
        boolean octahedral() {
            return grid > 0;
        }

        /** Views to draw: {@code grid * grid} frames for an octahedral sheet, {@link ImpostorViews#VIEWS} otherwise. */
        int views() {
            return octahedral() ? ImpostorViews.frames(grid) : ImpostorViews.VIEWS;
        }

        /** The yaw its body is turned to for view {@code view}, as {@link ImpostorViews#facing} gives it. */
        float facing(int view) {
            return octahedral() ? 180f - ImpostorViews.frameAround(view, grid) : ImpostorViews.facing(view);
        }

        /** Degrees the camera looks down on it from in view {@code view}. */
        float elevation(int view) {
            return octahedral() ? ImpostorViews.frameElevation(view, grid) : elevation();
        }

        /** The same figure, baked again with its picture covering {@code grow} times its box. */
        Request grown(double grow) {
            Request grown = of(key, puppet, grow, rider);
            return again ? grown.anew() : grown;
        }

        /** Baked again over the sheet it has: its picture is replaced once the new one is ready, never missing. */
        Request anew() {
            return new Request(key, puppet, figure, grow, rider, centred, walk, true, grid);
        }

        /** Blocks along a side of its tiles: a mount's, with its rider on top. */
        double size() {
            if (figure != null) return figure.worldSize();
            double height = rider == null ? ItemFigure.height(puppet) : Math.max(puppet.getBbHeight(), rider.seat.y + rider.entity.getBbHeight());
            double width = rider == null ? ItemFigure.width(puppet) : Math.max(puppet.getBbWidth(), rider.entity.getBbWidth());
            // Seen from any side and from above, round its middle: as wide as its box is across.
            if (octahedral()) return octahedralSize(height, width) * grow;
            if (rider == null) return ImpostorAtlas.size(puppet) * grow;
            return ImpostorViews.worldSize(height, width) * grow;
        }

        /** How far down a tile its origin is. */
        float feet() {
            if (figure != null) return figure.feet();
            if (octahedral()) return MIDDLE;
            return Float.isNaN(centred) ? ImpostorAtlas.feet(key) : centred;
        }

        /** Degrees the camera looks down on it from: 0 for a figure pictured level with it. */
        float elevation() {
            if (figure != null) return figure.elevation();
            float elevation = ImpostorKey.elevation(key);
            return Float.isNaN(elevation) ? 0f : elevation;
        }

        /** Pixels along a side of the target a view is drawn in: an octahedral frame is a tile, as a classic view. */
        int render() {
            return RENDER;
        }
    }

    /** Milliseconds a figure the pages had no room for waits before it is asked for again. */
    private static final long REFUSED_FOR = 10_000L;

    /**
     * How much larger a figure cut off by the very edge of its picture is baked again at
     * least, and how much larger than {@link #size} a picture can get: an Ice and Fire dragon's
     * tail reaches more than three times past its box.
     */
    private static final double GROW = 1.3, MAX_GROW = 5;

    /** How this game version draws and reads back the pictures, and writes the pages. */
    private static final BakeBackend BACKEND = BakeBackend.of();

    /** Whether the pages hold pictures for a shader pack, with their normal maps: see {@link #relief()}. */
    private static boolean relief;

    /** Whether the sheets of mobs, of the other entities and of players are octahedral: see {@link #octahedral(ImpostorKey)}. */
    private static boolean octahedralMobs, octahedralEntities, octahedralPlayers;
    /** Whether the octahedral sheets are drawn by the mod's own shader: see {@link #octahedralShader()}. */
    private static boolean octahedralShader;
    /** Whether it can draw the classic pictures: see {@link #classicShader()}. */
    private static boolean classicShader;
    /** Whether that shader draws them into live tiles, for a shader pack: see {@link #octahedralLive()}. */
    private static boolean octahedralLive;
    /** Whether the octahedral sheets drawn by the mod's shader have normal maps ({@code impostorOctaNormals}). */
    private static boolean octahedralNormals;
    /** Frames along a side of the octahedral sheets ({@code impostorOctaGrid}). */
    private static int grid = 8;
    /** The mod's own figures (birds): never octahedral, one tile tall. */
    private static final Set<ImpostorKey> FIGURES = new HashSet<>();

    /**
     * Whether the figures of {@code key}'s kind (mobs, the other entities or players, each in its
     * own {@link fr.clixmods.livinghorizon.Simplification mode}) are baked into octahedral sheets:
     * seen from {@link ImpostorViews#FRAMES} directions round and above them, each with its normal
     * map, which {@link OctahedralImpostors} blends three at a time on the graphics card and lights
     * as the game lights a model; on every version, the shader only where it exists
     * ({@link #octahedralShader()}). The mod's own figures (birds) never are.
     */
    public static boolean octahedral(ImpostorKey key) {
        if (FIGURES.contains(key)) return false;
        if (ImpostorKey.PLAYER.equals(key.type())) return octahedralPlayers;
        return MobKinds.creature(key.type()) ? octahedralMobs : octahedralEntities;
    }

    /** Whether any kind is baked into octahedral sheets now. */
    public static boolean octahedral() {
        return octahedralMobs || octahedralEntities || octahedralPlayers;
    }

    /**
     * Whether the octahedral sheets are baked for the mod's own shader, which blends their frames:
     * drawn by it on screen, or under a shader pack into the live tiles the pack draws
     * ({@link #octahedralLive()}). On a version without that shader ({@link OctahedralImpostors#supported()}),
     * or under a pack where the live tiles cannot be drawn ({@link LiveTiles#usable()}), they are not:
     * a pack draws every entity with its own shaders, which know nothing of ours, so the frame nearest
     * the camera is picked on the CPU ({@link ImpostorViews#pick}) and drawn as a classic picture,
     * which the pack lights from its normal map as it lights the classic ones ({@link #relief()}).
     */
    public static boolean octahedralShader() {
        return octahedral() && octahedralShader;
    }

    /**
     * Whether the mod's shader draws the classic pictures coming in or going out ({@code Dissolve}). Not
     * under a shader pack, whose own shader draws every entity: they are cut into squares there.
     */
    static boolean classicShader() {
        return classicShader;
    }

    /**
     * Whether a shader pack is on and the octahedral sheets are drawn through live tiles
     * ({@link LiveTiles}): the mod's shader blends each figure into a tile, which the pack draws.
     * Read once a frame (settled with the rest), never asked of Iris per figure.
     */
    public static boolean octahedralLive() {
        return octahedralShader() && octahedralLive;
    }

    /** Whether the octahedral sheets drawn by the mod's shader have normal maps now (with the depth for the parallax). */
    public static boolean octahedralNormals() {
        return octahedralShader() && octahedralNormals;
    }

    /** Frames along a side of the octahedral sheets baked now. */
    public static int grid() {
        return grid;
    }

    /** Whether the sheets baked now may have normal maps: for a shader pack, or for the octahedral shader. */
    static boolean normalMaps() {
        return relief || octahedralShader() && octahedralNormals;
    }

    /**
     * Whether the sheet of {@code key} has a normal map: an octahedral one as it was baked, a
     * classic one for a shader pack ({@link #relief}).
     */
    static boolean normalMaps(ImpostorKey key) {
        ImpostorKey.Octahedral octa = ImpostorKey.octahedral(key);
        return octa != null ? octa.normals() : relief;
    }

    /** Whether the sheet {@code request} bakes has a normal map: its depth is read back for it. */
    static boolean normalMaps(Request request) {
        return normalMaps(request.key);
    }

    /** Whether a sheet baked for {@code request} is lit evenly, the light being worked out later from its normal map. */
    static boolean evenLight(Request request) {
        return normalMaps(request.key);
    }

    /** Tiles down its page the sheet of {@code key} takes: several for an octahedral one. */
    private static int tall(ImpostorKey key) {
        ImpostorKey.Octahedral octa = ImpostorKey.octahedral(key);
        return octa != null ? ImpostorViews.tall(octa.grid()) : 1;
    }

    /**
     * The key the pictures of {@code key} are baked and looked up under now: its octahedral key when
     * its kind is pictured octahedral ({@link #octahedral(ImpostorKey)}), the key itself otherwise.
     * Both kinds stay in the pages: switching the mode finds the other kind baked already.
     */
    public static ImpostorKey shown(ImpostorKey key) {
        if (ImpostorKey.octahedral(key) != null || !octahedral(key)) return key;
        boolean shader = octahedralShader;
        // The steps of a walk on the resting picture's grid too: on a coarser one, a step seen
        // from above is not the figure its resting picture shows a moment before.
        return ImpostorKey.octahedral(key, grid, shader, shader ? octahedralNormals : relief);
    }

    /** Blocks along a side of an octahedral frame: the box seen across, from any side or above. */
    static double octahedralSize(double height, double width) {
        height = Math.max(0.3, height);
        width = Math.max(0.3, width);
        return Math.sqrt(height * height + 2 * width * width) * 1.1;
    }

    /**
     * The glow layer of each page with a figure that has glowing parts (a spider's eyes), by its
     * number, laid out as the page: what the game draws at full light in the dark, drawn over the
     * picture ({@link ImpostorRenderer}), which is lit by where the figure stands. Made only for a
     * page that holds such a sheet: the pages where nothing glows take no memory for it.
     */
    private static final Map<Integer, AbstractTexture> GLOWS = new HashMap<>();
    /** The sheets with a glow layer, by their index. */
    private static final java.util.BitSet GLOWING = new java.util.BitSet();

    /** Whether something on a sheet glows in the dark: its page has a glow layer ({@link #glowId}). */
    public static boolean glows(Sheet sheet) {
        return GLOWING.get(sheet.index());
    }

    /** The normal map of each page, by its number, while {@link #relief}. */
    private static final Map<Integer, AbstractTexture> NORMALS = new HashMap<>();

    /**
     * Whether the pictures are baked for a shader pack to light: lit evenly, with a normal map
     * beside each page, which Iris hands the pack as the pictures' own (a pack that reads
     * normal maps then lights a picture as it lights the model's sides). Only with a pack on,
     * the setting on, and a game version whose bake reads the depth back. A pack that reads no
     * normal maps keeps the pictures shaded by the game: lit evenly, it would show them brighter
     * than their models.
     */
    public static boolean relief() {
        return relief;
    }

    /** What {@link #relief} should be now; when it changes, every picture is baked again. */
    private static boolean wantsRelief() {
        // Asked for every picture drawn, every frame: the pack's answer is read again a few
        // times a second only, which is soon enough after a pack was changed.
        long now = System.nanoTime();
        if (!reliefRead || now - reliefAsked > RELIEF_EVERY) {
            reliefRead = true;
            reliefAsked = now;
            reliefWanted = FarConfig.get().impostorShading && BACKEND.reliefs() && ShaderPacks.readsNormalMaps();
            FarConfig config = FarConfig.get();
            octahedralMobsWanted = config.impostors.octahedral();
            octahedralEntitiesWanted = config.impostorEntities.octahedral();
            octahedralPlayersWanted = config.impostorPlayers.octahedral();
            // Where the mod's shader cannot run (a version without it, or a shader pack on without
            // live tiles), the nearest frame is drawn as a classic picture.
            boolean pack = ShaderPacks.packPrograms();
            octahedralShaderWanted = OctahedralImpostors.supported() && (!pack || LiveTiles.usable());
            octahedralLiveWanted = octahedralShaderWanted && pack;
            classicShaderWanted = OctahedralImpostors.supported() && !pack;
            // Normal maps come from the depth of the views, which only some versions' bake reads back.
            octahedralNormalsWanted = config.impostorOctaNormals && BACKEND.readsDepth();
            gridWanted = config.impostorOctaGrid;
        }
        return reliefWanted;
    }

    /** Nanoseconds between two readings of whether the pack lights the pictures with normal maps. */
    private static final long RELIEF_EVERY = 250_000_000L;
    private static long reliefAsked;
    private static boolean reliefRead, reliefWanted, octahedralShaderWanted, classicShaderWanted, octahedralLiveWanted, octahedralNormalsWanted;
    private static boolean octahedralMobsWanted, octahedralEntitiesWanted, octahedralPlayersWanted;
    private static int gridWanted = 8;

    /**
     * Whether levels read from disk can stand for the sheet of {@code key}: laid out as its layout
     * says, or, for a look of many colours, with its normal map apart rather than packed; an
     * octahedral one trimmed ({@link ImpostorDisk} trims older ones as it reads them).
     */
    private static boolean fits(ImpostorKey key, int[][] levels) {
        int layout = layout(key), tall = tall(key);
        if (layout == PACKED && layout(levels) == NORMAL_MAPPED) layout = NORMAL_MAPPED;
        int count = layout == NORMAL_MAPPED ? 2 * MIPS : MIPS;
        if (ImpostorKey.octahedral(key) == null) return ImpostorPixels.fits(levels, count, tall);
        return layout(levels) == layout && ImpostorPixels.fitsTrimmed(levels, count, tall, TrimmedFrames.ROW);
    }

    /** The texture Iris is handed as the normal map of {@code page}, or null for none. */
    public static @Nullable AbstractTexture normalsOf(Object page) {
        if (!relief) return null;
        for (Map.Entry<Integer, AbstractTexture> normals : NORMALS.entrySet()) {
            AbstractTexture texture = ALLOCATOR.texture(normals.getKey() * SheetAllocator.STRIDE);
            if (texture == page) return BACKEND.borrowed(normals.getValue());
        }
        return null;
    }

    /** The pages and their rows, each a texture of the game's, filed under {@link #id}. */
    private static final SheetAllocator<ImpostorKey, AbstractTexture> ALLOCATOR = new SheetAllocator<>(
            System::currentTimeMillis, ImpostorKey::type, ImpostorAtlas::budget,
            new SheetAllocator.Textures<>() {
                @Override
                public AbstractTexture open(int number, int layout, int width, int height) {
                    AbstractTexture texture = BACKEND.create("living horizon impostors " + number, width, height);
                    register(id(number), texture);
                    pageClass = texture.getClass();
                    if (relief) ShaderPacks.handNormalMaps(pageClass, ImpostorAtlas::normalsOf);
                    // A plain or packed page's table comes with it, under the name the octahedral shader reads
                    // a normal map by; a normal map comes with the first sheet that has one (place), and holds
                    // its sheets' tables in its alpha.
                    if (layout != NORMAL_MAPPED) {
                        AbstractTexture table = BACKEND.create("living horizon impostor tables " + number,
                                TrimmedFrames.ROW, height / ImpostorViews.TILE, 1);
                        TABLES.put(number, table);
                        register(normalsId(number), table);
                    }
                    return texture;
                }

                @Override
                public void release(int number, AbstractTexture texture) {
                    ImpostorAtlas.release(id(number), texture);
                    // A normal map is filed as a borrowed texture, which it closes itself; a table as itself.
                    AbstractTexture table = TABLES.remove(number);
                    if (NORMALS.containsKey(number) || table != null) ImpostorAtlas.release(normalsId(number), table);
                    AbstractTexture normals = NORMALS.remove(number);
                    if (normals != null) normals.close();
                    AbstractTexture glow = GLOWS.remove(number);
                    if (glow != null) ImpostorAtlas.release(glowId(number), glow);
                    ImpostorPreview.drop(number);
                }
            },
            ImpostorAtlas::forget, ImpostorAtlas::tall, ImpostorAtlas::layout, ImpostorAtlas::tileBytes);

    /**
     * The tables of each plain or packed page, by its number: a row of {@link TrimmedFrames#ROW} beside
     * each tile row, in each of a sheet's rows its palette (packed) and its frames' rectangles. Kept out
     * of {@link #NORMALS}: Iris is never handed one as a page's normal map ({@link #normalsOf}); under a
     * pack the octahedral shader reads it only to draw the live tiles ({@link LiveTiles}).
     */
    private static final Map<Integer, AbstractTexture> TABLES = new HashMap<>();

    private static final Deque<Request> QUEUE = new ArrayDeque<>();
    /**
     * The pictures of walks ({@link ImpostorKey#frame}), baked once {@link #QUEUE} is empty: every
     * figure gets its resting picture first, which also stands in while its walk is baked.
     */
    private static final Deque<Request> WALK_QUEUE = new ArrayDeque<>();
    /** Queued, or drawn and waiting for the read back. */
    private static final Set<ImpostorKey> QUEUED = new HashSet<>();
    /** Where each sheet's pictures come from, for the impostor screen. */
    private static final Map<ImpostorKey, Origin> ORIGINS = new HashMap<>();
    /** Mobs asked for before the sheets on disk were listed: asked for again once they are. */
    private static final Map<ImpostorKey, Entity> UNLISTED = new LinkedHashMap<>();
    /** The mod's own figures asked for before the sheets on disk were listed. */
    private static final Map<ImpostorKey, ImpostorFigure> UNLISTED_FIGURES = new LinkedHashMap<>();
    /** Sheets read from disk, handed over by the disk's thread. */
    private static final Queue<Loaded> LOADED = new ConcurrentLinkedQueue<>();
    /** Sheets read from disk rather than baked, and views drawn, since the game started. */
    private static int loads, bakes;
    /**
     * Figures whose pictures came out the same as another's, pixel for pixel: they share its
     * sheet. Two looks that differ only in something the picture does not show (a value
     * never drawn, one learnt to be restless after the first bake) take one row, one line of
     * the impostor screen.
     */
    private static final Map<ImpostorKey, ImpostorKey> ALIASES = new HashMap<>();
    /** The figure each picture was first baked for, by its kind and a hash of its pixels. */
    private static final Map<Look, ImpostorKey> LOOKS = new HashMap<>();

    /**
     * A picture's kind and a hash of its pixels, its normal map's with them: an octahedral sheet
     * baked for the mod's shader and one baked for a shader pack have the same colours, both lit
     * evenly, and only their normal maps differ. Shared on the colours alone, the pack drew the
     * pictures with the normal map meant for the mod's shader, lit wrong until baked again.
     */
    private record Look(String type, long pixels) {
        static Look of(ImpostorKey key, int[][] levels, int @Nullable [][] glow) {
            long pixels = ImpostorPixels.hash(levels[0]);
            // Its normal map, its glow layer, each from its largest level.
            for (int first = MIPS; first < levels.length; first += MIPS) pixels = pixels * 31 + ImpostorPixels.hash(levels[first]);
            if (glow != null) pixels = pixels * 31 + ImpostorPixels.hash(glow[0]);
            ImpostorKey.Octahedral octa = ImpostorKey.octahedral(key);
            if (octa != null) pixels = pixels * 31 + (octa.shader() ? 1 : 0) + (octa.normals() ? 2 : 0);
            return new Look(key.type(), pixels);
        }
    }

    /**
     * The bands of each octahedral sheet, by its index: per frame, eight strips down it, each a
     * byte, its left column in the low four bits and its right one in the high four, of sixteen.
     */
    private static final Map<Integer, long[]> BANDS = new HashMap<>();

    /** The bands of an octahedral sheet ({@link ImpostorPixels#bands}), null when it has none. */
    public static long @Nullable [] bands(Sheet sheet) {
        return BANDS.get(sheet.index());
    }

    /** How much larger each figure was last baked: asked for again, it starts there. */
    private static final Map<ImpostorKey, Double> GROWN = new HashMap<>();
    /**
     * How far down its tiles each figure pictured round its middle was last moved to, to stand
     * in the middle of them: a ship's middle is low, its masts reach far above it.
     */
    private static final Map<ImpostorKey, Float> CENTRED = new HashMap<>();
    /** Figures the pages had no room for, and when: not asked for again for a while. */
    private static final Map<ImpostorKey, Long> REFUSED = new HashMap<>();
    /**
     * Figures whose renderer gives nothing to draw, or whose model still reaches past its picture
     * at {@link #MAX_GROW}: never asked for again, drawn as models.
     */
    private static final Set<ImpostorKey> UNDRAWABLE = new HashSet<>();
    /** Kinds of figure left out for not fitting their picture, each logged once. */
    private static final Set<String> TOO_LARGE = new HashSet<>();
    /** Rows being baked: not free, not yet a sheet. */
    private static final Set<Integer> BAKING = new HashSet<>();
    //? if <1.21.6 {
    /*/^* Our target while a figure is drawn, which the game then takes for its main one. ^/
    private static @Nullable RenderTarget drawing;
    *///?}
    /** Bumped by every reset, so that a read back for pages thrown away is dropped. */
    private static int generation;
    private static boolean dirty, failed;

    private ImpostorAtlas() {
    }

    /**
     * Bumped by every reset ({@link #settle}): a sheet looked up before it may be on a page thrown away,
     * or on rows given to another. For the live tiles, drawn from figures looked up earlier.
     */
    public static int generation() {
        return generation;
    }

    /** The game's textures were reloaded: every picture may be out of date. */
    public static void invalidate() {
        dirty = true;
        MobCompats.reloaded();
    }

    /**
     * Throws every picture away and tries again, even after a failed bake: the figures on
     * hand are baked anew within the next seconds. From the impostor screen.
     */
    public static void regenerate() {
        failed = false;
        dirty = true;
        settle();
        ImpostorDisk.clear();
    }

    /** One baked figure, for the impostor screen: where its pictures come from, if known. */
    public record Baked(ImpostorKey key, Sheet sheet, @Nullable Origin origin) {
    }

    /** Where a sheet's pictures come from. */
    public enum Source {
        /** Baked in an earlier game and read back from disk: shared between games and worlds. */
        DISK,
        /** Baked in this game and saved: the worlds opened later and the next games read it back. */
        SAVED,
        /** Baked in this game and not kept on disk: players and riders. */
        TEMPORARY
    }

    /**
     * Where a sheet's pictures come from, when they were baked (milliseconds since 1970, 0 when
     * not known: saved by an older version) and in which world or server (empty when not known).
     */
    public record Origin(Source source, long bakedAt, String world) {
    }

    /** Every figure baked, without counting as a use: a new list, the caller's to sort. */
    public static List<Baked> baked() {
        settle();
        List<Baked> baked = new ArrayList<>(ALLOCATOR.size());
        ALLOCATOR.forEach((key, sheet) -> baked.add(new Baked(key, sheet, ORIGINS.get(key))));
        return baked;
    }

    /** The world or server being played, as its list names it; empty in none. */
    private static String world() {
        Minecraft minecraft = Minecraft.getInstance();
        try {
            if (minecraft.getSingleplayerServer() != null) return minecraft.getSingleplayerServer().getWorldData().getLevelName();
            if (minecraft.getCurrentServer() != null) return minecraft.getCurrentServer().name;
        } catch (RuntimeException ignored) {
            // Only a label for the impostor screen.
        }
        return "";
    }

    /** Whether impostors can be used at all: switched on, and the bake has not failed. */
    public static boolean usable() {
        FarConfig config = FarConfig.get();
        // Birds are drawn whatever else is: their pictures are baked even with nothing else far away.
        return (config.anyDistant() && config.anyImpostors() || config.birdImpostors()) && !failed;
    }

    /** The pictures of a figure, if baked. Counts as a use, so the sheets in use are kept. */
    public static @Nullable Sheet sheet(ImpostorKey key) {
        settle();
        key = shown(key);
        return ALLOCATOR.get(ALIASES.getOrDefault(key, key));
    }

    /**
     * Whether a figure without a picture yet is to have one: waiting its turn, being baked, or refused for
     * want of room and asked for again later. Meanwhile it is drawn not at all, however long, never as its
     * model, whose cost is what the pictures save: hidden for 8 seconds only, thousands of mobs came back as
     * models while their pictures were still being baked, which made the bakes slower still. False for one
     * no picture can show ({@link #UNDRAWABLE}), or once baking failed: those are models. Asked after
     * {@link #request}, which puts it in the queue.
     */
    public static boolean awaited(ImpostorKey key) {
        settle();
        return !failed && !UNDRAWABLE.contains(shown(key));
    }

    /**
     * Asks for a figure's pictures to be baked, within the next few frames. Already baked,
     * it counts as a use: the figures on hand keep their sheets.
     */
    public static void request(ImpostorKey key, Entity puppet) {
        settle();
        key = shown(key);
        ImpostorKey.Walk walk = ImpostorKey.walk(key);
        if (walk != null) {
            walking(walk.rest(), puppet);
            return;
        }
        ask(key, puppet);
    }

    /** {@link #request}, for a resting picture or one step of a walk the walk's owner asks for. */
    private static void ask(ImpostorKey key, Entity puppet) {
        if (failed || sheet(key) != null || UNDRAWABLE.contains(key) || refused(key) || !QUEUED.add(key)) return;
        if (!player(key)) {
            // Until the sheets on disk are listed, a mob waits, to be read back rather than baked again.
            if (!ImpostorDisk.ready()) {
                UNLISTED.put(key, puppet);
                return;
            }
            // A mob met in an earlier game: read back rather than baked.
            if (ImpostorDisk.has(key)) {
                int asked = generation;
                ImpostorDisk.read(key).whenComplete((stored, error) ->
                        LOADED.add(new Loaded(key, puppet, null, error == null ? stored : null, asked)));
                return;
            }
        }
        queue(Request.of(key, puppet, grown(key)));
    }

    /**
     * Whose walk each look's pictures of a walk are baked from, and since when: the first mob of
     * that look seen walking, which every picture of it and its resting one are baked from. Two
     * mobs of one look may differ in what no key reads (a pack's random parts, Fresh Animations'
     * per-mob values, a texture of a second layer): from two of them, a far sheep had horns on
     * one step of its walk and none on the next.
     */
    private record Walker(UUID id, long since) {
    }

    private static final Map<ImpostorKey, Walker> WALKERS = new HashMap<>();
    /** The mob each resting picture was baked from; none for one read back from disk. */
    private static final Map<ImpostorKey, UUID> BAKED_FROM = new HashMap<>();
    /** The mob a look's walk is baked from, and the one its resting picture was: for the game tests. */
    public static @Nullable UUID walker(ImpostorKey rest) {
        Walker owner = WALKERS.get(rest);
        return owner == null ? null : owner.id;
    }

    public static @Nullable UUID bakedFrom(ImpostorKey rest) {
        return BAKED_FROM.get(rest);
    }

    /** Milliseconds a walk's owner has to get its pictures baked before another mob of the look takes over. */
    private static final long WALKER_KEEP = 20_000L;

    /**
     * Asks for the whole walk of a look ({@link ImpostorKey#frame}), from {@code puppet}: every step,
     * and its resting picture again when that one was baked from another mob, so that the look's
     * pictures all show one mob. A walk another mob owns is left to it while it gets baked.
     */
    private static void walking(ImpostorKey rest, Entity puppet) {
        UUID id = puppet.getUUID();
        long now = System.currentTimeMillis();
        Walker owner = WALKERS.get(rest);
        boolean whole = true;
        for (int frame = 1; frame <= ImpostorWalk.FRAMES; frame++) whole &= baked(ImpostorKey.frame(rest, frame));
        if (owner != null && !owner.id.equals(id) && (whole || now - owner.since < WALKER_KEEP)) return;
        if (owner == null || !owner.id.equals(id)) {
            if (whole && owner == null) return;
            WALKERS.put(rest, new Walker(id, now));
        }
        boolean fromDisk = true;
        for (int frame = 1; frame <= ImpostorWalk.FRAMES; frame++) {
            ImpostorKey step = ImpostorKey.frame(rest, frame);
            fromDisk &= baked(step) || !player(step) && ImpostorDisk.ready() && ImpostorDisk.has(step);
            ask(step, puppet);
        }
        // Its resting picture from the same mob, unless every picture comes from disk, saved together.
        Origin origin = ORIGINS.get(rest);
        boolean restFromDisk = origin != null && origin.source() == Source.DISK;
        if (!(fromDisk && restFromDisk) && baked(rest) && !id.equals(BAKED_FROM.get(rest)) && QUEUED.add(rest)) {
            BAKED_FROM.put(rest, id);
            queue(Request.of(rest, puppet, grown(rest)).anew());
        }
    }

    /**
     * How much larger a figure was last baked. A picture of a walk starts as large as its resting
     * picture: baked smaller, it would only be baked again.
     */
    private static double grown(ImpostorKey key) {
        Double grown = GROWN.get(key);
        if (grown != null) return grown;
        ImpostorKey.Walk walk = ImpostorKey.walk(key);
        return walk == null ? 1.0 : GROWN.getOrDefault(walk.rest(), 1.0);
    }

    /** Queues a bake: the pictures of a walk after every resting one. */
    private static void queue(Request request) {
        (request.walk > 0 ? WALK_QUEUE : QUEUE).add(request);
    }

    /** The next bake: a resting picture first, then a walk's. */
    private static @Nullable Request next() {
        Request request = nearest(QUEUE);
        return request != null ? request : nearest(WALK_QUEUE);
    }

    /**
     * Takes the request of {@code queue} to bake first: the figure nearest the camera, those behind
     * it as if sixteen times farther. What the player looks at gets its picture first, the total
     * time staying the same; a figure of the mod's own (a bird) comes before any.
     */
    private static @Nullable Request nearest(Deque<Request> queue) {
        if (queue.size() < 2) return queue.poll();
        net.minecraft.client.Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 eye = camera.position();
        org.joml.Vector3fc look = camera.forwardVector();
        Request best = null;
        double bestScore = Double.MAX_VALUE;
        for (Request request : queue) {
            double score = 0;
            if (request.puppet != null) {
                double dx = request.puppet.getX() - eye.x, dy = request.puppet.getY() - eye.y, dz = request.puppet.getZ() - eye.z;
                score = dx * dx + dy * dy + dz * dz;
                // Squared: 256 times the square is sixteen times the distance.
                if (dx * look.x() + dy * look.y() + dz * look.z() < 0) score *= 256;
            }
            if (score < bestScore) {
                bestScore = score;
                best = request;
            }
        }
        queue.remove(best);
        return best;
    }

    /**
     * Asks for a mount and its rider to be baked together, within the next few frames. Never
     * kept on disk: a rider is a player, whose skin may change.
     */
    public static void request(ImpostorKey key, Entity mount, Rider rider) {
        settle();
        key = shown(key);
        if (failed || sheet(key) != null || UNDRAWABLE.contains(key) || refused(key) || !QUEUED.add(key)) return;
        queue(Request.of(key, mount, grown(key), rider));
    }

    /**
     * Asks for one of the mod's own figures to be baked, within the next few frames; read back
     * from disk when an earlier game baked it, as a mob's sheet is.
     */
    public static void request(ImpostorKey key, ImpostorFigure figure) {
        FIGURES.add(key);
        if (failed || sheet(key) != null || refused(key) || !QUEUED.add(key)) return;
        if (!ImpostorDisk.ready()) {
            UNLISTED_FIGURES.put(key, figure);
            return;
        }
        if (ImpostorDisk.has(key)) {
            int asked = generation;
            ImpostorDisk.read(key).whenComplete((stored, error) ->
                    LOADED.add(new Loaded(key, null, figure, error == null ? stored : null, asked)));
            return;
        }
        QUEUE.add(Request.of(key, figure));
    }

    private static boolean refused(ImpostorKey key) {
        Long when = REFUSED.get(key);
        if (when == null) return false;
        if (System.currentTimeMillis() - when < REFUSED_FOR) return true;
        REFUSED.remove(key);
        return false;
    }

    /**
     * Nanoseconds the render thread spent baking since the game started: drawing the views, reading
     * them back, making the pictures; then how many sheets were drawn. For the game tests and the
     * debug tools, to see what a bake costs.
     */
    static final long[] COSTS = new long[4];

    /** {@link #COSTS}, a copy. */
    public static long[] costs() {
        return COSTS.clone();
    }

    /** Sheets baked and placed since the game started, read back from disk not counted. */
    private static int placed;

    /** Sheets ready since the game started: baked, or read back from disk. For the progress bar. */
    public static int finished() {
        return placed + loads;
    }

    /** Sheets read from disk rather than baked, since the game started. */
    public static int loads() {
        return loads;
    }

    /** Figures drawn to be baked since the game started, read back or not. */
    public static int bakes() {
        return bakes;
    }

    public static int sheets() {
        return ALLOCATOR.size();
    }

    private static boolean baked(ImpostorKey key) {
        return ALLOCATOR.contains(key) || ALIASES.containsKey(key);
    }

    /** A sheet thrown away: the figures sharing it, and its pixels, go with it. */
    private static void forget(ImpostorKey key) {
        ImpostorKey.forget(key);
        // Baked again, it is packed if it fits a palette then: a player's skin may have changed.
        MANY_COLOURS.remove(key);
        ORIGINS.remove(key);
        WALKERS.remove(key);
        BAKED_FROM.remove(key);
        ALIASES.values().removeIf(key::equals);
        LOOKS.values().removeIf(key::equals);
    }

    /** Page numbers in use run below this. */
    public static int pages() {
        return ALLOCATOR.pages();
    }

    /** Pixels across a page, 0 for a number not in use. */
    public static int pageWidth(int number) {
        return ALLOCATOR.pageWidth(number);
    }

    /** Pixels down a page, 0 for a number not in use. */
    public static int pageHeight(int number) {
        return ALLOCATOR.pageHeight(number);
    }

    public static int waiting() {
        return QUEUED.size();
    }

    /** Figures that found no room in the pages of late, and are not drawn far away. */
    public static int withoutRoom() {
        return REFUSED.size();
    }

    public static boolean failed() {
        return failed;
    }

    //? if <1.21.6 {
    /*/^*
     * The target the game must draw into in place of its main one, while a figure is being
     * baked; null the rest of the time. Read by MinecraftMixin and LevelRendererMixin.
     ^/
    public static @Nullable RenderTarget drawing() {
        return drawing;
    }

    /^* Set by the backend around the drawing of a figure. ^/
    static void drawing(@Nullable RenderTarget target) {
        drawing = target;
    }
    *///?}

    /** The render type of each page, made once: the game hands back the same one every time. */
    private static RenderType[] types = new RenderType[16];

    public static RenderType type(int page) {
        if (page >= types.length) types = Arrays.copyOf(types, Math.max(page + 1, types.length * 2));
        RenderType type = types[page];
        if (type != null) return type;
        //? if >=26.1 {
        /*type = RenderTypes.entityCutout(id(page));
        *///?} else {
        type = RenderTypes.entityCutoutNoCull(id(page));
        //?}
        return types[page] = type;
    }

    /** The texture of one atlas page. */
    public static Identifier id(int page) {
        return Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "impostors/" + page);
    }

    /**
     * What a screen draws a sheet from: a texture, its size in pixels, where the sheet's first tile
     * row is down it, and how many tile rows the sheet shows there, its frames a tile each.
     */
    public record Shown(Identifier id, int width, int height, int top, int rows) {
    }

    /** What a screen draws {@code sheet} from: its page, or for a trimmed one its preview; null while that is read. */
    public static @Nullable Shown shown(Sheet sheet) {
        return shown(sheet, SheetLayer.COLOURS);
    }

    /** The same for one of the sheet's {@link #layers}, never the colours alone. */
    public static @Nullable Shown shown(Sheet sheet, SheetLayer layer) {
        if (layer == SheetLayer.COLOURS && !sheet.trimmed()) {
            return new Shown(id(sheet.page()), sheet.pageWidth(), sheet.pageHeight(), sheet.row() * ImpostorViews.TILE, sheet.tall());
        }
        Identifier preview = ImpostorPreview.shown(sheet, layer);
        int tall = sheet.trimmed() ? ImpostorViews.tall(sheet.grid()) : sheet.tall();
        return preview == null ? null : new Shown(preview, ImpostorViews.TILE * ImpostorViews.VIEWS, ImpostorViews.TILE * tall, 0, tall);
    }

    /** What there is to see of a sheet: its normals where its page keeps them, its depth where they hold it, its glow. */
    public static Set<SheetLayer> layers(Sheet sheet) {
        Set<SheetLayer> layers = EnumSet.of(SheetLayer.COLOURS, SheetLayer.ALPHA);
        boolean packed = sheet.layout() == PACKED;
        if (packed || NORMALS.containsKey(sheet.page())) {
            layers.add(SheetLayer.NORMALS);
            // A shader pack's normal map keeps something else there.
            if (packed || sheet.octahedral() && sheet.forShader()) layers.add(SheetLayer.DEPTH);
        }
        if (glows(sheet)) layers.add(SheetLayer.GLOW);
        return layers;
    }

    /** Whether page {@code number} holds packed texels, which only their shader reads ({@link #PACKED}). */
    public static boolean packed(int number) {
        return pageLayout(number) == PACKED;
    }

    /** Whether page {@code number} has a normal map, and a glow layer, of its own. */
    public static boolean hasNormals(int number) {
        return NORMALS.containsKey(number);
    }

    public static boolean hasGlow(int number) {
        return GLOWS.containsKey(number);
    }

    /** The texture a screen shows for page {@code number}: itself, or what a packed one holds; null while it is read. */
    public static @Nullable Identifier shownId(int number) {
        return ALLOCATOR.layout(number) == PACKED ? ImpostorPreview.shown(number) : id(number);
    }

    /** A page's texture, its palettes (a packed page's, null otherwise) and the backend, for {@link ImpostorPreview}. */
    static @Nullable AbstractTexture page(int number) {
        return ALLOCATOR.pageWidth(number) == 0 ? null : ALLOCATOR.texture(number * SheetAllocator.STRIDE);
    }

    static @Nullable AbstractTexture tables(int number) {
        return TABLES.get(number);
    }

    static @Nullable AbstractTexture normals(int number) {
        return NORMALS.get(number);
    }

    static @Nullable AbstractTexture glow(int number) {
        return GLOWS.get(number);
    }

    /** The layout of page {@code number}: {@link #PLAIN}, {@link #NORMAL_MAPPED} or {@link #PACKED}. */
    static int pageLayout(int number) {
        return ALLOCATOR.layout(number);
    }

    static BakeBackend backend() {
        return BACKEND;
    }

    /** The normal map of one atlas page, by name, while {@link #octahedral()}. */
    public static Identifier normalsId(int page) {
        return Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "impostors/" + page + "_normals");
    }

    /** The glow layer of one atlas page, by name: there once a sheet of the page {@link #glows}. */
    public static Identifier glowId(int page) {
        return Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "impostors/" + page + "_glow");
    }

    /** The render type of each page's glow layer, made once. */
    private static RenderType[] glowTypes = new RenderType[16];

    /**
     * How the glow layer of a page is drawn over its classic pictures, and under a shader pack: as
     * the game draws a spider's eyes, which packs light up. Blended by its alpha: before 1.21.2 the
     * game adds the eyes whatever their alpha, so its other glowing type stands in.
     */
    public static RenderType glowType(int page) {
        if (page >= glowTypes.length) glowTypes = Arrays.copyOf(glowTypes, Math.max(page + 1, glowTypes.length * 2));
        RenderType type = glowTypes[page];
        if (type != null) return type;
        //? if >=1.21.2 {
        type = RenderTypes.eyes(glowId(page));
        //?} else {
        /*type = RenderTypes.entityTranslucentEmissive(glowId(page));
        *///?}
        return glowTypes[page] = type;
    }

    /** Drops what a reload or a switch-off made stale. */
    private static void settle() {
        boolean wanted = wantsRelief();
        // The kinds' modes and the octahedral options only change which keys are asked for (shown):
        // every sheet already baked, classic or octahedral, stays.
        octahedralMobs = octahedralMobsWanted;
        octahedralEntities = octahedralEntitiesWanted;
        octahedralPlayers = octahedralPlayersWanted;
        octahedralShader = octahedralShaderWanted;
        classicShader = classicShaderWanted;
        octahedralLive = octahedralLiveWanted;
        octahedralNormals = octahedralNormalsWanted;
        grid = gridWanted;
        if (wanted != relief && !dirty) {
            // A shader pack turned on or off: only the classic sheets were baked for the other one.
            // An octahedral key says which it was baked for, and the other kind stays for coming back.
            relief = wanted;
            keepOctahedral();
            return;
        }
        if (!dirty) return;
        dirty = false;
        generation++;
        ALLOCATOR.clear();
        // Every page was released just now: the pictures to come are baked the new way.
        relief = wanted;
        BANDS.clear();
        GLOWING.clear();
        MANY_COLOURS.clear();
        ORIGINS.clear();
        ALIASES.clear();
        LOOKS.clear();
        QUEUE.clear();
        WALK_QUEUE.clear();
        QUEUED.clear();
        UNLISTED.clear();
        UNLISTED_FIGURES.clear();
        BAKING.clear();
        LOADED.clear();
        GROWN.clear();
        WALKERS.clear();
        BAKED_FROM.clear();
        CENTRED.clear();
        REFUSED.clear();
        UNDRAWABLE.clear();
        ImpostorKey.forgetAll();
        // The packs or the mods may have changed: the sheets on disk are looked for again.
        ImpostorDisk.reset();
    }

    /** The class of the pages' textures, once one was made: Iris finds their normal maps by it. */
    private static @Nullable Class<?> pageClass;

    /** Forgets the classic sheets and everything under way, keeping the octahedral sheets. */
    private static void keepOctahedral() {
        // The pages kept, made before the pack, are told to Iris now.
        if (relief && pageClass != null) ShaderPacks.handNormalMaps(pageClass, ImpostorAtlas::normalsOf);
        java.util.function.Predicate<ImpostorKey> classic = key -> ImpostorKey.octahedral(key) == null;
        generation++;
        ALLOCATOR.removeIf(classic);
        ORIGINS.keySet().removeIf(classic);
        ALIASES.entrySet().removeIf(alias -> classic.test(alias.getKey()) || classic.test(alias.getValue()));
        LOOKS.values().removeIf(classic);
        // The rows of what is being baked go back: its results are of the old generation, thrown
        // away when they come (and the figure drawn over several frames given up).
        for (int index : BAKING) ALLOCATOR.free(index);
        BAKING.clear();
        QUEUE.clear();
        WALK_QUEUE.clear();
        QUEUED.clear();
        UNLISTED.clear();
        UNLISTED_FIGURES.clear();
        LOADED.clear();
        // The sheets on disk are kept per pack setting: looked for again.
        ImpostorDisk.reset();
    }

    /**
     * Bakes what is queued, within a small budget. Called once a frame: from the GUI pass
     * from 1.21.6, at the start of the frame before.
     */
    public static void bakePending() {
        long started = Profile.begin(Profile.Section.BAKE);
        try {
            bakeQueued();
        } finally {
            Profile.end(Profile.Section.BAKE, started);
        }
    }

    private static void bakeQueued() {
        BACKEND.beginFrame();
        // What the picture thread has drawn is placed first.
        BakeThread.drain();
        settle();
        ImpostorPreview.sweep();
        finishPictured();
        if (!usable()) {
            for (Request request : QUEUE) QUEUED.remove(request.key);
            for (Request request : WALK_QUEUE) QUEUED.remove(request.key);
            QUEUE.clear();
            WALK_QUEUE.clear();
            for (Loaded loaded : LOADED) QUEUED.remove(loaded.key);
            LOADED.clear();
            QUEUED.removeAll(UNLISTED.keySet());
            UNLISTED.clear();
            QUEUED.removeAll(UNLISTED_FIGURES.keySet());
            UNLISTED_FIGURES.clear();
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.getOverlay() != null) return;
        ALLOCATOR.sweep();
        if (!UNLISTED.isEmpty() && ImpostorDisk.ready()) {
            List<Map.Entry<ImpostorKey, Entity>> listed = new ArrayList<>(UNLISTED.entrySet());
            UNLISTED.clear();
            for (Map.Entry<ImpostorKey, Entity> mob : listed) {
                QUEUED.remove(mob.getKey());
                request(mob.getKey(), mob.getValue());
            }
        }
        if (!UNLISTED_FIGURES.isEmpty() && ImpostorDisk.ready()) {
            List<Map.Entry<ImpostorKey, ImpostorFigure>> listed = new ArrayList<>(UNLISTED_FIGURES.entrySet());
            UNLISTED_FIGURES.clear();
            for (Map.Entry<ImpostorKey, ImpostorFigure> figure : listed) {
                QUEUED.remove(figure.getKey());
                request(figure.getKey(), figure.getValue());
            }
        }
        // A figure drawn over several frames is finished first.
        if (!resumePending(minecraft)) return;
        long end = until(System.nanoTime());
        Loaded loaded;
        while ((loaded = LOADED.poll()) != null) {
            if (loaded.generation != generation) continue;
            if (loaded.stored == null || !fits(loaded.key, loaded.stored.levels())
                    || loaded.stored.glow() != null && !glowFits(loaded.stored.glow(), loaded.stored.levels())) {
                ImpostorDisk.forget(loaded.key);
                queue(loaded.bake());
                continue;
            }
            QUEUED.remove(loaded.key);
            if (baked(loaded.key)) continue;
            // Saved with its normal map apart: a look of many colours.
            if (layout(loaded.key) == PACKED && layout(loaded.stored.levels()) == NORMAL_MAPPED) MANY_COLOURS.add(loaded.key);
            // As many tile rows as it was saved with: an octahedral sheet's frames are trimmed.
            int index = allocate(loaded.key, rows(loaded.stored.levels()));
            if (index < 0) {
                refuse(loaded.key);
                continue;
            }
            try {
                float feet = Float.isNaN(loaded.stored.feet()) ? feet(loaded.key) : loaded.stored.feet();
                ImpostorKey.Octahedral octa = ImpostorKey.octahedral(loaded.key);
                place(loaded.key, index, loaded.stored.worldSize(), feet, loaded.stored.levels(), loaded.stored.glow(),
                        octa == null ? 0 : octa.grid());
                if (ALLOCATOR.contains(loaded.key)) {
                    ORIGINS.put(loaded.key, new Origin(Source.DISK, loaded.stored.bakedAt(), loaded.stored.world()));
                }
                loads++;
            } catch (RuntimeException | LinkageError error) {
                ALLOCATOR.free(index);
                fail(error);
                return;
            }
        }
        Request request;
        while ((request = next()) != null) {
            // Gliding since it was asked for: lying in the air, it is asked for again once it lands.
            if (request.puppet != null && request.puppet.level() != minecraft.level || baked(request.key) && !request.again
                    || request.puppet instanceof LivingEntity glider && glider.isFallFlying()) {
                QUEUED.remove(request.key);
                continue;
            }
            Runnable held = hold(request);
            try {
                bake(minecraft, request);
            } catch (LeftOut leftOut) {
                // That one figure only: its renderer gives the mod nothing to draw, now or later.
                UNDRAWABLE.add(request.key);
                continue;
            } catch (RuntimeException | LinkageError error) {
                fail(error);
                return;
            } finally {
                held.run();
            }
            // A figure drawn over several frames: the next ones finish it before another starts.
            if (PENDING != null || System.nanoTime() > end) return;
        }
    }

    /** A figure whose renderer gives no state ({@link GhostRenderer#extract}): its bake is dropped, not the others. */
    private static final class LeftOut extends RuntimeException {
        LeftOut() {
            super(null, null, false, false);
        }
    }

    private static void fail(Throwable error) {
        failed = true;
        QUEUE.clear();
        WALK_QUEUE.clear();
        QUEUED.clear();
        UNLISTED.clear();
        UNLISTED_FIGURES.clear();
        LivingHorizonClient.LOGGER.error("Impostors could not be baked, falling back to full models", error);
    }

    /** {@code tall} rows for a figure, the images given more memory where the mod may ({@link GraphicsMemory#grow}); -1 for none. */
    private static int allocate(ImpostorKey key, int tall) {
        int index = ALLOCATOR.allocate(key, tall);
        return index < 0 && GraphicsMemory.grow(player(key)) ? ALLOCATOR.allocate(key, tall) : index;
    }

    /**
     * A row for a figure. -1 for none: the figure is not drawn ({@link #awaited}), nor asked for again
     * for {@link #REFUSED_FOR}, rather than baked again every second for nothing.
     */
    private static int room(Request request) {
        // An octahedral sheet is set aside the rows it takes once trimmed, about half its frames' (3 to
        // 5 of 8 for the game's mobs), and moved once its size is known (finish): set aside whole,
        // pages were opened as large as before trimming.
        int tall = tall(request.key);
        int index = allocate(request.key, ImpostorKey.octahedral(request.key) != null ? (tall + 1) / 2 : tall);
        if (index >= 0) return index;
        QUEUED.remove(request.key);
        refuse(request.key);
        return -1;
    }

    /**
     * A figure without a row, not asked for again for {@link #REFUSED_FOR}: said in the log, at most
     * every {@link #REFUSED_FOR}, since baking seems to stop meanwhile.
     */
    private static void refuse(ImpostorKey key) {
        long now = System.currentTimeMillis();
        REFUSED.put(key, now);
        refusedSinceLog++;
        if (now - refusedLogged < REFUSED_FOR) return;
        refusedLogged = now;
        LivingHorizonClient.LOGGER.info("Impostors: {} figures found no room in the pages ({} sheets, {} MB of pages);"
                + " not drawn, asked for again in {} s (Mob Picture Memory gives them more)", refusedSinceLog, sheets(), ALLOCATOR.taken(false) >> 20,
                REFUSED_FOR / 1000);
        refusedSinceLog = 0;
    }

    private static long refusedLogged;
    private static int refusedSinceLog;

    private static long rowBytes() {
        return textureBytes(PAGE_WIDTH, ImpostorViews.TILE, MIPS);
    }

    /** Bytes of video memory a texture of 4-byte texels takes, with {@code levels} mip levels. */
    static long textureBytes(int width, int height, int levels) {
        long bytes = 0;
        for (int level = 0; level < levels; level++) bytes += (long) Math.max(1, width >> level) * Math.max(1, height >> level) * PIXEL_BYTES;
        return bytes;
    }

    /**
     * Tile rows the pages of the mobs may hold, in place of what the settings allow, 0 for that
     * again: for the game tests, which fill them with a few hundred figures.
     */
    public static void limitMobRows(int rows) {
        mobRowsForTests = Math.max(0, rows);
    }

    /** Blocks along a side of a figure's tiles. */
    private static double size(Entity puppet) {
        return ImpostorViews.worldSize(Math.max(0.3, ItemFigure.height(puppet)), Math.max(0.3, ItemFigure.width(puppet)));
    }

    /**
     * Draws a figure's views with this version's backend, into a row found for it. Nothing sent
     * (it threw): the row goes back to its page and the figure is no longer waiting.
     */
    private static void bake(Minecraft minecraft, Request request) {
        int index = room(request);
        if (index < 0) return;
        double size = request.size();
        BAKING.add(index);
        bakes++;
        int baking = generation;
        boolean sent = false;
        long drawing = System.nanoTime();
        try {
            Object batch = BACKEND.start(minecraft, request, size, new BakeBackend.ReadBack() {
                @Override
                public boolean wanted() {
                    return baking == generation;
                }

                @Override
                public void done(int @Nullable [][] pictures, float @Nullable [][] depths, @Nullable Throwable error) {
                    if (error != null && wanted()) fail(error);
                    store(request, index, size, pictures, depths, baking);
                }
            });
            // Many views (an octahedral sheet's 64): a few now, the rest in the next frames.
            if (batch != null) {
                try {
                    if (!resumeWithin(minecraft, batch, until(drawing))) PENDING = new Pending(request, batch, index, baking);
                } catch (RuntimeException | LinkageError error) {
                    BACKEND.abandon(batch);
                    throw error;
                }
            }
            sent = true;
            COSTS[0] += System.nanoTime() - drawing;
            COSTS[3]++;
        } finally {
            if (!sent) {
                BAKING.remove(index);
                ALLOCATOR.free(index);
                QUEUED.remove(request.key);
            }
        }
    }

    /** Views of a figure with many drawn at a time, as long as the frame's budget lasts. */
    private static final int VIEWS_AT_ONCE = 2;

    /**
     * Draws views of a figure with many until they are all drawn (true) or the frame's budget is
     * spent ({@code until}, nanoseconds): two at least, so that a slow computer still gets on.
     */
    private static boolean resumeWithin(Minecraft minecraft, Object batch, long until) {
        boolean done;
        do {
            done = BACKEND.resume(minecraft, batch, VIEWS_AT_ONCE);
        } while (!done && System.nanoTime() < until);
        return done;
    }

    /** A figure whose views are being drawn over several frames, and the row it goes into. */
    private record Pending(Request request, Object batch, int index, int generation) {
    }

    /** The figure being drawn over several frames, null for none: nothing else is drawn until it is done. */
    private static @Nullable Pending PENDING;

    /** Draws a few more views of the figure being drawn over several frames; false while some are left. */
    private static boolean resumePending(Minecraft minecraft) {
        Pending pending = PENDING;
        if (pending == null) return true;
        Request request = pending.request;
        if (pending.generation != generation || request.puppet != null && request.puppet.level() != minecraft.level) {
            // Thrown away meanwhile, or its figure left the world: its row back, asked for again later.
            PENDING = null;
            BACKEND.abandon(pending.batch);
            if (pending.generation == generation) {
                BAKING.remove(pending.index);
                ALLOCATOR.free(pending.index);
                QUEUED.remove(request.key);
            }
            return true;
        }
        Runnable held = hold(request);
        long drawing = System.nanoTime();
        try {
            if (resumeWithin(minecraft, pending.batch, until(drawing))) PENDING = null;
        } catch (LeftOut leftOut) {
            PENDING = null;
            BACKEND.abandon(pending.batch);
            UNDRAWABLE.add(request.key);
            BAKING.remove(pending.index);
            ALLOCATOR.free(pending.index);
            QUEUED.remove(request.key);
        } catch (RuntimeException | LinkageError error) {
            PENDING = null;
            BACKEND.abandon(pending.batch);
            fail(error);
        } finally {
            held.run();
            COSTS[0] += System.nanoTime() - drawing;
        }
        return PENDING == null;
    }

    /** Stands a figure (and its rider) still for its views to be drawn; what puts it back as it was. */
    private static Runnable hold(Request request) {
        Runnable back = request.puppet != null ? Puppets.atRest(request.puppet) : () -> {
        };
        Runnable turnedBack = request.puppet != null ? facingBack(request.puppet) : () -> {
        };
        // Its clocks and legs held, as its rider's: see steady.
        Runnable played = request.puppet != null ? steady(request.puppet) : () -> {
        };
        Runnable riderPlayed = request.rider != null ? steady(request.rider.entity()) : () -> {
        };
        return () -> {
            back.run();
            turnedBack.run();
            played.run();
            riderPlayed.run();
        };
    }

    /** A figure's state for one view, still and lit evenly; seated if its key says so. */
    private static EntityRenderState staged(Minecraft minecraft, Request request, int view) {
        Entity puppet = request.puppet;
        float facing = request.facing(view);
        // A boat, a minecart: no body to turn in its state, the entity itself is turned
        // for each view, the way stage turns a mob's body. Put back after the bake.
        // A boat, a minecart: no body to turn in its state, the entity itself is turned
        // for each view, the way stage turns a mob's body. Put back after the bake. A mob is turned
        // in its state only: Fresh Animations smooths a body turning, and a mob turned view by view
        // was pictured from the side where its back should be.
        if (!(puppet instanceof LivingEntity)) turn(puppet, facing);
        if (puppet instanceof LivingEntity living) stride(living, request.walk);
        EntityRenderState state = GhostRenderer.extract(minecraft.getEntityRenderDispatcher(), puppet, 1.0f, FULL_BRIGHT);
        if (state == null) throw new LeftOut();
        if (puppet instanceof LivingEntity && !(state instanceof LivingEntityRenderState)) {
            // A mob drawn by another mod's renderer that reads its body from the mob itself
            // (Ambient Birds' birds): no body in its state either, the mob is turned as well.
            turn(puppet, facing);
            state = GhostRenderer.extract(minecraft.getEntityRenderDispatcher(), puppet, 1.0f, FULL_BRIGHT);
            if (state == null) throw new LeftOut();
        }
        stage(state, facing);
        if (request.walk > 0) moving(state, request.walk);
        Posture.baked(state, request.key.posture());
        // Water mobs were in water when last seen; a puppet is in no world.
        if (state instanceof LivingEntityRenderState living && GhostRenderer.livesInWater(puppet)) {
            living.isInWater = true;
        }
        return state;
    }

    /**
     * Poses a figure at picture {@code frame} of its movement ({@link ImpostorWalk}): a mob's, a
     * player's or a mannequin's legs where that step of the stride has them, a boat's oars where
     * that step of a stroke has them (from 1.21.2: before, the game reads them from the boat itself).
     */
    private static void moving(EntityRenderState state, int frame) {
        if (state instanceof LivingEntityRenderState walking) {
            walking.walkAnimationPos = ImpostorWalk.position(frame);
            walking.walkAnimationSpeed = ImpostorWalk.BAKED_SPEED;
        }
        //? if >=1.21.2 {
        if (state instanceof BoatRenderState boat) {
            boat.rowingTimeLeft = boat.rowingTimeRight = (float) (ImpostorWalk.cycle(frame) * 2 * Math.PI + OARS);
        }
        //?}
    }

    /**
     * Radians a stroke of the oars is shifted by: {@code sin(-time)} swings them from end to end, so
     * its quarters, not its start, are the two ends a picture of a stroke shows.
     */
    public static final double OARS = Math.PI / 2;

    /**
     * Blocks a figure is raised by in its picture: lying down, but not riding ({@link Posture#BAKED_LIFT});
     * lowered by half its height when it is a flyer seen from a height, its middle where the tile turns.
     */
    private static double lift(Request request) {
        // Octahedral: turned round its middle, which stands in the middle of its frames.
        if (request.octahedral()) {
            return (request.rider == null ? Posture.bakedLift(request.key.posture()) : 0)
                    - middle(request.puppet, request.rider);
        }
        if (request.puppet != null && !Float.isNaN(ImpostorKey.elevation(request.key))) {
            return -middle(request.puppet, request.rider);
        }
        return request.rider == null ? Posture.bakedLift(request.key.posture()) : 0;
    }

    /**
     * Stands a figure on the ground, still, while it is baked; gives back what puts it back as it
     * was. Some renderers read the entity rather than its state: Entity Model Features plays Fresh
     * Animations on the entity's own stride and whether it is on the ground, and a copy in no world
     * is not, so a mob was pictured as if it jumped, head down and hindquarters up, and the eight
     * views of one picture, drawn one after the other, came out each in another pose. Its age is
     * left alone: Fresh Animations lays a pig down, or sits a mob, on timers counted from it.
     */
    private static Runnable steady(Entity puppet) {
        boolean grounded = puppet.onGround();
        Puppets.stand(puppet, true);
        Runnable back = () -> Puppets.stand(puppet, grounded);
        if (!(puppet instanceof LivingEntity living)) return back;
        float position = living.walkAnimation.position, speed = living.walkAnimation.speed,
                speedOld = living.walkAnimation.speedOld;
        return () -> {
            back.run();
            living.walkAnimation.position = position;
            living.walkAnimation.speed = speed;
            living.walkAnimation.speedOld = speedOld;
        };
    }

    /** Sets a figure's own legs at picture {@code frame} of its walk, or at rest for 0, steady. */
    private static void stride(LivingEntity living, int frame) {
        living.walkAnimation.position = frame == 0 ? 0 : ImpostorWalk.position(frame);
        living.walkAnimation.speed = living.walkAnimation.speedOld = frame == 0 ? 0 : ImpostorWalk.BAKED_SPEED;
    }

    /** Turns an entity itself to face {@code facing}, level, for the view being baked. */
    private static void turn(Entity puppet, float facing) {
        puppet.setYRot(facing);
        puppet.yRotO = facing;
        puppet.setXRot(0f);
        puppet.xRotO = 0f;
        //? if <1.21.2
        /*if (puppet instanceof ItemEntity item) ItemFigure.turn(item, facing);*/
        if (puppet instanceof LivingEntity living) {
            living.yBodyRot = living.yBodyRotO = facing;
            living.yHeadRot = living.yHeadRotO = facing;
        }
    }

    /** What puts back the way an entity faces, turned view by view while baked ({@link #turn}). */
    private static Runnable facingBack(Entity puppet) {
        float yaw = puppet.getYRot(), yawO = puppet.yRotO, pitch = puppet.getXRot(), pitchO = puppet.xRotO;
        //? if <1.21.2
        /*Runnable turned = puppet instanceof ItemEntity item ? ItemFigure.back(item) : () -> { };*/
        if (!(puppet instanceof LivingEntity living)) {
            return () -> {
                //? if <1.21.2
                /*turned.run();*/
                puppet.setYRot(yaw);
                puppet.yRotO = yawO;
                puppet.setXRot(pitch);
                puppet.xRotO = pitchO;
            };
        }
        float body = living.yBodyRot, bodyO = living.yBodyRotO, head = living.yHeadRot, headO = living.yHeadRotO;
        return () -> {
            living.setYRot(yaw);
            living.yRotO = yawO;
            living.setXRot(pitch);
            living.xRotO = pitchO;
            living.yBodyRot = body;
            living.yBodyRotO = bodyO;
            living.yHeadRot = head;
            living.yHeadRotO = headO;
        };
    }

    /** A rider's state for one view: on the mount, turned with it, in the riding pose. */
    private static EntityRenderState stagedRider(Minecraft minecraft, Rider rider, float facing) {
        if (rider.entity instanceof LivingEntity living) stride(living, 0);
        EntityRenderState state = GhostRenderer.extract(minecraft.getEntityRenderDispatcher(), rider.entity, 1.0f, FULL_BRIGHT);
        if (state == null) throw new LeftOut();
        stage(state, facing);
        if (state instanceof LivingEntityRenderState living) living.bodyRot += rider.yaw;
        Posture.seat(state);
        return state;
    }

    /** Where a rider's feet are drawn in a view: its seat, turned with the mount. */
    private static Vec3 seat(Rider rider, float mount) {
        return rider.seat.yRot((float) -Math.toRadians(mount));
    }

    /**
     * As the inventory does it: pixels for blocks, y down, so turned over to stand. A figure
     * of the mod's seen from above has its top tipped towards the camera, which looks along +z.
     */
    static PoseStack pose(Request request, double size, int render, int view) {
        PoseStack pose = new PoseStack();
        float scale = (float) (render / size);
        pose.translate(render / 2f, render * request.feet(), 0f);
        pose.scale(scale, scale, -scale);
        pose.mulPose(new Quaternionf().rotateZ((float) Math.PI));
        float elevation = request.elevation(view);
        if (elevation != 0f) {
            pose.mulPose(new Quaternionf().rotateX((float) Math.toRadians(-elevation)));
        }
        return pose;
    }

    /**
     * Whether a figure's views can be replayed from its first ({@link BakeReplay}): a mob or a
     * player, turned by its body alone, so that every view is the first one turned.
     */
    static boolean replayable(Request request) {
        return BakeReplay.SUPPORTED && REPLAY && request.figure == null && request.puppet instanceof LivingEntity
                && (request.rider == null || request.puppet instanceof LivingEntity);
    }

    /** Off with {@code -Dlh.bakeReplay=false}: every view drawn by the game, to compare. */
    static boolean REPLAY = !"false".equals(System.getProperty("lh.bakeReplay"));

    /** For the game tests: whether views are replayed from the first. */
    public static void replay(boolean on) {
        REPLAY = on;
    }

    /**
     * Where a view has the figure's own frame, in the picture's pixels: its pose, the figure lifted
     * as it is drawn, and turned by its body ({@code 180 - facing}, as a living renderer turns it).
     */
    static org.joml.Matrix4f placement(Request request, double size, int render, int view) {
        return new org.joml.Matrix4f(pose(request, size, render, view).last().pose())
                .translate(0f, (float) lift(request), 0f)
                .rotateY((float) Math.toRadians(180f - request.facing(view)));
    }

    /**
     * One view of a figure, handed to the game to draw: an entity through its own renderer,
     * a figure of the mod's drawn by itself, turned the same way an entity is by {@link #stage}.
     */
    //? if >=1.21.9 {
    static void draw(Minecraft minecraft, Request request, int view, PoseStack pose, SubmitNodeStorage storage) {
        if (request.figure != null) {
            request.figure.draw(pose, new Sink(storage), request.facing(view));
        } else {
            minecraft.getEntityRenderDispatcher().submit(staged(minecraft, request, view), new CameraRenderState(),
                    0.0, lift(request), 0.0, pose, storage);
            if (request.rider != null) {
                Vec3 seat = seat(request.rider, request.facing(view));
                minecraft.getEntityRenderDispatcher().submit(stagedRider(minecraft, request.rider, request.facing(view)),
                        new CameraRenderState(), seat.x, seat.y + lift(request), seat.z, pose, storage);
            }
        }
    }
    //?} else {
    /*static void draw(Minecraft minecraft, Request request, int view, PoseStack pose, MultiBufferSource buffers) {
        if (request.figure != null) {
            request.figure.draw(pose, new Sink(buffers), request.facing(view));
        } else {
            GhostRenderer.drawState(staged(minecraft, request, view), 0.0, lift(request), 0.0, pose, buffers, FULL_BRIGHT);
            if (request.rider != null) {
                Vec3 seat = seat(request.rider, request.facing(view));
                GhostRenderer.drawState(stagedRider(minecraft, request.rider, request.facing(view)), seat.x, seat.y + lift(request), seat.z,
                        pose, buffers, FULL_BRIGHT);
            }
            // Lycanites Mobs queues most of its models for later: drawn into this picture now.
            MobCompats.drawDeferred();
        }
    }
    *///?}

    /**
     * The views are drawn and read back, bottom row first: their levels go into the page,
     * and the sheet can be used. No pictures when the read back failed. A figure cut off by
     * the edge of its tiles is queued again, larger.
     */
    private static void store(Request request, int index, double size, int @Nullable [][] pictures,
                              float @Nullable [][] depths, int generation) {
        long started = Profile.begin(Profile.Section.BAKE_STORE);
        try {
            storeSheet(request, index, size, pictures, depths, generation);
        } finally {
            Profile.end(Profile.Section.BAKE_STORE, started);
            COSTS[2] += System.nanoTime() - started;
        }
    }

    private static void storeSheet(Request request, int index, double size, int @Nullable [][] read,
                                   float @Nullable [][] depths, int generation) {
        ImpostorKey key = request.key;
        boolean again = false, deferred = false;
        try {
            if (generation != ImpostorAtlas.generation || read == null) return;
            // A figure with glowing parts: its views, then as many for its glow layer.
            int views = request.views();
            int[][] pictures = read.length > views ? Arrays.copyOf(read, views) : read;
            int[][] lit = read.length > views ? Arrays.copyOfRange(read, views, read.length) : null;
            ImpostorPixels.straighten(pictures);
            double growth = request.figure != null ? 1 : growth(pictures, request.render(), request.feet());
            if (growth > 1.01 && turns(request)) {
                // Pictured round its middle and cut off: moved to the middle of its pictures first,
                // which may be all it needs. Its tile cannot grow past MAX_GROW, but it can still move.
                ImpostorPixels.Fit fit = centred(pictures, request.render(), request.feet());
                float feet = 1 - fit.feet() / (float) request.render();
                if (Math.abs(feet - request.feet()) * request.render() >= 2) {
                    CENTRED.put(key, feet);
                    growth = fit.growth();
                    if (growth <= 1.01 || request.grow >= MAX_GROW) {
                        queue(request.grown(request.grow));
                        again = true;
                        return;
                    }
                }
            }
            if (growth > 1.01 && request.grow < MAX_GROW) {
                double grow = Math.min(MAX_GROW, request.grow * growth);
                GROWN.put(key, grow);
                queue(request.grown(grow));
                again = true;
                return;
            }
            if (growth > 1.01) {
                // Still cut off with all the room it may have (Ice and Fire's sea serpent): a
                // picture of part of it would stand for it everywhere, its model is drawn instead.
                UNDRAWABLE.add(key);
                if (TOO_LARGE.add(key.type())) {
                    LivingHorizonClient.LOGGER.info("{} is drawn as a model far away: it does not fit its picture",
                            key.type());
                }
                return;
            }
            // The pixels are worked out on threads of their own, then placed on the render thread
            // (finish): a sheet of 64 frames took 14 ms of the frame it was read back in.
            boolean normals = normalMaps(request), reliefNow = relief, pack = ALLOCATOR.layout(index / SheetAllocator.STRIDE) == PACKED;
            ImpostorKey.Octahedral octa = ImpostorKey.octahedral(key);
            deferred = true;
            PIXELS.execute(() -> {
                int[][] levels = null, glow = null;
                Throwable failure = null;
                try {
                    levels = levels(request, pictures, depths, normals, reliefNow, octa);
                    int[][] glowing = lit == null ? null : ImpostorPixels.glow(lit);
                    if (glowing != null) glow = laidOut(request, glowing, true);
                    // A glow layer is drawn with the depth and normals beside its colours: never packed.
                    if (octa != null) levels = TrimmedFrames.sheet(octa, levels, pack && glow == null);
                    // Read where the colours are: cut by the same rectangles.
                    if (octa != null && glow != null) glow = TrimmedFrames.cut(glow, levels, ImpostorViews.frames(request.grid()));
                } catch (RuntimeException | LinkageError error) {
                    failure = error;
                }
                PICTURED.add(new Pictured(request, index, size, levels, glow, generation, failure));
            });
        } catch (RuntimeException | LinkageError error) {
            if (generation == ImpostorAtlas.generation) fail(error);
        } finally {
            if (generation == ImpostorAtlas.generation && !deferred) {
                if (!again) QUEUED.remove(key);
                if (BAKING.remove(index)) ALLOCATOR.free(index);
            }
        }
    }

    /**
     * A sheet's levels worked out off the render thread ({@link #storeSheet}), to place on it ({@link #finish}),
     * and those of its glow layer, kept apart: null when nothing on it glows.
     */
    private record Pictured(Request request, int index, double size, int @Nullable [][] levels, int @Nullable [][] glow,
                            int generation, @Nullable Throwable failure) {
    }

    private static final Queue<Pictured> PICTURED = new ConcurrentLinkedQueue<>();

    /**
     * The threads the pictures' pixels are worked out on: their mip levels, normal maps, frames laid out.
     * A sheet of 64 frames takes tens of milliseconds, and each is worked out on its own: half the cores,
     * four at most, behind the game's own threads.
     */
    private static final java.util.concurrent.ExecutorService PIXELS = java.util.concurrent.Executors.newFixedThreadPool(
            Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() / 2)), task -> {
                Thread thread = new Thread(task, "Living Horizon pictures");
                thread.setDaemon(true);
                thread.setPriority(Thread.NORM_PRIORITY - 1);
                return thread;
            });

    /**
     * The levels of a sheet from its views as read back: its colours, then its normal map's
     * (lit by a shader pack or the octahedral shader). Asks the game nothing: any thread.
     */
    private static int[][] levels(Request request, int[][] pictures, float @Nullable [][] depths, boolean normalMaps,
                                  boolean relief, ImpostorKey.@Nullable Octahedral octa) {
        int[][] levels = laidOut(request, pictures, false);
        if (!normalMaps) return levels;
        // The octahedral shader's normal maps hold the depth too, for the parallax; a pack's are leant for Iris.
        boolean shaded = octa != null && octa.shader();
        int[][] normals = new int[pictures.length][];
        for (int view = 0; view < pictures.length; view++) {
            normals[view] = depths == null || !request.octahedral() && !relief ? ImpostorPixels.flat(pictures[view])
                    : shaded ? ImpostorPixels.frameNormals(pictures[view], depths[view], request.render())
                    : ImpostorPixels.normals(pictures[view], depths[view], request.render());
        }
        return followed(levels, laidOut(request, normals, false));
    }

    /** The mip levels of a figure's views as they go in its page, or of its glow layer's. Any thread. */
    private static int[][] laidOut(Request request, int[][] pictures, boolean glow) {
        // Octahedral: its frames laid a tile each, eight tiles a row, rows stacked.
        int tall = request.octahedral() ? ImpostorViews.tall(request.grid()) : 1, render = request.render();
        int[][] views = request.octahedral() ? ImpostorPixels.octahedral(pictures, render, tall) : pictures;
        // An octahedral sheet's colours crisp, as a model's texels: its frames are read where the line of
        // sight meets them, often magnified, and an averaged texel edge showed as a blur.
        int[][] sheet = glow ? ImpostorPixels.glowSheet(views, render, ImpostorViews.TILE, MIPS)
                : ImpostorPixels.sheet(views, render, ImpostorViews.TILE, MIPS, request.octahedral());
        return ImpostorPixels.stack(sheet, ImpostorViews.TILE, tall);
    }

    /** Whether a glow layer read from disk fits its sheet's levels: as many texels at each level as its colours. */
    private static boolean glowFits(int[][] glow, int[][] levels) {
        if (glow.length != MIPS) return false;
        for (int level = 0; level < MIPS; level++) {
            if (glow[level] == null || glow[level].length != levels[level].length) return false;
        }
        return true;
    }

    /** A sheet's levels, then {@code more} of them: its normal map's after its colours. */
    private static int[][] followed(int[][] levels, int[][] more) {
        int[][] all = Arrays.copyOf(levels, levels.length + more.length);
        System.arraycopy(more, 0, all, levels.length, more.length);
        return all;
    }

    /** Places the sheets whose pixels are ready, on the render thread. */
    private static void finishPictured() {
        Pictured done;
        while ((done = PICTURED.poll()) != null) finish(done);
    }

    private static void finish(Pictured done) {
        if (done.generation != generation) return;
        Request request = done.request;
        ImpostorKey key = request.key;
        int index = done.index;
        try {
            if (done.failure != null) {
                fail(done.failure);
                return;
            }
            if (done.levels != null && layout(done.levels) != ALLOCATOR.layout(index / SheetAllocator.STRIDE)) {
                // Its colours did not fit a palette, or it has a glow layer: its colours and normal map
                // apart, on a page that has both.
                if (layout(done.levels) == NORMAL_MAPPED) MANY_COLOURS.add(key);
                BAKING.remove(index);
                ALLOCATOR.free(index);
                index = allocate(key, rows(done.levels));
                if (index < 0) {
                    refuse(key);
                    return;
                }
                BAKING.add(index);
            }
            // Trimmed, an octahedral sheet takes the first run as tall as it now is, often a gap another
            // left: kept where its rows were set aside, those gaps were too short for the next
            // sheet's, and pages were opened for them, as large as before trimming.
            if (done.levels != null && rows(done.levels) != ALLOCATOR.run(index)) {
                BAKING.remove(index);
                ALLOCATOR.free(index);
                index = allocate(key, rows(done.levels));
                if (index < 0) {
                    refuse(key);
                    return;
                }
                BAKING.add(index);
            }
            if (done.levels == null || !place(key, index, done.size, request.feet(), done.levels, done.glow, request.grid())) return;
            placed++;
            BAKING.remove(index);
            if (request.walk == 0 && request.puppet != null) BAKED_FROM.put(key, request.puppet.getUUID());
            // Mobs and the mod's own figures are kept; players come and go.
            boolean kept = !player(key);
            long now = System.currentTimeMillis();
            String world = world();
            if (ALLOCATOR.contains(key)) ORIGINS.put(key, new Origin(kept ? Source.SAVED : Source.TEMPORARY, now, world));
            if (kept) ImpostorDisk.write(key, done.size, request.feet(), done.levels, done.glow, now, world);
        } catch (RuntimeException | LinkageError error) {
            fail(error);
        } finally {
            QUEUED.remove(key);
            if (BAKING.remove(index)) ALLOCATOR.free(index);
        }
    }

    /**
     * Writes a sheet's levels, its views side by side, into its row, and those of its glow layer
     * ({@code glow}, null when nothing glows) into the page's: it can be used. The same pixels as a
     * sheet of its kind already baked: it shares that one, and its row is freed.
     */
    private static boolean place(ImpostorKey key, int index, double size, float feet, int[][] levels,
                                 int @Nullable [][] glow, int grid) {
        AbstractTexture page = ALLOCATOR.texture(index);
        if (page == null) return false;
        Look look = Look.of(key, levels, glow);
        ImpostorKey same = LOOKS.get(look);
        if (same != null && !same.equals(key) && ALLOCATOR.contains(same)) {
            ALIASES.put(key, same);
            ALLOCATOR.touch(same);
            ALLOCATOR.free(index);
            return true;
        }
        // Baked again (a walk's resting picture, from the mob the walk is baked from): its own pixels now.
        ALIASES.remove(key);
        LOOKS.values().removeIf(key::equals);
        LOOKS.put(look, key);
        int row = index % SheetAllocator.STRIDE;
        // Tiles down its row: several for an octahedral sheet.
        int tall = rows(levels);
        write(page, row, tall, levels, 0);
        int number = index / SheetAllocator.STRIDE;
        boolean trimmed = grid > 0 && TrimmedFrames.trimmed(levels);
        int[] table = trimmed ? levels[levels.length - 1] : null;
        ImpostorKey.Octahedral octa = ImpostorKey.octahedral(key);
        AbstractTexture normals = levels.length >= 2 * MIPS ? normalsPage(number, page) : null;
        if (normals != null) {
            for (int level = 0; level < MIPS; level++) {
                int tile = ImpostorViews.TILE >> level;
                int[] texels = levels[MIPS + level];
                // The mod's shader finds where its frames went in the normal map's alpha, which it never reads otherwise.
                if (level == 0 && table != null && octa != null && octa.shader()) texels = TrimmedFrames.inAlpha(texels, table, ImpostorViews.frames(grid));
                BACKEND.write(normals, level, 0, row * tile, tile * ImpostorViews.VIEWS, tile * tall, texels);
            }
        }
        if (glow != null) write(glowPage(number), row, tall, glow, 0);
        GLOWING.set(index, glow != null);
        AbstractTexture tables = table != null ? TABLES.get(number) : null;
        if (tables != null) {
            // The table beside each of its rows: a row of the page is read alone, by the impostor screen too.
            int[] rows = new int[TrimmedFrames.ROW * tall];
            for (int r = 0; r < tall; r++) System.arraycopy(table, 0, rows, r * TrimmedFrames.ROW, TrimmedFrames.ROW);
            BACKEND.write(tables, 0, 0, row, TrimmedFrames.ROW, tall, rows);
        }
        ImpostorPreview.changed(number);
        Sheet placed = ALLOCATOR.put(key, index, size, feet, grid, table == null ? null : TrimmedFrames.rects(table, ImpostorViews.frames(grid)),
                octa != null && octa.shader());
        // The strips each frame's outline fills, for the bands ({@code impostorOctaBands}).
        if (placed != null && grid > 0) {
            BANDS.put(index, table != null ? TrimmedFrames.bands(levels[0], table, grid, layout(levels) == PACKED)
                    : ImpostorPixels.bands(levels[0], grid));
        }
        return true;
    }

    /**
     * Writes {@link #MIPS} of a sheet's levels, from {@code first}, into a page's texture: its
     * {@code tall} tile rows from {@code row}, its first.
     */
    private static void write(AbstractTexture texture, int row, int tall, int[][] levels, int first) {
        for (int level = 0; level < MIPS; level++) {
            int tile = ImpostorViews.TILE >> level;
            BACKEND.write(texture, level, 0, row * tile, tile * ImpostorViews.VIEWS, tile * tall, levels[first + level]);
        }
    }

    /** The glow layer of a page, made with the first sheet placed in it that has one, as large as the page. */
    private static AbstractTexture glowPage(int number) {
        AbstractTexture glow = GLOWS.get(number);
        if (glow != null) return glow;
        glow = BACKEND.create("living horizon impostor glow " + number, ALLOCATOR.pageWidth(number), ALLOCATOR.pageHeight(number));
        GLOWS.put(number, glow);
        register(glowId(number), glow);
        return glow;
    }

    /**
     * The normal map of a page, made with the first sheet placed in it that has one, as large as
     * the page, and named for the octahedral shader, which reads it by name as it reads the colours.
     */
    private static AbstractTexture normalsPage(int number, AbstractTexture page) {
        AbstractTexture normals = NORMALS.get(number);
        if (normals != null) return normals;
        normals = BACKEND.create("living horizon impostor normals " + number, ALLOCATOR.pageWidth(number), ALLOCATOR.pageHeight(number));
        NORMALS.put(number, normals);
        register(normalsId(number), BACKEND.borrowed(normals));
        return normals;
    }

    /**
     * Files a texture of ours with the game's texture manager, under a name render types read. From
     * 26.4 the manager is handed a provider, which serves the texture as it is and never closes it.
     */
    static void register(Identifier id, AbstractTexture texture) {
        //? if >=26.4 {
        /*Minecraft.getInstance().getTextureManager().registerProvider(id,
                new net.minecraft.client.renderer.texture.ExternalTextureProvider(texture, (name, path) -> { }));
        *///?} else
        Minecraft.getInstance().getTextureManager().register(id, texture);
    }

    /**
     * Gives back a texture filed with {@link #register}, and {@code texture} with it: the manager
     * closes it before 26.4, and from 26.4 the provider that served it does not, so it is closed here.
     */
    static void release(Identifier id, @Nullable AbstractTexture texture) {
        Minecraft.getInstance().getTextureManager().release(id);
        //? if >=26.4
        /*if (texture != null) texture.close();*/
    }

    /** Whether a figure is pictured round its middle, from a height: a flyer, a boat, a vehicle. */
    private static boolean turns(Request request) {
        return request.puppet != null && !Float.isNaN(ImpostorKey.elevation(request.key));
    }

    /**
     * Where a figure pictured round its middle would stand in the middle of its pictures, and how
     * much larger they would then be. Its middle stays no lower down its tiles than a standing
     * figure's feet ({@link #FEET}), and as far from their top.
     */
    private static ImpostorPixels.Fit centred(int[][] pictures, int render, float feet) {
        int hidden = (int) Math.ceil(ImpostorRenderer.INSET * render);
        return ImpostorPixels.centred(pictures, render, hidden, Math.round(render * (1 - feet)),
                Math.round(render * (1 - FEET)), Math.round(render * FEET), GROW);
    }

    /** How much larger the views must be drawn to stay within what their tiles show. */
    private static double growth(int[][] pictures, int render, float feet) {
        int hidden = (int) Math.ceil(ImpostorRenderer.INSET * render);
        double growth = 1;
        for (int[] picture : pictures) {
            growth = Math.max(growth, ImpostorPixels.growth(picture, render, hidden, render * (1 - feet), GROW));
        }
        return growth;
    }

    /**
     * Stands a figure still, lit evenly and turned for one view. The camera sits in front of
     * a figure whose body faces 180 degrees, as in the inventory; a camera that sees it
     * from {@code r} degrees round its front sees the figure turned by minus {@code r}.
     */
    private static void stage(EntityRenderState state, float facing) {
        // Before 1.21.9 the light is handed over when the figure is drawn, and no shadow or
        // outline is drawn along with it.
        //? if >=1.21.9 {
        state.lightCoords = FULL_BRIGHT;
        state.shadowPieces.clear();
        state.shadowRadius = 0;
        state.outlineColor = 0;
        //?}
        state.nameTag = null;
        state.ageInTicks = 0;
        state.displayFireAnimation = false;
        //? if >=1.21.2
        if (state instanceof ItemEntityRenderState item) ItemFigure.turn(item, facing);
        if (state instanceof LivingEntityRenderState living) {
            living.bodyRot = facing;
            living.yRot = 0;
            living.xRot = 0;
            living.walkAnimationPos = 0;
            living.walkAnimationSpeed = 0;
            living.deathTime = 0;
            living.hasRedOverlay = false;
            living.bedOrientation = null;
        }
    }
}
