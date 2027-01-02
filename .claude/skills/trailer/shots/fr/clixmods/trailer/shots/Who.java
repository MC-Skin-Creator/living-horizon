package fr.clixmods.trailer.shots;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.trailer.Director;
import fr.clixmods.trailer.Script;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

/**
 * Whom the mod shows, and where: to frame a shot on one of them. {@code type} for one kind only,
 * {@code x0 z0 x1 z1} for a part of the land only.
 */
public final class Who implements Script {
    @Override
    public Object run(JsonObject a) throws Exception {
        String type = a.has("type") ? a.get("type").getAsString() : null;
        return Director.client(minecraft -> {
            JsonArray out = new JsonArray();
            for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) {
                Entity copy = mob.puppet();
                if (copy == null) continue;
                String kind = EntityType.getKey(copy.getType()).getPath();
                if (type != null && !type.equals(kind)) continue;
                if (a.has("x0") && (copy.getX() < a.get("x0").getAsDouble() || copy.getX() > a.get("x1").getAsDouble()
                        || copy.getZ() < a.get("z0").getAsDouble() || copy.getZ() > a.get("z1").getAsDouble())) continue;
                JsonArray one = new JsonArray();
                one.add(mob.id().toString());
                one.add(kind);
                for (double v : new double[]{copy.getX(), copy.getY(), copy.getZ()}) one.add(Math.round(v * 100) / 100.0);
                out.add(one);
            }
            return out;
        });
    }
}
