package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.Vanishing;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorKey;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * How a distant mob goes ({@link Vanishing}): the same row, near and far, filmed a frame per tick as it
 * vanishes in each effect, the game's puff of smoke and nothing at all included.
 */
public final class VanishScenario implements Scenario {
    private static final String[] MOBS = {"cow", "villager", "sheep", "creeper", "horse"};
    /** Ticks filmed, the first two with the mobs whole. */
    private static final int BEFORE = 2, TICKS = 14, AFTER = 4;

    private record Pass(String name, double distance, double spacing, int fov) {
    }

    private static final Pass[] PASSES = {new Pass("near", 24, 2.6, 50), new Pass("far", 70, 5, 50)};
    private static final String[] WAYS = {"none", "smoke", "fade", "dither", "pixels", "rise", "embers", "shrink"};

    /** Films this pass alone when set: near or far. */
    private static final String ONLY = System.getenv("LH_VANISH");

    @Override
    public String name() {
        return "vanish";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            minecraft.options.entityDistanceScaling().set(5.0);
            minecraft.options.simulationDistance().set(12);
            Scene.hideGui(minecraft, true);
        });
        Scene.configure(context, config -> {
            config.picturesIn(Simplification.OCTAHEDRAL);
            // The game's own mobs alone, drawn as pictures: no copy of one gone may come back in the film.
            config.distantMobs = false;
            config.distantEntities = false;
            config.debugAllPictured = true;
            config.hideOccludedMobs = false;
            config.onlyOverTerrain = false;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            double ground = context.computeOnClient(minecraft -> minecraft.player.getY());
            for (int tree = -4; tree <= 4; tree++) {
                Scene.command(world, String.format(Locale.ROOT, "place feature minecraft:oak %d %d %d", tree * 11 + 4, (int) ground, 88 + Math.floorMod(tree * 7, 11)));
            }
            for (Pass pass : PASSES) {
                if (ONLY != null && !ONLY.equals(pass.name)) continue;
                context.runOnClient(minecraft -> minecraft.options.fov().set(pass.fov));
                Scene.command(world, String.format(Locale.ROOT, "tp @p 0.5 %.2f 0.5 0 %.1f", ground,
                        Math.toDegrees(Math.atan2(0.9, pass.distance))));
                for (String way : WAYS) film(context, world, pass, way, ground);
            }
            died(context, world);
            context.runOnClient(minecraft -> Scene.hideGui(minecraft, false));
        } finally {
            Vanishing.held = -1;
            Vanishing.effect = Vanishing.Effect.NONE;
        }
    }

    private void film(ClientGameTestContext context, TestSingleplayerContext world, Pass pass, String way, double ground) {
        for (int i = 0; i < MOBS.length; i++) {
            Scene.command(world, String.format(Locale.ROOT, "summon %s %.2f %.2f %.2f {NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[%df,0f]}",
                    MOBS[i], 0.5 + (i - (MOBS.length - 1) / 2.0) * pass.spacing, ground, 0.5 + pass.distance, 130 + i * 25));
        }
        context.waitTicks(20);
        context.runOnClient(minecraft -> {
            for (Entity entity : minecraft.level.entitiesForRendering()) {
                if (entity instanceof LivingEntity && entity != minecraft.player) ImpostorAtlas.request(ImpostorKey.of(entity), entity);
            }
        });
        context.waitTicks(80);
        for (int tick = 0; tick < BEFORE + TICKS + AFTER; tick++) {
            int now = tick;
            context.runOnClient(minecraft -> {
                Vanishing.held = 1 + now * 50_000_000L;
                Vanishing.lasts = TICKS * 50_000_000L;
                if (now != BEFORE) return;
                boolean known = false;
                for (Vanishing.Effect effect : Vanishing.Effect.values()) known |= effect.name().equalsIgnoreCase(way);
                Vanishing.effect = known ? Vanishing.Effect.valueOf(way.toUpperCase(Locale.ROOT)) : Vanishing.Effect.NONE;
                List<Entity> gone = new ArrayList<>();
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (entity instanceof LivingEntity && entity != minecraft.player) gone.add(entity);
                }
                Random random = new Random(7);
                for (Entity entity : gone) {
                    Vanishing.start(entity);
                    minecraft.level.removeEntity(entity.getId(), Entity.RemovalReason.DISCARDED);
                    if (!way.equals("smoke")) continue;
                    for (int i = 0; i < 20; i++) {
                        minecraft.level.addAlwaysVisibleParticle(ParticleTypes.POOF, true, entity.getRandomX(1.0), entity.getRandomY(),
                                entity.getRandomZ(1.0), random.nextGaussian() * 0.02, random.nextGaussian() * 0.02, random.nextGaussian() * 0.02);
                    }
                }
                fr.clixmods.livinghorizon.track.FarPlayerTracker.get().mobs().forgetAll();
                Scene.log("vanish " + pass.name + " " + way + ": " + gone.size() + " mobs go");
            });
            context.takeScreenshot(TestScreenshotOptions.of(name() + "-" + pass.name + "-" + way + "-" + String.format("%02d", tick)).withSize(1280, 720));
            context.waitTick();
        }
        Scene.command(world, "tp @e[type=!player] 0 -200 0");
        Scene.command(world, "kill @e[type=!player]");
        context.waitTicks(30);
    }

    /** A remembered cow that dies far away, out of the player's reach, goes in the effect rather than at once. */
    private void died(ClientGameTestContext context, TestSingleplayerContext world) {
        Vanishing.effect = Vanishing.Effect.RISE;
        Vanishing.held = -1;
        Vanishing.lasts = 60_000_000_000L;
        Scene.configure(context, config -> {
            config.distantMobs = true;
            config.distantEntities = true;
            config.debugAllPictured = false;
        });
        context.runOnClient(minecraft -> minecraft.options.entityDistanceScaling().set(0.5));
        Scene.command(world, "tp @p 0.5 ~ 0.5 0 0");
        Scene.command(world, "summon cow 0.5 ~ 40 {NoAI:1b,Silent:1b,PersistenceRequired:1b}");
        context.waitTicks(80);
        Scene.command(world, "tp @p 0.5 ~ -80 0 0");
        context.waitTicks(100);
        int before = context.computeOnClient(minecraft -> Vanishing.count());
        boolean copied = context.computeOnClient(minecraft -> fr.clixmods.livinghorizon.track.FarPlayerTracker.get().mobs().shown()
                .stream().anyMatch(mob -> mob.puppet() != null && System.nanoTime() - mob.drawnAt() < 1_000_000_000L));
        Scene.log("vanish the cow's copy is drawn: " + copied);
        Scene.command(world, "kill @e[type=cow]");
        context.waitTicks(60);
        int after = context.computeOnClient(minecraft -> Vanishing.count());
        Scene.log("vanish died far away: " + before + " going before, " + after + " after");
        if (before != 0 || after != 1) throw new AssertionError("The cow that died far away did not go in the effect: " + before + ", " + after);
    }
}
