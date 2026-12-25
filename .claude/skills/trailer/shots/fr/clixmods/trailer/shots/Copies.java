package fr.clixmods.trailer.shots;

import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.trailer.Director;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.entity.EntityTypeTest;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Starts a take with every copy where the server has its mob. Off camera only: a cast just put in
 * place would otherwise walk there, at its own pace, under the camera. Once filming, the copies
 * follow their mobs as they do in any game.
 */
final class Copies {
    private static final Field X = field("x"), Y = field("y"), Z = field("z"), YAW = field("yaw"), HEAD = field("head"), MOTION = field("motion");

    private Copies() {
    }

    /** How many copies were moved by more than a hand's breadth. */
    static int jump(String dimension) throws Exception {
        Map<UUID, double[]> where = Director.server(server -> {
            Map<UUID, double[]> out = new HashMap<>();
            for (Entity e : Cast.level(server, dimension).getEntities(EntityTypeTest.forClass(Entity.class), e -> e.entityTags().contains("lh"))) {
                float body = e instanceof LivingEntity living ? living.yBodyRot : e.getYRot();
                out.put(e.getUUID(), new double[]{e.getX(), e.getY(), e.getZ(), body, e instanceof LivingEntity living ? living.yHeadRot : body});
            }
            return out;
        });
        return Director.client(minecraft -> {
            int moved = 0;
            for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) {
                double[] w = where.get(mob.id());
                if (w == null || !(mob.puppet() instanceof LivingEntity puppet)) continue;
                try {
                    Object motion = MOTION.get(mob);
                    if (motion == null) continue;
                    if (puppet.distanceToSqr(w[0], w[1], w[2]) < 0.01) continue;
                    X.setDouble(mob, w[0]);
                    Y.setDouble(mob, w[1]);
                    Z.setDouble(mob, w[2]);
                    YAW.setFloat(mob, (float) w[3]);
                    HEAD.setFloat(mob, (float) w[4]);
                    Method jump = motion.getClass().getDeclaredMethod("jump", LivingEntity.class, MobMemory.Remembered.class);
                    jump.setAccessible(true);
                    jump.invoke(motion, puppet, mob);
                    moved++;
                } catch (IllegalAccessException | NoSuchMethodException | InvocationTargetException e) {
                    throw new IllegalStateException("the mod's copies changed", e);
                }
            }
            return moved;
        });
    }

    private static Field field(String name) {
        try {
            Field field = MobMemory.Remembered.class.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException("the mod's remembered mobs changed", e);
        }
    }
}
