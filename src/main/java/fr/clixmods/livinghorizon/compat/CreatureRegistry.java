package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.track.RestingPuppet;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * The {@link CreatureCompat} adapters of the mods installed, and which of them answers each hook:
 * for the hooks that take an entity, by the entity's class, worked out once per class and kept
 * in a {@link ClassValue} (no map lookup per figure); for the others, one array per hook.
 * {@link CreatureCompats} holds the one the game uses; tests make their own.
 */
final class CreatureRegistry {
    private static final Logger LOGGER = LoggerFactory.getLogger("Living Horizon");
    static final CreatureCompat[] NONE = {};

    /** Every hook of {@link CreatureCompat}: its method, and whether it takes an entity. */
    enum Hook {
        FLIGHT(false, "flight", String.class),
        PREPARE_COPY(true, "prepareCopy", String.class, Entity.class),
        ANIMATE(true, "animate", Entity.class, boolean.class),
        LEFT_TO_GAME(true, "leftToGame", Entity.class),
        PICTURED_FROM_HEIGHTS(true, "picturedFromHeights", Entity.class),
        DRAWN(true, "drawn", Entity.class),
        STATE_LIGHT(false, "stateLight", Object.class, int.class),
        DRAW_DEFERRED(false, "drawDeferred"),
        DRAWING(false, "drawing", Object.class),
        WORN_TEXTURE(true, "wornTexture", Entity.class, Identifier.class),
        LOOK_HASH(true, "lookHash", Entity.class),
        MODEL_VARIANT(true, "modelVariant", Entity.class),
        RELOADED(false, "reloaded"),
        SEEN_LOOK(false, "seenLook", UUID.class),
        DRESS_OFFLINE(false, "dressOffline", Level.class, UUID.class, String.class),
        LEFT_SERVER(false, "leftServer"),
        BEFORE_PUPPET_TICK(true, "beforePuppetTick", RestingPuppet.class),
        AFTER_PUPPET_TICK(true, "afterPuppetTick", RestingPuppet.class);

        /** Resolved by the entity's class ({@link CreatureCompat#covers}), or for every entity. */
        final boolean perEntity;
        final String method;
        final Class<?>[] parameters;

        Hook(boolean perEntity, String method, Class<?>... parameters) {
            this.perEntity = perEntity;
            this.method = method;
            this.parameters = parameters;
        }

        /** Whether this adapter overrides the hook, rather than keeping the interface's nothing. */
        boolean in(CreatureCompat adapter) {
            try {
                return adapter.getClass().getMethod(method, parameters).getDeclaringClass() != CreatureCompat.class;
            } catch (NoSuchMethodException error) {
                throw new IllegalStateException("CreatureCompat has no " + method, error);
            }
        }
    }

    private static final Hook[] HOOKS = Hook.values();

    /** One adapter, made only when {@code present} says its mod is installed. */
    record Entry(String name, BooleanSupplier present, Supplier<? extends CreatureCompat> make) {
    }

    /** For each hook, every adapter that has it, in the order of {@link CreatureCompats#KNOWN}. */
    private final CreatureCompat[][] all = new CreatureCompat[HOOKS.length][];
    /** Whether any adapter has a hook that takes an entity: without, no class is ever looked at. */
    private final boolean anyPerEntity;
    private final ClassValue<CreatureCompat[][]> byClass = new ClassValue<>() {
        @Override
        protected CreatureCompat[][] computeValue(Class<?> type) {
            CreatureCompat[][] found = new CreatureCompat[HOOKS.length][];
            for (Hook hook : HOOKS) {
                CreatureCompat[] candidates = all[hook.ordinal()];
                if (!hook.perEntity || candidates.length == 0) {
                    found[hook.ordinal()] = candidates;
                    continue;
                }
                List<CreatureCompat> covering = new ArrayList<>(candidates.length);
                for (CreatureCompat adapter : candidates) {
                    if (covers(adapter, type)) covering.add(adapter);
                }
                found[hook.ordinal()] = covering.isEmpty() ? NONE : covering.toArray(NONE);
            }
            return found;
        }
    };

    CreatureRegistry(List<? extends CreatureCompat> adapters) {
        boolean perEntity = false;
        for (Hook hook : HOOKS) {
            List<CreatureCompat> having = new ArrayList<>();
            for (CreatureCompat adapter : adapters) {
                if (hook.in(adapter)) having.add(adapter);
            }
            all[hook.ordinal()] = having.isEmpty() ? NONE : having.toArray(NONE);
            perEntity |= hook.perEntity && !having.isEmpty();
        }
        anyPerEntity = perEntity;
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

    /** Every adapter that has this hook, whatever the entity. */
    CreatureCompat[] all(Hook hook) {
        return all[hook.ordinal()];
    }

    /** The adapters that have this hook for entities of this class: none for most. */
    CreatureCompat[] of(Hook hook, Class<?> type) {
        // Nothing installed has the hook: no class looked at.
        if (!anyPerEntity || all[hook.ordinal()].length == 0) return NONE;
        return byClass.get(type)[hook.ordinal()];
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
