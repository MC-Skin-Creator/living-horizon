package fr.clixmods.trailer.shots;

import com.google.gson.JsonObject;
import fr.clixmods.trailer.Director;
import fr.clixmods.trailer.Script;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/**
 * Makes the film's world, from the title screen, and opens it: {@code name} and {@code seed}, creative,
 * commands allowed, structures on. Answers with the data packs it was made with: the mods' own must be there.
 */
public final class NewWorld implements Script {
    @Override
    public Object run(JsonObject args) throws Exception {
        String name = args.get("name").getAsString();
        long seed = Long.parseLong(args.get("seed").getAsString());
        Minecraft game = Minecraft.getInstance();
        if (game.getLevelSource().levelExists(name)) throw new IllegalStateException("there is a world " + name + " already");
        game.execute(() -> game.createWorldOpenFlows().createFreshLevel(name,
                new LevelSettings(name, GameType.CREATIVE, LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT),
                new WorldOptions(seed, true, false), WorldPresets::createNormalWorldDimensions, game.gui.screen()));
        long until = System.nanoTime() + 300_000_000_000L;
        while (game.level == null || game.player == null || game.gui.screen() != null) {
            if (System.nanoTime() > until) throw new IllegalStateException("the world did not open");
            Thread.sleep(500);
        }
        return Director.server(server -> {
            JsonObject out = new JsonObject();
            out.addProperty("seed", server.overworld().getSeed());
            out.addProperty("packs", String.join(", ", server.getWorldData().getDataConfiguration().dataPacks().getEnabled()));
            return out;
        });
    }
}
