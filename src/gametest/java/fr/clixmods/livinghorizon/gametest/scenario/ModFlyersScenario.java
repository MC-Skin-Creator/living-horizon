package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Another mod's flying mobs left behind in the air (issues #101 to #103: Alex's Mobs, Alex's Caves,
 * Ice and Fire), whose models spread their wings by a {@code flyProgress} their tick moves:
 * {@code LH_FLYERS=alexsmobs:crow,alexscaves:vesper run.sh modflyers --with alexs-mobs-continued,codxlib}.
 * Without {@code LH_FLYERS} it checks nothing.
 *
 * <p>Each is summoned in flight, 15 blocks up, past where the game draws it; then the player goes
 * away. Each copy of one that flew must keep flying: wings spread as its live mob had them, in the
 * air, moving.
 */
public final class ModFlyersScenario implements Scenario {
    @Override
    public String name() {
        return "modflyers";
    }

    @Override
    public void run(ClientGameTestContext context) {
        String env = System.getenv("LH_FLYERS");
        if (env == null || env.isBlank()) {
            Scene.log("modflyers: LH_FLYERS not set, nothing to check");
            return;
        }
        List<String> kinds = Arrays.asList(env.split(","));
        context.runOnClient(minecraft -> {
            minecraft.options.entityDistanceScaling().set(0.5);
            // Past it, the server no longer moves them, and their copies fly their own way.
            minecraft.options.simulationDistance().set(5);
            minecraft.options.fov().set(40);
        });
        List<String> failures = new ArrayList<>();
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.configure(context, config -> {
                config.hideOccludedMobs = false;
                config.onlyOverTerrain = false;
                config.impostors = Simplification.OFF;
                config.animationMinPixels = 0;
                for (String kind : kinds) if (!config.mobTypes.contains(kind)) config.mobTypes.add(kind);
            });
            for (int i = 0; i < kinds.size(); i++) {
                // Held in the air, flying: the mods' tick spreads the wings of the live one.
                Scene.command(world, "summon " + kinds.get(i) + " " + ((i - kinds.size() / 2.0) * 6)
                        + " ~15 60 {Flying:1b,NoAI:1b,NoGravity:1b,PersistenceRequired:1b}");
            }
            context.waitTicks(60);
            double ground = context.computeOnClient(minecraft -> minecraft.player.getY());
            Map<String, Float> live = new HashMap<>();
            context.runOnClient(minecraft -> {
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    String kind = EntityType.getKey(entity.getType()).toString();
                    Float progress = progress(entity);
                    if (!kinds.contains(kind) || progress == null) continue;
                    live.merge(kind, progress, Math::max);
                    Scene.log("modflyers live " + kind + " " + Math.round(entity.getY() - ground) + " blocks up, flyProgress " + progress);
                }
            });
            Scene.screenshot(context, this, "live");
            // Walked back a few blocks at a time, as in modmobs, then away.
            for (int z = 48; z >= 20; z -= 4) {
                Scene.command(world, "tp @a 0 ~ " + z + " 0 0");
                context.waitTicks(10);
            }
            Scene.command(world, "tp @a 0 ~ -80 0 0");
            context.waitTicks(300);
            Map<Entity, double[]> first = new IdentityHashMap<>();
            Map<String, Integer> flying = new HashMap<>(), copies = new HashMap<>(), moved = new HashMap<>();
            for (int sample = 0; sample < 2; sample++) {
                context.runOnClient(minecraft -> {
                    MobMemory memory = FarPlayerTracker.get().mobs();
                    for (MobMemory.Remembered mob : memory.shown()) {
                        if (!kinds.contains(mob.type()) || !(mob.puppet() instanceof LivingEntity copy)) continue;
                        memory.catchUp(mob);
                        Float progress = progress(copy);
                        double up = copy.getY() - ground;
                        double[] was = first.putIfAbsent(copy, new double[] {copy.getX(), copy.getY(), copy.getZ()});
                        if (was == null) {
                            copies.merge(mob.type(), 1, Integer::sum);
                            if (progress != null && progress > 0 && up > 2) flying.merge(mob.type(), 1, Integer::sum);
                            Scene.log("modflyers copy " + mob.type() + " " + String.format("%.1f", up) + " blocks up, flyProgress " + progress);
                        } else if (Math.abs(copy.getX() - was[0]) + Math.abs(copy.getZ() - was[2]) > 1) {
                            moved.merge(mob.type(), 1, Integer::sum);
                        }
                    }
                });
                context.waitTicks(40);
            }
            Scene.screenshot(context, this, "remembered");
            for (String kind : kinds) {
                Float flew = live.get(kind);
                Scene.log("modflyers " + kind + ": live flyProgress " + flew + ", copies " + copies.getOrDefault(kind, 0)
                        + ", flying " + flying.getOrDefault(kind, 0) + ", moving " + moved.getOrDefault(kind, 0));
                if (flew == null || flew <= 0) continue;
                if (copies.getOrDefault(kind, 0) == 0) failures.add("No copy of " + kind + " was remembered");
                else if (flying.getOrDefault(kind, 0) == 0) failures.add("The copy of " + kind + " left in the air folds its wings");
                else if (moved.getOrDefault(kind, 0) == 0) failures.add("The copy of " + kind + " left in the air hangs still");
            }
        }
        if (!failures.isEmpty()) throw new AssertionError(String.join("; ", failures));
    }

    /** Its {@code flyProgress}, public or not; null for a mob without one. */
    private static @Nullable Float progress(Entity mob) {
        for (Class<?> type = mob.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField("flyProgress");
                field.setAccessible(true);
                return field.getFloat(mob);
            } catch (NoSuchFieldException next) {
                // Declared higher up.
            } catch (ReflectiveOperationException | RuntimeException error) {
                return null;
            }
        }
        return null;
    }
}
