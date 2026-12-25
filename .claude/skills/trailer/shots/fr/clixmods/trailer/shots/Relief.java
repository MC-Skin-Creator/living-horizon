package fr.clixmods.trailer.shots;

import com.google.gson.JsonObject;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import fr.clixmods.trailer.Script;
import net.minecraft.core.registries.BuiltInRegistries;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * The land as Voxy has it, far past what the world saved: the height and the top block of a column
 * every {@code step} blocks from {@code x0, z0} to {@code x1, z1}, in the file {@code out}.
 */
public final class Relief implements Script {
    private static final int BATCH = 256;

    @Override
    public Object run(JsonObject a) throws Exception {
        int x0 = a.get("x0").getAsInt(), z0 = a.get("z0").getAsInt(), step = a.get("step").getAsInt();
        int w = (a.get("x1").getAsInt() - x0) / step, h = (a.get("z1").getAsInt() - z0) / step, known = 0;
        short[] top = new short[w * h], block = new short[w * h];
        Map<String, Short> names = new HashMap<>();
        List<CompletableFuture<FarWorld.Surface[]>> asked = new ArrayList<>();
        for (int from = 0; from < w * h; from += BATCH) {
            int[] xs = new int[Math.min(BATCH, w * h - from)], zs = new int[xs.length];
            for (int i = 0; i < xs.length; i++) {
                xs[i] = x0 + (from + i) % w * step;
                zs[i] = z0 + (from + i) / w * step;
            }
            asked.add(FarWorld.surfaces(xs, zs));
            // Not all at once: the mod's own reads share the readers.
            if (asked.size() > 64) asked.get(asked.size() - 64).get(60, TimeUnit.SECONDS);
        }
        for (int k = 0; k < asked.size(); k++) {
            FarWorld.Surface[] found = asked.get(k).get(60, TimeUnit.SECONDS);
            for (int i = 0; i < BATCH && k * BATCH + i < w * h; i++) {
                FarWorld.Surface surface = found == null ? null : found[i];
                top[k * BATCH + i] = surface == null ? Short.MIN_VALUE : (short) (surface.y() + 1);
                String name = surface == null ? null : surface.water() ? "minecraft:water"
                        : surface.block() == null ? "minecraft:stone" : BuiltInRegistries.BLOCK.getKey(surface.block().getBlock()).toString();
                block[k * BATCH + i] = name == null ? -1 : names.computeIfAbsent(name, n -> (short) names.size());
                if (surface != null) known++;
            }
        }
        ByteBuffer bytes = ByteBuffer.allocate(w * h * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (short v : top) bytes.putShort(v);
        for (short v : block) bytes.putShort(v);
        Path out = Path.of(a.get("out").getAsString());
        Files.createDirectories(out.getParent());
        Files.write(out, bytes.array());
        String[] ordered = new String[names.size()];
        names.forEach((name, i) -> ordered[i] = name);
        JsonObject index = new JsonObject();
        index.addProperty("x0", x0);
        index.addProperty("z0", z0);
        index.addProperty("step", step);
        index.addProperty("w", w);
        index.addProperty("h", h);
        index.add("names", new com.google.gson.Gson().toJsonTree(ordered));
        Files.writeString(out.resolveSibling(out.getFileName() + ".json"), index.toString());
        return known + " of " + w * h + " columns known";
    }
}
