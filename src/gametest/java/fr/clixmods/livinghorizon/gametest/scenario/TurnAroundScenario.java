package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Turning to a herd left as copies behind the player: copies found outside the view are left
 * untested for a few frames, until the camera has turned enough to show them. Every copy on the
 * screen, there for a whole tick, must have been drawn in it: once the camera turns at once, then
 * thirty degrees a tick, both ways. A game test draws a few frames a tick: a copy held out for
 * sixteen frames whatever the turn is caught as the screen sweeps over it.
 */
public final class TurnAroundScenario implements Scenario {
    @Override
    public String name() {
        return "turnaround";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(8));
        Scene.configure(context, config -> {
            config.hideOccludedMobs = false;
            config.onlyOverTerrain = false;
        });
        Watch watch = new Watch();
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            int i = 0;
            for (int x = -120; x <= 120; x += 12) {
                for (int z = -120; z <= 120; z += 12) {
                    Scene.command(world, "summon " + (i++ % 2 == 0 ? "cow" : "sheep") + " " + x + " -60 " + z + " {NoAI:1b}");
                }
            }
            context.waitTicks(60);
            // Away from them, facing them: copies 180 to 420 blocks ahead, the player held in the air.
            Scene.command(world, "gamemode spectator @p");
            Scene.command(world, "tp @a 0 -40 -300 0 10");
            context.waitTicks(300);
            int steady = context.computeOnClient(m -> fr.clixmods.livinghorizon.Stats.drawn());
            Scene.log("turnaround remembered " + context.computeOnClient(m -> FarPlayerTracker.get().mobs().shown().size())
                    + ", drawn facing them " + steady);
            // Turned away from them for a while, then round at once.
            Scene.command(world, "tp @a 0 -40 -300 180 10");
            context.waitTicks(60);
            Scene.command(world, "tp @a 0 -40 -300 0 10");
            for (int t = 0; t < 10; t++) {
                context.waitTicks(1);
                context.runOnClient(watch::look);
            }
            // Round again, thirty degrees a tick, one way then the other.
            for (int way : new int[]{1, -1}) {
                Scene.command(world, "tp @a 0 -40 -300 180 10");
                context.waitTicks(60);
                watch.forget();
                for (int yaw = 180; Math.abs(yaw - 180) <= 180; yaw += 30 * way) {
                    Scene.command(world, "tp @a 0 -40 -300 " + yaw + " 10");
                    context.waitTicks(1);
                    context.runOnClient(watch::look);
                }
            }
            Scene.screenshot(context, this, "facing");
            Scene.log("turnaround checked " + watch.checked + " copies in view, missed " + watch.missed);
            if (steady == 0) throw new AssertionError("no copy drawn while facing the herd");
            if (watch.checked == 0) throw new AssertionError("no copy was in view as the camera turned");
            if (watch.missed > 0) throw new AssertionError(watch.missed + " copies in view were not drawn as the camera turned");
        }
    }

    private static final class Watch {
        /**
         * The copies in view at the last look, and when each was last drawn: those still in view
         * now were for the whole frame between, which the game tests draw once a tick.
         */
        private Map<UUID, Long> inView = new HashMap<>();
        int checked, missed;

        void forget() {
            inView = new HashMap<>();
        }

        void look(Minecraft minecraft) {
            MobMemory memory = FarPlayerTracker.get().mobs();
            var camera = minecraft.gameRenderer.getMainCamera();
            Vec3 eye = camera.position();
            Vector3fc forward = camera.forwardVector();
            // Inside the screen, a tenth of the way in from each edge.
            double up = Math.tan(Math.toRadians(minecraft.options.fov().get()) / 2) * 0.9;
            double across = up * minecraft.getWindow().getWidth() / Math.max(1, minecraft.getWindow().getHeight());
            Vec3 ahead = new Vec3(forward.x(), forward.y(), forward.z());
            Vec3 right = ahead.cross(new Vec3(0, 1, 0)).normalize();
            Vec3 top = right.cross(ahead);
            Map<UUID, Long> now = new HashMap<>();
            for (MobMemory.Remembered mob : memory.shown(minecraft.level)) {
                Entity puppet = mob.puppet();
                if (puppet == null) continue;
                Vec3 d = puppet.position().add(0, puppet.getBbHeight() / 2, 0).subtract(eye);
                double distance = d.length();
                if (distance < 100) continue;
                double depth = d.dot(ahead);
                if (depth <= 0 || Math.abs(d.dot(right)) > across * depth || Math.abs(d.dot(top)) > up * depth) continue;
                long drawn = drawnAt(mob);
                now.put(mob.id(), drawn);
                Long before = inView.get(mob.id());
                if (before == null) continue;
                checked++;
                if (drawn == before) {
                    missed++;
                    if (missed <= 5) Scene.log(String.format("turnaround: a copy %.0f blocks away in view and not drawn", distance));
                }
            }
            inView = now;
        }

        private static long drawnAt(MobMemory.Remembered mob) {
            try {
                Field field = MobMemory.Remembered.class.getDeclaredField("drawnAt");
                field.setAccessible(true);
                return field.getLong(mob);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }
}
