package fr.clixmods.livinghorizon.compat.mob;

import fr.clixmods.livinghorizon.compat.mob.MobCompatRegistry.Entry;
import fr.clixmods.livinghorizon.compat.mob.MobCompatRegistry.Role;
import fr.clixmods.livinghorizon.track.MobFlight;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Which adapters answer each role: by the entity's class, worked out once per class; in the order
 * they are listed; never an adapter that does not take the role; never one of a mod not installed.
 * Fake adapters and plain classes stand in for the mods and their entities.
 */
class MobCompatRegistryTest {
    /** Copies, for the classes of numbers; counts how often it is asked what it covers. */
    static final class Numbers implements MobCopyCompat {
        final AtomicInteger asked = new AtomicInteger();

        @Override
        public boolean covers(Class<?> type) {
            asked.incrementAndGet();
            return Number.class.isAssignableFrom(type);
        }
    }

    /** Copies, for every class. */
    static final class Everything implements MobCopyCompat {
    }

    /** Copies and textures, for every class: two roles in one adapter. */
    static final class Both implements MobCopyCompat, MobTextureCompat {
        @Override
        public Identifier wornTexture(Entity entity, Identifier texture) {
            return texture;
        }
    }

    /** Only the flight, which takes no entity; counts how often it is asked what it covers. */
    static final class Flyer implements MobCopyCompat {
        final AtomicInteger asked = new AtomicInteger();

        @Override
        public boolean covers(Class<?> type) {
            asked.incrementAndGet();
            return false;
        }

        @Override
        public MobFlight flight(String type) {
            return type.equals("test:bird") ? MobFlight.WHEEL : null;
        }
    }

    /** The only one in its role; counts how often it is asked what it covers. */
    static final class Ticker implements OfflinePlayerTickCompat {
        final AtomicInteger asked = new AtomicInteger();

        @Override
        public boolean covers(Class<?> type) {
            asked.incrementAndGet();
            return true;
        }
    }

    /** Throws when asked what it covers: left out rather than breaking the others. */
    static final class Broken implements MobCopyCompat {
        @Override
        public boolean covers(Class<?> type) {
            throw new IllegalStateException("not the version this mod knows");
        }
    }

    @Test
    void resolvedByClass() {
        Numbers numbers = new Numbers();
        MobCompatRegistry registry = new MobCompatRegistry(List.of(numbers));
        assertArrayEquals(new MobCopyCompat[]{numbers}, registry.of(MobCompatRegistry.COPY, Integer.class));
        assertArrayEquals(new MobCopyCompat[]{numbers}, registry.of(MobCompatRegistry.COPY, Double.class));
        assertEquals(0, registry.of(MobCompatRegistry.COPY, String.class).length);
    }

    @Test
    void eachClassResolvedOnce() {
        Numbers numbers = new Numbers();
        MobCompatRegistry registry = new MobCompatRegistry(List.of(numbers));
        MobCopyCompat[] first = registry.of(MobCompatRegistry.COPY, Long.class);
        for (int i = 0; i < 100; i++) assertSame(first, registry.of(MobCompatRegistry.COPY, Long.class));
        assertEquals(1, numbers.asked.get());
        registry.of(MobCompatRegistry.COPY, Short.class);
        assertEquals(2, numbers.asked.get());
    }

    @Test
    void inTheOrderListed() {
        Numbers numbers = new Numbers();
        Everything everything = new Everything();
        assertArrayEquals(new MobCopyCompat[]{everything, numbers},
                new MobCompatRegistry(List.of(everything, numbers)).of(MobCompatRegistry.COPY, Integer.class));
        assertArrayEquals(new MobCopyCompat[]{numbers, everything},
                new MobCompatRegistry(List.of(numbers, everything)).of(MobCompatRegistry.COPY, Integer.class));
        assertArrayEquals(new MobCopyCompat[]{everything},
                new MobCompatRegistry(List.of(numbers, everything)).of(MobCompatRegistry.COPY, String.class));
    }

    @Test
    void onlyTheAdaptersInTheRole() {
        Numbers numbers = new Numbers();
        Both both = new Both();
        MobCompatRegistry registry = new MobCompatRegistry(List.of(numbers, both));
        assertArrayEquals(new MobCopyCompat[]{numbers, both}, registry.all(MobCompatRegistry.COPY));
        assertArrayEquals(new MobTextureCompat[]{both}, registry.all(MobCompatRegistry.TEXTURE));
        assertArrayEquals(new MobTextureCompat[]{both}, registry.of(MobCompatRegistry.TEXTURE, Integer.class));
        assertEquals(0, registry.all(MobCompatRegistry.DRAW).length);
        // The arrays are of the role's own type: no cast per call.
        assertSame(MobTextureCompat[].class, registry.of(MobCompatRegistry.TEXTURE, String.class).getClass());
    }

    @Test
    void nothingInTheRoleLooksAtNoClass() {
        Ticker ticker = new Ticker();
        MobCompatRegistry empty = new MobCompatRegistry(List.of());
        assertSame(MobCompatRegistry.COPY.none, empty.of(MobCompatRegistry.COPY, Integer.class));
        assertSame(MobCompatRegistry.COPY.none, empty.all(MobCompatRegistry.COPY));
        MobCompatRegistry ticking = new MobCompatRegistry(List.of(ticker));
        // No adapter copies: asked of a copy, no class is looked at, so the ticker is never asked.
        assertSame(MobCompatRegistry.COPY.none, ticking.of(MobCompatRegistry.COPY, Integer.class));
        assertEquals(0, ticker.asked.get());
    }

    @Test
    void aGlobalHookNeedsNoClass() {
        Flyer flyer = new Flyer();
        MobCompatRegistry registry = new MobCompatRegistry(List.of(flyer));
        assertEquals(MobFlight.WHEEL, registry.all(MobCompatRegistry.COPY)[0].flight("test:bird"));
        assertEquals(0, flyer.asked.get());
        assertEquals(0, registry.of(MobCompatRegistry.COPY, Integer.class).length);
        assertEquals(1, flyer.asked.get());
    }

    @Test
    void aBrokenAdapterIsLeftOut() {
        Numbers numbers = new Numbers();
        MobCompatRegistry registry = new MobCompatRegistry(List.of(new Broken(), numbers));
        assertArrayEquals(new MobCopyCompat[]{numbers}, registry.of(MobCompatRegistry.COPY, Integer.class));
    }

    @Test
    void anAbsentModIsNeverMade() {
        List<String> made = new ArrayList<>();
        List<MobCompat> installed = MobCompatRegistry.installed(List.of(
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
    void everyRoleAtItsIndex() {
        for (int i = 0; i < MobCompatRegistry.ROLES.size(); i++) {
            Role<?> role = MobCompatRegistry.ROLES.get(i);
            assertEquals(i, role.index, role.toString());
            assertSame(role.type, role.none.getClass().getComponentType());
        }
    }

    @Test
    void everyAdapterOfTheGameTakesARoleAndIsListedOnce() {
        List<String> names = MobCompats.KNOWN.stream().map(Entry::name).toList();
        assertEquals(names.size(), names.stream().distinct().count());
        for (Entry entry : MobCompats.KNOWN) {
            // Made without its mod: an adapter's constructor reaches nothing of it.
            MobCompat adapter = entry.make().get();
            assertTrue(MobCompatRegistry.ROLES.stream().anyMatch(role -> role.type.isInstance(adapter)),
                    entry.name() + " takes no role");
        }
    }
}
