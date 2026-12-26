package fr.clixmods.livinghorizon.track;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The mobs a server with the mod shares ({@link PositionPublisher}), numbered: kind 1 is the
 * first of {@link #TYPES}. The numbers travel in {@link PositionsMessage}, so a kind is only
 * ever added at the end, never moved.
 */
public final class MobKinds {
    public static final List<String> TYPES = List.of(
            "minecraft:horse", "minecraft:donkey", "minecraft:mule", "minecraft:llama", "minecraft:camel",
            "minecraft:cow", "minecraft:mooshroom", "minecraft:pig", "minecraft:sheep", "minecraft:chicken",
            "minecraft:rabbit", "minecraft:goat", "minecraft:cat", "minecraft:wolf", "minecraft:fox",
            "minecraft:parrot", "minecraft:panda", "minecraft:polar_bear", "minecraft:turtle", "minecraft:axolotl",
            "minecraft:frog", "minecraft:armadillo", "minecraft:sniffer", "minecraft:bee", "minecraft:ocelot",
            "minecraft:happy_ghast", "minecraft:strider", "minecraft:villager", "minecraft:iron_golem",
            "minecraft:snow_golem", "minecraft:allay",
            // Boats are not mobs, but a parked boat vanishes from far away just the same.
            "minecraft:oak_boat", "minecraft:spruce_boat", "minecraft:birch_boat", "minecraft:jungle_boat",
            "minecraft:acacia_boat", "minecraft:cherry_boat", "minecraft:dark_oak_boat", "minecraft:pale_oak_boat",
            "minecraft:mangrove_boat", "minecraft:bamboo_raft",
            "minecraft:oak_chest_boat", "minecraft:spruce_chest_boat", "minecraft:birch_chest_boat",
            "minecraft:jungle_chest_boat", "minecraft:acacia_chest_boat", "minecraft:cherry_chest_boat",
            "minecraft:dark_oak_chest_boat", "minecraft:pale_oak_chest_boat", "minecraft:mangrove_chest_boat",
            "minecraft:bamboo_chest_raft",
            // Guessed in the End, where the game puts no mob as it generates the land (SeedDraws.filled).
            "minecraft:enderman");

    /**
     * Kinds numbered only to be guessed ({@link SeedDraws}): a server never remembers nor shares a
     * real one, which despawns as soon as nobody is around.
     */
    private static final java.util.Set<String> GUESSED_ONLY = java.util.Set.of("minecraft:enderman");

    /** Whether a server remembers and shares the real mobs of this kind. */
    public static boolean shared(String type) {
        return TYPES.contains(type) && !GUESSED_ONLY.contains(type);
    }

    /**
     * A mob, as the list of mobs files it: a living kind, mannequins excepted. Boats, vehicles and
     * mannequins are the other entities, with a switch, a limit and a distance of their own.
     */
    public static boolean creature(EntityType<?> type) {
        Boolean known = CREATURES.get(type);
        if (known == null) {
            known = DefaultAttributes.hasSupplier(type) && !EntityType.getKey(type).toString().equals("minecraft:mannequin");
            CREATURES.put(type, known);
        }
        return known;
    }

    /**
     * {@link #creature(EntityType)} by the type's id, as a picture's key holds it; a type the game
     * does not know is taken for a mob.
     */
    public static boolean creature(String id) {
        return CREATURE_IDS.computeIfAbsent(id, key -> {
            Identifier parsed = Identifier.tryParse(key);
            return parsed == null || BuiltInRegistries.ENTITY_TYPE.getOptional(parsed).map(MobKinds::creature).orElse(true);
        });
    }

    /** {@link #creature(String)}, worked out once per id: it is asked for every picture drawn, every frame. */
    private static final Map<String, Boolean> CREATURE_IDS = new ConcurrentHashMap<>();

    /** {@link #creature} by type, worked out once: it is asked for every distant figure, every frame. */
    private static final Map<EntityType<?>, Boolean> CREATURES = new ConcurrentHashMap<>();

    /** Every boat and raft, chest or not; before 1.21.2, the one boat of every wood. */
    public static boolean isBoat(String type) {
        return type.endsWith("_boat") || type.endsWith("_raft") || type.equals("minecraft:boat");
    }

    private MobKinds() {
    }

    public static @Nullable String type(int kind) {
        return kind >= 1 && kind <= TYPES.size() ? TYPES.get(kind - 1) : null;
    }

    /** The number a type is shared by, 0 for one a server does not share. */
    public static int kind(String type) {
        return TYPES.indexOf(type) + 1;
    }

    /** The three climates a cow, a pig, a chicken or a frog is dressed for, the game's default first. */
    private static final List<String> CLIMATES = List.of("minecraft:temperate", "minecraft:warm", "minecraft:cold");

    /**
     * The variants a kind saves by name, numbered by their place: 0 is the game's default, which
     * needs no saying. The numbers travel in {@link PositionsMessage}: only ever added at the end.
     */
    private static final Map<String, List<String>> NAMED = Map.of(
            "minecraft:cow", CLIMATES, "minecraft:pig", CLIMATES, "minecraft:chicken", CLIMATES, "minecraft:frog", CLIMATES,
            "minecraft:fox", List.of("red", "snow"),
            "minecraft:wolf", List.of("minecraft:pale", "minecraft:spotted", "minecraft:snowy", "minecraft:black",
                    "minecraft:ashen", "minecraft:rusty", "minecraft:woods", "minecraft:chestnut", "minecraft:striped"));

    /** Whether a kind saves its variant by name, not as a number. */
    public static boolean named(String type) {
        return NAMED.containsKey(type);
    }

    /** The number of a mob's variant, from its saved data, as {@link #nbt} writes it back; 0 for a kind with none. */
    public static int variant(String type, CompoundTag saved) {
        String field = variantField(type);
        if (field == null) return 0;
        //? if >=1.21.5 {
        return named(type) ? variant(type, saved.getStringOr(field, "")) : saved.getIntOr(field, 0) & 2047;
        //?} else
        /*return named(type) ? variant(type, saved.getString(field)) : saved.getInt(field) & 2047;*/
    }

    /** The number of a variant a kind saves by name; 0, the game's default, for one it does not know (a data pack's). */
    public static int variant(String type, String name) {
        return Math.max(0, NAMED.getOrDefault(type, List.of()).indexOf(name));
    }

    /**
     * The saved field the server reads the variant from, written back the same way so
     * the game itself turns the number into a coat, a fleece, a colour.
     */
    static @Nullable String variantField(String type) {
        return switch (type) {
            case "minecraft:cow", "minecraft:pig", "minecraft:chicken", "minecraft:frog", "minecraft:wolf" -> "variant";
            case "minecraft:fox" -> "Type";
            case "minecraft:horse", "minecraft:llama", "minecraft:axolotl", "minecraft:parrot" -> "Variant";
            case "minecraft:sheep" -> "Color";
            case "minecraft:rabbit" -> "RabbitType";
            default -> null;
        };
    }

    /** The saved data of a mob known only from the server: its variant, and its age. */
    static String nbt(String type, int variant, boolean baby) {
        StringBuilder nbt = new StringBuilder("{");
        String field = variantField(type);
        List<String> names = NAMED.get(type);
        if (names != null) {
            if (variant > 0 && variant < names.size()) nbt.append(field).append(":\"").append(names.get(variant)).append('"');
        } else if (field != null) {
            nbt.append(field).append(':').append(variant);
            if (field.equals("Color")) nbt.append('b');
        }
        if (baby) {
            if (nbt.length() > 1) nbt.append(',');
            nbt.append("Age:-24000");
        }
        return nbt.append('}').toString();
    }
}
