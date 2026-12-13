package fr.clixmods.livinghorizon.compat.mob;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;

/**
 * A mod that dresses a mob in another texture than the one its renderer names, picked from what no
 * synched value shows (Entity Texture Features). Taking this role alone says a texture must be read
 * for the pictures' keys: none is read for a mob no such adapter covers.
 */
public interface TextureCompat extends CreatureCompat {
    /**
     * The texture its mod dresses this entity in, in place of {@code texture}, the one its renderer
     * names: {@code texture} itself when it has no other. The same whatever the frame. Each adapter
     * is handed what the one before gave.
     */
    Identifier wornTexture(Entity entity, Identifier texture);
}
