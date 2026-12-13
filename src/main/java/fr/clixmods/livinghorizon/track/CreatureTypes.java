package fr.clixmods.livinghorizon.track;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Which entity types the list of mobs files as mobs, asked of the game's registries: apart from
 * {@link MobKinds}, which stays plain Java for the server plugins.
 */
public final class CreatureTypes {
    private CreatureTypes() {
    }

    /**
     * A mob, as the list of mobs files it: a living kind, mannequins excepted. Boats, vehicles and
     * mannequins are the other entities, with a switch, a limit and a distance of their own.
     */
    public static boolean is(EntityType<?> type) {
        Boolean known = CREATURES.get(type);
        if (known == null) {
            known = DefaultAttributes.hasSupplier(type) && !EntityType.getKey(type).toString().equals("minecraft:mannequin");
            CREATURES.put(type, known);
        }
        return known;
    }

    /**
     * {@link #is(EntityType)} by the type's id, as a picture's key holds it; a type the game
     * does not know is taken for a mob.
     */
    public static boolean is(String id) {
        return CREATURE_IDS.computeIfAbsent(id, key -> {
            Identifier parsed = Identifier.tryParse(key);
            return parsed == null || BuiltInRegistries.ENTITY_TYPE.getOptional(parsed).map(CreatureTypes::is).orElse(true);
        });
    }

    /** {@link #is(String)}, worked out once per id: it is asked for every picture drawn, every frame. */
    private static final Map<String, Boolean> CREATURE_IDS = new ConcurrentHashMap<>();

    /** {@link #is} by type, worked out once: it is asked for every distant figure, every frame. */
    private static final Map<EntityType<?>, Boolean> CREATURES = new ConcurrentHashMap<>();
}
