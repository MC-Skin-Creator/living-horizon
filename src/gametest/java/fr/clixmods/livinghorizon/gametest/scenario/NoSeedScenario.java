package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.ServerConfig;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorldSource;
import fr.clixmods.livinghorizon.debug.DebugMarks;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.Foresight;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.livinghorizon.track.SeedDraws;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Mobs guessed on a server that shares no seed: from the biomes and the ground a far-terrain mod
 * recorded. A flat world played as if its server had not the mod, under a far terrain made up here:
 * plains to the east, snow to the west, a road along the way, nothing past 400 blocks. Each side
 * must get its own biome's mobs, none on the road nor where nothing is recorded, and <i>Guess
 * Nearby Mobs</i> must end. Once the seed is known they all go: the seed is the first choice.
 *
 * <p>With Distant Horizons ({@code --with distanthorizons}), its own terrain is read instead, in a
 * world of the usual terrain: some must be guessed there, on the ground it recorded.
 */
public final class NoSeedScenario implements Scenario {
    /** Where the recorded land ends, and the road along z in the middle of the plains. */
    private static final int EDGE = 400, ROAD_FROM = 160, ROAD_TO = 200;

    @Override
    public String name() {
        return "noseed";
    }

    @Override
    public void run(ClientGameTestContext context) {
        boolean real = context.computeOnClient(minecraft -> FarWorld.present());
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(4));
        Scene.configure(context, config -> {
            config.seedMobs = true;
            config.onlyOverTerrain = false;
            config.hideOccludedMobs = false;
            config.mobMaxDistance = 640;
        });
        Foresight.seedless = true;
        FarWorldSource before = real ? null : replaceSource(new MadeUp());
        // The server in this game shares nothing of its mobs either: all that is guessed is this client's.
        Path settings = Platform.configDir().resolve(ServerConfig.FILE);
        String kept = write(settings, "{\"shareMobs\": false}");
        try (TestSingleplayerContext world = real ? usualTerrain(context) : Scene.flatWorld(context)) {
            if (real) recordedByTheMod(context, world);
            else madeUp(context);
        } finally {
            Foresight.seedless = false;
            write(settings, kept);
            if (!real) replaceSource(before);
        }
    }

    /**
     * A world of the usual terrain, where Distant Horizons records what the player sees and generates
     * nothing by itself: on a server it cannot, and here it kept its own reads waiting for minutes.
     */
    private static TestSingleplayerContext usualTerrain(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(8));
        distantHorizons(context, "worldGenerator", "both.IDhApiWorldGenerationConfig", "enableDistantWorldGeneration", false);
        // Without a graphics card its few threads all wait for its terrain to be uploaded, and no read is answered.
        distantHorizons(context, "graphics", "client.IDhApiGraphicsConfig", "chunkRenderDistance", 32);
        distantHorizons(context, "multiThreading", "client.IDhApiMultiThreadingConfig", "threadCount", 16);
        return context.worldBuilder().setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("living horizon")).create();
    }

    /** One of Distant Horizons' settings, through its API: this game's only. */
    private static void distantHorizons(ClientGameTestContext context, String group, String type, String setting, Object to) {
        context.runOnClient(minecraft -> {
            String api = "com.seibel.distanthorizons.api.";
            try {
                Object configs = Class.forName(api + "DhApi$Delayed").getField("configs").get(null);
                Object found = Class.forName(api + "interfaces.config.IDhApiConfig").getMethod(group).invoke(configs);
                Object value = Class.forName(api + "interfaces.config." + type).getMethod(setting).invoke(found);
                Class.forName(api + "interfaces.config.IDhApiConfigValue").getMethod("setValue", Object.class).invoke(value, to);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError("Distant Horizons' " + setting + ": " + e, e);
            }
        });
    }

    private void madeUp(ClientGameTestContext context) {
        // The ten seconds a server has to share its seed, then a few to guess.
        context.waitTicks(400);
        List<MobMemory.Remembered> shown = guessed(context);
        Map<String, Long> east = kinds(shown, true), west = kinds(shown, false);
        Scene.log("noseed guessed " + shown.size() + " mobs, on the plains " + east + ", on the snow " + west);
        if (!east.containsKey("minecraft:cow") || !east.containsKey("minecraft:sheep")) throw new AssertionError("no cow or sheep on the plains: " + east);
        if (west.isEmpty() || !List.of("minecraft:rabbit", "minecraft:polar_bear").containsAll(west.keySet())) {
            throw new AssertionError("not the mobs of a snowy plain: " + west);
        }
        for (MobMemory.Remembered mob : shown) {
            // A wandering copy may be a few blocks off by now.
            if (mob.x() > ROAD_FROM + 12 && mob.x() < ROAD_TO - 12) throw new AssertionError(mob.type() + " on the road, at " + mob.x());
            if (Math.max(Math.abs(mob.x()), Math.abs(mob.z())) > EDGE + 12) {
                throw new AssertionError(mob.type() + " where nothing is recorded, at " + mob.x() + ", " + mob.z());
            }
        }
        Scene.screenshot(context, this, "guessed");

        context.runOnClient(minecraft -> FarPlayerTracker.get().mobs().foresight().start(minecraft, 256));
        for (int waited = 0; context.computeOnClient(minecraft -> FarPlayerTracker.get().mobs().foresight().scanning()); waited += 10) {
            if (waited > 600) throw new AssertionError("Guess Nearby Mobs never ended");
            context.waitTicks(10);
        }
        Scene.log("noseed Guess Nearby Mobs done");

        Foresight.seedless = false;
        context.waitTicks(60);
        int left = guessed(context).size();
        if (left > 0) throw new AssertionError(left + " mobs guessed without the seed still there once it is known");
        Scene.log("noseed the seed known: none left");
    }

    /** Writes the server's settings, and hands back what they were: null for no file, which null leaves too. */
    private static @Nullable String write(Path settings, @Nullable String text) {
        try {
            String before = Files.exists(settings) ? Files.readString(settings) : null;
            if (text == null) Files.deleteIfExists(settings);
            else Files.writeString(settings, text);
            return before;
        } catch (IOException e) {
            throw new AssertionError("could not change " + settings, e);
        }
    }

    private void recordedByTheMod(ClientGameTestContext context, TestSingleplayerContext world) {
        // What it recorded as the player went by, as on a server: seen again from outside, over the trees.
        Scene.command(world, "gamemode spectator @a");
        Scene.command(world, "tp @a ~ 130 ~ 0 15");
        context.waitTicks(300);
        Scene.command(world, "execute as @a at @s run tp @s ~ 100 ~-230 0 8");
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(3));
        List<MobMemory.Remembered> shown = List.of();
        for (int round = 0; round < 12 && shown.size() < 30; round++) {
            context.waitTicks(200);
            shown = guessed(context);
            Scene.log("noseed after " + (round + 1) * 10 + " s, over " + context.computeOnClient(minecraft -> FarWorld.status() + " " + FarWorld.details())
                    + ": " + shown.size() + " guessed " + shown.stream().collect(Collectors.groupingBy(MobMemory.Remembered::type, TreeMap::new, Collectors.counting())));
        }
        if (shown.isEmpty()) throw new AssertionError("nothing guessed from the terrain recorded");
        // The largest group on dry land, from just past the chunks held; then without them, to compare.
        List<MobMemory.Remembered> all = shown;
        MobMemory.Remembered middle = shown.stream().filter(mob -> mob.y() > 64)
                .max(Comparator.comparingLong(mob -> all.stream().filter(other -> near(mob, other)).count())).orElse(shown.get(0));
        Scene.log("noseed looks at " + shown.stream().filter(mob -> near(middle, mob)).map(MobMemory.Remembered::type).toList());
        Scene.command(world, String.format(Locale.ROOT, "tp @a %.1f %.1f %.1f 0 20", middle.x(), middle.y() + 47, middle.z() - 130));
        context.runOnClient(minecraft -> minecraft.options.fov().set(30));
        Scene.configure(context, config -> config.debugBoxes = true);
        context.waitTicks(100);
        // Chosen is not drawn: the mark says what the frame did with each.
        int drawn = context.computeOnClient(minecraft -> DebugMarks.count(DebugMarks.Mark.FORESEEN));
        Scene.log("noseed draws " + drawn + " guessed mobs over Distant Horizons' terrain");
        if (drawn == 0) throw new AssertionError("none of the guessed mobs is drawn");
        // This looks at which mobs are guessed; what hides behind its hills is dhhill's.
        Scene.configure(context, config -> {
            config.debugBoxes = false;
            config.depthOcclusion = false;
        });
        context.waitTicks(20);
        Scene.screenshot(context, this, "recorded");
        Scene.configure(context, config -> config.seedMobs = false);
        context.waitTicks(40);
        Scene.screenshot(context, this, "recorded-none");
    }

    private static boolean near(MobMemory.Remembered mob, MobMemory.Remembered other) {
        return Math.hypot(mob.x() - other.x(), mob.z() - other.z()) < 16;
    }

    private static List<MobMemory.Remembered> guessed(ClientGameTestContext context) {
        return context.computeOnClient(minecraft -> FarPlayerTracker.get().mobs().shown().stream()
                .filter(mob -> SeedDraws.foreseen(mob.id())).toList());
    }

    private static Map<String, Long> kinds(List<MobMemory.Remembered> mobs, boolean east) {
        return mobs.stream().filter(mob -> mob.x() > 0 == east && Math.abs(mob.x()) > 16)
                .collect(Collectors.groupingBy(MobMemory.Remembered::type, TreeMap::new, Collectors.counting()));
    }

    /** Puts a far-terrain mod of our own first in {@link FarWorld}'s list, and hands back the one it stands in for. */
    private static FarWorldSource replaceSource(FarWorldSource source) {
        try {
            Field sources = FarWorld.class.getDeclaredField("SOURCES");
            sources.setAccessible(true);
            FarWorldSource[] list = (FarWorldSource[]) sources.get(null);
            FarWorldSource before = list[0];
            list[0] = source;
            return before;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("FarWorld.SOURCES: " + e, e);
        }
    }

    /** The flat world's height everywhere. */
    private static final class MadeUp implements FarWorldSource {
        @Override
        public String name() {
            return "made up";
        }

        @Override
        public boolean loaded() {
            return true;
        }

        @Override
        public boolean available() {
            return true;
        }

        @Override
        public @Nullable String failure() {
            return null;
        }

        @Override
        public void clear() {
        }

        @Override
        public Object open() {
            return this;
        }

        @Override
        public FarWorld.@Nullable Surface column(Object world, int x, int z) {
            if (Math.max(Math.abs(x), Math.abs(z)) > EDGE) return null;
            boolean road = x >= ROAD_FROM && x < ROAD_TO;
            return new FarWorld.Surface(-61, x < 0 ? "minecraft:snowy_plains" : "minecraft:plains", false,
                    (road ? Blocks.STONE_BRICKS : Blocks.GRASS_BLOCK).defaultBlockState());
        }

        @Override
        public double firstHit(Object world, double ax, double ay, double az, double dx, double dy, double dz, double from, double to) {
            return Double.NaN;
        }

        @Override
        public void fail(Throwable e) {
            throw new AssertionError("the made up terrain failed", e);
        }
    }
}
