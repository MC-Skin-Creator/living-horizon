package fr.clixmods.trailer.shots;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.clixmods.trailer.Director;
import fr.clixmods.trailer.Script;

/**
 * Puts the cast in the world, once for all its shots: {@code groups}, as {@link Cast#place} takes them,
 * after the {@code commands} that build what they stand on. They stay from one start of the game to the next.
 */
public final class Populate implements Script {
    @Override
    public Object run(JsonObject a) throws Exception {
        String dimension = a.has("dimension") ? a.get("dimension").getAsString() : "overworld";
        JsonObject placed = new JsonObject();
        if (a.has("load")) placed.addProperty("chunks loaded", Cast.load(a.getAsJsonArray("load"), dimension));
        JsonArray said = new JsonArray();
        if (a.has("commands")) for (JsonElement command : a.getAsJsonArray("commands")) {
            String line = "execute in minecraft:" + dimension + " run " + command.getAsString();
            for (String answer : Director.command(line)) {
                if (answer.contains("<--[HERE]") || answer.contains("not loaded") || answer.contains("outside")) said.add(command.getAsString() + ": " + answer);
            }
        }
        for (JsonElement element : a.getAsJsonArray("groups")) {
            JsonObject group = element.getAsJsonObject();
            placed.addProperty(group.get("tag").getAsString(), Cast.place(group, dimension));
        }
        if (!said.isEmpty()) placed.add("refused", said);
        return placed;
    }
}
