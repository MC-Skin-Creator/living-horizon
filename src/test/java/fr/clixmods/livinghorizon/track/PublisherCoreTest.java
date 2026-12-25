package fr.clixmods.livinghorizon.track;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What a server shares, whatever runs it ({@link PublisherCore}): the mod's server and the server
 * plugins both run this, so it is checked here once, on a server made of plain objects.
 */
class PublisherCoreTest {
    private static final String OVERWORLD = "minecraft:overworld";
    private static final int HORSE = MobKinds.kind("minecraft:horse");
    private static final int COW = MobKinds.kind("minecraft:cow");

    @TempDir
    Path world;

    /** A player who joins with the mod is sent everything at once; one without it, nothing. */
    @Test
    void sendsEverythingToAPlayerWhoJoinsWithTheMod() {
        Fake server = new Fake(world);
        Gamer alex = server.join("Alex", true, 10, 64, 20);
        Gamer steve = server.join("Steve", false, 0, 64, 0);
        server.mobs.add(new Beast(UUID.randomUUID(), COW, 30, 64, 30));
        PublisherCore<Gamer, Beast> core = new PublisherCore<>(server);
        core.run();
        List<PositionsMessage.Decoded> sent = server.decoded(alex);
        assertEquals(List.of(PositionsMessage.WORLD, PositionsMessage.PLAYERS, PositionsMessage.OFFLINE, PositionsMessage.MOBS,
                        PositionsMessage.SEED),
                sent.stream().map(PositionsMessage.Decoded::kind).toList());
        // Everyone online is shown, with the mod or not.
        assertEquals(List.of("Alex", "Steve"), names(sent.get(1).players()));
        assertTrue(server.sent.getOrDefault(steve, List.of()).isEmpty(), "a player without the mod is sent nothing");
        // The cow is not shared before its saved data is read, a few mobs at each publication.
        core.run();
        server.sent.clear();
        for (int i = 0; i < PublisherCore.PERIOD * 25; i++) core.run();
        PositionsMessage.Mobs mobs = server.decoded(alex).stream().filter(message -> message.mobs() != null)
                .findFirst().orElseThrow().mobs();
        assertEquals(1, mobs.mobs().size());
        assertEquals(COW, mobs.mobs().get(0).kind());
    }

    /**
     * A player who logs off on a horse is kept where they were, with the horse under them, which is
     * no longer a mob of its own; the file keeps them for the next run.
     */
    @Test
    void keepsAPlayerWhoLogsOffOnTheirMount() throws Exception {
        Fake server = new Fake(world);
        Gamer alex = server.join("Alex", true, 10, 64, 20);
        Gamer steve = server.join("Steve", true, 100, 64, 100);
        Beast horse = new Beast(UUID.randomUUID(), HORSE, 10, 63, 20);
        server.mobs.add(horse);
        PublisherCore<Gamer, Beast> core = new PublisherCore<>(server);
        for (int i = 0; i < 30; i++) core.run();
        alex.riding = horse;
        core.run();
        server.leave(alex);
        server.mobs.remove(horse);
        server.loaded = false;
        server.sent.clear();
        for (int i = 0; i < 30; i++) core.run();
        PositionsMessage.Player gone = server.decoded(steve).stream().filter(message -> message.kind() == PositionsMessage.OFFLINE)
                .flatMap(message -> Objects.requireNonNull(message.players()).stream()).findFirst().orElseThrow();
        assertEquals("Alex", gone.name());
        assertFalse(gone.online());
        assertNotNull(gone.mount());
        assertEquals("minecraft:horse", gone.mount().type());
        assertEquals("{Tame:1b}", gone.mount().nbt());
        assertTrue(server.decoded(steve).stream().filter(message -> message.mobs() != null)
                .allMatch(message -> message.mobs().mobs().stream().noneMatch(mob -> mob.id().equals(horse.id))),
                "the horse taken away is not a mob of its own any more");

        core.save();
        assertTrue(Files.isRegularFile(world.resolve(PublisherCore.FILE)));
        Fake next = new Fake(world);
        Gamer joining = next.join("Steve", true, 100, 64, 100);
        new PublisherCore<>(next).run();
        PositionsMessage.Player kept = next.decoded(joining).stream().filter(message -> message.kind() == PositionsMessage.OFFLINE)
                .flatMap(message -> Objects.requireNonNull(message.players()).stream()).findFirst().orElseThrow();
        assertEquals("Alex", kept.name());
        assertNotNull(kept.mount());
    }

    /** A mob remembered in a chunk that is loaded and does not hold it is gone; one in a chunk not loaded stays. */
    @Test
    void forgetsAMobOnlyWhereItsChunkIsLoaded() {
        Fake server = new Fake(world);
        Gamer alex = server.join("Alex", true, 0, 64, 0);
        Beast cow = new Beast(UUID.randomUUID(), COW, 30, 64, 30);
        server.mobs.add(cow);
        PublisherCore<Gamer, Beast> core = new PublisherCore<>(server);
        for (int i = 0; i < 30; i++) core.run();
        server.mobs.remove(cow);
        server.loaded = false;
        for (int i = 0; i < 30; i++) core.run();
        server.sent.clear();
        for (int i = 0; i < 30; i++) core.run();
        assertTrue(lastMobs(server, alex).stream().anyMatch(mob -> mob.id().equals(cow.id)), "kept while out of reach");
        server.loaded = true;
        for (int i = 0; i < 30; i++) core.run();
        server.sent.clear();
        for (int i = 0; i < 30; i++) core.run();
        assertTrue(lastMobs(server, alex).isEmpty(), "forgotten once its chunk is loaded without it");
    }

    private static List<PositionsMessage.Mob> lastMobs(Fake server, Gamer to) {
        List<PositionsMessage.Mob> last = null;
        for (PositionsMessage.Decoded message : server.decoded(to)) if (message.mobs() != null) last = message.mobs().mobs();
        return Objects.requireNonNull(last, "no mobs sent");
    }

    private static List<String> names(List<PositionsMessage.Player> players) {
        return Objects.requireNonNull(players).stream().map(PositionsMessage.Player::name).toList();
    }

    static final class Gamer {
        final UUID id = UUID.randomUUID();
        final String name;
        final boolean modded;
        double x, y, z;
        Beast riding;

        Gamer(String name, boolean modded, double x, double y, double z) {
            this.name = name;
            this.modded = modded;
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    record Beast(UUID id, int kind, double x, double y, double z) {
    }

    /** A server of plain objects: one dimension, every chunk loaded unless told otherwise. */
    /**
     * The world is named once, and keeps its name from one start to the next: the servers behind a
     * proxy share an address, and a client tells them apart by it.
     */
    @Test
    void namesTheWorldTheSameAtEveryStart() {
        Fake server = new Fake(world);
        Gamer alex = server.join("Alex", true, 0, 64, 0);
        new PublisherCore<>(server).run();
        String name = server.decoded(alex).get(0).world();
        assertNotNull(name);
        assertEquals(name, PublisherCore.worldName(world.resolve(PublisherCore.WORLD_FILE)));

        Fake again = new Fake(world);
        Gamer back = again.join("Alex", true, 0, 64, 0);
        new PublisherCore<>(again).run();
        assertEquals(name, again.decoded(back).get(0).world());
    }

    static final class Fake implements PublisherCore.Server<Gamer, Beast> {
        final Path world;
        final List<Gamer> online = new ArrayList<>();
        final List<Beast> mobs = new ArrayList<>();
        final Map<Gamer, List<byte[]>> sent = new HashMap<>();
        boolean loaded = true;

        Fake(Path world) {
            this.world = world;
        }

        Gamer join(String name, boolean modded, double x, double y, double z) {
            Gamer gamer = new Gamer(name, modded, x, y, z);
            online.add(gamer);
            return gamer;
        }

        void leave(Gamer gamer) {
            online.remove(gamer);
        }

        List<PositionsMessage.Decoded> decoded(Gamer to) {
            List<PositionsMessage.Decoded> read = new ArrayList<>();
            for (byte[] message : sent.getOrDefault(to, List.of())) read.add(Objects.requireNonNull(PositionsMessage.read(message)));
            return read;
        }

        @Override
        public boolean running() {
            return true;
        }

        @Override
        public boolean tell() {
            return true;
        }

        @Override
        public Path settingsFile() {
            return world.resolve("settings.json");
        }

        @Override
        public Path worldFolder() {
            return world;
        }

        @Override
        public Executor io() {
            return Runnable::run;
        }

        @Override
        public Supplier<List<PositionsMessage.Player>> importPlayers(boolean leaveOutSpectators) {
            return null;
        }

        @Override
        public List<Gamer> online() {
            return List.copyOf(online);
        }

        @Override
        public UUID id(Gamer player) {
            return player.id;
        }

        @Override
        public String name(Gamer player) {
            return player.name;
        }

        @Override
        public boolean canSend(Gamer player) {
            return player.modded;
        }

        @Override
        public void send(Gamer player, byte[] message) {
            sent.computeIfAbsent(player, key -> new ArrayList<>()).add(message);
        }

        @Override
        public boolean spectator(Gamer player) {
            return false;
        }

        @Override
        public boolean invisible(Gamer player) {
            return false;
        }

        @Override
        public PositionsMessage.Player position(Gamer player) {
            return new PositionsMessage.Player(player.name, player.x, player.y, player.z, 0f, OVERWORLD, true,
                    player.riding != null, player.riding != null ? player.riding.id() : null);
        }

        @Override
        public PositionsMessage.Look look(Gamer player) {
            return new PositionsMessage.Look("skin", null, List.of());
        }

        @Override
        public PublisherCore.Ride ride(Gamer player) {
            Beast mount = player.riding;
            return mount == null ? null : new PublisherCore.Ride(mount.id(), "minecraft:horse", 0, 0.85, 0, 0f, 0f);
        }

        @Override
        public String saveRide(Gamer player) {
            return "{Tame:1b}";
        }

        @Override
        public String team(String name) {
            return null;
        }

        @Override
        public List<String> dimensions() {
            return List.of(OVERWORLD);
        }

        @Override
        public Iterable<Beast> entities(String dimension) {
            return List.copyOf(mobs);
        }

        @Override
        public int kind(Beast entity) {
            return entity.kind();
        }

        @Override
        public UUID entityId(Beast entity) {
            return entity.id();
        }

        @Override
        public String dimensionOf(Beast entity) {
            return mobs.contains(entity) ? OVERWORLD : null;
        }

        @Override
        public boolean entitiesLoaded(String dimension, double x, double z) {
            return loaded;
        }

        @Override
        public PositionsMessage.Mob mob(Beast entity, int variant, String extra) {
            return new PositionsMessage.Mob(entity.id(), entity.x(), entity.y(), entity.z(), entity.kind(), OVERWORLD,
                    false, variant, extra);
        }

        /** What a mob's saved data reads as: read at once, unless a test says otherwise. */
        PublisherCore.Saved saved = new PublisherCore.Saved(0, null);

        @Override
        public PublisherCore.Saved read(Beast entity) {
            return saved;
        }
    }

    @Test
    void sharesNoSeedUnlessTheServerSaysOne() {
        Fake server = new Fake(world);
        Gamer alex = server.join("Alex", true, 0, 64, 0);
        new PublisherCore<>(server).run();
        PositionsMessage.Decoded seed = server.decoded(alex).stream().filter(message -> message.seed() != null)
                .findFirst().orElseThrow();
        assertEquals(PositionsMessage.Seed.NONE, seed.seed());
        assertNull(seed.players());
    }

    /**
     * A server that reads saved data on another thread (Folia) says a mob is not read yet: it is not
     * shared until it is, then shared with what was read, never with a variant left at 0.
     */
    @Test
    void waitsForAMobReadLater() {
        Fake server = new Fake(world);
        Gamer alex = server.join("Alex", true, 0, 64, 0);
        Beast horse = new Beast(UUID.randomUUID(), HORSE, 30, 64, 30);
        server.mobs.add(horse);
        server.saved = PublisherCore.Saved.LATER;
        PublisherCore<Gamer, Beast> core = new PublisherCore<>(server);
        for (int i = 0; i < 30; i++) core.run();
        assertTrue(lastMobs(server, alex).isEmpty(), "shared before its saved data was read");
        server.saved = new PublisherCore.Saved(513, "{Tame:1b}");
        server.sent.clear();
        for (int i = 0; i < 30; i++) core.run();
        PositionsMessage.Mob shared = lastMobs(server, alex).get(0);
        assertEquals(513, shared.variant());
        assertEquals("{Tame:1b}", shared.extra());
    }
}
