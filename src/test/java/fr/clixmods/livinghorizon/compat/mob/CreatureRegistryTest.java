package fr.clixmods.livinghorizon.compat.mob;

import fr.clixmods.livinghorizon.compat.mob.CreatureRegistry.Entry;
import fr.clixmods.livinghorizon.compat.mob.CreatureRegistry.Role;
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
class CreatureRegistryTest {
    /** Copies, for the classes of numbers; counts how often it is asked what it covers. */
    static final class Numbers implements CopyCompat {
        final AtomicInteger asked = new AtomicInteger();

        @Override
        public boolean covers(Class<?> type) {
            asked.incrementAndGet();
            return Number.class.isAssignableFrom(type);
        }
    }

    /** Copies, for every class. */
    static final class Everything implements CopyCompat {
    }

    /** Copies and textures, for every class: two roles in one adapter. */
    static final class Both implements CopyCompat, TextureCompat {
        @Override
        public Identifier wornTexture(Entity entity, Identifier texture) {
            return texture;
        }
    }

    /** Only the flight, which takes no entity; counts how often it is asked what it covers. */
    static final class Flyer implements CopyCompat {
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
    static final class Ticker implements PuppetTickCompat {
        final AtomicInteger asked = new AtomicInteger();

        @Override
        public boolean covers(Class<?> type) {
            asked.incrementAndGet();
            return true;
        }
    }

    /** Throws when asked what it covers: left out rather than breaking the others. */
    static final class Broken implements CopyCompat {
        @Override
        public boolean covers(Class<?> type) {
            throw new IllegalStateException("not the version this mod knows");
        }
    }

    @Test
    void resolvedByClass() {
        Numbers numbers = new Numbers();
        CreatureRegistry registry = new CreatureRegistry(List.of(numbers));
        assertArrayEquals(new CopyCompat[]{numbers}, registry.of(CreatureRegistry.COPY, Integer.class));
        assertArrayEquals(new CopyCompat[]{numbers}, registry.of(CreatureRegistry.COPY, Double.class));
        assertEquals(0, registry.of(CreatureRegistry.COPY, String.class).length);
    }

    @Test
    void eachClassResolvedOnce() {
        Numbers numbers = new Numbers();
        CreatureRegistry registry = new CreatureRegistry(List.of(numbers));
        CopyCompat[] first = registry.of(CreatureRegistry.COPY, Long.class);
        for (int i = 0; i < 100; i++) assertSame(first, registry.of(CreatureRegistry.COPY, Long.class));
        assertEquals(1, numbers.asked.get());
        registry.of(CreatureRegistry.COPY, Short.class);
        assertEquals(2, numbers.asked.get());
    }

    @Test
    void inTheOrderListed() {
        Numbers numbers = new Numbers();
        Everything everything = new Everything();
        assertArrayEquals(new CopyCompat[]{everything, numbers},
                new CreatureRegistry(List.of(everything, numbers)).of(CreatureRegistry.COPY, Integer.class));
        assertArrayEquals(new CopyCompat[]{numbers, everything},
                new CreatureRegistry(List.of(numbers, everything)).of(CreatureRegistry.COPY, Integer.class));
        assertArrayEquals(new CopyCompat[]{everything},
                new CreatureRegistry(List.of(numbers, everything)).of(CreatureRegistry.COPY, String.class));
    }

    @Test
    void onlyTheAdaptersInTheRole() {
        Numbers numbers = new Numbers();
        Both both = new Both();
        CreatureRegistry registry = new CreatureRegistry(List.of(numbers, both));
        assertArrayEquals(new CopyCompat[]{numbers, both}, registry.all(CreatureRegistry.COPY));
        assertArrayEquals(new TextureCompat[]{both}, registry.all(CreatureRegistry.TEXTURE));
        assertArrayEquals(new TextureCompat[]{both}, registry.of(CreatureRegistry.TEXTURE, Integer.class));
        assertEquals(0, registry.all(CreatureRegistry.DRAW).length);
        // The arrays are of the role's own type: no cast per call.
        assertSame(TextureCompat[].class, registry.of(CreatureRegistry.TEXTURE, String.class).getClass());
    }

    @Test
    void nothingInTheRoleLooksAtNoClass() {
        Ticker ticker = new Ticker();
        CreatureRegistry empty = new CreatureRegistry(List.of());
        assertSame(CreatureRegistry.COPY.none, empty.of(CreatureRegistry.COPY, Integer.class));
        assertSame(CreatureRegistry.COPY.none, empty.all(CreatureRegistry.COPY));
        CreatureRegistry ticking = new CreatureRegistry(List.of(ticker));
        // No adapter copies: asked of a copy, no class is looked at, so the ticker is never asked.
        assertSame(CreatureRegistry.COPY.none, ticking.of(CreatureRegistry.COPY, Integer.class));
        assertEquals(0, ticker.asked.get());
    }

    @Test
    void aGlobalHookNeedsNoClass() {
        Flyer flyer = new Flyer();
        CreatureRegistry registry = new CreatureRegistry(List.of(flyer));
        assertEquals(MobFlight.WHEEL, registry.all(CreatureRegistry.COPY)[0].flight("test:bird"));
        assertEquals(0, flyer.asked.get());
        assertEquals(0, registry.of(CreatureRegistry.COPY, Integer.class).length);
        assertEquals(1, flyer.asked.get());
    }

    @Test
    void aBrokenAdapterIsLeftOut() {
        Numbers numbers = new Numbers();
        CreatureRegistry registry = new CreatureRegistry(List.of(new Broken(), numbers));
        assertArrayEquals(new CopyCompat[]{numbers}, registry.of(CreatureRegistry.COPY, Integer.class));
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
    void everyRoleAtItsIndex() {
        for (int i = 0; i < CreatureRegistry.ROLES.size(); i++) {
            Role<?> role = CreatureRegistry.ROLES.get(i);
            assertEquals(i, role.index, role.toString());
            assertSame(role.type, role.none.getClass().getComponentType());
        }
    }

    @Test
    void everyAdapterOfTheGameTakesARoleAndIsListedOnce() {
        List<String> names = CreatureCompats.KNOWN.stream().map(Entry::name).toList();
        assertEquals(names.size(), names.stream().distinct().count());
        for (Entry entry : CreatureCompats.KNOWN) {
            // Made without its mod: an adapter's constructor reaches nothing of it.
            CreatureCompat adapter = entry.make().get();
            assertTrue(CreatureRegistry.ROLES.stream().anyMatch(role -> role.type.isInstance(adapter)),
                    entry.name() + " takes no role");
        }
    }
}
