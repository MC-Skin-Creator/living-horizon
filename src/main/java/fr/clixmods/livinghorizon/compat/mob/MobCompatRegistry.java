package fr.clixmods.livinghorizon.compat.mob;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Array;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * The {@link MobCompat} adapters of the mods installed, by role: for each role, every adapter
 * that takes it, and for each class of entity, those that {@link MobCompat#covers cover} it,
 * worked out once per class and kept in a {@link ClassValue} (no map lookup per figure).
 * {@link MobCompats} holds the one the game uses; tests make their own.
 */
final class MobCompatRegistry {
    private static final Logger LOGGER = LoggerFactory.getLogger("Living Horizon");

    /** One role an adapter may take: an interface of hooks about one thing. */
    static final class Role<T extends MobCompat> {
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

    static final Role<MobCopyCompat> COPY = new Role<>(MobCopyCompat.class, 0);
    static final Role<MobDrawCompat> DRAW = new Role<>(MobDrawCompat.class, 1);
    static final Role<MobLookCompat> LOOK = new Role<>(MobLookCompat.class, 2);
    static final Role<MobTextureCompat> TEXTURE = new Role<>(MobTextureCompat.class, 3);
    static final Role<OfflinePlayerLookCompat> OFFLINE_LOOK = new Role<>(OfflinePlayerLookCompat.class, 4);
    static final Role<OfflinePlayerTickCompat> PUPPET_TICK = new Role<>(OfflinePlayerTickCompat.class, 5);
    /** Every role, each at its index. A new role is one interface and one line here. */
    static final List<Role<?>> ROLES = List.of(COPY, DRAW, LOOK, TEXTURE, OFFLINE_LOOK, PUPPET_TICK);

    /** One adapter, made only when {@code present} says its mod is installed. */
    record Entry(String name, BooleanSupplier present, Supplier<? extends MobCompat> make) {
    }

    /** For each role, every adapter that takes it, in the order of {@link MobCompats#KNOWN}. */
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

    MobCompatRegistry(List<? extends MobCompat> adapters) {
        for (Role<?> role : ROLES) all[role.index] = taking(role, adapters);
    }

    /** The adapters of the mods installed among {@code entries}; an absent one is never made. */
    static List<MobCompat> installed(List<Entry> entries) {
        List<MobCompat> made = new ArrayList<>();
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
    <T extends MobCompat> T[] all(Role<T> role) {
        return (T[]) all[role.index];
    }

    /** The adapters in this role that cover entities of this class: none for most. */
    @SuppressWarnings("unchecked")
    <T extends MobCompat> T[] of(Role<T> role, Class<?> type) {
        T[] candidates = (T[]) all[role.index];
        // No installed mod takes the role: no class looked at.
        if (candidates.length == 0) return candidates;
        return (T[]) byClass.get(type)[role.index];
    }

    private static <T extends MobCompat> T[] taking(Role<T> role, List<? extends MobCompat> adapters) {
        List<T> taking = new ArrayList<>();
        for (MobCompat adapter : adapters) {
            if (role.type.isInstance(adapter)) taking.add(role.type.cast(adapter));
        }
        return taking.isEmpty() ? role.none : taking.toArray(role.none);
    }

    private <T extends MobCompat> T[] covering(Role<T> role, Class<?> type) {
        T[] candidates = all(role);
        if (candidates.length == 0) return candidates;
        List<T> covering = new ArrayList<>(candidates.length);
        for (T adapter : candidates) {
            if (covers(adapter, type)) covering.add(adapter);
        }
        return covering.isEmpty() ? role.none : covering.toArray(role.none);
    }

    private static boolean covers(MobCompat adapter, Class<?> type) {
        try {
            return adapter.covers(type);
        } catch (RuntimeException | LinkageError error) {
            LOGGER.warn("Living Horizon: {} could not tell whether it covers {}", adapter.getClass().getSimpleName(),
                    type.getName(), error);
            return false;
        }
    }
}
