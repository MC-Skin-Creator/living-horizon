package fr.clixmods.trailer.shots;

import com.google.gson.JsonObject;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobKinds;
import fr.clixmods.trailer.Director;
import fr.clixmods.trailer.Pose;
import fr.clixmods.trailer.Script;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The player goes and sees the cast before it is filmed from afar. A server shares where the animals and
 * the villagers are, but not the monsters, nor what a villager does for a living: the mod shows those this
 * client has met, dressed as they were, and follows them from there on. Here each one unknown is met, from a
 * place where nobody is close: a mob that vanishes at the player's feet is one that died, not one left behind.
 */
public final class Meeting implements Script {
    /** Blocks: how near a mob is met, and how far from everyone the player stands for it. */
    private static final double NEAR = 105, CLEAR = 45;
    /** The film's render distance has the server send mobs up to 32 blocks only. */
    private static final int CHUNKS = 12;

    @Override
    public Object run(JsonObject a) throws Exception {
        return all(a.get("dimension").getAsString()) + " stops, " + strangers(a.get("dimension").getAsString()).size() + " still unknown";
    }

    /** Meets every one of a dimension's cast this client does not know; how many stops it took. */
    static int all(String dimension) throws Exception {
        int chunks = Director.client(minecraft -> minecraft.options.renderDistance().get());
        Director.client(minecraft -> {
            Stage.distances(minecraft, CHUNKS, 1);
            return null;
        });
        int stops = 0;
        for (Map<UUID, Vec3> unknown = strangers(dimension); !unknown.isEmpty() && stops < 30; unknown = strangers(dimension)) {
            Vec3 stand = clear(unknown.values().iterator().next(), cast(dimension));
            Stage.go(new Pose(stand.x, stand.y + 20, stand.z, 0, 30, 0, 70), dimension);
            Set<UUID> expected = new HashSet<>();
            unknown.forEach((id, at) -> {
                if (at.distanceTo(stand) < NEAR) expected.add(id);
            });
            long until = System.nanoTime() + 20_000_000_000L;
            while (System.nanoTime() < until && !Director.client(minecraft -> live().containsAll(expected))) Thread.sleep(100);
            stops++;
        }
        Director.client(minecraft -> {
            Stage.distances(minecraft, chunks, 1);
            return null;
        });
        return stops;
    }

    /** Those the server has and this client neither has nor has ever seen. */
    static Map<UUID, Vec3> strangers(String dimension) throws Exception {
        Map<UUID, Vec3> cast = cast(dimension);
        return Director.client(minecraft -> {
            Set<UUID> live = live();
            cast.keySet().removeIf(id -> live.contains(id) || Copies.seen(id));
            return cast;
        });
    }

    private static Set<UUID> live() {
        Set<UUID> out = new HashSet<>();
        for (Entity entity : FarPlayerTracker.get().mobs().live()) out.add(entity.getUUID());
        return out;
    }

    /** Those among the cast of whom the server tells nothing, the monsters, or not all, a villager's trade; and where they are. */
    private static Map<UUID, Vec3> cast(String dimension) throws Exception {
        return Director.server(server -> {
            ServerLevel level = Cast.level(server, dimension);
            Map<UUID, Vec3> out = new LinkedHashMap<>();
            for (Entity e : level.getEntities(EntityTypeTest.forClass(Entity.class), e -> !e.isRemoved() && e.entityTags().contains("lh"))) {
                String type = EntityType.getKey(e.getType()).toString();
                if (type.equals("minecraft:villager") || !MobKinds.shared(type)) out.put(e.getUUID(), e.position());
            }
            return out;
        });
    }

    /** The nearest place to one of them with nobody close by, at its height. */
    private static Vec3 clear(Vec3 of, Map<UUID, Vec3> cast) {
        Vec3 best = null;
        double most = -1;
        for (int r = (int) CLEAR + 5; r <= NEAR - 10; r += 10) {
            for (int k = 0; k < 16; k++) {
                Vec3 at = of.add(r * Math.cos(k * Math.PI / 8), 0, r * Math.sin(k * Math.PI / 8));
                double nearest = Double.MAX_VALUE;
                for (Vec3 other : cast.values()) nearest = Math.min(nearest, Math.hypot(other.x - at.x, other.z - at.z));
                if (nearest >= CLEAR) return at;
                if (nearest > most) {
                    most = nearest;
                    best = at;
                }
            }
        }
        return best;
    }
}
