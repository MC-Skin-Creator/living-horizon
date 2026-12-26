package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorldSource;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import fr.clixmods.livinghorizon.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Farfield's world, read by reflection from its internal classes (it has no API for its world;
 * LGPL-3: read, never copied). Its world of the player's dimension ({@code LodWorldProvider},
 * asked on the game's thread) holds sections of 32³ voxels at 16 levels of detail, a voxel
 * {@code 1 << level} blocks across, each read decoded from its store into a section of its own:
 * safe on any thread. Where no section was built from real chunks, its preview of the terrain
 * from the seed (tiles of 512 blocks, a height every 4) answers.
 *
 * <p>A column is read at the finest level that holds it, up to {@link #COARSEST}: far away Farfield
 * may only keep the coarse ones. Nothing of it is ever written; it has no biome to give here.
 */
final class FarfieldWorld implements FarWorldSource {
    /** Its section side, in voxels, and the coarsest level read: voxels of 16 blocks. */
    private static final int SIZE = 32, COARSEST = 4;
    /** Its material classes: a fluid or glass, seen through. */
    private static final int TRANSLUCENT = 2;

    private static boolean ready, linked;
    private static Method current, read, exists, blockStates, key, air, materials, classOf, pack, material,
            preview, previewRead, height, top, water, seaLevel;

    private volatile boolean broken;
    private volatile @Nullable String failure;
    /** The world of the player's dimension, as last asked on the game's thread, and its heights. */
    private volatile @Nullable Object world;
    private volatile int minY = -64, maxY = 320;
    /** Its block-state ids to states, until the next {@link #clear()}: its ids are its world's. */
    private volatile ConcurrentHashMap<Integer, BlockState> blocks = new ConcurrentHashMap<>();
    private final AtomicInteger reads = new AtomicInteger(), found = new AtomicInteger(), previewed = new AtomicInteger();
    private int ticks;

    @Override
    public String name() {
        return "Farfield";
    }

    @Override
    public boolean loaded() {
        return Platform.isModLoaded(FarfieldLink.MOD_ID);
    }

    @Override
    public boolean available() {
        if (broken) return false;
        if (!link()) {
            failure = "not the version this mod knows";
            return false;
        }
        return true;
    }

    private static synchronized boolean link() {
        if (ready) return linked;
        ready = true;
        try {
            String root = "io.lakio.farfield.";
            current = Class.forName(root + "client.LodWorldProvider").getMethod("current", Minecraft.class, ClientLevel.class);
            Class<?> lodWorld = Class.forName(root + "core.world.LodWorld");
            read = lodWorld.getMethod("read", long.class);
            exists = lodWorld.getMethod("exists", long.class);
            blockStates = lodWorld.getMethod("blockStates");
            air = lodWorld.getMethod("air");
            materials = lodWorld.getMethod("materials");
            preview = lodWorld.getMethod("preview");
            key = Class.forName(root + "core.anvil.KeyRegistry").getMethod("key", int.class);
            classOf = Class.forName(root + "core.world.MaterialTable").getMethod("classOf", int.class);
            pack = Class.forName(root + "core.LodKey").getMethod("pack", int.class, int.class, int.class, int.class);
            material = Class.forName(root + "core.lod.LodSection").getMethod("material", int.class, int.class, int.class);
            previewRead = Class.forName(root + "core.preview.PreviewStore").getMethod("read", int.class, int.class);
            Class<?> tile = Class.forName(root + "core.preview.PreviewTile");
            height = tile.getMethod("height", int.class, int.class);
            top = tile.getMethod("top", int.class, int.class);
            water = tile.getMethod("water");
            seaLevel = tile.getMethod("seaLevel");
            linked = true;
        } catch (ReflectiveOperationException | LinkageError e) {
            LivingHorizonClient.LOGGER.warn("Farfield found, but its world is not the version this mod knows", e);
        }
        return linked;
    }

    @Override
    public @Nullable String failure() {
        return failure;
    }

    @Override
    public void clear() {
        world = null;
        blocks = new ConcurrentHashMap<>();
    }

    /** Its world of the player's dimension, asked on the game's thread as its javadoc wants, twice a second. */
    @Override
    public void tick() {
        if (broken || !link() || ticks++ % 10 != 0) return;
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            world = null;
            return;
        }
        try {
            minY = level.getMinY();
            maxY = level.getMinY() + level.getHeight();
            world = current.invoke(null, minecraft, level);
        } catch (ReflectiveOperationException | RuntimeException e) {
            fail(e);
        }
    }

    @Override
    public @Nullable Object open() {
        return world;
    }

    @Override
    public boolean knowsBiomes() {
        return false;
    }

    @Override
    public FarWorld.@Nullable Surface column(Object world, int x, int z) throws Throwable {
        return column(world, x, z, null);
    }

    /** A section of its world, read once per {@code sections} when one is given (along a ray). */
    private static @Nullable Object section(Object world, long sectionKey, @Nullable Map<Long, Optional<Object>> sections)
            throws ReflectiveOperationException {
        if (sections != null) {
            Optional<Object> known = sections.get(sectionKey);
            if (known != null) return known.orElse(null);
        }
        Object section = (boolean) exists.invoke(world, sectionKey) ? read.invoke(world, sectionKey) : null;
        if (sections != null) sections.put(sectionKey, Optional.ofNullable(section));
        return section;
    }

    private FarWorld.@Nullable Surface column(Object world, int x, int z, @Nullable Map<Long, Optional<Object>> sections)
            throws Throwable {
        reads.incrementAndGet();
        int airId = (int) air.invoke(world);
        Object classes = materials.invoke(world);
        for (int level = 0; level <= COARSEST; level++) {
            int voxel = 1 << level, size = SIZE << level;
            int sx = Math.floorDiv(x, size), sz = Math.floorDiv(z, size);
            int vx = Math.floorMod(x, size) >> level, vz = Math.floorMod(z, size) >> level;
            boolean any = false;
            Integer waterTop = null;
            for (int sy = Math.floorDiv(maxY - 1, size); sy >= Math.floorDiv(minY, size); sy--) {
                Object section = section(world, (long) pack.invoke(null, level, sx, sy, sz), sections);
                if (section == null) continue;
                any = true;
                for (int vy = SIZE - 1; vy >= 0; vy--) {
                    int m = (int) material.invoke(section, vx, vy, vz);
                    if (m == airId) continue;
                    int y = (sy * SIZE + vy) * voxel + voxel - 1;
                    BlockState state = block(world, m);
                    if ((int) classOf.invoke(classes, m) == TRANSLUCENT && !state.getFluidState().isEmpty()) {
                        // The water's top, and on down to the ground under it.
                        if (waterTop == null) waterTop = y;
                        continue;
                    }
                    if (waterTop != null && waterTop > y) {
                        found.incrementAndGet();
                        return new FarWorld.Surface(waterTop, "", true, Blocks.WATER.defaultBlockState());
                    }
                    found.incrementAndGet();
                    return new FarWorld.Surface(y, "", false, state);
                }
            }
            if (waterTop != null) {
                found.incrementAndGet();
                return new FarWorld.Surface(waterTop, "", true, Blocks.WATER.defaultBlockState());
            }
            // Sections of this level there, all air: nothing at this column.
            if (any) return null;
        }
        return previewColumn(world, x, z);
    }

    /** Its preview from the seed at a column, or null where it built none. */
    private FarWorld.@Nullable Surface previewColumn(Object world, int x, int z) throws Throwable {
        Object store = preview.invoke(world);
        if (store == null) return null;
        Object tile = previewRead.invoke(store, Math.floorDiv(x, 512), Math.floorDiv(z, 512));
        if (tile == null) return null;
        int bx = Math.floorMod(x, 512), bz = Math.floorMod(z, 512);
        // The first free block above the ground.
        int ground = (int) height.invoke(tile, bx, bz) - 1;
        if (ground < minY) return null;
        previewed.incrementAndGet();
        int sea = (int) seaLevel.invoke(tile);
        if ((int) water.invoke(tile) >= 0 && sea - 1 > ground) {
            return new FarWorld.Surface(sea - 1, "", true, Blocks.WATER.defaultBlockState());
        }
        int topMaterial = (int) top.invoke(tile, bx >> 2, bz >> 2);
        return new FarWorld.Surface(ground, "", false, topMaterial < 0 ? Blocks.STONE.defaultBlockState() : block(world, topMaterial));
    }

    /** The block of one of its ids, its state's properties left out; stone when not a block here. */
    private BlockState block(Object world, int id) {
        ConcurrentHashMap<Integer, BlockState> known = blocks;
        BlockState state = known.get(id);
        if (state != null) return state;
        state = Blocks.STONE.defaultBlockState();
        try {
            String name = String.valueOf(key.invoke(blockStates.invoke(world), id));
            int properties = name.indexOf('[');
            Identifier parsed = Identifier.tryParse(properties < 0 ? name : name.substring(0, properties));
            if (parsed != null) {
                //? if >=1.21.2 {
                Block block = BuiltInRegistries.BLOCK.getValue(parsed);
                //?} else {
                /*Block block = BuiltInRegistries.BLOCK.get(parsed);
                *///?}
                if (block != Blocks.AIR) state = block.defaultBlockState();
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            // Not a block this game knows: stone, which walks and hides the same.
        }
        known.put(id, state);
        return state;
    }

    /**
     * Walks the ray a block at a time up to 256 blocks, then in steps of up to 4, against the top of
     * each column: a wall a few blocks thick is never stepped over near. Each section is decoded
     * once per ray.
     */
    @Override
    public double firstHit(Object world, double ax, double ay, double az, double dx, double dy, double dz,
                           double from, double to) throws Throwable {
        long last = Long.MIN_VALUE;
        FarWorld.Surface column = null;
        Map<Long, Optional<Object>> sections = new HashMap<>();
        for (double t = from; t < to; t += Math.clamp(t / 256.0, 1.0, 4.0)) {
            int x = (int) Math.floor(ax + dx * t), z = (int) Math.floor(az + dz * t);
            long at = (long) x << 32 | (z & 0xFFFFFFFFL);
            if (at != last) {
                last = at;
                column = column(world, x, z, sections);
            }
            if (column != null && !column.water() && ay + dy * t <= column.y() + 1) return t;
        }
        return Double.NaN;
    }

    /** Its draw distance, which its fog ends at; clear up to six tenths of it, where its fog starts. */
    @Override
    public double clearDistance() {
        return drawnDistance() * 0.6;
    }

    @Override
    public double drawnDistance() {
        FarfieldLink.Frame frame = Minecraft.getInstance().isSameThread() ? FarfieldLink.frame() : null;
        return frame == null ? 0 : frame.viewDistance();
    }

    @Override
    public String details() {
        return reads.get() + " columns read, " + found.get() + " with blocks, " + previewed.get() + " from its preview";
    }

    @Override
    public void fail(Throwable e) {
        if (broken) return;
        broken = true;
        failure = String.valueOf(e);
        LivingHorizonClient.LOGGER.warn("Reading Farfield's world failed, turned off for this session", e);
    }
}
