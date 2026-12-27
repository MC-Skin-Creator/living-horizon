package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.compat.InstalledMod;
import fr.clixmods.livinghorizon.compat.VersionTable;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;

/**
 * How Voxy keeps its world: sections of 32 blocks a side at level 0, a number a voxel, whose block and
 * biome its {@code Mapper} knows. {@link VoxyWorld} reads it through this.
 */
abstract class VoxySections {
    static final VersionTable<VoxySections> VERSIONS = VersionTable.<VoxySections>of("world")
            .from("0.2.0", HandedOver::new)
            .older(InFields::new);

    private static final String WORLD = "me.cortex.voxy.common.world.";
    private final MethodHandle acquire, voxels, release, mapper, isAir, biomeId, blockId, biomeEntries, biomeName, blockState;

    private VoxySections(InstalledMod mod, MethodHandle voxels) throws ReflectiveOperationException {
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        Class<?> engine = mod.find(WORLD + "WorldEngine");
        Class<?> section = section(mod);
        Class<?> types = mapper(mod);
        Class<?> biome = mod.find(WORLD + "other.Mapper$BiomeEntry");
        // Erased to Object so that invokeExact works without Voxy's classes in sight:
        // an exact call costs what a plain call does, a generic one boxes every argument.
        this.voxels = voxels.asType(MethodType.methodType(long[].class, Object.class));
        acquire = lookup.findVirtual(engine, "acquireIfExists", MethodType.methodType(section, int.class, int.class, int.class, int.class))
                .asType(MethodType.methodType(Object.class, Object.class, int.class, int.class, int.class, int.class));
        release = lookup.findVirtual(section, "release", MethodType.methodType(int.class))
                .asType(MethodType.methodType(int.class, Object.class));
        mapper = lookup.findVirtual(engine, "getMapper", MethodType.methodType(types))
                .asType(MethodType.methodType(Object.class, Object.class));
        isAir = lookup.findStatic(types, "isAir", MethodType.methodType(boolean.class, long.class));
        biomeId = lookup.findStatic(types, "getBiomeId", MethodType.methodType(int.class, long.class));
        blockId = lookup.findStatic(types, "getBlockId", MethodType.methodType(int.class, long.class));
        biomeEntries = lookup.findVirtual(types, "getBiomeEntries", MethodType.methodType(biome.arrayType()))
                .asType(MethodType.methodType(Object[].class, Object.class));
        biomeName = lookup.findGetter(biome, "biome", String.class)
                .asType(MethodType.methodType(String.class, Object.class));
        blockState = lookup.unreflect(types.getMethod("getBlockStateFromBlockId", int.class))
                .asType(MethodType.methodType(BlockState.class, Object.class, int.class));
    }

    private static Class<?> section(InstalledMod mod) throws ClassNotFoundException {
        return mod.find(WORLD + "WorldSection");
    }

    private static Class<?> mapper(InstalledMod mod) throws ClassNotFoundException {
        return mod.find(WORLD + "other.Mapper");
    }

    /** Whether a world is still open, where Voxy says it. */
    abstract boolean live(Object world) throws Throwable;

    /** Whether a voxel that is not air stops the light. {@code types} is its world's {@link #types}. */
    abstract boolean opaque(Object types, long voxel) throws Throwable;

    /** A section of a world at level 0, held until {@link #release}; null where Voxy has none. */
    final @Nullable Object acquire(Object world, int x, int y, int z) throws Throwable {
        return (Object) acquire.invokeExact(world, 0, x, y, z);
    }

    final void release(Object section) throws Throwable {
        int ignored = (int) release.invokeExact(section);
    }

    /** A section's voxels, as they are: {@code y, z, x}. */
    final long[] voxels(Object section) throws Throwable {
        return (long[]) voxels.invokeExact(section);
    }

    /** What the numbers of a world's voxels stand for. */
    final Object types(Object world) throws Throwable {
        return (Object) mapper.invokeExact(world);
    }

    final boolean air(long voxel) throws Throwable {
        return (boolean) isAir.invokeExact(voxel);
    }

    final @Nullable BlockState block(Object types, long voxel) throws Throwable {
        return (BlockState) blockState.invokeExact(types, (int) blockId.invokeExact(voxel));
    }

    /** The id of a voxel's biome; empty where Voxy does not know it. */
    final String biome(Object types, long voxel) throws Throwable {
        Object[] biomes = (Object[]) biomeEntries.invokeExact(types);
        int b = (int) biomeId.invokeExact(voxel);
        return b >= 0 && b < biomes.length ? (String) biomeName.invokeExact(biomes[b]) : "";
    }

    /** From 0.2.0: a method for each. */
    private static final class HandedOver extends VoxySections {
        private final MethodHandle isLive, opacity;

        HandedOver(InstalledMod mod) throws ReflectiveOperationException {
            super(mod, MethodHandles.publicLookup().findVirtual(section(mod), "_unsafeGetRawDataArray", MethodType.methodType(long[].class)));
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            isLive = lookup.findVirtual(mod.find(WORLD + "WorldEngine"), "isLive", MethodType.methodType(boolean.class))
                    .asType(MethodType.methodType(boolean.class, Object.class));
            opacity = lookup.findVirtual(mapper(mod), "getBlockStateOpacity", MethodType.methodType(int.class, long.class))
                    .asType(MethodType.methodType(int.class, Object.class, long.class));
        }

        @Override
        boolean live(Object world) throws Throwable {
            return (boolean) isLive.invokeExact(world);
        }

        @Override
        boolean opaque(Object types, long voxel) throws Throwable {
            return (int) opacity.invokeExact(types, voxel) > 0;
        }
    }

    /** 0.1: the voxels in a field, a world that goes with its renderer, and block types that say nothing of their opacity. */
    private static final class InFields extends VoxySections {
        InFields(InstalledMod mod) throws ReflectiveOperationException {
            super(mod, data(mod));
        }

        private static MethodHandle data(InstalledMod mod) throws ReflectiveOperationException {
            // Every version has that field: only 0.1 is read by it.
            mod.find(VoxyLink.CORE + "IGetVoxelCore");
            Field field = section(mod).getDeclaredField("data");
            field.setAccessible(true);
            return MethodHandles.lookup().unreflectGetter(field);
        }

        @Override
        boolean live(Object world) {
            return true;
        }

        @Override
        boolean opaque(Object types, long voxel) throws Throwable {
            BlockState state = block(types, voxel);
            return state != null && (state.canOcclude() || !state.getFluidState().isEmpty() || state.is(BlockTags.LEAVES));
        }
    }
}
