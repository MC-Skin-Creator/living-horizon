package fr.clixmods.livinghorizon.render.impostor;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * What the screens show of a trimmed sheet ({@link TrimmedFrames}), its frames packed together, and
 * of a packed page ({@link ImpostorAtlas#PACKED}), whose texels hold a colour's place in a palette:
 * no screen can draw either as it is. Asked for, the page is read back from the graphics card, a
 * packed one with its tables and its colours worked out on the CPU into a texture of one level laid
 * out as the page (the atlas of the game tests; another page is shown as itself), and each sheet asked for into one of its own, its
 * frames a tile each again from the rectangles its {@link ImpostorAtlas.Sheet} keeps (the impostor
 * screen). Read again once a sheet was placed in the page since; dropped when no screen asked for
 * them for {@link #KEEP} milliseconds, or with their page. On the render thread.
 */
public final class ImpostorPreview {
    /** Milliseconds a preview is kept once no screen asks for it. */
    static final long KEEP = 5_000L;

    /** A page read back and, packed, its colours worked out. */
    private static final class Page {
        /** Null until read. */
        @Nullable AbstractTexture texture;
        /** Bytes of video memory {@link #texture} takes. */
        long bytes;
        /** Its colours as read, for the sheets' own previews. */
        int @Nullable [] colours;
        int width;
        /** The page's {@link #VERSIONS} it was read at, and the one being read, -1 for none. */
        int version = -1, reading = -1;
        long used;
    }

    /** A trimmed sheet laid out again as baked, its frames a tile each. */
    private static final class Sheet {
        final AbstractTexture texture;
        final int version;
        /** Bytes of video memory {@link #texture} takes. */
        final long bytes;
        long used;

        Sheet(AbstractTexture texture, int version, long bytes) {
            this.texture = texture;
            this.version = version;
            this.bytes = bytes;
        }
    }

    private static final Map<Integer, Page> PAGES = new HashMap<>();
    private static final Map<Integer, Sheet> SHEETS = new HashMap<>();
    /** Sheets placed in each page so far: a preview older than its page's is read again. */
    private static final Map<Integer, Integer> VERSIONS = new HashMap<>();

    private ImpostorPreview() {
    }

    /** The name of page {@code number}'s preview. */
    static Identifier id(int number) {
        return Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "impostors/" + number + "_preview");
    }

    /** The name of the preview of the sheet at {@code index}. */
    static Identifier sheetId(int index) {
        return Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "impostors/sheet_" + index + "_preview");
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
     * The preview of a trimmed sheet, its frames a tile each ({@link ImpostorViews#tall} tile rows of
     * its grid); null while its page is read back.
     */
    static @Nullable Identifier shown(ImpostorAtlas.Sheet sheet) {
        int number = sheet.page();
        Page page = page(number);
        Sheet shown = SHEETS.get(sheet.index());
        // Built only from a read as new as the page: an older one may hold another sheet in its rows.
        boolean current = page.colours != null && sheet.rects() != null && page.version == VERSIONS.getOrDefault(number, 0);
        if (!current) {
            if (shown == null) return null;
            shown.used = System.currentTimeMillis();
            return sheetId(sheet.index());
        }
        if (shown == null || shown.version != page.version) {
            if (shown != null) Minecraft.getInstance().getTextureManager().release(sheetId(sheet.index()));
            int tall = ImpostorViews.tall(sheet.grid()), wide = ImpostorViews.TILE * ImpostorViews.VIEWS;
            int[] row = new int[TrimmedFrames.ROW];
            System.arraycopy(sheet.rects(), 0, row, PackedTexels.COLOURS, sheet.rects().length);
            int[] strip = new int[wide * ImpostorViews.TILE * sheet.tall()];
            System.arraycopy(page.colours, sheet.row() * ImpostorViews.TILE * wide, strip, 0, strip.length);
            int[] pixels = TrimmedFrames.untrim(strip, row, ImpostorViews.frames(sheet.grid()), tall, 0);
            BakeBackend backend = ImpostorAtlas.backend();
            AbstractTexture texture = backend.create("living horizon impostor sheet preview " + sheet.index(), wide,
                    ImpostorViews.TILE * tall, 1);
            backend.write(texture, 0, 0, 0, wide, ImpostorViews.TILE * tall, pixels);
            Minecraft.getInstance().getTextureManager().register(sheetId(sheet.index()), texture);
            SHEETS.put(sheet.index(), shown = new Sheet(texture, page.version, (long) pixels.length * ImpostorAtlas.PIXEL_BYTES));
        }
        shown.used = System.currentTimeMillis();
        return sheetId(sheet.index());
    }

    private static Page page(int number) {
        Page page = PAGES.computeIfAbsent(number, n -> new Page());
        page.used = System.currentTimeMillis();
        int version = VERSIONS.getOrDefault(number, 0);
        // One read at a time: started again for every sheet placed meanwhile, none would end.
        if (page.version != version && page.reading < 0) read(number, page, version);
        return page;
    }

    /** Whether every page asked for since a while has a preview up to date: for the game tests. */
    public static boolean ready() {
        for (Map.Entry<Integer, Page> entry : PAGES.entrySet()) {
            if (entry.getValue().version != VERSIONS.getOrDefault(entry.getKey(), 0)) return false;
        }
        return true;
    }

    /**
     * Bytes of video memory the previews shown lately take: a level of each page read back, each
     * sheet laid out again. Kept {@link #KEEP} once no screen asks for them.
     */
    static long bytes() {
        long bytes = 0;
        for (Page page : PAGES.values()) if (page.texture != null) bytes += page.bytes;
        for (Sheet sheet : SHEETS.values()) bytes += sheet.bytes;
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
        if (page != null && page.texture != null) Minecraft.getInstance().getTextureManager().release(id(number));
        for (Iterator<Map.Entry<Integer, Sheet>> it = SHEETS.entrySet().iterator(); it.hasNext(); ) {
            int index = it.next().getKey();
            if (index / SheetAllocator.STRIDE != number) continue;
            it.remove();
            Minecraft.getInstance().getTextureManager().release(sheetId(index));
        }
    }

    /** Drops the previews no screen asked for lately. Once a frame, with the bake. */
    static void sweep() {
        if (PAGES.isEmpty() && SHEETS.isEmpty()) return;
        long now = System.currentTimeMillis();
        for (Iterator<Map.Entry<Integer, Page>> it = PAGES.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Page> entry = it.next();
            if (now - entry.getValue().used < KEEP) continue;
            it.remove();
            if (entry.getValue().texture != null) Minecraft.getInstance().getTextureManager().release(id(entry.getKey()));
        }
        for (Iterator<Map.Entry<Integer, Sheet>> it = SHEETS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Sheet> entry = it.next();
            if (now - entry.getValue().used < KEEP) continue;
            it.remove();
            Minecraft.getInstance().getTextureManager().release(sheetId(entry.getKey()));
        }
    }

    private static void read(int number, Page preview, int version) {
        boolean packed = ImpostorAtlas.pageLayout(number) == ImpostorAtlas.PACKED;
        AbstractTexture page = ImpostorAtlas.page(number), tables = packed ? ImpostorAtlas.tables(number) : null;
        int width = ImpostorAtlas.pageWidth(number), height = ImpostorAtlas.pageHeight(number);
        if (page == null || packed && tables == null || width == 0) return;
        preview.reading = version;
        BakeBackend backend = ImpostorAtlas.backend();
        int rows = height / ImpostorViews.TILE;
        // Both read now, while both textures are open; joined once both are back, frames later from 1.21.5.
        // A page of plain colours is read alone: its texels are its colours.
        int[][] both = new int[2][];
        boolean[] back = {false, !packed};
        Runnable join = () -> {
            if (!back[0] || !back[1]) return;
            // Thrown away meanwhile.
            if (PAGES.get(number) != preview || preview.reading != version) return;
            preview.reading = -1;
            if (both[0] == null || packed && both[1] == null) return;
            int[] pixels = packed ? decode(both[0], both[1], width, height) : both[0];
            // A texture only for a packed page: any other is shown as itself (ImpostorAtlas.shownId), and
            // read only for its sheets' previews.
            if (packed) {
                if (preview.texture == null) {
                    preview.texture = backend.create("living horizon impostor preview " + number, width, height, 1);
                    preview.bytes = (long) width * height * ImpostorAtlas.PIXEL_BYTES;
                    Minecraft.getInstance().getTextureManager().register(id(number), preview.texture);
                }
                backend.write(preview.texture, 0, 0, 0, width, height, pixels);
            }
            preview.colours = pixels;
            preview.width = width;
            preview.version = version;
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
