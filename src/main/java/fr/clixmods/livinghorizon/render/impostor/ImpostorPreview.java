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
 * What the screens show of a packed page ({@link ImpostorAtlas#PACKED}): its texels hold a colour's
 * place in a palette, which no screen can draw as it is. Asked for, the page and its palettes are
 * read back from the graphics card, their colours worked out on the CPU and put in a texture of one
 * level, laid out as the page, so that a sheet's place in it is the same. Read again once a sheet
 * was placed in the page since; dropped when no screen asked for it for {@link #KEEP} milliseconds,
 * or with its page. On the render thread.
 */
public final class ImpostorPreview {
    /** Milliseconds a preview is kept once no screen asks for it. */
    static final long KEEP = 5_000L;

    private static final class Preview {
        /** Null until read. */
        @Nullable AbstractTexture texture;
        /** The page's {@link #VERSIONS} it was read at, and the one being read, -1 for none. */
        int version = -1, reading = -1;
        long used;
    }

    private static final Map<Integer, Preview> PREVIEWS = new HashMap<>();
    /** Sheets placed in each page so far: a preview older than its page's is read again. */
    private static final Map<Integer, Integer> VERSIONS = new HashMap<>();

    private ImpostorPreview() {
    }

    /** The name of page {@code number}'s preview. */
    static Identifier id(int number) {
        return Identifier.fromNamespaceAndPath(LivingHorizonClient.MOD_ID, "impostors/" + number + "_preview");
    }

    /**
     * The preview of a packed page, read now if it is not yet or no longer up to date; null until
     * it is read for the first time. An older one is shown while the new one is read.
     */
    static @Nullable Identifier shown(int number) {
        Preview preview = PREVIEWS.computeIfAbsent(number, n -> new Preview());
        preview.used = System.currentTimeMillis();
        int version = VERSIONS.getOrDefault(number, 0);
        if (preview.version != version && preview.reading != version) read(number, preview, version);
        return preview.texture == null ? null : id(number);
    }

    /** Whether every packed page asked for since a while has a preview up to date: for the game tests. */
    public static boolean ready() {
        for (Map.Entry<Integer, Preview> entry : PREVIEWS.entrySet()) {
            if (entry.getValue().version != VERSIONS.getOrDefault(entry.getKey(), 0)) return false;
        }
        return true;
    }

    /** A sheet was placed in page {@code number}: its preview is read again when next asked for. */
    static void changed(int number) {
        VERSIONS.merge(number, 1, Integer::sum);
    }

    /** Page {@code number} given back: its preview goes. */
    static void drop(int number) {
        VERSIONS.remove(number);
        Preview preview = PREVIEWS.remove(number);
        if (preview != null && preview.texture != null) Minecraft.getInstance().getTextureManager().release(id(number));
    }

    /** Drops the previews no screen asked for lately. Once a frame, with the bake. */
    static void sweep() {
        if (PREVIEWS.isEmpty()) return;
        long now = System.currentTimeMillis();
        for (Iterator<Map.Entry<Integer, Preview>> it = PREVIEWS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Preview> entry = it.next();
            if (now - entry.getValue().used < KEEP) continue;
            it.remove();
            if (entry.getValue().texture != null) Minecraft.getInstance().getTextureManager().release(id(entry.getKey()));
        }
    }

    private static void read(int number, Preview preview, int version) {
        AbstractTexture page = ImpostorAtlas.page(number), palettes = ImpostorAtlas.palettes(number);
        int width = ImpostorAtlas.pageWidth(number), height = ImpostorAtlas.pageHeight(number);
        if (page == null || palettes == null || width == 0) return;
        preview.reading = version;
        BakeBackend backend = ImpostorAtlas.backend();
        int rows = height / ImpostorViews.TILE;
        backend.read(page, 0, width, height, texels -> backend.read(palettes, 0, PackedTexels.COLOURS, rows, colours -> {
            // Thrown away meanwhile, or a newer one asked for.
            if (PREVIEWS.get(number) != preview || preview.reading != version) return;
            preview.reading = -1;
            if (texels == null || colours == null) return;
            int[] pixels = decode(texels, colours, width, height);
            if (preview.texture == null) {
                preview.texture = backend.create("living horizon impostor preview " + number, width, height, 1);
                Minecraft.getInstance().getTextureManager().register(id(number), preview.texture);
            }
            backend.write(preview.texture, 0, 0, 0, width, height, pixels);
            preview.version = version;
        }));
    }

    /**
     * The colours of a packed page, {@code width} by {@code height} texels, from its palettes: the
     * row of {@link PackedTexels#COLOURS} beside each tile row, as {@link ImpostorAtlas} writes them.
     */
    static int[] decode(int[] texels, int[] palettes, int width, int height) {
        int[] pixels = new int[width * height];
        for (int y = 0; y < height; y++) {
            int palette = y / ImpostorViews.TILE * PackedTexels.COLOURS;
            for (int x = 0; x < width; x++) {
                int texel = texels[y * width + x];
                pixels[y * width + x] = PackedTexels.alphaOfTexel(texel) << 24 | palettes[palette + (texel & 255)] & 0xFFFFFF;
            }
        }
        return pixels;
    }
}
