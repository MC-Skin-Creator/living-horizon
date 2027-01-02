package fr.clixmods.livinghorizon.plugin;

import com.google.common.collect.Multimap;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.profile.PlayerTextures;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Method;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Spigot's API, without Paper's serializers: an entity and an item as the text the game writes
 * ({@code Entity.getAsString()}, {@code ItemMeta.getAsComponentString()}, from Spigot 1.20.6), read
 * back by {@link Nbt#parse}. Before 1.20.6 Spigot gives no entity's data, so mobs go without their
 * variant and players without the mount they log off on; items keep their tag
 * ({@code ItemMeta.getAsString()}). The skin is the profile's own, signed, read from CraftBukkit's
 * player, whose method keeps its name on every version, or else rebuilt unsigned from its address.
 *
 * <p>The methods newer than the API the plugin is compiled against are looked up once, by name.
 */
final class SpigotData implements GameData {
    private static final @Nullable Method ENTITY_TEXT = method(Entity.class, "getAsString");
    private static final @Nullable Method COMPONENTS = method(ItemMeta.class, "getAsComponentString");
    private static final @Nullable Method BODY_YAW = method(org.bukkit.entity.LivingEntity.class, "getBodyYaw");

    /** Whether this Spigot gives an entity's data (1.20.6 and later). */
    static boolean sharesEntities() {
        return ENTITY_TEXT != null;
    }

    @Override
    public @Nullable Map<String, Object> entity(Entity entity) {
        if (ENTITY_TEXT == null) return null;
        try {
            Object text = ENTITY_TEXT.invoke(entity);
            return text instanceof String snbt ? SavedData.strip(Nbt.parse(snbt)) : null;
        } catch (ReflectiveOperationException | java.io.IOException | RuntimeException e) {
            return null;
        }
    }

    @Override
    public String item(ItemStack item) {
        try {
            String id = item.getType().getKey().toString();
            ItemMeta meta = item.getItemMeta();
            Map<String, Object> tag = new LinkedHashMap<>();
            tag.put("id", id);
            if (COMPONENTS != null) {
                tag.put("count", item.getAmount());
                if (meta != null) {
                    Map<String, Object> components = SavedData.components((String) COMPONENTS.invoke(meta));
                    if (!components.isEmpty()) tag.put("components", components);
                }
            } else {
                tag.put("Count", (byte) item.getAmount());
                if (meta != null) {
                    Map<String, Object> saved = Nbt.parse(meta.getAsString());
                    if (!saved.isEmpty()) tag.put("tag", saved);
                }
            }
            String text = Nbt.text(tag);
            return text.length() > SavedData.MAX_ITEM ? "" : text;
        } catch (ReflectiveOperationException | java.io.IOException | RuntimeException e) {
            return "";
        }
    }

    @Override
    public String @Nullable [] textures(Player player) {
        String[] signed = craftTextures(player);
        if (signed != null) return signed;
        PlayerTextures textures = player.getPlayerProfile().getTextures();
        URL skin = textures.getSkin();
        if (skin == null) return null;
        String model = textures.getSkinModel() == PlayerTextures.SkinModel.SLIM ? ",\"metadata\":{\"model\":\"slim\"}" : "";
        URL cape = textures.getCape();
        String json = "{\"textures\":{\"SKIN\":{\"url\":\"" + skin + "\"" + model + "}"
                + (cape != null ? ",\"CAPE\":{\"url\":\"" + cape + "\"}" : "") + "}}";
        return new String[]{Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8)), null};
    }

    /** The profile CraftBukkit's player keeps, Mojang's own class: its signed {@code textures}, or null. */
    @SuppressWarnings("unchecked")
    private static String @Nullable [] craftTextures(Player player) {
        try {
            Object profile = player.getClass().getMethod("getProfile").invoke(player);
            // A multimap of Guava's, as named by every authlib: getProperties() up to 1.21.8, then a record's properties().
            if (!(call(profile, "getProperties", "properties") instanceof Multimap<?, ?> properties)) return null;
            Collection<?> list = ((Multimap<String, ?>) properties).get("textures");
            if (list.isEmpty()) return null;
            Object property = list.iterator().next();
            return new String[]{(String) call(property, "value", "getValue"), (String) call(property, "signature", "getSignature")};
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    @Override
    public float bodyYaw(Player player) {
        if (BODY_YAW != null) {
            try {
                return (float) BODY_YAW.invoke(player);
            } catch (ReflectiveOperationException | RuntimeException e) {
                // As below.
            }
        }
        Location at = player.getLocation();
        return at.getYaw();
    }

    @Override
    public boolean stopping() {
        return false;
    }

    private static Object call(Object target, String name, String otherName) throws ReflectiveOperationException {
        try {
            return target.getClass().getMethod(name).invoke(target);
        } catch (NoSuchMethodException e) {
            return target.getClass().getMethod(otherName).invoke(target);
        }
    }

    private static @Nullable Method method(Class<?> owner, String name) {
        try {
            return owner.getMethod(name);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }
}
