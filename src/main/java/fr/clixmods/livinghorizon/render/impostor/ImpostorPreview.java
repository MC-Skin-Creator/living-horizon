package fr.clixmods.livinghorizon.render.impostor;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.function.IntPredicate;

/**
 * What the screens show of a sheet that no screen can draw as it is: a trimmed one
 * ({@link TrimmedFrames}), its frames packed together; one of a packed page
 * ({@link ImpostorAtlas#PACKED}), whose texels hold a colour's place in a palette; and the layers of
 * any sheet ({@link SheetLayer}: its alpha, normals, depth, glow). Asked for, the page's textures are
 * read back from the graphics card, a packed one's colours worked out on the CPU into a texture of
 * one level laid out as the page (the atlas of the game tests; another page is shown as itself), and
 * each layer of a sheet asked for into one of its own, its frames a tile each again from the
 * rectangles its {@link ImpostorAtlas.Sheet} keeps (the impostor screen). Read again once a sheet was
 * placed in the page since; dropped when no screen asked for them for {@link #KEEP} milliseconds, or
 * with their page. On the render thread.
 */
public final class ImpostorPreview {
    /** Milliseconds a preview is kept once no screen asks for it. */
    static final long KEEP = 5_000L;
    private static final int LAYERS = SheetLayer.values().length;

    /** One of a page's textures read back. */
    private static final class Read {
        int @Nullable [] texels;
        /** The page's {@link #VERSIONS} it was read at, and the one being read, -1 for none. */
        int version = -1, reading = -1;

        boolean stale(int now) {
            return version != now && reading < 0;
        }
    }

    /** A page read back and, packed, its colours worked out. */
    private static final class Page {
        /** A packed page's colours; null until read, and for any other page. */
        @Nullable AbstractTexture texture;
        /** Bytes of video memory {@link #texture} takes. */
        long bytes;
        /** Its colours, and, only once a layer needs them, its texels as stored, normal map or glow layer. */
        final Read colours = new Read(), normals = new Read(), glow = new Read();
        int @Nullable [] packed;
        long used;
    }

    /** A layer of a sheet laid out as baked, its frames a tile each. */
    private static final class Laid {
        final AbstractTexture texture;
        final int version;
        /** Bytes of video memory {@link #texture} takes. */
        final long bytes;
        long used;

        Laid(AbstractTexture texture, int version, long bytes) {
            this.texture = texture;
            this.version = version;
            this.bytes = bytes;
        }
    }

    private static final Map<Integer, Page> PAGES = new HashMap<>();
    /** By sheet and layer: {@link #key}. */
    private static final Map<Integer, Laid> SHEETS = new HashMap<>();
    /** Sheets placed in each page so far: a preview older than its page's is read again. */
    private static final Map<Integer, Integer> VERSIONS = new HashMap<>();

    private ImpostorPreview() {
    }

    /** The name of page {@code number}'s preview. */
    static Identifier id(int number) {
        return Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "impostors/" + number + "_preview");
    }

    private static int key(int index, SheetLayer layer) {
        return index * LAYERS + layer.ordinal();
    }

    /** The name of the preview of a sheet's layer, by its {@link #key}. */
    private static Identifier sheetId(int key) {
        return Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "impostors/sheet_" + key + "_preview");
    }

    /**
     * The preview of a packed page, read now if it is not yet or no longer up to date; null until
     * it is read for the first time. An older one is shown while the new one is read.
     */
    static @Nullable Identifier shown(int number) {
        Page page = page(number);
        return page.texture == null ? null : id(number);
    }

    /**
     * The preview of a sheet's layer, a trimmed sheet's frames a tile each ({@link ImpostorViews#tall}
     * tile rows of its grid); null while its page is read back.
     */
    static @Nullable Identifier shown(ImpostorAtlas.Sheet sheet, SheetLayer layer) {
        int number = sheet.page(), version = VERSIONS.getOrDefault(number, 0), key = key(sheet.index(), layer);
        Page page = page(number);
        boolean packed = ImpostorAtlas.pageLayout(number) == ImpostorAtlas.PACKED;
        Read extra = switch (layer) {
            case COLOURS, ALPHA -> null;
            case NORMALS, DEPTH -> packed ? null : page.normals;
            case GLOW -> page.glow;
        };
        if (extra != null && extra.stale(version)) {
            readExtra(number, page, extra, layer == SheetLayer.GLOW ? ImpostorAtlas.glow(number) : ImpostorAtlas.normals(number), version);
        }
        Laid laid = SHEETS.get(key);
        // Built only from a read as new as the page: an older one may hold another sheet in its rows.
        boolean current = page.colours.texels != null && page.colours.version == version
                && (extra == null || extra.texels != null && extra.version == version);
        if (current && (laid == null || laid.version != version)) {
            if (laid != null) ImpostorAtlas.release(sheetId(key), laid.texture);
            laid = lay(sheet, layer, page, extra == null ? page.packed : extra.texels, packed && extra == null, version);
        }
        if (laid == null) return null;
        laid.used = System.currentTimeMillis();
        return sheetId(key);
    }

    private static Laid lay(ImpostorAtlas.Sheet sheet, SheetLayer layer, Page page, int @Nullable [] texels, boolean packed, int version) {
        int wide = ImpostorViews.TILE * ImpostorViews.VIEWS, from = sheet.row() * ImpostorViews.TILE * wide;
        int length = wide * ImpostorViews.TILE * sheet.tall(), key = key(sheet.index(), layer);
        int[] pixels = layer.pixels(strip(page.colours.texels, from, length), texels == null ? null : strip(texels, from, length), packed);
        int tall = sheet.tall();
        if (sheet.rects() != null) {
            int[] row = new int[TrimmedFrames.ROW];
            System.arraycopy(sheet.rects(), 0, row, PackedTexels.COLOURS, sheet.rects().length);
            tall = ImpostorViews.tall(sheet.grid());
            pixels = TrimmedFrames.untrim(pixels, row, ImpostorViews.frames(sheet.grid()), tall, 0);
        }
        BakeBackend backend = ImpostorAtlas.backend();
        AbstractTexture texture = backend.create("living horizon impostor sheet preview " + key, wide, ImpostorViews.TILE * tall, 1);
        backend.write(texture, 0, 0, 0, wide, ImpostorViews.TILE * tall, pixels);
        ImpostorAtlas.register(sheetId(key), texture);
        Laid laid = new Laid(texture, version, (long) pixels.length * ImpostorAtlas.PIXEL_BYTES);
        SHEETS.put(key, laid);
        return laid;
    }

    private static int[] strip(int[] texels, int from, int length) {
        int[] strip = new int[length];
        System.arraycopy(texels, from, strip, 0, length);
        return strip;
    }

    private static Page page(int number) {
        Page page = PAGES.computeIfAbsent(number, n -> new Page());
        page.used = System.currentTimeMillis();
        int version = VERSIONS.getOrDefault(number, 0);
        // One read at a time: started again for every sheet placed meanwhile, none would end.
        if (page.colours.stale(version)) read(number, page, version);
        return page;
    }

    /** Whether every page asked for since a while has a preview up to date: for the game tests. */
    public static boolean ready() {
        for (Map.Entry<Integer, Page> entry : PAGES.entrySet()) {
            Page page = entry.getValue();
            if (page.colours.version != VERSIONS.getOrDefault(entry.getKey(), 0)
                    || page.normals.reading >= 0 || page.glow.reading >= 0) return false;
        }
        return true;
    }

    /**
     * Bytes of video memory the previews shown lately take: a level of each packed page read back,
     * each layer of a sheet laid out again. Kept {@link #KEEP} once no screen asks for them.
     */
    static long bytes() {
        long bytes = 0;
        for (Page page : PAGES.values()) if (page.texture != null) bytes += page.bytes;
        for (Laid laid : SHEETS.values()) bytes += laid.bytes;
        return bytes;
    }

    /** A sheet was placed in page {@code number}: its previews are read again when next asked for. */
    static void changed(int number) {
        VERSIONS.merge(number, 1, Integer::sum);
    }

    /** Page {@code number} given back: its previews go. */
    static void drop(int number) {
        VERSIONS.remove(number);
        Page page = PAGES.remove(number);
        if (page != null && page.texture != null) ImpostorAtlas.release(id(number), page.texture);
        dropSheets(key -> key / LAYERS / SheetAllocator.STRIDE == number);
    }

    /** Drops the previews no screen asked for lately. Once a frame, with the bake. */
    static void sweep() {
        if (PAGES.isEmpty() && SHEETS.isEmpty()) return;
        long now = System.currentTimeMillis();
        for (Iterator<Map.Entry<Integer, Page>> it = PAGES.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Page> entry = it.next();
            if (now - entry.getValue().used < KEEP) continue;
            it.remove();
            if (entry.getValue().texture != null) ImpostorAtlas.release(id(entry.getKey()), entry.getValue().texture);
        }
        dropSheets(key -> now - SHEETS.get(key).used >= KEEP);
    }

    private static void dropSheets(IntPredicate gone) {
        for (int key : SHEETS.keySet().stream().mapToInt(Integer::intValue).filter(gone).toArray()) {
            ImpostorAtlas.release(sheetId(key), SHEETS.remove(key).texture);
        }
    }

    /** Reads a page's normal map or glow layer back. */
    private static void readExtra(int number, Page preview, Read read, @Nullable AbstractTexture texture, int version) {
        int width = ImpostorAtlas.pageWidth(number), height = ImpostorAtlas.pageHeight(number);
        if (texture == null || width == 0) return;
        read.reading = version;
        ImpostorAtlas.backend().read(texture, 0, width, height, texels -> {
            read.reading = -1;
            // Thrown away meanwhile.
            if (PAGES.get(number) != preview || texels == null) return;
            read.texels = texels;
            read.version = version;
        });
    }

    private static void read(int number, Page preview, int version) {
        boolean packed = ImpostorAtlas.pageLayout(number) == ImpostorAtlas.PACKED;
        AbstractTexture page = ImpostorAtlas.page(number), tables = packed ? ImpostorAtlas.tables(number) : null;
        int width = ImpostorAtlas.pageWidth(number), height = ImpostorAtlas.pageHeight(number);
        if (page == null || packed && tables == null || width == 0) return;
        Read read = preview.colours;
        read.reading = version;
        BakeBackend backend = ImpostorAtlas.backend();
        int rows = height / ImpostorViews.TILE;
        // Both read now, while both textures are open; joined once both are back, frames later from 1.21.5.
        // A page of plain colours is read alone: its texels are its colours.
        int[][] both = new int[2][];
        boolean[] back = {false, !packed};
        Runnable join = () -> {
            if (!back[0] || !back[1]) return;
            // Thrown away meanwhile.
            if (PAGES.get(number) != preview || read.reading != version) return;
            read.reading = -1;
            if (both[0] == null || packed && both[1] == null) return;
            int[] pixels = packed ? decode(both[0], both[1], width, height) : both[0];
            // A texture only for a packed page: any other is shown as itself (ImpostorAtlas.shownId), and
            // read only for its sheets' previews.
            if (packed) {
                if (preview.texture == null) {
                    preview.texture = backend.create("living horizon impostor preview " + number, width, height, 1);
                    preview.bytes = (long) width * height * ImpostorAtlas.PIXEL_BYTES;
                    ImpostorAtlas.register(id(number), preview.texture);
                }
                backend.write(preview.texture, 0, 0, 0, width, height, pixels);
                preview.packed = both[0];
            }
            read.texels = pixels;
            read.version = version;
        };
        backend.read(page, 0, width, height, texels -> {
            both[0] = texels;
            back[0] = true;
            join.run();
        });
        if (packed) {
            backend.read(tables, 0, TrimmedFrames.ROW, rows, colours -> {
                both[1] = colours;
                back[1] = true;
                join.run();
            });
        }
    }

    /**
     * The colours of a packed page, {@code width} by {@code height} texels, from its palettes: the
     * row of {@link TrimmedFrames#ROW} beside each tile row, as {@link ImpostorAtlas} writes them.
     */
    static int[] decode(int[] texels, int[] palettes, int width, int height) {
        int[] pixels = new int[width * height];
        for (int y = 0; y < height; y++) {
            int palette = y / ImpostorViews.TILE * TrimmedFrames.ROW;
            for (int x = 0; x < width; x++) {
                int texel = texels[y * width + x];
                pixels[y * width + x] = PackedTexels.alphaOfTexel(texel) << 24 | palettes[palette + (texel & 255)] & 0xFFFFFF;
            }
        }
        return pixels;
    }
}
