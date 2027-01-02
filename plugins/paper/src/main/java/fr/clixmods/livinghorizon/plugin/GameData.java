package fr.clixmods.livinghorizon.plugin;

import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * The game's data that the Bukkit API does not give as such, read the way each platform allows:
 * Paper serializes entities and items ({@link PaperData}), Spigot writes them as text
 * ({@link SpigotData}). What comes out is what the mod's server reads from the game's own classes.
 */
interface GameData {
    /** An entity's saved data, without what the platform adds ({@link SavedData#entity}); null when it cannot be read. */
    @Nullable Map<String, Object> entity(Entity entity);

    /** An item as the mod's {@code Gear} keeps it: the game's text for it, empty when unknown. */
    String item(ItemStack item);

    /** The {@code textures} property of a player's profile: its value and signature, each null when unknown. */
    String @Nullable [] textures(Player player);

    /** The way a living entity's body faces, the place's yaw where the platform does not say. */
    float bodyYaw(Player player);

    /** Whether the server is stopping, false where the platform does not say. */
    boolean stopping();

    /** The one for this platform. Paper's is loaded by name: Spigot never links a class of Paper's. */
    static GameData of() {
        if (!Platforms.paper()) return new SpigotData();
        try {
            return (GameData) Class.forName("fr.clixmods.livinghorizon.plugin.PaperData").getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Paper's data reader is missing from the plugin", e);
        }
    }
}
