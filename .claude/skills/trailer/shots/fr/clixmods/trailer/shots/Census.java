package fr.clixmods.trailer.shots;

import com.google.gson.JsonObject;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.trailer.Director;
import fr.clixmods.trailer.Script;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.entity.EntityTypeTest;

import java.util.Map;
import java.util.TreeMap;

/** How many of the cast each side of the game has in a dimension, group by group: "piglins: 50, 48 known, 45 drawn". */
public final class Census implements Script {
    @Override
    public Object run(JsonObject a) throws Exception {
        String dimension = a.get("dimension").getAsString();
        Map<String, java.util.List<java.util.UUID>> cast = Director.server(server -> {
            ServerLevel level = Cast.level(server, dimension);
            Map<String, java.util.List<java.util.UUID>> out = new TreeMap<>();
            for (Entity e : level.getEntities(EntityTypeTest.forClass(Entity.class), e -> !e.isRemoved() && e.entityTags().contains("lh"))) {
                String group = e.entityTags().stream().filter(tag -> tag.startsWith("lh.") && tag.indexOf('.', 3) < 0).findFirst().orElse("?");
                out.computeIfAbsent(group + " " + e.getType().toShortString(), k -> new java.util.ArrayList<>()).add(e.getUUID());
            }
            return out;
        });
        return Director.client(minecraft -> {
            java.util.Set<java.util.UUID> live = new java.util.HashSet<>(), shown = new java.util.HashSet<>();
            for (Entity e : FarPlayerTracker.get().mobs().live()) live.add(e.getUUID());
            for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) shown.add(mob.id());
            StringBuilder out = new StringBuilder();
            cast.forEach((group, ids) -> out.append(group).append(": ").append(ids.size()).append(", ")
                    .append(ids.stream().filter(id -> live.contains(id) || Copies.remembered().containsKey(id)).count()).append(" known, ")
                    .append(ids.stream().filter(id -> live.contains(id) || shown.contains(id)).count()).append(" drawn; "));
            return out.toString();
        });
    }
}
