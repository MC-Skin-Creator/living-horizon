package fr.clixmods.livinghorizon.track;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.track.MobMemory.Remembered;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMaps;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Function;

/**
 * The guessed mobs ({@link SeedDraws}) meeting the real ones, as the land they were guessed on is
 * generated and loaded. A guess has an id of its own, so nothing says which real mob it stood for:
 * dropped as its chunk came in, a herd blinked out and another one stood there a moment later.
 *
 * <p>A guess drawn as its land comes in stays, waiting for its real mob:
 * <ul>
 * <li>one of its kind sent within {@link #WITHIN} blocks: the guess walks up to it as a copy does to
 * its own mob ({@code MobMemory.joining}), the real one kept out of view until it is there. One guess
 * each, the nearest ({@link Pairing});</li>
 * <li>one the server only shares, out of range yet: its copy starts from where the guess stands, and
 * walks to its place;</li>
 * <li>none for it, where the server would have sent one by now: it walks to a real one of its kind as
 * close, the one the fewest guesses went to, and is let go there, two guesses for one mob becoming one;
 * with none so close, it goes where it stands.</li>
 * </ul>
 * Only while the player sees it: out of view or behind terrain, it is let go at once.
 *
 * <p>
 * Never drawn anew on land already known, and never kept there for good: a guess left on a real mob
 * was a mob drawn twice (issue #502). On the game's thread.
 */
final class GuessMeeting {
    /**
     * Blocks a guess walks at most to a real mob, about as wide as a herd: at 16, and 32 for one too
     * many, mobs were seen leaving for another a long way off.
     */
    static final double WITHIN = 10;
    /** Ticks a guess waits where the server shares its mobs (every seven seconds or so), or where nothing says how far it sends them. */
    private static final int PATIENCE = 200;

    private final MobMemory memory;
    /** Real mobs just sent, a guess of their kind close by: out of view until the next tick pairs them. */
    private final Set<Entity> arrivals = Collections.newSetFromMap(new IdentityHashMap<>());
    /** Guesses whose land is here, not their real mob yet, and since which tick. */
    private final Map<Remembered, Integer> waiting = new LinkedHashMap<>();
    /** Guesses too many, on their way to a real mob drawn already or that another guess stands for, by its id. */
    private final Map<Remembered, UUID> merging = new LinkedHashMap<>();
    /** How many guesses went to each real mob, by its id: the next one goes to another. */
    private final Map<UUID, Integer> taken = new HashMap<>();
    /** The guesses drawn, by chunk ({@link SeedDraws#chunk}), as of the last choice. */
    private Long2ObjectMap<List<Remembered>> drawn = Long2ObjectMaps.emptyMap();

    GuessMeeting(MobMemory memory) {
        this.memory = memory;
    }

    /** Whether a guess may wait for a real mob: walking up to one is on, and a server has real ones of its kind to send. */
    static boolean meets(Remembered guess) {
        return FarConfig.get().joinMaxDistance > 0 && MobKinds.shared(guess.type);
    }

    /** The guesses the last choice draws, by chunk, and those of them whose land is known by now. */
    void chosen(Long2ObjectMap<List<Remembered>> byChunk, List<Remembered> landed) {
        drawn = byChunk;
        for (Remembered guess : landed) if (!keep(guess)) memory.forget(guess.id);
    }

    /** Whether a guess about to be let go for its land being known is kept instead, to meet its real mob: only one the player sees. */
    boolean keep(Remembered guess) {
        if (guess.handover != null || waiting.containsKey(guess)) return true;
        if (!(guess.puppet() instanceof LivingEntity) || !meets(guess) || memory.unseen(guess)) return false;
        waiting.put(guess, memory.clock());
        return true;
    }

    boolean waits(Remembered guess) {
        return waiting.containsKey(guess);
    }

    /** A real mob just sent, that no copy of its own walks to: paired at the next tick if a guess stands close by. */
    void sent(Entity real) {
        if (!(real instanceof LivingEntity) || real.isPassenger() || real.isVehicle()) return;
        String type = EntityType.getKey(real.getType()).toString();
        if (around(real.getX(), real.getZ()).stream().anyMatch(guess -> guess.type.equals(type) && free(guess))) arrivals.add(real);
    }

    boolean hides(Entity real) {
        return arrivals.contains(real);
    }

    /** The guesses drawn in the chunks within {@link #WITHIN} blocks, and a few more for those that strolled off. */
    private List<Remembered> around(double x, double z) {
        if (drawn.isEmpty()) return List.of();
        List<Remembered> found = new ArrayList<>();
        double reach = WITHIN + 8;
        for (int cx = Mth.floor(x - reach) >> 4; cx <= Mth.floor(x + reach) >> 4; cx++) {
            for (int cz = Mth.floor(z - reach) >> 4; cz <= Mth.floor(z + reach) >> 4; cz++) {
                found.addAll(drawn.getOrDefault(SeedDraws.chunk(cx, cz), List.of()));
            }
        }
        return found;
    }

    /** Drawn, and no real mob waits for it: standing, or one too many on its way to another's. */
    private boolean free(Remembered guess) {
        return guess.puppet() instanceof LivingEntity && (guess.handover == null || merging.containsKey(guess)) && meets(guess);
    }

    void tick(ClientLevel level, FarConfig config) {
        List<Remembered> kept = new ArrayList<>(waiting.keySet());
        kept.addAll(merging.keySet());
        for (Remembered guess : kept) if (memory.unseen(guess)) memory.forget(guess.id);
        if (!arrivals.isEmpty()) {
            List<Entity> reals = new ArrayList<>();
            for (Entity real : arrivals) if (MobMemory.inWorld(level, real)) reals.add(real);
            arrivals.clear();
            pairSent(reals, level);
        }
        for (Map.Entry<Remembered, UUID> walk : new ArrayList<>(merging.entrySet())) merge(walk.getKey(), walk.getValue(), config);
        if (memory.clock() % MobMemory.RECONCILE_EVERY != 0) return;
        taken.keySet().removeIf(id -> memory.standing(id) == null);
        for (Map.Entry<Remembered, Integer> wait : new ArrayList<>(waiting.entrySet())) {
            Remembered guess = wait.getKey();
            // Close enough to be sent its real mob, it is found missing instead (MobMemory.reconcile).
            boolean told = memory.shares(guess) || memory.nearRange(guess) <= 0 || !memory.generated(guess);
            if (told && memory.clock() - wait.getValue() > PATIENCE) missing(guess);
        }
    }

    private void pairSent(List<Entity> reals, ClientLevel level) {
        pair(reals, real -> {
            String type = EntityType.getKey(real.getType()).toString();
            return new Pairing.Spot(type, real.getX(), real.getY(), real.getZ(), ((LivingEntity) real).isBaby(), coat(real, type, level));
        }, (guess, real) -> waits(guess) || memory.generated(guess), (guess, real) -> {
            waiting.remove(guess);
            merging.remove(guess);
            taken.merge(real.getUUID(), 1, Integer::sum);
            memory.join(guess, real);
        });
    }

    /**
     * Hands each real mob the guess that stands for it, of those free nearby whose land is here
     * ({@code landed}). Out of view nobody would see it walk: it is let go, the real one there at once.
     */
    private <T> void pair(List<T> reals, Function<T, Pairing.Spot> spot, BiPredicate<Remembered, T> landed, BiConsumer<Remembered, T> meet) {
        Set<Remembered> close = new LinkedHashSet<>();
        List<Pairing.Spot> spots = new ArrayList<>();
        for (T real : reals) {
            Pairing.Spot at = spot.apply(real);
            spots.add(at);
            for (Remembered guess : around(at.x(), at.z())) if (free(guess) && landed.test(guess, real)) close.add(guess);
        }
        if (close.isEmpty()) return;
        List<Remembered> guesses = List.copyOf(close);
        int[] paired = Pairing.pair(spots, guesses.stream().map(GuessMeeting::spot).toList(), WITHIN);
        for (int i = 0; i < paired.length; i++) {
            if (paired[i] < 0) continue;
            Remembered guess = guesses.get(paired[i]);
            if (memory.unseen(guess)) memory.forget(guess.id);
            else meet.accept(guess, reals.get(i));
        }
    }

    /** A real mob's variant, as the server shares it; 0 where its data does not read. */
    private static int coat(Entity real, String type, ClientLevel level) {
        try {
            return MobKinds.variant(type, EntityNbt.save(real, level));
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private static Pairing.Spot spot(Remembered guess) {
        Entity puppet = guess.puppet;
        SharedPositions.MobReport look = guess.looked;
        return new Pairing.Spot(guess.type, puppet.getX(), puppet.getY(), puppet.getZ(), look != null && look.baby(),
                look == null ? 0 : look.variant());
    }

    /** Real mobs the server shares for the first time, still out of its range: the copy of each starts where a guess of its kind stands. */
    void shared(List<Remembered> newcomers, ClientLevel level, FarConfig config) {
        pair(newcomers, real -> {
            SharedPositions.MobReport look = real.looked;
            return new Pairing.Spot(real.type, real.x, real.y, real.z, look != null && look.baby(), look == null ? 0 : look.variant());
            // The land a real mob stands on is generated, whatever is still foreseen there.
        }, (guess, real) -> waits(guess) || memory.generated(guess) || chunk(guess) == chunk(real), (guess, real) -> {
            taken.merge(real.id, 1, Integer::sum);
            memory.showNow(real, level, config);
            giveWay(guess, real);
        });
    }

    private static long chunk(Remembered mob) {
        return SeedDraws.chunk(Mth.floor(mob.x) >> 4, Mth.floor(mob.z) >> 4);
    }

    /** The real mob's copy goes on from where the guess stands, which is let go; not without a copy yet. */
    void giveWay(Remembered guess, Remembered real) {
        if (!(guess.puppet() instanceof LivingEntity from) || !(real.puppet() instanceof LivingEntity copy)) return;
        MobMemory.motion(real).takeOver(copy, real, MobMemory.motion(guess), from);
        // Drawn in its place from now on, as much as it was: the guess is not seen going over it.
        real.presence.follow(guess.presence);
        guess.drawnAt = 0;
        memory.forget(guess.id);
    }

    /** No real mob came for a guess: it walks into one of its kind close by, or goes where it stands. */
    void missing(Remembered guess) {
        waiting.remove(guess);
        if (guess.handover != null) return;
        UUID into = meets(guess) && !memory.unseen(guess) ? closeBy(guess) : null;
        Entity real = into == null ? null : memory.standing(into);
        if (real == null) {
            memory.vanish(guess.id);
            return;
        }
        merging.put(guess, into);
        taken.merge(into, 1, Integer::sum);
        memory.walkTo(guess, real);
    }

    /** The real mob of its kind it joins ({@link Pairing#join}), sent or drawn as a copy: its id. */
    private @Nullable UUID closeBy(Remembered guess) {
        Entity puppet = guess.puppet;
        if (!(puppet instanceof LivingEntity)) return null;
        List<UUID> ids = new ArrayList<>();
        List<Pairing.Spot> reals = new ArrayList<>();
        for (Entity real : memory.live()) {
            if (real.getType() != puppet.getType() || real.isPassenger() || real.isVehicle()) continue;
            ids.add(real.getUUID());
            reals.add(new Pairing.Spot(guess.type, real.getX(), real.getY(), real.getZ(), false, 0));
        }
        for (Remembered other : memory.shown()) {
            Entity copy = other.puppet();
            if (copy == null || copy.getType() != puppet.getType() || SeedDraws.foreseen(other.id)) continue;
            ids.add(other.id);
            reals.add(new Pairing.Spot(guess.type, copy.getX(), copy.getY(), copy.getZ(), false, 0));
        }
        int real = Pairing.join(spot(guess), reals, ids.stream().mapToInt(id -> taken.getOrDefault(id, 0)).toArray(),
                Math.min(WITHIN, FarConfig.get().joinMaxDistance));
        return real < 0 ? null : ids.get(real);
    }

    /** A tick of the walk of a guess too many: the real mob is followed by its id, sent or not as the player moves. */
    private void merge(Remembered guess, UUID into, FarConfig config) {
        Entity real = memory.standing(into);
        if (real == null) {
            // Gone meanwhile: another one, or none.
            merging.remove(guess);
            guess.handover = null;
            missing(guess);
            return;
        }
        guess.handover = real;
        if (!memory.walkUp(guess, real, config)) return;
        boolean there = guess.puppet() != null && guess.puppet().distanceToSqr(real) < 1;
        merging.remove(guess);
        memory.handOver(guess);
        // There before the guess the real one waited for: it shows now, and that one is the one too many.
        Remembered lead = there ? memory.release(real) : null;
        if (lead != null) merging.put(lead, into);
    }

    void forgotten(Remembered mob) {
        waiting.remove(mob);
        merging.remove(mob);
    }

    void clear() {
        arrivals.clear();
        waiting.clear();
        for (Remembered guess : merging.keySet()) guess.handover = null;
        merging.clear();
        taken.clear();
        drawn = Long2ObjectMaps.emptyMap();
    }
}
