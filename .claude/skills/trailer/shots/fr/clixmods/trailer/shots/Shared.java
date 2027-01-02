package fr.clixmods.trailer.shots;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.trailer.Director;
import fr.clixmods.trailer.Script;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * What this client knows of a group of the cast: {@code group}, {@code dimension}. For each mob, whether
 * the server has it, and whether the mod remembers it, has chosen to draw it and has its copy made.
 */
public final class Shared implements Script {
    @Override
    public Object run(JsonObject a) throws Exception {
        String dimension = a.get("dimension").getAsString();
        Map<String, UUID> cast = Director.server(server -> {
            ServerLevel level = Cast.level(server, dimension);
            Map<String, UUID> out = new TreeMap<>();
            for (String group : a.get("group").getAsString().split(",")) {
                List<Entity> mobs = Cast.find(level, group);
                for (int i = 0; i < mobs.size(); i++) out.put(group + "." + i, mobs.get(i).getUUID());
            }
            return out;
        });
        return Director.client(minecraft -> {
            MobMemory memory = FarPlayerTracker.get().mobs();
            JsonObject out = new JsonObject();
            out.addProperty("stats", memory.stats().toString());
            JsonArray lines = new JsonArray();
            cast.forEach((name, id) -> {
                MobMemory.Remembered known = Copies.remembered().get(id);
                boolean chosen = memory.shown().contains(known);
                boolean live = memory.live().stream().anyMatch(e -> e.getUUID().equals(id));
                lines.add(name + " " + id.toString().substring(0, 8) + (live ? " live" : "") + (known == null ? " unknown"
                        : String.format(java.util.Locale.ROOT, " known at %.0f %.0f %.0f%s%s", known.x(), known.y(), known.z(),
                                chosen ? ", chosen" : "", known.puppet() == null ? "" : ", made")));
            });
            out.add("cast", lines);
            return out;
        });
    }
}
