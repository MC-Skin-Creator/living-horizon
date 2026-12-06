package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.compat.CreatureRegistry.Entry;
import fr.clixmods.livinghorizon.compat.CreatureRegistry.Hook;
import fr.clixmods.livinghorizon.track.MobFlight;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Which adapters answer each hook: by the entity's class, worked out once per class; in the order
 * they are listed; never an adapter that does not have the hook; never one of a mod not installed.
 * Fake adapters and plain classes stand in for the mods and their entities.
 */
class CreatureRegistryTest {
    /** Has the copy hook, for the classes of numbers; counts how often it is asked. */
    static final class Numbers implements CreatureCompat {
        final AtomicInteger asked = new AtomicInteger();

        @Override
        public boolean covers(Class<?> type) {
            asked.incrementAndGet();
            return Number.class.isAssignableFrom(type);
        }

        @Override
        public void prepareCopy(String type, Entity copy) {
        }
    }

    /** Has the copy hook for every class. */
    static final class Everything implements CreatureCompat {
        @Override
        public void prepareCopy(String type, Entity copy) {
        }
    }

    /** Has only the flight hook, which takes no entity. */
    static final class Flyer implements CreatureCompat {
        final AtomicInteger asked = new AtomicInteger();

        @Override
        public boolean covers(Class<?> type) {
            asked.incrementAndGet();
            return true;
        }

        @Override
        public @Nullable MobFlight flight(String type) {
            return type.equals("test:bird") ? MobFlight.WHEEL : null;
        }
    }

    /** Throws when asked what it covers: left out rather than breaking the others. */
    static final class Broken implements CreatureCompat {
        @Override
        public boolean covers(Class<?> type) {
            throw new IllegalStateException("not the version this mod knows");
        }

        @Override
        public void prepareCopy(String type, Entity copy) {
        }
    }

    @Test
    void resolvedByClass() {
        Numbers numbers = new Numbers();
        CreatureRegistry registry = new CreatureRegistry(List.of(numbers));
        assertArrayEquals(new CreatureCompat[]{numbers}, registry.of(Hook.PREPARE_COPY, Integer.class));
        assertArrayEquals(new CreatureCompat[]{numbers}, registry.of(Hook.PREPARE_COPY, Double.class));
        assertSame(CreatureRegistry.NONE, registry.of(Hook.PREPARE_COPY, String.class));
    }

    @Test
    void eachClassResolvedOnce() {
        Numbers numbers = new Numbers();
        CreatureRegistry registry = new CreatureRegistry(List.of(numbers));
        CreatureCompat[] first = registry.of(Hook.PREPARE_COPY, Long.class);
        for (int i = 0; i < 100; i++) assertSame(first, registry.of(Hook.PREPARE_COPY, Long.class));
        assertEquals(1, numbers.asked.get());
        registry.of(Hook.PREPARE_COPY, Short.class);
        assertEquals(2, numbers.asked.get());
    }

    @Test
    void inTheOrderListed() {
        Numbers numbers = new Numbers();
        Everything everything = new Everything();
        assertArrayEquals(new CreatureCompat[]{everything, numbers},
                new CreatureRegistry(List.of(everything, numbers)).of(Hook.PREPARE_COPY, Integer.class));
        assertArrayEquals(new CreatureCompat[]{numbers, everything},
                new CreatureRegistry(List.of(numbers, everything)).of(Hook.PREPARE_COPY, Integer.class));
        assertArrayEquals(new CreatureCompat[]{everything},
                new CreatureRegistry(List.of(numbers, everything)).of(Hook.PREPARE_COPY, String.class));
    }

    @Test
    void onlyTheAdaptersThatHaveTheHook() {
        Numbers numbers = new Numbers();
        Flyer flyer = new Flyer();
        CreatureRegistry registry = new CreatureRegistry(List.of(numbers, flyer));
        assertArrayEquals(new CreatureCompat[]{flyer}, registry.all(Hook.FLIGHT));
        assertArrayEquals(new CreatureCompat[]{numbers}, registry.all(Hook.PREPARE_COPY));
        assertArrayEquals(new CreatureCompat[]{numbers}, registry.of(Hook.PREPARE_COPY, Integer.class));
        // The flyer has no hook that takes an entity: never asked what it covers.
        assertEquals(0, flyer.asked.get());
    }

    @Test
    void nothingInstalledLooksAtNoClass() {
        Flyer flyer = new Flyer();
        CreatureRegistry empty = new CreatureRegistry(List.of());
        assertSame(CreatureRegistry.NONE, empty.of(Hook.PREPARE_COPY, Integer.class));
        assertSame(CreatureRegistry.NONE, empty.all(Hook.FLIGHT));
        CreatureRegistry flying = new CreatureRegistry(List.of(flyer));
        assertSame(CreatureRegistry.NONE, flying.of(Hook.PREPARE_COPY, Integer.class));
        assertEquals(0, flyer.asked.get());
    }

    @Test
    void aBrokenAdapterIsLeftOut() {
        Numbers numbers = new Numbers();
        CreatureRegistry registry = new CreatureRegistry(List.of(new Broken(), numbers));
        assertArrayEquals(new CreatureCompat[]{numbers}, registry.of(Hook.PREPARE_COPY, Integer.class));
    }

    @Test
    void anAbsentModIsNeverMade() {
        List<String> made = new ArrayList<>();
        List<CreatureCompat> installed = CreatureRegistry.installed(List.of(
                new Entry("Absent", () -> false, () -> {
                    made.add("absent");
                    return new Numbers();
                }),
                new Entry("Present", () -> true, () -> {
                    made.add("present");
                    return new Flyer();
                }),
                new Entry("Failing", () -> true, () -> {
                    throw new NoClassDefFoundError("its classes moved");
                })));
        assertEquals(List.of("present"), made);
        assertEquals(1, installed.size());
        assertEquals(Flyer.class, installed.get(0).getClass());
    }

    @Test
    void everyHookIsAMethodOfTheInterface() {
        // A hook whose name or parameters do not match a default method throws here.
        for (Hook hook : Hook.values()) {
            assertEquals(false, hook.in(new CreatureCompat() {
            }));
        }
    }

    @Test
    void theGameListsNoAdapterTwice() {
        List<String> names = CreatureCompats.KNOWN.stream().map(Entry::name).toList();
        assertEquals(names.size(), names.stream().distinct().count());
    }
}
