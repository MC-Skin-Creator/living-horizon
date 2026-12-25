package fr.clixmods.trailer.shots;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import fr.clixmods.trailer.Director;
import fr.clixmods.trailer.Script;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.SimpleBitStorage;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;

/**
 * The land as it is saved, read from the region files: for each column its height, the ground under
 * its water and its top block, and where the structures are. {@code dim} and {@code out}, a folder.
 * What the cameras' paths are worked out from.
 */
public final class Survey implements Script {
    private final Map<String, Integer> names = new ConcurrentHashMap<>();
    private final AtomicInteger next = new AtomicInteger();
    private final List<JsonObject> structures = Collections.synchronizedList(new ArrayList<>());
    private int minY, height;

    @Override
    public Object run(JsonObject args) throws Exception {
        String dimension = args.get("dim").getAsString();
        Path out = Path.of(args.get("out").getAsString());
        Files.createDirectories(out);
        Path world = Director.server(server -> {
            ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.withDefaultNamespace(dimension)));
            minY = level.getMinY();
            height = level.getHeight();
            server.saveAllChunks(true, true, true);
            return server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
        });
        List<Path> regions = new ArrayList<>();
        try (var files = Files.newDirectoryStream(world.resolve("dimensions/minecraft").resolve(dimension).resolve("region"), "*.mca")) {
            files.forEach(regions::add);
        }
        AtomicInteger chunks = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            List<Future<?>> jobs = new ArrayList<>();
            for (Path region : regions) {
                jobs.add(pool.submit(() -> {
                    chunks.addAndGet(region(region, out));
                    return null;
                }));
            }
            for (Future<?> job : jobs) job.get();
        } finally {
            pool.shutdown();
        }
        JsonObject index = new JsonObject();
        index.addProperty("minY", minY);
        index.addProperty("height", height);
        String[] ordered = new String[next.get()];
        names.forEach((name, i) -> ordered[i] = name);
        index.add("names", new Gson().toJsonTree(ordered));
        index.add("structures", new Gson().toJsonTree(structures));
        Files.writeString(out.resolve("index.json"), index.toString());
        return regions.size() + " regions, " + chunks + " chunks, " + structures.size() + " structures";
    }

    private int id(String name) {
        return names.computeIfAbsent(name, n -> next.getAndIncrement());
    }

    private int region(Path file, Path out) throws Exception {
        byte[] bytes = Files.readAllBytes(file);
        if (bytes.length < 8192) return 0;
        ByteBuffer header = ByteBuffer.wrap(bytes);
        // Four planes of 512 by 512: surface, ground under the water, top block, biome.
        ByteBuffer planes = ByteBuffer.allocate(512 * 512 * 2 * 4).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < 512 * 512; i++) planes.putShort(i * 2, Short.MIN_VALUE);
        int read = 0;
        for (int i = 0; i < 1024; i++) {
            int offset = header.getInt(i * 4) >>> 8;
            if (offset < 2 || offset * 4096L + 5 > bytes.length) continue;
            int length = header.getInt(offset * 4096), kind = bytes[offset * 4096 + 4];
            if (length <= 1 || offset * 4096L + 4 + length > bytes.length) continue;
            InputStream raw = new ByteArrayInputStream(bytes, offset * 4096 + 5, length - 1);
            InputStream in = kind == 2 ? new InflaterInputStream(raw) : kind == 1 ? new GZIPInputStream(raw)
                    : kind == 4 ? new net.jpountz.lz4.LZ4BlockInputStream(raw) : raw;
            CompoundTag chunk;
            try (DataInputStream data = new DataInputStream(new java.io.BufferedInputStream(in, 65536))) {
                chunk = NbtIo.read(data, NbtAccounter.unlimitedHeap());
            } catch (Exception e) {
                continue;
            }
            structures(chunk);
            if (!chunk.getStringOr("Status", "").endsWith("full")) continue;
            columns(chunk, i & 31, i >> 5, planes);
            read++;
        }
        String name = file.getFileName().toString().replace(".mca", ".bin");
        if (read > 0) Files.write(out.resolve(name), planes.array());
        return read;
    }

    private void columns(CompoundTag chunk, int cx, int cz, ByteBuffer planes) {
        CompoundTag maps = chunk.getCompoundOrEmpty("Heightmaps");
        long[] surface = maps.getLongArray("WORLD_SURFACE").orElse(null), floor = maps.getLongArray("OCEAN_FLOOR").orElse(null);
        if (surface == null || floor == null) return;
        int bits = Mth.ceillog2(height + 1);
        SimpleBitStorage tops = new SimpleBitStorage(bits, 256, surface), grounds = new SimpleBitStorage(bits, 256, floor);
        CompoundTag[] sections = new CompoundTag[height / 16];
        for (var tag : chunk.getListOrEmpty("sections")) {
            CompoundTag section = (CompoundTag) tag;
            int at = section.getByteOr("Y", (byte) 0) - (minY >> 4);
            if (at >= 0 && at < sections.length) sections[at] = section;
        }
        Palette[] blocks = new Palette[sections.length], biomes = new Palette[sections.length];
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                int top = tops.get(z * 16 + x), at = (cz * 16 + z) * 512 + cx * 16 + x;
                planes.putShort(at * 2, (short) (top + minY));
                planes.putShort((512 * 512 + at) * 2, (short) (grounds.get(z * 16 + x) + minY));
                int y = Math.max(0, top - 1), section = y >> 4;
                if (section >= sections.length || sections[section] == null) continue;
                if (blocks[section] == null) {
                    blocks[section] = new Palette(sections[section].getCompoundOrEmpty("block_states"), 4, 4096, true);
                    biomes[section] = new Palette(sections[section].getCompoundOrEmpty("biomes"), 0, 64, false);
                }
                planes.putShort((2 * 512 * 512 + at) * 2, (short) blocks[section].at((y & 15) << 8 | z << 4 | x));
                planes.putShort((3 * 512 * 512 + at) * 2, (short) biomes[section].at((y >> 2 & 3) << 4 | z >> 2 << 2 | x >> 2));
            }
        }
    }

    private final class Palette {
        final int[] ids;
        final SimpleBitStorage data;

        Palette(CompoundTag tag, int least, int size, boolean states) {
            ListTag palette = tag.getListOrEmpty("palette");
            ids = new int[Math.max(1, palette.size())];
            for (int i = 0; i < palette.size(); i++) {
                String name = states ? palette.getCompoundOrEmpty(i).getStringOr("Name", palette.getStringOr(i, "?")) : palette.getStringOr(i, "?");
                ids[i] = id(name);
            }
            long[] packed = tag.getLongArray("data").orElse(null);
            data = packed == null || ids.length < 2 ? null : new SimpleBitStorage(Math.max(least, Mth.ceillog2(ids.length)), size, packed);
        }

        int at(int index) {
            return data == null ? ids[0] : ids[Math.min(ids.length - 1, data.get(index))];
        }
    }

    private void structures(CompoundTag chunk) {
        CompoundTag starts = chunk.getCompoundOrEmpty("structures").getCompoundOrEmpty("starts");
        for (String name : starts.keySet()) {
            CompoundTag start = starts.getCompoundOrEmpty(name);
            ListTag pieces = start.getListOrEmpty("Children");
            if (pieces.isEmpty()) continue;
            int[] box = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
            for (int i = 0; i < pieces.size(); i++) {
                int[] piece = pieces.getCompoundOrEmpty(i).getIntArray("BB").orElse(null);
                if (piece == null || piece.length < 6) continue;
                for (int k = 0; k < 3; k++) {
                    box[k] = Math.min(box[k], piece[k]);
                    box[k + 3] = Math.max(box[k + 3], piece[k + 3]);
                }
            }
            JsonObject found = new JsonObject();
            found.addProperty("name", name);
            found.add("box", new Gson().toJsonTree(box));
            found.addProperty("pieces", pieces.size());
            structures.add(found);
        }
    }
}
