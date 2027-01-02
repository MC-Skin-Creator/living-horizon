package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.GhostRenderer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * A mob the server still sends, which the mod draws in the game's place, turns its head and its
 * body smoothly: past the game's entity distance, then inside it and past Simplification Distance,
 * where the game leaves it to the mod as a picture.
 *
 * <p>Entity Culling skips the tick of every entity the game did not draw, and its shorter tick
 * turns the head without moving its angle of the tick before, and never the body: the head swung
 * between an old angle and the new one every tick (issue #184), and a picture kept facing where
 * its mob had faced. Run with Entity Culling ({@code --with entityculling}) to check that case;
 * without it the mob turns as it always did.
 */
public final class HeadTurnScenario implements Scenario {
    private static final float[] TURNS = {90, 200, 300};
    /** Blocks from the player. At half the entity distance the game stops drawing a cow at about 51. */
    private static final int PAST_ENTITY_DISTANCE = 60;
    /** Inside the game's entity distance, past Simplification Distance (40): left to the mod as a picture. */
    private static final int SIMPLIFIED = 46;
    /** Ticks a turn is looked at, once it had the time to end. */
    private static final int WATCHED = 5;

    @Override
    public String name() {
        return "headturn";
    }

    @Override
    public void run(ClientGameTestContext context) {
        Scene.log("headturn entity culling " + FabricLoader.getInstance().isModLoaded("entityculling"));
        context.runOnClient(minecraft -> {
            minecraft.options.entityDistanceScaling().set(0.5);
            minecraft.options.fov().set(30);
        });
        Scene.configure(context, config -> config.hideOccludedMobs = false);
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.summon(world, "cow", 0, PAST_ENTITY_DISTANCE, 0);
            context.waitTicks(40);
            turns(context, world, "past the entity distance", false);

            // The same cow, brought where the game would draw it: simplified, it is left to the mod.
            Scene.command(world, "execute as @e[type=cow] at @s run tp @s ~ ~ ~-" + (PAST_ENTITY_DISTANCE - SIMPLIFIED));
            context.waitFor(minecraft -> {
                LivingEntity cow = cow(minecraft);
                return cow != null && GhostRenderer.pictured(cow) && cow.shouldRender(eye(minecraft).x, eye(minecraft).y, eye(minecraft).z);
            }, 400);
            context.waitTicks(40);
            turns(context, world, "simplified inside the entity distance", true);
        }
    }

    /**
     * Turns the cow to each of {@link #TURNS} and fails when, once it had the time to turn, its head
     * still swings from tick to tick or its body has not followed. The screenshot, taken before the
     * checks, shows it after the first turn, side on: a picture that did not follow still faces away.
     *
     * @param inside whether the cow stands inside the game's entity distance, left to the mod as a picture
     */
    private void turns(ClientGameTestContext context, TestSingleplayerContext world, String where, boolean inside) {
        for (float yaw : TURNS) {
            Scene.command(world, "execute as @e[type=cow] at @s run tp @s ~ ~ ~ " + yaw + " 0");
            context.waitTicks(30);
            if (yaw == TURNS[0]) Scene.screenshot(context, this, inside ? "turned-simplified" : "turned");
            for (int tick = 0; tick < WATCHED; tick++) {
                boolean first = tick == 0;
                String wrong = context.computeOnClient(minecraft -> {
                    LivingEntity cow = cow(minecraft);
                    if (cow == null) return "The client has no cow";
                    Vec3 eye = eye(minecraft);
                    boolean game = cow.shouldRender(eye.x, eye.y, eye.z);
                    boolean pictured = GhostRenderer.pictured(cow);
                    float head = Math.abs(Mth.wrapDegrees(cow.yHeadRot - cow.yHeadRotO));
                    float body = Math.abs(Mth.wrapDegrees(cow.yBodyRot - yaw));
                    if (first) {
                        Scene.log("headturn " + where + ", " + yaw + ": head " + cow.yHeadRot + ", the tick before "
                                + cow.yHeadRotO + ", body " + cow.yBodyRot + ", "
                                + Math.round(Math.sqrt(cow.distanceToSqr(minecraft.player))) + " blocks away, "
                                + (game ? "inside" : "past") + " the game's entity distance, "
                                + (pictured ? "a picture" : "a model"));
                    }
                    if (game != inside) {
                        return "The cow " + where + " is " + (game ? "inside" : "past") + " the game's entity distance";
                    }
                    if (inside && !pictured) return "The cow " + where + " is not a picture: the game draws it, not the mod";
                    if (head > 1) {
                        return "The head of a cow " + where + " swings " + head + " degrees every tick after turning to " + yaw;
                    }
                    if (body > 2) {
                        return "The body of a cow " + where + " is " + body + " degrees from " + yaw + " after turning to it";
                    }
                    return null;
                });
                if (wrong != null) throw new AssertionError(wrong);
                context.waitTicks(1);
            }
        }
    }

    private static Vec3 eye(Minecraft minecraft) {
        return minecraft.gameRenderer.getMainCamera().position();
    }

    private static LivingEntity cow(Minecraft minecraft) {
        if (minecraft.level == null) return null;
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (entity.getType() == EntityType.COW && entity instanceof LivingEntity cow) return cow;
        }
        return null;
    }
}
