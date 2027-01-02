package fr.clixmods.trailer.shots;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.clixmods.trailer.Director;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The mobs of the shots: real ones, on the server, in chunks kept loaded, so that the distant mobs
 * filmed are what the mod shows of them and nothing else. Those of a group are told by their tag,
 * {@code lh.<group>}, and their rank in it, {@code lh.<group>.<rank>}.
 */
final class Cast {
    private Cast() {
    }

    static ServerLevel level(MinecraftServer server, String dimension) {
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.withDefaultNamespace(dimension)));
        if (level == null) throw new IllegalArgumentException("no dimension " + dimension);
        return level;
    }

    /**
     * Places a group: {@code tag}, {@code type}, {@code at} (places of two numbers, on the ground, or
     * three), and if wanted {@code nbt}, {@code each} (one more nbt per mob, in turn), {@code yaw} (one for
     * all; each its own otherwise) and {@code ai} (false: they stand where they are put). Under a roof, as in
     * the Nether, {@code floor} says between which heights the ground of a place of two numbers is; a place
     * without any is left out, and {@code count} says when there are enough. The one placed before under
     * that tag goes first.
     */
    static int place(JsonObject group, String dimension) throws Exception {
        String tag = "lh." + group.get("tag").getAsString();
        JsonArray places = group.getAsJsonArray("at");
        load(places, dimension);
        return Director.server(server -> {
            ServerLevel level = level(server, dimension);
            for (Entity old : level.getEntities(EntityTypeTest.forClass(Entity.class), e -> e.entityTags().contains(tag))) old.discard();
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse(group.get("type").getAsString()));
            JsonArray each = group.has("each") ? group.getAsJsonArray("each") : new JsonArray();
            boolean ai = !group.has("ai") || group.get("ai").getAsBoolean();
            double[] floor = group.has("floor") ? numbers(group.getAsJsonArray("floor")) : null;
            int placed = 0, enough = group.has("count") ? group.get("count").getAsInt() : places.size();
            for (int k = 0; k < places.size() && placed < enough; k++) {
                int i = placed;
                double[] p = numbers(places.get(k).getAsJsonArray());
                double x = p[0], z = p[p.length - 1], y = p.length > 2 ? p[1] : floor != null ? floor(level, x, z, floor) : ground(level, x, z);
                if (Double.isNaN(y) || y <= level.getMinY()) continue;
                Entity entity = type.create(level, null, BlockPos.containing(x, y, z), EntitySpawnReason.COMMAND, false, false);
                if (entity == null) throw new IllegalStateException("no " + group.get("type"));
                float yaw = group.has("yaw") ? group.get("yaw").getAsFloat() : (float) (Math.floorMod(i * 137, 360) - 180);
                entity.snapTo(x, y, z, yaw, 0);
                entity.addTag("lh");
                entity.addTag(tag);
                entity.addTag(tag + "." + i);
                if (entity instanceof LivingEntity living) {
                    living.setYBodyRot(yaw);
                    living.setYHeadRot(yaw);
                }
                if (entity instanceof Mob mob) {
                    mob.setPersistenceRequired();
                    mob.setNoAi(!ai);
                }
                if (!level.tryAddFreshEntityWithPassengers(entity)) continue;
                placed++;
                if (group.has("nbt")) said(server, entity, group.get("nbt").getAsString());
                if (!each.isEmpty()) said(server, entity, each.get(i % each.size()).getAsString());
            }
            return placed;
        });
    }

    private static void said(MinecraftServer server, Entity entity, String nbt) {
        List<String> answer = Director.command(server, "data merge entity " + entity.getStringUUID() + " " + nbt);
        if (answer.stream().anyMatch(line -> line.contains("<--[HERE]"))) throw new IllegalArgumentException(nbt + ": " + answer);
    }

    /** The chunks of those places, kept loaded and ticking, wherever the player goes. */
    static int load(JsonArray places, String dimension) throws Exception {
        Set<Long> chunks = new HashSet<>();
        for (JsonElement place : places) {
            double[] p = numbers(place.getAsJsonArray());
            int cx = (int) Math.floor(p[0]) >> 4, cz = (int) Math.floor(p[p.length - 1]) >> 4;
            chunks.add((long) cx << 32 | cz & 0xffffffffL);
        }
        int loaded = 0;
        for (long chunk : chunks) {
            int cx = (int) (chunk >> 32), cz = (int) chunk;
            loaded += Director.server(server -> {
                ServerLevel level = level(server, dimension);
                boolean fresh = level.setChunkForced(cx, cz, true);
                level.getChunk(cx, cz);
                return fresh ? 1 : 0;
            });
        }
        return loaded;
    }

    static double[] numbers(JsonArray array) {
        return array.asList().stream().mapToDouble(JsonElement::getAsDouble).toArray();
    }

    static double ground(ServerLevel level, double x, double z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
    }

    /** The highest ground to stand on between two heights, or NaN: two blocks of air over something solid. */
    private static double floor(ServerLevel level, double x, double z, double[] between) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int free = 0;
        for (int y = (int) between[1]; y >= between[0]; y--) {
            at.set((int) Math.floor(x), y, (int) Math.floor(z));
            BlockState state = level.getBlockState(at);
            if (state.isAir() || state.getCollisionShape(level, at).isEmpty() && state.getFluidState().isEmpty()) {
                free++;
            } else {
                if (free >= 3 && state.isFaceSturdy(level, at, Direction.UP)) return y + 1;
                free = 0;
            }
        }
        return Double.NaN;
    }

    /** Those of a group, each at its rank. */
    static List<Entity> find(ServerLevel level, String group) {
        String tag = "lh." + group;
        List<Entity> found = new ArrayList<>(level.getEntities(EntityTypeTest.forClass(Entity.class),
                e -> !e.isRemoved() && e.entityTags().contains(tag)));
        found.sort(Comparator.comparingInt(e -> rank(e, tag)));
        return found;
    }

    private static int rank(Entity entity, String tag) {
        for (String own : entity.entityTags()) {
            if (own.startsWith(tag + ".")) return Integer.parseInt(own.substring(tag.length() + 1));
        }
        return Integer.MAX_VALUE;
    }

    /**
     * A group walking, running or flying along a way: {@code group}, {@code path}, {@code speed} (blocks a
     * second), {@code from} (blocks along it at the shot's first second), and each one's own place in it,
     * {@code slots}: blocks behind the first, and to its right.
     */
    static final class Mover {
        private final String group;
        private final Path3 path;
        private final double speed, from, since;
        private final double[][] slots;
        private List<Entity> mobs;

        Mover(JsonObject json) {
            group = json.get("group").getAsString();
            path = new Path3(json.getAsJsonArray("path"));
            speed = json.get("speed").getAsDouble();
            from = json.has("from") ? json.get("from").getAsDouble() : 0;
            since = json.has("since") ? json.get("since").getAsDouble() : Double.NEGATIVE_INFINITY;
            slots = json.getAsJsonArray("slots").asList().stream().map(s -> numbers(s.getAsJsonArray())).toArray(double[][]::new);
        }

        /** The server's thread: all of them where they are at the shot's second {@code t}; left to themselves before {@code since}. */
        void at(ServerLevel level, double t) {
            if (t < since) return;
            if (mobs == null) mobs = find(level, group);
            for (int i = 0; i < mobs.size(); i++) {
                Entity mob = mobs.get(i);
                double[] slot = slots[i % slots.length];
                double s = from + speed * t - slot[0];
                double[] p = path.at(s);
                double yaw = Math.toRadians(p[3]);
                double x = p[0] - Math.cos(yaw) * slot[1], z = p[2] - Math.sin(yaw) * slot[1], y = p[1];
                if (Double.isNaN(y)) {
                    // The slope rather than its steps: a runner's height goes up evenly.
                    double sum = 0;
                    for (int k = -2; k <= 2; k++) sum += ground(level, x - Math.sin(yaw) * k * 0.5, z + Math.cos(yaw) * k * 0.5);
                    y = sum / 5;
                } else if (slot.length > 2) {
                    y += slot[2];
                }
                mob.snapTo(x, y, z, (float) p[3], 0);
                mob.setOnGround(true);
                if (mob instanceof LivingEntity living) {
                    living.setYBodyRot((float) p[3]);
                    living.setYHeadRot((float) p[3]);
                }
            }
        }
    }
}
