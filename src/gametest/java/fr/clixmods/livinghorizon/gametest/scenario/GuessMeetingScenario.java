package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.Dissolve;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.livinghorizon.track.SeedDraws;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Herds guessed from the seed, flown up to until their land is generated and the real ones are sent.
 * A guess drawn as its chunk comes in must walk to a real mob of its kind and be let go there, never
 * blink out with a real one around; the real mob it stands for must not be drawn beside it. Then a
 * herd whose land the server generates with one animal left in its middle: the guesses end in that one.
 * One with two left: they share them out. And one the camera turns away from as its guesses walk: none
 * of them is left.
 */
public final class GuessMeetingScenario implements Scenario {
    /** Blocks the camera starts from a herd, past the render distance, and ends at, and how high it stands. */
    private static final int FROM = 104, TO = 28, ABOVE = 24;
    /** Blocks round a herd its kind is counted in, and chunks each way emptied of it but for one: wider. */
    private static final int AROUND = 40, CLEARED = 4;
    /** Ticks after which no guess may still be waiting or walking: ten seconds, then thirty at most. */
    private static final int SETTLED = 900;
    /** Blocks within which a guess walks to a real mob for sure ({@code GuessMeeting}, 10): with none so close, it goes where it stands. */
    private static final int MERGES = 8;

    /** A herd of guesses: its kind, its middle, and who is in it. */
    private record Herd(String type, Vec3 middle, Set<UUID> guesses) {
    }

    /** What became of a herd's guesses: gone on a real mob, gone away from any, and gone little by little over the real one. */
    private static final class Fate {
        int met, blinked, alone, real, over;
        /** How many guesses were gone on each real mob; how many were left a moment after the camera turned away, -1 when it did not. */
        final Map<UUID, Integer> on = new HashMap<>();
        int unseen = -1;
        final List<String> lines = new ArrayList<>();
    }

    @Override
    public String name() {
        return "guessmeeting";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            minecraft.options.renderDistance().set(4);
            // A herd is a few pixels otherwise.
            minecraft.options.fov().set(30);
        });
        Scene.configure(context, config -> {
            config.seedMobs = true;
            config.onlyOverTerrain = false;
            config.hideOccludedMobs = false;
        });
        String kept = Scene.serverSettings(null);
        try (TestSingleplayerContext world = context.worldBuilder()
                .setUseConsistentSettings(false)
                .adjustSettings(settings -> settings.setSeed("living horizon"))
                .create()) {
            context.waitTicks(60);
            //? if >=1.21.11 {
            Scene.command(world, "gamerule advance_time false");
            //?} else
            /*Scene.command(world, "gamerule doDaylightCycle false");*/
            Scene.command(world, "time set noon");
            Scene.command(world, "weather clear");
            Scene.command(world, "gamemode spectator @a");
            context.waitTicks(260);

            Set<UUID> tried = new HashSet<>();
            int met = 0, blinked = 0, real = 0, over = 0;
            // About half the herds are where the game puts them: the first few, until enough met theirs.
            for (int herds = 0; herds < 5 && met < 4; herds++) {
                Herd herd = herd(context, tried);
                if (herd == null) break;
                Fate fate = fly(context, world, herd, met == 0 ? "herd" : null, false);
                Scene.log("guessmeeting herd of " + herd.guesses.size() + " " + herd.type + ": real ones " + fate.real + ", guesses gone on one "
                        + fate.met + ", away from one " + fate.blinked + ", with none around " + fate.alone + ", going over one " + fate.over + fate.lines);
                met += fate.met;
                blinked += fate.blinked;
                real += fate.real;
                over += fate.over;
            }

            // One animal left of a herd the server generated: two guesses and more become that one.
            Herd herd = herd(context, tried);
            if (herd == null) throw new AssertionError("no other herd to leave one animal of");
            int left = leave(context, world, herd, 1);
            Fate fate = fly(context, world, herd, "one", false);
            // Guesses of the herds around may walk to it too: until they are done.
            for (int waited = 0; waited < SETTLED && context.computeOnClient(minecraft -> {
                MobMemory memory = FarPlayerTracker.get().mobs();
                return memory.shown().stream().anyMatch(mob -> mob.type().equals(herd.type) && SeedDraws.foreseen(mob.id())
                        && (memory.awaitsReal(mob) || memory.handingOver(mob)));
            }); waited += 20) {
                context.waitTicks(20);
            }
            // Every one of its kind there, as the server has them, and as this client draws them.
            int there = world.getServer().computeOnServer(server -> kind(server.getLevel(Level.OVERWORLD), herd, AROUND).size());
            int around = context.computeOnClient(minecraft -> {
                MobMemory memory = FarPlayerTracker.get().mobs();
                int count = 0;
                for (MobMemory.Remembered mob : memory.shown()) {
                    if (mob.puppet() == null || !mob.type().equals(herd.type) || mob.puppet().position().distanceTo(herd.middle) >= AROUND) continue;
                    count++;
                    fate.lines.add("\n  copy " + mob.id() + (SeedDraws.foreseen(mob.id()) ? " guessed" : "") + (memory.handingOver(mob) ? " walking" : "")
                            + (memory.awaitsReal(mob) ? " waiting" : "") + " at " + mob.puppet().position());
                }
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (!EntityType.getKey(entity.getType()).toString().equals(herd.type) || entity.position().distanceTo(herd.middle) >= AROUND
                            || memory.hides(entity)) continue;
                    count++;
                    fate.lines.add("\n  real " + entity.getUUID() + " at " + entity.position());
                }
                return count;
            });
            Scene.log("guessmeeting " + herd.guesses.size() + " guessed " + herd.type + ", " + left + " real left: guesses gone on it " + fate.met
                    + ", away from it " + fate.blinked + ", going over it " + fate.over + ", the server has " + there + " there at the end, drawn " + around + fate.lines);
            if (real == 0) throw new AssertionError("no real animal where herds were guessed");
            if (met == 0) throw new AssertionError("no guessed animal walked to its real one");
            if (over + fate.over > 0) {
                throw new AssertionError((over + fate.over) + " guessed animals seen going over the real one they reached");
            }
            if (blinked > 0 || fate.blinked > 0) {
                throw new AssertionError((blinked + fate.blinked) + " guessed animals gone away from the real ones around, " + (met + fate.met) + " on them");
            }
            if (fate.met < 2 || there != left || around != there) {
                throw new AssertionError(herd.guesses.size() + " guesses for " + left + " animal: " + fate.met + " went to it, " + around + " drawn there");
            }

            // Two left, four blocks apart, for four guesses or so: not all to the same one. The server shares none,
            // or those of the herd it generated would be met before they are taken out.
            Scene.serverSettings("{\"shareMobs\": false}");
            context.waitTicks(40);
            Herd shared = herd(context, tried);
            if (shared == null) throw new AssertionError("no other herd to leave two animals of");
            leave(context, world, shared, 2);
            Fate two = fly(context, world, shared, "two", false);
            Scene.log("guessmeeting " + shared.guesses.size() + " guessed " + shared.type + ", 2 real left: gone on each " + two.on.values()
                    + ", away from them " + two.blinked + two.lines);

            // The camera turned away as they walk: let go at once, the real ones shown.
            Herd away = herd(context, tried);
            if (away == null) throw new AssertionError("no other herd to turn away from");
            leave(context, world, away, 2);
            Fate turned = fly(context, world, away, null, true);
            Scene.log("guessmeeting " + away.guesses.size() + " guessed " + away.type + ", the camera turned away as they walk: " + turned.unseen
                    + " left" + turned.lines);
            if (two.met < 3 || two.on.size() != 2 || Collections.max(two.on.values()) - Collections.min(two.on.values()) > 1) {
                throw new AssertionError(two.met + " guesses shared out among the 2 real animals left: " + two.on.values());
            }
            if (turned.unseen != 0) throw new AssertionError(turned.unseen + " guesses still there, nobody looking at them");
        } finally {
            Scene.serverSettings(kept);
        }
    }

    /** The nearest herd drawn past the render distance, three of a kind at least in a chunk, of none tried before. */
    private static Herd herd(ClientGameTestContext context, Set<UUID> tried) {
        for (int second = 0; second < 20; second++) {
            Herd found = context.computeOnClient(minecraft -> {
                Map<String, List<MobMemory.Remembered>> groups = new HashMap<>();
                for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) {
                    if (!SeedDraws.foreseen(mob.id()) || mob.puppet() == null || tried.contains(mob.id())
                            || FarPlayerTracker.get().mobs().awaitsReal(mob)) continue;
                    groups.computeIfAbsent(mob.type() + ((int) Math.floor(mob.x()) >> 4) + "," + ((int) Math.floor(mob.z()) >> 4),
                            key -> new ArrayList<>()).add(mob);
                }
                Herd nearest = null;
                double best = Double.MAX_VALUE;
                for (List<MobMemory.Remembered> group : groups.values()) {
                    MobMemory.Remembered first = group.get(0);
                    double apart = Math.hypot(first.x() - minecraft.player.getX(), first.z() - minecraft.player.getZ());
                    if (group.size() < 3 || apart < FROM - 8 || apart >= best) continue;
                    best = apart;
                    Set<UUID> ids = new HashSet<>();
                    Vec3 middle = Vec3.ZERO;
                    for (MobMemory.Remembered mob : group) {
                        ids.add(mob.id());
                        middle = middle.add(mob.x() / group.size(), mob.y() / group.size(), mob.z() / group.size());
                    }
                    nearest = new Herd(first.type(), middle, ids);
                }
                return nearest;
            });
            if (found != null) {
                tried.addAll(found.guesses);
                return found;
            }
            context.waitTicks(20);
        }
        return null;
    }

    /** The herd's land generated on the server, this many animals of its kind left there, four blocks apart in its middle; how many. */
    private static int leave(ClientGameTestContext context, TestSingleplayerContext world, Herd herd, int count) {
        // Looked at first: guesses out of view are let go as soon as their land is generated.
        Vec3 from = context.computeOnClient(minecraft -> minecraft.player.position());
        double dx = herd.middle.x - from.x, dz = herd.middle.z - from.z, length = Math.hypot(dx, dz);
        stand(world, herd, dx / length, dz / length, FROM);
        context.waitTicks(20);
        int cx = (int) Math.floor(herd.middle.x) >> 4, cz = (int) Math.floor(herd.middle.z) >> 4;
        Scene.command(world, "forceload add " + (cx - CLEARED) * 16 + " " + (cz - CLEARED) * 16 + " " + (cx + CLEARED) * 16 + " " + (cz + CLEARED) * 16);
        for (int waited = 0; !world.getServer().computeOnServer(server -> {
            ServerLevel level = server.getLevel(Level.OVERWORLD);
            for (int x = cx - CLEARED; x <= cx + CLEARED; x++) {
                for (int z = cz - CLEARED; z <= cz + CLEARED; z++) if (!level.areEntitiesLoaded((long) x & 0xFFFFFFFFL | (long) z << 32)) return false;
            }
            return true;
        }); waited += 10) {
            if (waited > 1200) throw new AssertionError("the server never generated the land of the herd");
            context.waitTicks(10);
        }
        world.getServer().runOnServer(server -> kind(server.getLevel(Level.OVERWORLD), herd, AROUND + 16).forEach(Entity::discard));
        for (int i = 0; i < count; i++) {
            Scene.command(world, String.format(java.util.Locale.ROOT, "summon %s %.2f %.2f %.2f {NoAI:1b}", herd.type,
                    herd.middle.x + i * 4 - (count - 1) * 2, herd.middle.y, herd.middle.z));
        }
        return count;
    }

    /** The animals of a herd's kind the server has round its middle, the nearest first. */
    private static List<Entity> kind(ServerLevel level, Herd herd, double within) {
        List<Entity> kind = new ArrayList<>();
        for (Entity entity : level.getAllEntities()) {
            if (EntityType.getKey(entity.getType()).toString().equals(herd.type) && entity.position().distanceTo(herd.middle) < within) kind.add(entity);
        }
        kind.sort(Comparator.comparingDouble(entity -> entity.position().distanceTo(herd.middle)));
        return kind;
    }

    /** The camera this many blocks from a herd, above it, looking at it along {@code ux}, {@code uz}. */
    private static void stand(TestSingleplayerContext world, Herd herd, double ux, double uz, double away) {
        Scene.command(world, String.format(java.util.Locale.ROOT, "tp @a %.2f %.2f %.2f %.1f %.1f", herd.middle.x - ux * away, herd.middle.y + ABOVE,
                herd.middle.z - uz * away, Math.toDegrees(Math.atan2(-ux, uz)), Math.toDegrees(Math.atan2(ABOVE, away))));
    }

    /** Flies up to a herd, watching every tick what becomes of its guesses; turns away from it once they walk, if asked. */
    private Fate fly(ClientGameTestContext context, TestSingleplayerContext world, Herd herd, String shot, boolean turn) {
        Fate fate = new Fate();
        Vec3 start = context.computeOnClient(minecraft -> minecraft.player.position());
        double dx = herd.middle.x - start.x, dz = herd.middle.z - start.z, length = Math.hypot(dx, dz);
        double ux = dx / length, uz = dz / length;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        Map<UUID, Vec3> last = new HashMap<>();
        Set<UUID> beside = new HashSet<>(), real = new HashSet<>();
        int shots = 0;
        for (int tick = 0; tick < 900; tick++) {
            double away = Math.max(TO, FROM - Math.max(0, tick - 40) * 0.5);
            if (tick % 2 == 0 && away > TO || tick == 0) {
                stand(world, herd, ux, uz, away);
            }
            context.waitTicks(1);
            int now = tick;
            boolean left = context.computeOnClient(minecraft -> {
                MobMemory memory = FarPlayerTracker.get().mobs();
                List<Entity> kind = new ArrayList<>();
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (EntityType.getKey(entity.getType()).toString().equals(herd.type)) kind.add(entity);
                }
                Map<UUID, Vec3> here = new HashMap<>();
                for (MobMemory.Remembered mob : memory.shown()) {
                    if (mob.puppet() == null) continue;
                    if (herd.guesses.contains(mob.id())) {
                        here.put(mob.id(), mob.puppet().position());
                        // Waiting or walking, or on land nobody holds: never settled on land that is here.
                        if (minecraft.level.getChunkSource().hasChunk((int) Math.floor(mob.x()) >> 4, (int) Math.floor(mob.z()) >> 4)
                                && !memory.awaitsReal(mob) && !memory.handingOver(mob) && beside.add(mob.id()) && now % 20 == 0) {
                            fate.lines.add("\n  settled on land that is here: " + mob.id());
                        }
                    } else if (mob.type().equals(herd.type) && !SeedDraws.foreseen(mob.id())) {
                        kind.add(mob.puppet());
                    }
                }
                for (Entity entity : kind) {
                    if (entity.position().distanceTo(herd.middle) < 40) real.add(entity.getUUID());
                }
                for (Map.Entry<UUID, Vec3> was : last.entrySet()) {
                    if (here.containsKey(was.getKey())) continue;
                    kind.stream().filter(entity -> entity.position().distanceTo(was.getValue()) < 1.5)
                            .min(Comparator.comparingDouble(entity -> entity.position().distanceTo(was.getValue())))
                            .ifPresent(entity -> fate.on.merge(entity.getUUID(), 1, Integer::sum));
                    double nearest = kind.stream().mapToDouble(entity -> entity.position().distanceTo(was.getValue())).min().orElse(1e9);
                    if (nearest < 1.5 && Dissolve.leaving(was.getKey())) fate.over++;
                    if (nearest < 1.5) fate.met++;
                    else if (nearest < MERGES) fate.blinked++;
                    else fate.alone++;
                    fate.lines.add(String.format("%n  tick %d: gone %.1f from a real one, %.0f from the camera", now, Math.min(nearest, 999),
                            was.getValue().distanceTo(minecraft.player.position())));
                }
                last.clear();
                last.putAll(here);
                return !here.isEmpty();
            });
            if (shot != null && (tick == 38 || !real.isEmpty() && shots < 8 && tick % 30 == 0)) {
                Scene.screenshot(context, this, shot + "-" + shots++);
            }
            if (turn && meeting(context, herd) > 0) {
                Scene.command(world, String.format(java.util.Locale.ROOT, "execute as @a at @s run tp @s ~ ~ ~ %.1f 0", yaw + 180));
                context.waitTicks(25);
                fate.unseen = meeting(context, herd);
                break;
            }
            if (!left && away <= TO) break;
        }
        fate.real = real.size();
        return fate;
    }

    /** The guesses of a herd waiting for a real mob or walking to one. */
    private static int meeting(ClientGameTestContext context, Herd herd) {
        return context.computeOnClient(minecraft -> {
            MobMemory memory = FarPlayerTracker.get().mobs();
            return (int) memory.shown().stream().filter(mob -> herd.guesses.contains(mob.id())
                    && (memory.awaitsReal(mob) || memory.handingOver(mob))).count();
        });
    }
}
