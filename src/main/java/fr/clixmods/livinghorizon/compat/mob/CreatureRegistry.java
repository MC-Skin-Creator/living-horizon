package fr.clixmods.livinghorizon.compat.mob;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * The {@link CreatureCompat} adapters of the mods installed, by role: for each role, every adapter
 * that takes it, and for each class of entity, those that {@link CreatureCompat#covers cover} it,
 * worked out once per class and kept in a {@link ClassValue} (no map lookup per figure).
 * {@link CreatureCompats} holds the one the game uses; tests make their own.
 */
final class CreatureRegistry {
    private static final Logger LOGGER = LoggerFactory.getLogger("Living Horizon");

    /** One role an adapter may take: an interface of hooks about one thing. */
    static final class Role<T extends CreatureCompat> {
        final Class<T> type;
        final int index;
        final T[] none;

        @SuppressWarnings("unchecked")
        private Role(Class<T> type, int index) {
            this.type = type;
            this.index = index;
            this.none = (T[]) Array.newInstance(type, 0);
        }

        @Override
        public String toString() {
            return type.getSimpleName();
        }
    }

    static final Role<CopyCompat> COPY = new Role<>(CopyCompat.class, 0);
    static final Role<DrawCompat> DRAW = new Role<>(DrawCompat.class, 1);
    static final Role<LookCompat> LOOK = new Role<>(LookCompat.class, 2);
    static final Role<TextureCompat> TEXTURE = new Role<>(TextureCompat.class, 3);
    static final Role<OfflineLookCompat> OFFLINE_LOOK = new Role<>(OfflineLookCompat.class, 4);
    static final Role<PuppetTickCompat> PUPPET_TICK = new Role<>(PuppetTickCompat.class, 5);
    /** Every role, each at its index. A new role is one interface and one line here. */
    static final List<Role<?>> ROLES = List.of(COPY, DRAW, LOOK, TEXTURE, OFFLINE_LOOK, PUPPET_TICK);

    /** One adapter, made only when {@code present} says its mod is installed. */
    record Entry(String name, BooleanSupplier present, Supplier<? extends CreatureCompat> make) {
    }

    /** For each role, every adapter that takes it, in the order of {@link CreatureCompats#KNOWN}. */
    private final Object[][] all = new Object[ROLES.size()][];
    /** For each class, and each role, the adapters that cover it. */
    private final ClassValue<Object[][]> byClass = new ClassValue<>() {
        @Override
        protected Object[][] computeValue(Class<?> type) {
            Object[][] found = new Object[ROLES.size()][];
            for (Role<?> role : ROLES) found[role.index] = covering(role, type);
            return found;
        }
    };

    CreatureRegistry(List<? extends CreatureCompat> adapters) {
        for (Role<?> role : ROLES) all[role.index] = taking(role, adapters);
    }

    /** The adapters of the mods installed among {@code entries}; an absent one is never made. */
    static List<CreatureCompat> installed(List<Entry> entries) {
        List<CreatureCompat> made = new ArrayList<>();
        for (Entry entry : entries) {
            try {
                if (!entry.present().getAsBoolean()) continue;
                made.add(entry.make().get());
                LOGGER.debug("Living Horizon: {} found, its creatures are drawn as it draws them", entry.name());
            } catch (RuntimeException | LinkageError error) {
                LOGGER.warn("{} found, but not the version this mod knows", entry.name(), error);
            }
        }
        return made;
    }

    /** Every adapter that takes this role, whatever the entity: for the hooks that take none. */
    @SuppressWarnings("unchecked")
    <T extends CreatureCompat> T[] all(Role<T> role) {
        return (T[]) all[role.index];
    }

    /** The adapters in this role that cover entities of this class: none for most. */
    @SuppressWarnings("unchecked")
    <T extends CreatureCompat> T[] of(Role<T> role, Class<?> type) {
        T[] candidates = (T[]) all[role.index];
        // No installed mod takes the role: no class looked at.
        if (candidates.length == 0) return candidates;
        return (T[]) byClass.get(type)[role.index];
    }

    private static <T extends CreatureCompat> T[] taking(Role<T> role, List<? extends CreatureCompat> adapters) {
        List<T> taking = new ArrayList<>();
        for (CreatureCompat adapter : adapters) {
            if (role.type.isInstance(adapter)) taking.add(role.type.cast(adapter));
        }
        return taking.isEmpty() ? role.none : taking.toArray(role.none);
    }

    private <T extends CreatureCompat> T[] covering(Role<T> role, Class<?> type) {
        T[] candidates = all(role);
        if (candidates.length == 0) return candidates;
        List<T> covering = new ArrayList<>(candidates.length);
        for (T adapter : candidates) {
            if (covers(adapter, type)) covering.add(adapter);
        }
        return covering.isEmpty() ? role.none : covering.toArray(role.none);
    }

    private static boolean covers(CreatureCompat adapter, Class<?> type) {
        try {
            return adapter.covers(type);
        } catch (RuntimeException | LinkageError error) {
            LOGGER.warn("Living Horizon: {} could not tell whether it covers {}", adapter.getClass().getSimpleName(),
                    type.getName(), error);
            return false;
        }
    }
}
