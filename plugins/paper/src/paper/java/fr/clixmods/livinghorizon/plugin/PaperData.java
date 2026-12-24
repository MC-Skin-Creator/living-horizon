package fr.clixmods.livinghorizon.plugin;

import com.destroystokyo.paper.profile.ProfileProperty;
import org.bukkit.Bukkit;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.util.Map;

/** Paper's own serializers and profiles: the game's data as the game saves it. Loaded on Paper only. */
final class PaperData implements GameData {
    @Override
    @SuppressWarnings("deprecation")
    public @Nullable Map<String, Object> entity(Entity entity) {
        try {
            return SavedData.entity(Bukkit.getUnsafe().serializeEntity(entity));
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    @Override
    public String item(ItemStack item) {
        return SavedData.item(item.serializeAsBytes());
    }

    @Override
    public String @Nullable [] textures(Player player) {
        for (ProfileProperty property : player.getPlayerProfile().getProperties()) {
            if (property.getName().equals("textures")) return new String[]{property.getValue(), property.getSignature()};
        }
        return null;
    }

    @Override
    public float bodyYaw(Player player) {
        return player.getBodyYaw();
    }

    @Override
    public boolean stopping() {
        return Bukkit.isStopping();
    }
}
