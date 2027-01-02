package fr.clixmods.trailer.shots;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.trailer.Director;
import fr.clixmods.trailer.Script;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.lang.reflect.Field;
import java.util.Locale;
import java.util.Set;

/**
 * Every figure of a kind this client may draw, to find one drawn twice: {@code type} (a ghast). For each,
 * whether it is a copy of the mod's, a real one the mod knows of, or one the game's level holds; the number
 * tells two objects of one mob apart.
 */
public final class Doubles implements Script {
    @Override
    public Object run(JsonObject a) throws Exception {
        String type = a.get("type").getAsString();
        JsonObject out = new JsonObject();
        out.add("client", Director.client(minecraft -> list(minecraft, type)));
        out.add("server", Director.server(server -> sent(server, type)));
        return out;
    }

    /** To whom the server sends each of them, and from how far. */
    private static JsonArray sent(MinecraftServer server, String type) {
        JsonArray out = new JsonArray();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ChunkMap map = player.level().getChunkSource().chunkMap;
            for (Object tracked : ((Int2ObjectMap<?>) read(map, "entityMap")).values()) {
                Entity entity = (Entity) read(tracked, "entity");
                if (!is(entity, type)) continue;
                JsonObject one = new JsonObject();
                one.addProperty("id", entity.getStringUUID().substring(0, 8));
                one.addProperty("at", String.format(Locale.ROOT, "%.1f %.1f %.1f", entity.getX(), entity.getY(), entity.getZ()));
                one.addProperty("away", Math.round(entity.position().distanceTo(player.position())));
                one.addProperty("range", String.valueOf(read(tracked, "range")));
                one.addProperty("seenBy", ((Set<?>) read(tracked, "seenBy")).size());
                one.addProperty("chunkSent", map.isChunkTracked(player, entity.chunkPosition().x(), entity.chunkPosition().z()));
                out.add(one);
            }
        }
        return out;
    }

    private static Object read(Object from, String name) {
        try {
            Field field = from.getClass().getDeclaredField(name);
            field.setAccessible(true);
            return field.get(from);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("the game's tracker changed", e);
        }
    }

    static JsonArray list(Minecraft minecraft, String type) {
        MobMemory memory = FarPlayerTracker.get().mobs();
        JsonArray out = new JsonArray();
        for (MobMemory.Remembered mob : memory.shown()) {
            if (mob.type().endsWith(":" + type)) out.add(line("copy", mob.id().toString(), mob.puppet(), minecraft));
        }
        for (Entity live : memory.live()) if (is(live, type)) out.add(line("live", live.getStringUUID(), live, minecraft));
        for (Entity here : minecraft.level.entitiesForRendering()) if (is(here, type)) out.add(line("world", here.getStringUUID(), here, minecraft));
        return out;
    }

    private static boolean is(Entity entity, String type) {
        return EntityType.getKey(entity.getType()).getPath().equals(type);
    }

    private static JsonObject line(String from, String id, Entity entity, Minecraft minecraft) {
        JsonObject one = new JsonObject();
        one.addProperty("from", from);
        one.addProperty("id", id.substring(0, 8));
        if (entity == null) return one;
        one.addProperty("object", Integer.toHexString(System.identityHashCode(entity)));
        one.addProperty("at", String.format(Locale.ROOT, "%.1f %.1f %.1f", entity.getX(), entity.getY(), entity.getZ()));
        one.addProperty("away", Math.round(entity.position().distanceTo(minecraft.gameRenderer.mainCamera().position())));
        one.addProperty("chunk", minecraft.level.getChunkSource().hasChunk(entity.getBlockX() >> 4, entity.getBlockZ() >> 4));
        one.addProperty("removed", entity.isRemoved());
        return one;
    }
}
