package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.gametest.Scene;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** {@link HillScenario} with Distant Horizons (`--sodium --with distanthorizons`). */
public final class DhHillScenario extends HillScenario {
    public DhHillScenario() {
        super("dhhill", "distanthorizons", "Distant Horizons", true);
    }

    /** It keeps the ground it first read there: it is handed the hill's chunks again. */
    @Override
    void handOver(ClientGameTestContext context, TestSingleplayerContext world) {
        int read = world.getServer().computeOnServer(server -> readAgain(server.overworld()));
        Scene.log("dhhill: " + read + " chunks of the hill handed to Distant Horizons");
    }

    /** The hill's chunks given to Distant Horizons through its API; how many it took. */
    private static int readAgain(ServerLevel level) {
        String api = "com.seibel.distanthorizons.api.", world = api + "interfaces.world.";
        try {
            Object proxy = Class.forName(api + "DhApi$Delayed").getField("worldProxy").get(null);
            Object terrain = Class.forName(api + "DhApi$Delayed").getField("terrainRepo").get(null);
            Method give = Class.forName(api + "interfaces.data.IDhApiTerrainDataRepo")
                    .getMethod("overwriteChunkDataAsync", Class.forName(world + "IDhApiLevelWrapper"), Object[].class);
            Method unwrap = Class.forName(api + "interfaces.IDhApiUnsafeWrapper").getMethod("getWrappedMcObject");
            Field success = Class.forName(api + "objects.DhApiResult").getField("success");
            Iterable<?> levels = (Iterable<?>) Class.forName(world + "IDhApiWorldProxy").getMethod("getAllLoadedLevelWrappers").invoke(proxy);
            int read = 0;
            for (Object wrapper : levels) {
                if (unwrap.invoke(wrapper) != level) continue;
                for (int x = -4; x <= 3; x++) {
                    for (int z = 5; z <= 7; z++) {
                        Object result = give.invoke(terrain, wrapper, new Object[]{level.getChunk(x, z), level});
                        if (success.getBoolean(result)) read++;
                    }
                }
            }
            return read;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("could not hand the hill to Distant Horizons", e);
        }
    }
}
