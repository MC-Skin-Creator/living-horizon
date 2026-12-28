package fr.clixmods.trailer.shots;

import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.livinghorizon.track.SeedDraws;
import fr.clixmods.trailer.Director;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.EntityTypeTest;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Starts a take with every copy where the server has its mob. Off camera only: a cast just put in
 * place would otherwise walk there, at its own pace, under the camera. Once filming, the copies
 * follow their mobs as they do in any game.
 */
final class Copies {
    private static final Field X = field("x"), Y = field("y"), Z = field("z"), YAW = field("yaw"), HEAD = field("head"), MOTION = field("motion"),
            TOLD = field("packLook");

    private Copies() {
    }

    /**
     * Every copy made again, as when a world opens, and those of mobs the server no longer has
     * forgotten: the ones a former cast left, which nothing tells this client are gone.
     */
    static int renew(String dimension) throws Exception {
        String full = "minecraft:" + dimension;
        Map<UUID, double[]> known = Director.client(minecraft -> {
            Map<UUID, double[]> out = new HashMap<>();
            for (MobMemory.Remembered mob : remembered().values()) {
                if (mob.dimension().equals(full)) out.put(mob.id(), new double[]{mob.x(), mob.z()});
            }
            return out;
        });
        List<UUID> gone = Director.server(server -> {
            ServerLevel level = Cast.level(server, dimension);
            List<UUID> out = new ArrayList<>();
            known.forEach((id, at) -> {
                // Those guessed are none of the server's: it never has them.
                if (SeedDraws.foreseen(id) || level.getEntity(id) != null) return;
                int cx = (int) Math.floor(at[0]) >> 4, cz = (int) Math.floor(at[1]) >> 4;
                if (level.getChunkSource().hasChunk(cx, cz) && level.areEntitiesLoaded(ChunkPos.pack(cx, cz))) out.add(id);
            });
            return out;
        });
        Director.client(minecraft -> {
            MobMemory memory = FarPlayerTracker.get().mobs();
            for (UUID id : gone) call(memory, "forget", new Class<?>[]{UUID.class}, id);
            call(memory, "forgetPuppets", new Class<?>[]{ClientLevel.class}, minecraft.level);
            return null;
        });
        return gone.size();
    }

    /** Whether every copy chosen is there to draw. */
    static boolean built() throws Exception {
        return Director.client(minecraft -> FarPlayerTracker.get().mobs().shown().stream().allMatch(mob -> mob.puppet() != null));
    }

    @SuppressWarnings("unchecked")
    static Map<UUID, MobMemory.Remembered> remembered() {
        try {
            Field field = MobMemory.class.getDeclaredField("mobs");
            field.setAccessible(true);
            return (Map<UUID, MobMemory.Remembered>) field.get(FarPlayerTracker.get().mobs());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("the mod's memory changed", e);
        }
    }

    /** The game's thread: whether this client saw it itself, and has more of it than what the server tells. */
    static boolean seen(UUID id) {
        MobMemory.Remembered mob = remembered().get(id);
        try {
            return mob != null && TOLD.get(mob) == null;
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("the mod's copies changed", e);
        }
    }

    private static void call(Object of, String name, Class<?>[] types, Object... values) {
        try {
            Method method = of.getClass().getDeclaredMethod(name, types);
            method.setAccessible(true);
            method.invoke(of, values);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("the mod's memory changed: " + name, e);
        }
    }

    /** The game's thread: a copy that follows its mob stands with its body and its head turned that way, whatever the server has. */
    static void turn(UUID id, float body, float head) {
        MobMemory.Remembered mob = remembered().get(id);
        if (mob == null) return;
        try {
            YAW.setFloat(mob, body);
            HEAD.setFloat(mob, head);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException("the mod's copies changed", e);
        }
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
