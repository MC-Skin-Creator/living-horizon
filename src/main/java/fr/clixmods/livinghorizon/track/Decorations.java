package fr.clixmods.livinghorizon.track;

import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
//? if >=1.21 {
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
//?} else
/*import net.minecraft.world.entity.decoration.HangingEntity;*/
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;

import java.util.Set;

/**
 * What builders leave in the world and never moves by itself: cushions, item frames, paintings,
 * armour stands and displays, other mods' built on the game's classes included. Told by their
 * class, as {@link Vehicles} tells a vehicle, and shown far away from the start.
 */
public final class Decorations {
    /** The game's own kinds, by id: a list drawn before one is met, whatever the game version has of them. */
    private static final Set<String> GAME = Set.of("minecraft:armor_stand", "minecraft:item_frame",
            "minecraft:glow_item_frame", "minecraft:painting", "minecraft:cushion", "minecraft:block_display",
            "minecraft:item_display", "minecraft:text_display");

    private Decorations() {
    }

    /** One of the game's own kinds, by its id; another mod's is told by its class. */
    public static boolean known(String type) {
        return GAME.contains(type);
    }

    public static boolean is(Entity entity) {
        return kindOf(entity.getClass());
    }

    /** Whether entities of this class are decorations. */
    public static boolean kindOf(Class<?> type) {
        return ArmorStand.class.isAssignableFrom(type) || Display.class.isAssignableFrom(type) || attached(type);
    }

    /**
     * Held by a block: a cushion, an item frame, a painting; not the knot of a lead, which goes
     * with the mob it holds. Its saved data places it, on its block: put at its own position by
     * hand, the game works out its block again from there, and a painting two blocks wide, whose
     * middle is on the edge of one, moved a block further each time.
     */
    public static boolean attached(Entity entity) {
        return attached(entity.getClass());
    }

    private static boolean attached(Class<?> type) {
        if (LeashFenceKnotEntity.class.isAssignableFrom(type)) return false;
        // The cushion is held by a block without hanging on a wall; the class above both came in 1.21.
        //? if >=1.21 {
        return BlockAttachedEntity.class.isAssignableFrom(type);
        //?} else
        /*return HangingEntity.class.isAssignableFrom(type);*/
    }

    /**
     * Always drawn as it is, never as a picture: a handful of faces already, some of them turned
     * by the block they hang on or by data of their own rather than by the way they face.
     * Armour stands are pictured as mobs are.
     */
    public static boolean unpictured(Entity entity) {
        return !(entity instanceof LivingEntity) && is(entity);
    }

    /**
     * Whether anything of it is to be seen: not an armour stand that only holds a floating text up,
     * unseen itself and wearing nothing, which servers put by the hundred.
     */
    static boolean shows(Entity entity) {
        if (!(entity instanceof ArmorStand stand) || !stand.isInvisible()) return true;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (!stand.getItemBySlot(slot).isEmpty()) return true;
        }
        return false;
    }

    /** What a display shows is worked out in its tick, which a copy never runs. */
    static void settle(Entity entity) {
        if (entity instanceof Display) entity.tick();
    }
}
