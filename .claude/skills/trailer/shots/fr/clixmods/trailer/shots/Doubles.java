package fr.clixmods.trailer.shots;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.trailer.Director;
import fr.clixmods.trailer.Script;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.UUID;

/**
 * Every figure of one kind there is to draw, wherever it comes from: the copies shown, whether the
 * memory still holds each, the real mobs it knows of, and those of the client's world. To find out
 * why one mob is on the picture twice.
 */
public final class Doubles implements Script {
    @Override
    public Object run(JsonObject a) throws Exception {
        String type = a.get("type").getAsString();
        return Director.client(minecraft -> {
            MobMemory memory = FarPlayerTracker.get().mobs();
            Map<?, ?> held = (Map<?, ?>) read(MobMemory.class, "mobs", memory);
            JsonArray out = new JsonArray();
            int row = 0;
            for (MobMemory.Remembered mob : memory.shown()) {
                Entity copy = mob.puppet();
                if (mob.type().endsWith(":" + type)) {
                    JsonObject one = line("copy", mob.id(), copy);
                    one.addProperty("row", row);
                    one.addProperty("held", held.get(mob.id()) == mob);
                    one.addProperty("said", String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f", mob.x(), mob.y(), mob.z()));
                    for (String name : new String[]{"gone", "simulated", "fromPack", "row", "snapshotIn", "chosenIn", "tookOver", "frozen"}) {
                        try {
                            one.addProperty(name.equals("row") ? "itsRow" : name, String.valueOf(read(MobMemory.Remembered.class, name, mob)));
                        } catch (IllegalStateException missing) {
                            one.addProperty(name, "?");
                        }
                    }
                    out.add(one);
                }
                row++;
            }
            for (Entity live : memory.live()) if (is(live, type)) out.add(line("live", live.getUUID(), live));
            for (Entity here : minecraft.level.entitiesForRendering()) if (is(here, type)) out.add(line("world", here.getUUID(), here));
            return out;
        });
    }

    private static boolean is(Entity entity, String type) {
        return EntityType.getKey(entity.getType()).getPath().equals(type);
    }

    private static JsonObject line(String from, UUID id, Entity entity) {
        JsonObject one = new JsonObject();
        one.addProperty("from", from);
        one.addProperty("id", id.toString().substring(0, 8));
        one.addProperty("at", entity == null ? "none" : String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f", entity.getX(), entity.getY(), entity.getZ()));
        return one;
    }

    private static Object read(Class<?> of, String name, Object from) {
        try {
            Field field = of.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(from);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("no " + name, e);
        }
    }
}
