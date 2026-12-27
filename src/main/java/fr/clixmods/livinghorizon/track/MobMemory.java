package fr.clixmods.livinghorizon.track;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.reflect.TypeToken;
import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.JsonStore;
import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.Profile;
import fr.clixmods.livinghorizon.ambient.Herd;
import fr.clixmods.livinghorizon.compat.mob.MobCompats;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import fr.clixmods.livinghorizon.compat.terrain.depth.OcclusionQueries;
import fr.clixmods.livinghorizon.platform.Platform;
import fr.clixmods.livinghorizon.render.DepthFar;
import fr.clixmods.livinghorizon.render.Dissolve;
import fr.clixmods.livinghorizon.render.GhostRenderer;
import fr.clixmods.livinghorizon.render.TargetFps;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.TamableAnimal;
//? if >=26.2 {
/*import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.parrot.Parrot;
*///?} else {
import net.minecraft.world.entity.animal.FlyingAnimal;
//?}
//? if >=1.21.9
import net.minecraft.world.entity.decoration.Mannequin;
//? if >=1.21.2
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;

/**
 * The mobs this client has met, left where it last saw them once the server stops
 * sending them, doing a little loop of their own.
 *
 * <p>Nothing runs on the server and no AI runs here: a remembered mob is a copy that was
 * never added to the world, saved as the game saves it (so the horse keeps its coat,
 * the sheep its colour, the wolf its collar), that plays where it was an animation
 * chosen from the blocks around it ({@link MobPaths}, {@link MobMotion}): a stroll, a pause
 * to graze or look around, and back; a phantom or a ghast flies its own loop ({@link MobFlight}).
 * It is a picture of what lives there, not a simulation.
 * When the server sends the real mob again, the copy walks up to it first: the real one
 * is only drawn once the copy stands where it is.
 *
 * <p>In a single player world, where the server is right here, a remembered mob the server
 * still moves is followed instead ({@link ServerMobs}): the copy walks where the real one is.
 *
 * <p>Only mobs that stay put are worth remembering: animals do, hostile mobs despawn as
 * soon as nobody is around. Which ones is {@link FarConfig#mobTypes}, plus every mob with
 * a name tag ({@link FarConfig#rememberNamedMobs}), but never one of {@link FarConfig#hiddenMobs}.
 * A memory is dropped when the mob is seen dying, or when this client comes back within
 * range of where it was and it is not there any more.
 *
 * <p>Remembered per server across sessions, in {@code config/livinghorizon/mobs/<server>.json}.
 */
public final class MobMemory {
    /** One remembered mob. Gson writes every field that is not transient. */
    public static final class Remembered {
        UUID id;
        String type;
        String dimension;
        /** The world it lives in, told apart by its seed: null in a file from before worlds were told apart. */
        @Nullable Long world;
        double x, y, z;
        /** Where its body faces, as drawn: not where it last walked to, which a mob standing still keeps. */
        float yaw;
        /** Where its head turned, when it was just seen; NaN when not known, then the body's. */
        transient float head = Float.NaN;
        /**
         * Its saved data as text, as written in the file. Null while it is only held as a tag
         * ({@link #parsed}), as for a mob just met or built from the server's word: the text is
         * made when the file is written, off the game's thread, and kept from then on.
         */
        @Nullable String nbt;
        long seenAt;
        /** Published by the server (the field kept its name in saved files): dropped when the server drops it, which means it died. */
        boolean fromPack;
        /** Wore a name tag when last seen. */
        boolean named;
        /**
         * What it sat in when last seen (a minecart, a boat, another mob), the bottom of the stack:
         * its copy sits in that one's copy, or stays put when there is none.
         */
        @Nullable UUID vehicle;
        /** Foreseen by this client ({@link Foresight}), not shared by the server: it lets it go. */
        transient boolean foreseenHere;
        /**
         * Built from what the server said of it alone (kind, variant, age, what it wears), as that
         * text: rebuilt when the server says something else. Null for a mob this client saw.
         */
        @Nullable String packLook;
        /**
         * The ground around it, read whole where it was last remembered ({@link MobPaths.Ground#save()}):
         * it walks on it from the start next time, before the far world is read, or where it knows nothing.
         */
        @Nullable String ground;
        /**
         * Stood underground (a cave, a mine) where it is remembered; null until known
         * ({@link Underground}). Set on the game's thread, or by a far world read ({@link #placeUnderground}).
         */
        volatile @Nullable Boolean underground;

        transient @Nullable Entity puppet;
        /** Its culling box, kept with it for the frame's extraction ({@code CullBox.of}). */
        public final transient fr.clixmods.livinghorizon.render.CullBox.Kept cull = new fr.clixmods.livinghorizon.render.CullBox.Kept();
        /** Whether it is a mob as the list files it: 0 not known yet, 1 a mob, 2 another entity. */
        private transient byte creature;
        /** The animation it plays, chosen from the blocks around where it is remembered; null until read. */
        transient volatile MobPaths.@Nullable Choice choice;
        transient volatile boolean planning;
        /** Its ground was read with columns missing: when to read it again, and how many times it was. */
        transient int replanAt, replans;
        /** The choice whose ground is saved in {@link #ground}. */
        transient MobPaths.@Nullable Choice saved;
        /** Where its animation took it, where it looks. */
        transient @Nullable MobMotion motion;
        /** The real mob, sent again by the server, that the copy walks up to before it takes over. */
        transient @Nullable Entity handover;
        transient boolean failed;
        /**
         * Its saved data, being read off the game's thread, or the tag it was made from. Read by
         * every copy made of it and written out by the save: nothing may change it.
         */
        transient @Nullable CompletableFuture<CompoundTag> parsed;
        /** The server's word its look was last checked against: the same look is not checked again. */
        transient SharedPositions.@Nullable MobReport looked;
        transient @Nullable EntityType<?> entityType;
        transient int missingChecks;
        transient double distance;
        /** Forgotten while still on the list being drawn: not drawn again, nor rebuilt. */
        transient boolean gone;
        /** The single player server moves it now: the copy follows it instead of playing its animation. */
        transient boolean simulated;
        /** How the server last had it turned, body and head; NaN before its first answer. */
        transient float serverBody = Float.NaN, serverHead = Float.NaN;
        /** Too small or too far for its animation to show; kept between ticks for the hysteresis. */
        transient boolean still;
        /** The last choice that drew it ({@code MobMemory.choose}). */
        transient int chosenIn;
        /** Its row among the copies shown ({@link Glance}); -1 before it was ever shown. */
        transient int row = -1;
        /** The choice copy it was last part of ({@code MobMemory.prepare}). */
        transient int snapshotIn;
        /** The last round of guessed mobs that still wanted it ({@code MobMemory.foreseen}). */
        transient int wantedIn;
        /** Its {@link MobMotion} is settled: read by every tick without going to it, thousands of times. */
        transient boolean settled;
        /** Ticks it rested untouched since its clocks were last caught up ({@code MobMemory.catchUp}). */
        transient int owed;
        /** Not drawn for a moment and left where it is ({@link FarConfig#optFreezeHidden}), until the frame draws it again. */
        transient boolean frozen;
        /** Seated in its ride's copy ({@code MobMemory.ride}): got off it once that copy is gone. */
        transient boolean aboard;
        /** The tick in sixteen it is looked at again while it rests, from its id; -1 until worked out. */
        transient int slot = -1;
        /** When it was last drawn, in nanoseconds; 0 if never. */
        transient long drawnAt;
        /** A minecart still rolling along its rails, where the server keeps moving it; null once it stands. */
        transient @Nullable MinecartCoast coast;
        /** The tick the far world was last asked whether it is underground; 0 if never. */
        transient int undergroundAskedAt;
        transient volatile boolean undergroundAsking;

        /** The real mob stood there until it stopped being sent: perhaps in plain view, its copy drawn at once. */
        transient boolean tookOver;
        /** How much of its copy is there as it comes in or goes out. */
        public final transient Dissolve.Presence presence = new Dissolve.Presence();
        public boolean tookOver() { return tookOver; }
        /** Out of view or behind terrain: as it comes back, it is a copy like the others. */
        public void leftView() { tookOver = false; }

        /** Said by the renderer each frame it draws this copy. */
        public void drawn() { drawnAt = System.nanoTime(); }
        /** When it was last drawn, 0 for never: for the game tests. */
        public long drawnAt() { return drawnAt; }
        /** Left where it is while nobody drew it: {@link MobMemory#thaw} before it is drawn again. */
        public boolean frozen() { return frozen; }

        public UUID id() { return id; }
        public @Nullable Entity puppet() { return gone ? null : puppet; }
        /** {@code MobKinds.creature} of its copy, worked out once: asked of thousands of copies every frame. */
        public boolean creature(Entity copy) {
            if (creature == 0) creature = MobKinds.creature(copy.getType()) ? (byte) 1 : (byte) 2;
            return creature == 1;
        }
        public boolean waiting() { return !gone && puppet == null && !failed; }
        /** Resting untouched, its legs not caught up since ({@code MobMemory.catchUp}): still, whatever they say. */
        public boolean resting() { return settled || owed > 0; }
        /** The dimension it was seen in, by id ({@code minecraft:overworld}). */
        public String dimension() { return dimension; }
        public double x() { return x; }
        public double y() { return y; }
        public double z() { return z; }
        public String type() { return type; }
        public boolean fromPack() { return fromPack; }
        /** Known to stand underground ({@link Underground}). */
        public boolean underground() { return Boolean.TRUE.equals(underground); }
        /** Its saved data, as text, made now from its tag if need be; null while it is still being read. Game's thread. */
        public @Nullable String nbt() {
            CompletableFuture<CompoundTag> tag = parsed;
            if (nbt == null && tag != null && tag.isDone()) {
                CompoundTag read = tag.exceptionally(e -> null).join();
                if (read != null) nbt = read.toString();
            }
            return nbt;
        }
        /** When this client last had it loaded (or the server last said where it is), in milliseconds since the epoch. */
        public long seenAt() { return seenAt; }

        /** What the file keeps of it, for the save to write while this one lives on. */
        Remembered saved() {
            Remembered copy = new Remembered();
            copy.id = id;
            copy.type = type;
            copy.dimension = dimension;
            copy.world = world;
            copy.x = x;
            copy.y = y;
            copy.z = z;
            copy.yaw = yaw;
            copy.nbt = nbt;
            copy.seenAt = seenAt;
            copy.fromPack = fromPack;
            copy.named = named;
            copy.packLook = packLook;
            copy.ground = ground;
            copy.underground = underground;
            return copy;
        }
    }

    /** A mob to write: what the file keeps of it, the mob itself, and the tag its text is made from when it has none. */
    private record Saving(Remembered copy, Remembered mob, @Nullable CompletableFuture<CompoundTag> from) {
    }

    /** The text the save made of a mob's tag, handed back to the mob on the game's thread. */
    private record Told(Remembered mob, CompletableFuture<CompoundTag> from, String nbt) {
    }

    /** Seconds the save waits for the mobs' data to be read; closing waits twice that for the save. */
    private static final long SAVE_WAIT = 10;

    /** Writes {@code <}, {@code >}, {@code =} and {@code '} as they are, not as {@code \u003c} and so on: saved data is full of them. */
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    /**
     * What the game saves of a mob that never shows on it, left out of the file: a villager's
     * memories, what villagers say of the players, its trades. A mob scanned from the world
     * carries them all, several kilobytes for a villager.
     */
    private static final Set<String> UNSEEN = Set.of("Brain", "Gossips", "Offers");
    /** Where the game saves a pet's order to sit. */
    private static final String SITTING = "Sitting";
    /** Layout of the file: 1 is the list under {@code "mobs"}, with its version; 0 the bare list before it. */
    static final int VERSION = 1;
    /** Bounds the file; the oldest sightings go first. */
    private static final int MAX_REMEMBERED = 2000;
    /** Nanoseconds per tick for building puppets, so that a crowd does not cost one long frame. */
    private static final long BUILD_BUDGET = 2_000_000L;
    /**
     * Copies made the moment their mob stops being sent, whatever they cost: the few that leave together
     * as the player walks. Past the budget alone, the second of two was missing for a tick or two.
     */
    private static final int BUILT_AT_ONCE = 8;
    /** A copy not drawn for this long (nanoseconds) is frozen, with {@link FarConfig#optFreezeHidden}. */
    private static final long FREEZE_AFTER = 500_000_000L;
    /** Grounds asked for per tick, at most: a copy of a few sections each here, the rest off the game's thread. */
    private static final int READS_PER_TICK = 6;
    /** Mobs at most read from the blocks a second for {@link FarConfig#hideUndergroundMobs}, of those not known yet. */
    private static final int UNDERGROUND_CHECKS = 512;
    /** Mobs past the loaded chunks asked of the far world at once, whether underground. */
    private static final int FAR_UNDERGROUND_READS = 64;
    /** Ticks before the far world is asked again about a mob it said nothing of. */
    private static final int FAR_UNDERGROUND_RETRY = 1200;
    /** Saved data this short (a mob foreseen or built from what the server said) is read at once, never queued. */
    private static final int READ_AT_ONCE = 512;
    /** Copies the player sees are built first: this far either side of where they look. */
    private static final double SEEN_COS = Math.cos(Math.toRadians(70));
    /**
     * Ticks before a ground read with columns missing is read again - the far world may not
     * be open yet, as when the world was just entered - doubled each time, up to a minute.
     */
    private static final int REPLAN_FIRST = 40, REPLAN_MAX = 1200;
    /** Ticks between two looks for live mobs where this client holds no chunk ({@link #strand}). */
    private static final int STRAND_EVERY = 10;

    private final Map<UUID, Remembered> mobs = new LinkedHashMap<>();
    /** How far the server sends entities, in blocks, as of the last tick ({@link ServerView}). */
    private int renderBlocks;
    /** Mobs the server sends right now: never drawn twice. */
    private final Map<UUID, Entity> live = new HashMap<>();
    /**
     * Mobs riding something as of the last tick, and the bottom of their stack. The game makes a
     * vehicle's passengers get off before it says the vehicle left: by the time a villager in a
     * minecart is said to leave, it is not in it any more.
     */
    private final Map<UUID, UUID> riders = new HashMap<>();
    /** Real mobs kept out of the frame while their copy, or a guess that stands for them, walks up to them. */
    private final Map<Entity, Remembered> joining = new IdentityHashMap<>();
    /** The guessed mobs whose land is here, meeting the real ones. */
    private final GuessMeeting guesses = new GuessMeeting(this);
    /**
     * Per kind of mob, the farthest this server was seen to send one, in blocks across:
     * how near a remembered mob must be before its absence means something. Servers differ
     * a lot - vanilla sends animals as far as the view distance, Paper only to 48 blocks.
     */
    private final Map<MobCategory, Double> reach = new EnumMap<>(MobCategory.class);
    /** Per kind, the mobs the server stopped sending well inside the reach since the last look: how many, the nearest. */
    private final Map<MobCategory, double[]> dropped = new EnumMap<>(MobCategory.class);
    /** A mob just left or came back: choose what is drawn on the next tick, not in a second. */
    private boolean chooseSoon;
    /** Ticks until a choice is due for mobs forgotten since the last one; 0 when none is. */
    private int chooseIn;
    private static final int AFTER_FORGETTING = 5;
    /** Mobs were met since the limit was last looked at ({@link #trim}). */
    private boolean metMore;
    /** The mounts far players ride: their copy is drawn under the player, never on its own. */
    private Set<UUID> carried = Set.of();
    /**
     * Published mobs this client went to look at and did not find, with where the server had
     * them: not taken back from the server until it says they moved.
     */
    private final Map<UUID, Double> dismissed = new HashMap<>();
    /**
     * Mobs this client saw go (killed, despawned, taken away), with the first of the server's words
     * on the mobs ({@link SharedPositions#mobWords}) that is newer than that: the older ones still have them.
     */
    private final Map<UUID, Integer> departed = new HashMap<>();
    /** Mounts players took away as they logged off: never remembered when the server takes them out of the world. */
    private final Set<UUID> takenAway = new HashSet<>();
    /**
     * Mobs still in the level, but where this client holds no chunk, so that the game no longer
     * moves them ({@link #strand}): their copy stands in for them until their chunk is back.
     */
    private final Map<UUID, Entity> stranded = new HashMap<>();
    /** What the server shared, as last synced. */
    private @Nullable SharedPositions lastPack;
    private List<Remembered> shown = List.of();
    /**
     * The level {@link #shown} was put together in. The dimension changes between two ticks: until
     * the next one, the copies chosen there are not drawn in the new level.
     */
    private @Nullable ClientLevel shownIn;
    /** The mobs of a level left are being remembered: no copy of them is made to draw. */
    private boolean leaving;
    /** Mobs moved by this client out of its chunks are being remembered: never sent there, they say nothing of the reach. */
    private boolean stranding;
    /** Mobs that left since {@link #shown} was put together: added to it in one go, when it is next read. */
    private final List<Remembered> arriving = new ArrayList<>();
    /** The file being written; null before the first save. */
    private @Nullable CompletableFuture<Void> saving;
    /** The file, being read as the world opens: its mobs are taken in once it is read ({@link #adoptRead}). */
    private @Nullable CompletableFuture<List<Remembered>> reading;
    /** Mobs forgotten while the file was being read: not taken back from it. */
    private final Set<UUID> forgottenWhileReading = new HashSet<>();
    /** Texts the save made, for their mobs to keep: not made again at the next save. */
    private final Queue<Told> told = new ConcurrentLinkedQueue<>();
    private @Nullable Path file;
    private boolean firstVisit;
    /** The level the memory is read for: what unloads from any other one is not remembered. */
    private @Nullable ClientLevel bound;
    /** The seed of the world of {@link #bound}: what a memory must carry to be drawn. */
    private long world;
    private boolean dirty;
    private int clock;
    /** {@link FarConfig#hideUndergroundMobs} applies to the level of the last tick ({@link Underground#hiding}). */
    private boolean hidingUnderground;
    private double selfX, selfY, selfZ;
    private boolean selfKnown;
    /** Nanoseconds spent since the last tick building copies of mobs as they unloaded. */
    private long builtNow;
    private int builtCount;
    /** In a single player world, where the server has the remembered mobs. */
    private final ServerMobs serverMobs = new ServerMobs();
    /** Rounds of guessed mobs taken in, to mark those still wanted ({@link Remembered#wantedIn}). */
    private int foreseenRounds;
    /** The copies the server moved at its last answer ({@link Remembered#simulated}). */
    private final List<Remembered> followed = new ArrayList<>();
    /** The first animals of the land nobody explored, foreseen by this client. */
    private final Foresight foresight = new Foresight();
    private boolean scoping;

    public List<Remembered> shown() {
        if (!arriving.isEmpty()) {
            List<Remembered> next = new ArrayList<>(shown.size() + arriving.size());
            next.addAll(shown);
            next.addAll(arriving);
            arriving.clear();
            shown = Collections.unmodifiableList(next);
        }
        return shown;
    }

    /** What the frame reads of the copies shown without going to each ({@link Glance}). */
    private Glance glance = Glance.NONE;
    /** The copies this tick looked at, and may have moved: their rows are checked at its end ({@link #checkRows}). */
    private final List<Remembered> looked = new ArrayList<>();

    /** Forgets the rows of the copies this tick moved: the frame reads those from the copy itself again. */
    private void checkRows() {
        for (Remembered mob : looked) {
            Entity puppet = mob.puppet;
            if (puppet == null) glance.forget(mob);
            else glance.looked(mob, puppet.getX(), puppet.getY(), puppet.getZ(), Glance.facing(puppet));
        }
        looked.clear();
    }

    /** The rows of the copies of {@link #shown}, the list given: made again when the list was. */
    public Glance glance(List<Remembered> shown) {
        if (glance.of != shown) glance = glance.onto(shown);
        return glance;
    }

    /** Ticks counted since the game started: what a {@link Glance} row is kept until. */
    public int clock() {
        return clock;
    }

    /** The copies to draw in this level: none of another, chosen before the dimension changed. */
    public List<Remembered> shown(@Nullable ClientLevel level) {
        return level != null && level == shownIn ? shown() : List.of();
    }

    /** Draws nothing until the next choice. */
    private void showNone() {
        shown = List.of();
        arriving.clear();
        // Nothing kept of the copies let go: none of them rests any more.
        glance = Glance.NONE;
    }

    /** The first animals of the land nobody explored, foreseen by this client: the scan, the spyglass. */
    public Foresight foresight() {
        return foresight;
    }

    public int size() {
        return mobs.size();
    }

    /** Choices made so far, each copy marked with the last that drew it. */
    private int choices;

    /** Copies built last tick, and how many waited to be when it began. */
    private int lastBuilds, lastCandidates;

    /** How many mobs are remembered, and of which kind, for the Statistics screen. */
    public record Stats(int remembered, int met, int shared, int guessed, int chosen, int built, int waiting,
                        int reading, int builtLastTick, int candidatesLastTick, @Nullable Path file) {
    }

    public Stats stats() {
        int met = 0, shared = 0, guessed = 0, built = 0, waiting = 0, reading = 0;
        for (Remembered mob : mobs.values()) {
            if (mob.fromPack) shared++;
            else if (mob.foreseenHere) guessed++;
            else met++;
        }
        for (Remembered mob : shown()) {
            if (mob.puppet() != null) built++;
            else if (mob.waiting()) {
                waiting++;
                if (mob.parsed != null && !mob.parsed.isDone()) reading++;
            }
        }
        return new Stats(mobs.size(), met, shared, guessed, shown.size(), built, waiting, reading, lastBuilds, lastCandidates, file);
    }

    /**
     * For {@code /livinghorizon debug copies}: every copy drawn within {@code radius} blocks across
     * of the player, with what decides whether it goes: guessed, shared by the server or seen; where
     * it was remembered and where it is drawn; whether its chunk is loaded; whether a real mob with
     * its id is sent, and in the world; walking up to it, stranded; and how close a copy of its kind
     * is forgotten when its mob is missing. Nearest first. Technical English, as the log is.
     */
    public List<String> describeNear(ClientLevel level, double x, double z, double radius) {
        List<Remembered> near = new ArrayList<>();
        for (Remembered mob : shown()) {
            Entity puppet = mob.puppet();
            if (puppet != null && Math.hypot(puppet.getX() - x, puppet.getZ() - z) <= radius) near.add(mob);
        }
        near.sort(Comparator.comparingDouble((Remembered mob) -> Math.hypot(mob.puppet.getX() - x, mob.puppet.getZ() - z)));
        List<String> lines = new ArrayList<>(near.size());
        for (Remembered mob : near) {
            Entity puppet = mob.puppet;
            Entity real = live.get(mob.id);
            String kind = SeedDraws.foreseen(mob.id) ? "guessed" : mob.fromPack ? "shared by the server" : "seen";
            boolean held = level.getChunkSource().hasChunk(Mth.floor(mob.x) >> 4, Mth.floor(mob.z) >> 4);
            double range = nearRange(type(mob));
            double across = Math.hypot(mob.x - x, mob.z - z);
            lines.add(String.format(java.util.Locale.ROOT,
                    "%s %s, id %s: drawn at %.1f %.1f %.1f (%.0f blocks), remembered at %.1f %.1f %.1f (%.1f off), "
                            + "its chunk %s; real one %s%s%s; forgotten when missing within %.0f blocks (%s, %d looks)%s",
                    mob.type, kind, mob.id, puppet.getX(), puppet.getY(), puppet.getZ(),
                    Math.hypot(puppet.getX() - x, puppet.getZ() - z), mob.x, mob.y, mob.z,
                    Math.hypot(puppet.getX() - mob.x, puppet.getZ() - mob.z), held ? "loaded" : "not loaded",
                    real == null ? "not sent" : inWorld(level, real) ? "sent, in the world" : "sent, NOT in the world",
                    mob.handover != null ? ", walking up to it" : guesses.waits(mob) ? ", waiting for a real one" : "",
                    stranded.containsKey(mob.id) ? ", stranded" : "",
                    range, across < range ? "inside" : "outside", mob.missingChecks,
                    mob.world == null || mob.world != world ? ", OTHER WORLD" : ""));
        }
        return lines;
    }

    /** Whether the level holds this very entity: one told arriving may never have joined it. */
    static boolean inWorld(ClientLevel level, Entity entity) {
        return !entity.isRemoved() && level.getEntity(entity.getId()) == entity;
    }

    /** The mobs and boats the server sends right now. */
    public Collection<Entity> live() {
        return live.values();
    }

    /** A real mob its copy, or the guess that stands for it, is still walking up to: not drawn yet. */
    public boolean hides(Entity entity) {
        return !joining.isEmpty() && joining.containsKey(entity) || guesses.hides(entity);
    }

    /** A guessed mob whose land is here, its real mob not yet: drawn there for a moment only ({@link GuessMeeting}). */
    public boolean awaitsReal(Remembered mob) {
        return guesses.waits(mob);
    }

    /** A copy walking up to its real mob: drawn however close it is. */
    public boolean handingOver(Remembered mob) {
        return mob.handover != null;
    }

    /** How far this server was seen sending each kind of mob, for the debug panel. */
    public Map<MobCategory, Double> reach() {
        return reach;
    }

    /** Every remembered mob of a dimension, drawn or not, for the debug view. */
    public List<Remembered> remembered(String dimension) {
        List<Remembered> here = new ArrayList<>();
        for (Remembered mob : mobs.values()) {
            if (mob.dimension.equals(dimension) && isHere(mob) && !live.containsKey(mob.id)) here.add(mob);
        }
        return here;
    }

    /**
     * The mobs far players ride, told each tick: a mount is drawn under its rider, so the copy
     * remembered on its own (met, or published by the server) is left out at once.
     */
    void carried(Set<UUID> ids) {
        if (ids.equals(carried)) return;
        carried = Set.copyOf(ids);
        if (shown().stream().anyMatch(mob -> carried.contains(mob.id))) {
            shown = shown.stream().filter(mob -> !carried.contains(mob.id)).toList();
        }
        chooseSoon = true;
    }

    /** The remembered mob with this id, in this world: null when none is. */
    @Nullable Remembered known(UUID id) {
        Remembered mob = mobs.get(id);
        return mob != null && isHere(mob) ? mob : null;
    }

    /** A new copy of a remembered mob, for a far player to ride: null when it cannot be made. */
    @Nullable Entity copy(Remembered mob, ClientLevel level) {
        EntityType<?> type = type(mob);
        CompoundTag tag = tag(mob);
        Entity entity = type == null || tag == null ? null : Puppets.create(type, level);
        if (entity == null) return null;
        try {
            EntityNbt.load(entity, level, tag);
            MobCompats.loaded(entity, tag);
        } catch (RuntimeException e) {
            return null;
        }
        Puppets.inWater(entity);
        entity.setPos(mob.x, mob.y, mob.z);
        entity.setYRot(mob.yaw);
        entity.setOldPosAndRot();
        return entity;
    }

    // --- Lifecycle ---------------------------------------------------------------------

    void open(String server) {
        close();
        file = Platform.configDir()
                .resolve("livinghorizon").resolve("mobs").resolve(RestingPlayers.safe(server) + ".json");
        foresight.open(Platform.configDir().resolve("livinghorizon").resolve("foreseen").resolve(RestingPlayers.safe(server)));
        fr.clixmods.livinghorizon.compat.terrain.world.GroundMemory.open(
                Platform.configDir().resolve("livinghorizon").resolve("ground").resolve(RestingPlayers.safe(server)));
        // No file yet: the mod has never been in this world.
        firstVisit = !Files.exists(file);
        if (firstVisit) return;
        // Read off the game's thread, a few megabytes on a big server; taken in on a tick.
        Path from = file;
        reading = SaveThread.supply(() -> read(from));
    }

    /**
     * The mobs of the file, once it is read; {@code wait} for it, as before a save, which must
     * not write the file without them. A mob met, shared or forgotten since the world opened is
     * newer than the file, which does not take it back. The file's come first, as the oldest.
     */
    private void adoptRead(boolean wait) {
        CompletableFuture<List<Remembered>> read = reading;
        if (read == null || (!wait && !read.isDone())) return;
        reading = null;
        List<Remembered> saved;
        try {
            saved = read.get(SAVE_WAIT, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            saved = List.of();
        } catch (Exception e) {
            LivingHorizonClient.LOGGER.warn("Living Horizon: could not read the remembered mobs", e);
            saved = List.of();
        }
        Map<UUID, Remembered> merged = new LinkedHashMap<>();
        for (Remembered mob : saved) {
            // A memory with no world cannot be told from another world's: dropped.
            if (mob.world == null || mobs.containsKey(mob.id) || live.containsKey(mob.id)
                    || forgottenWhileReading.contains(mob.id) || takenAway.contains(mob.id)) continue;
            merged.put(mob.id, mob);
        }
        forgottenWhileReading.clear();
        if (merged.isEmpty()) return;
        merged.putAll(mobs);
        mobs.clear();
        mobs.putAll(merged);
        chooseSoon = true;
    }

    /**
     * The mobs saved in a file: none when it does not read, then kept aside ({@link JsonStore}),
     * so that saving the memory again does not write over what it held.
     */
    static List<Remembered> read(Path file) {
        JsonElement root = JsonStore.read(file);
        if (root == null) return List.of();
        try {
            JsonStore.Versioned saved = JsonStore.unwrap(root, "mobs");
            if (saved == null) throw new IllegalStateException("not a list of mobs");
            if (saved.version() > VERSION) JsonStore.keepNewer(file, saved.version());
            return read(saved.data());
        } catch (RuntimeException e) {
            JsonStore.keepBad(file, e);
            return List.of();
        }
    }

    /** The mobs of a list as saved; those missing what they need are left out. */
    static List<Remembered> read(JsonElement list) {
        List<Remembered> read = GSON.fromJson(list, new TypeToken<List<Remembered>>() { }.getType());
        if (read == null) return List.of();
        List<Remembered> kept = new ArrayList<>(read.size());
        for (Remembered mob : read) {
            if (mob != null && mob.id != null && mob.type != null && mob.dimension != null) kept.add(mob);
        }
        return kept;
    }

    /** Writes the mobs as {@link #read(Path)} reads them back. */
    static void write(Collection<Remembered> mobs, Writer writer) throws IOException {
        JsonStore.writeVersioned(writer, GSON, VERSION, "mobs", new ArrayList<>(mobs));
    }

    /** True once per world the mod has never been in before: the cue for a first scan. */
    boolean takeFirstVisit() {
        boolean first = firstVisit;
        firstVisit = false;
        return first;
    }

    void close() {
        save();
        // Written before the next world reads its file, or the game quits.
        SaveThread.await(saving, SAVE_WAIT * 2, "writing the remembered mobs");
        saving = null;
        reading = null;
        forgottenWhileReading.clear();
        told.clear();
        foresight.close();
        fr.clixmods.livinghorizon.compat.terrain.world.GroundMemory.close();
        firstVisit = false;
        mobs.clear();
        live.clear();
        riders.clear();
        joining.clear();
        guesses.clear();
        reach.clear();
        dropped.clear();
        dismissed.clear();
        departed.clear();
        takenAway.clear();
        stranded.clear();
        showNone();
        shownIn = null;
        chooseSoon = false;
        file = null;
        bound = null;
        selfKnown = false;
        serverMobs.reset();
        followed.clear();
    }

    /** Puppets belong to one level. */
    void forgetPuppets(ClientLevel current) {
        // The real mobs of the level left: Forge and NeoForge never unload them as the dimension
        // changes, and they were drawn at their old place in the new one. Remembered there instead.
        List<Entity> left = new ArrayList<>();
        for (Entity entity : live.values()) {
            if (entity.level() != current) left.add(entity);
        }
        leaving = true;
        try {
            for (Entity entity : left) {
                if (entity.level() instanceof ClientLevel old) onUnload(entity, old);
                live.remove(entity.getUUID(), entity);
            }
        } finally {
            leaving = false;
        }
        for (Remembered mob : mobs.values()) {
            mob.puppet = null;
            mob.motion = null;
            mob.handover = null;
            mob.failed = false;
            mob.simulated = false;
        }
        joining.clear();
        guesses.clear();
        stranded.clear();
        showNone();
        serverMobs.reset();
        followed.clear();
    }

    // --- What the server sends and stops sending ----------------------------------------

    /**
     * Seen live: the memory is out of date, the real one is here. A copy on screen walks
     * up to it first, so that the mob does not jump from where the copy was.
     */
    public void onLoad(Entity entity) {
        if (rememberable(entity)) {
            live.put(entity.getUUID(), entity);
            discover(entity);
        }
        // Back in the world with its rider: remembered again once it leaves.
        takenAway.remove(entity.getUUID());
        departed.remove(entity.getUUID());
        Remembered mob = mobs.get(entity.getUUID());
        if (mob != null && joins(mob, entity)) {
            join(mob, entity);
            return;
        }
        if (mob != null && mob.puppet != null && Dissolve.lately(mob.drawnAt)) Dissolve.takesOver(entity, mob.presence);
        forget(entity.getUUID());
        guesses.sent(entity);
    }

    /** A copy, or the guess that stands for this mob, walks up to it: the real one is out of view until it is there. */
    void join(Remembered mob, Entity real) {
        walkTo(mob, real);
        joining.put(real, mob);
        Dissolve.takesOver(real, mob.presence);
    }

    /** A copy leaves its own animation to walk to a real mob. */
    void walkTo(Remembered mob, Entity real) {
        wake(mob, clock);
        mob.handover = real;
    }

    /** A real mob gone before its copy reached it: the copy, which carries on, or waits for another when it was a guess. */
    private @Nullable Remembered part(Entity real) {
        Remembered joined = joining.remove(real);
        if (joined == null) return null;
        joined.handover = null;
        if (SeedDraws.foreseen(joined.id) && !guesses.keep(joined)) forget(joined.id);
        return joined;
    }

    /** Shows a real mob kept out of view for a guess still on its way, which is returned; null when none is. */
    @Nullable Remembered release(Entity real) {
        Remembered lead = joining.get(real);
        if (lead == null || !SeedDraws.foreseen(lead.id)) return null;
        return joining.remove(real);
    }

    /** A real mob as it stands now, by its id: sent, or drawn as a copy; null when neither. */
    @Nullable Entity standing(UUID id) {
        Entity real = live.get(id);
        if (real != null) return real;
        Remembered mob = mobs.get(id);
        return mob == null ? null : mob.puppet();
    }

    /** Not drawn for a moment: nobody would see it walk. */
    boolean unseen(Remembered mob) {
        return System.nanoTime() - mob.drawnAt > FREEZE_AFTER;
    }

    /** Whether the server tells this client of the real mobs where this one stands. */
    boolean shares(Remembered mob) {
        return lastPack != null && lastPack.covers(mob.dimension, mob.x, mob.z);
    }

    /**
     * A copy drawn now, on its own feet, not so far from the real one that walking up to it would
     * take long ({@code joinMaxDistance}). It walks there, faster with the player close
     * ({@link #hurry}), and the real one takes over where and as the copy stands: never a jump,
     * nor a frame with neither.
     */
    private boolean joins(Remembered mob, Entity real) {
        int far = FarConfig.get().joinMaxDistance;
        return far > 0 && !mob.gone && mob.handover == null && mob.puppet instanceof LivingEntity puppet
                && real instanceof LivingEntity && !real.isPassenger() && !real.isVehicle()
                && shown().contains(mob) && puppet.distanceToSqr(real) < (double) far * far;
    }

    /**
     * How many times its own pace a copy walks to its real mob: faster while the player is close
     * to either ({@code joinHurryDistance}), where the real one kept out of view is missed.
     */
    private double hurry(Entity puppet, Entity real, FarConfig config) {
        int near = config.joinHurryDistance;
        if (near <= 0 || !selfKnown) return 1;
        double limit = (double) near * near;
        boolean close = puppet.distanceToSqr(selfX, selfY, selfZ) < limit || real.distanceToSqr(selfX, selfY, selfZ) < limit;
        return close ? Math.max(1, config.joinHurrySpeed / 100.0) : 1;
    }

    /** A tick of a copy's walk to a real mob: true once it is there, or cannot go any more. */
    boolean walkUp(Remembered mob, Entity real, FarConfig config) {
        looked.add(mob);
        // Sitting or standing as the real one is, which may have got up meanwhile.
        if (mob.puppet() instanceof TamableAnimal pet && real instanceof TamableAnimal live) {
            pet.setInSittingPose(live.isInSittingPose());
        }
        catchUp(mob);
        return real.isRemoved() || !(mob.puppet() instanceof LivingEntity puppet)
                || motion(mob).follow(puppet, mob, real, hurry(puppet, real, config), config);
    }

    /** Its copy reached the real mob, or cannot any more: the real one takes over. */
    void handOver(Remembered mob) {
        Entity real = mob.handover;
        if (real != null) joining.remove(real, mob);
        mob.handover = null;
        // A guess on its real mob is let go at once, never seen going over it; one that gave up on the way
        // goes in smoke, or little by little: the real one was never where it stands.
        if (SeedDraws.foreseen(mob.id) && real != null && mob.puppet != null
                && (mob.puppet.distanceToSqr(real) <= 4 || poof(mob))) mob.drawnAt = 0;
        if (mobs.get(mob.id) == mob) forget(mob.id);
    }

    /**
     * Which world a level is: its seed, as the server sends it (hashed). Dimensions of one
     * world share it, and so do two names or two addresses that lead to different worlds
     * only by it - a proxy, a multiworld plugin, two saves called the same.
     */
    private static long worldOf(ClientLevel level) {
        // 26.4 no longer sends the hashed seed: one world per name or address there.
        //? if >=26.4 {
        /*return 0;
        *///?} else
        return level.getBiomeManager().biomeZoomSeed;
    }

    private boolean isHere(Remembered mob) {
        return mob.world != null && mob.world == world;
    }

    /** Dropped from memory, and from the frame at once rather than at the next choice. */
    void forget(UUID id) {
        if (reading != null) forgottenWhileReading.add(id);
        Remembered mob = mobs.remove(id);
        if (mob == null) return;
        if (mob.handover != null) joining.remove(mob.handover, mob);
        mob.handover = null;
        guesses.forgotten(mob);
        dissolve(mob);
        mob.gone = true;
        mob.puppet = null;
        glance.forget(mob);
        dirty = true;
        // Gone from the frame already: the choice only fills its place, within a few ticks, one
        // for all those forgotten meanwhile. One at every mob forgotten was several a second.
        if (chooseIn == 0) chooseIn = AFTER_FORGETTING;
    }

    /**
     * Its copy is let go: on screen until now, it goes out little by little ({@link Dissolve}). Not one
     * whose mob is drawn in its place, by the game, or under the player riding it.
     */
    private void dissolve(Remembered mob) {
        if (mob.puppet == null || !Dissolve.lately(mob.drawnAt) || live.containsKey(mob.id) || carried.contains(mob.id)) return;
        Dissolve.leave(mob.id, mob.puppet, mob.presence);
    }

    /**
     * Forgotten because the mob is not there any more (died, despawned, never was): a copy the
     * player was looking at goes in the puff of smoke the game shows as a mob dies, if the
     * settings ask for it ({@link FarConfig#vanishPuff}), little by little otherwise ({@link #dissolve}).
     */
    void vanish(UUID id) {
        Remembered mob = mobs.get(id);
        // Gone in the smoke: nothing of it left to go out little by little.
        if (mob != null && poof(mob)) mob.drawnAt = 0;
        forget(id);
    }

    /**
     * The game's puff of smoke where a copy drawn a moment ago stands, as {@code LivingEntity.makePoofParticles}
     * makes it, and as the game's Particles setting allows. An enderman leaves the specks of its teleport.
     * False when there is none.
     */
    private static boolean poof(Remembered mob) {
        if (!FarConfig.get().vanishPuff) return false;
        Entity puppet = mob.puppet;
        if (mob.gone || puppet == null || !Dissolve.lately(mob.drawnAt)) return false;
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || puppet.level() != level || minecraft.player == null
                || puppet.distanceToSqr(minecraft.player) > POOF_RANGE * POOF_RANGE) return false;
        // The game's Particles setting, as for its own smoke: Decreased drops a third, Minimal all of it.
        // Its order (All, Decreased, Minimal) is the same on every version; its class moved in 1.21.2.
        int particles = minecraft.options.particles().get().ordinal();
        if (particles >= 2) return false;
        var random = java.util.concurrent.ThreadLocalRandom.current();
        if (puppet.getType() == EntityType.ENDERMAN) {
            // An enderman teleports away instead: the purple specks the game scatters over its body as it goes.
            for (int i = 0; i < 128; i++) {
                if (particles == 1 && random.nextInt(3) == 0) continue;
                level.addAlwaysVisibleParticle(ParticleTypes.PORTAL, true,
                        puppet.getX() + (random.nextDouble() - 0.5) * puppet.getBbWidth() * 2.0,
                        puppet.getY() + random.nextDouble() * puppet.getBbHeight(),
                        puppet.getZ() + (random.nextDouble() - 0.5) * puppet.getBbWidth() * 2.0,
                        (random.nextFloat() - 0.5f) * 0.2f, (random.nextFloat() - 0.5f) * 0.2f,
                        (random.nextFloat() - 0.5f) * 0.2f);
            }
            return true;
        }
        for (int i = 0; i < 20; i++) {
            if (particles == 1 && random.nextInt(3) == 0) continue;
            // Past the game's 32 blocks for particles too: the copies are mostly farther than that.
            level.addAlwaysVisibleParticle(ParticleTypes.POOF, true, puppet.getRandomX(1.0), puppet.getRandomY(),
                    puppet.getRandomZ(1.0), random.nextGaussian() * 0.02, random.nextGaussian() * 0.02,
                    random.nextGaussian() * 0.02);
        }
        return true;
    }

    /** Blocks within which a vanishing copy leaves a puff: farther, it is a speck on screen. */
    private static final double POOF_RANGE = 160;

    /**
     * A mount a far player got off, where its copy under them was: it stays there, rather than
     * walk from where it was remembered before it was ridden. What the server last said of it is
     * older than that, and is not taken until it says something new.
     */
    void released(UUID id, Vec3 at, float yaw) {
        Remembered mob = mobs.get(id);
        if (mob == null || live.containsKey(id) || !isHere(mob)) return;
        mob.x = at.x;
        mob.y = at.y;
        mob.z = at.z;
        mob.yaw = yaw;
        mob.head = Float.NaN;
        mob.puppet = null;
        glance.forget(mob);
        mob.motion = null;
        mob.choice = null;
        mob.saved = null;
        mob.ground = null;
        mob.failed = false;
        setAside(id);
        dirty = true;
        chooseSoon = true;
    }

    /** A mount a player took with them as they logged off: it rests under them, not here. */
    void forgetRidden(UUID id) {
        forget(id);
        takenAway.add(id);
        // What the server last said of it is older than that: not taken back until it says something new.
        setAside(id);
    }

    /**
     * What the server last shared of a mob is older than what this client knows of it now (it got
     * off a mount, rode away): not taken back from it ({@link #sync}) until the server says
     * something new, or the copy would come back where that old word had it.
     */
    private void setAside(UUID id) {
        SharedPositions.MobReport report = lastPack == null ? null : lastPack.readMob(id);
        if (report != null) dismissed.put(id, report.x() + report.y() * 31 + report.z() * 961);
    }

    /**
     * This client knows the mob is gone, and the server's word on the mobs, a few seconds old, still
     * has it: read again, it brought back a copy standing where the mob was before (issue #524).
     */
    private void wentAway(UUID id) {
        if (lastPack != null) departed.put(id, freshWord(lastPack.mobWords()));
    }

    /**
     * The first word on the mobs surely newer than now, {@code heard} being the last one received:
     * the next may come at once, with the mobs as they were up to a second before; the one after
     * it comes seconds later.
     */
    static int freshWord(int heard) {
        return heard + 2;
    }

    /**
     * Taken out of the world by the server where it would still send it, so gone, not out of range:
     * around the player as they stand now, not where they teleported from. In a single player world
     * how far mobs are sent is known; on a server it is learnt, and only the nearest are sure.
     */
    private boolean goneInSight(Entity mob, ClientLevel level) {
        Entity.RemovalReason reason = mob.getRemovalReason();
        // Unloaded with its chunk or its level: not gone.
        if (reason == null || !reason.shouldDestroy() || !held(level, mob)) return false;
        LocalPlayer self = Minecraft.getInstance().player;
        if (self == null || self.level() != level) return false;
        double near = Minecraft.getInstance().getSingleplayerServer() != null ? nearRange(mob.getType())
                : goneNear(sent(mob.getType()), renderBlocks);
        return Math.hypot(mob.getX() - self.getX(), mob.getZ() - self.getZ()) < near;
    }

    /** No longer sent: remembered if it walked out of range, forgotten if it died. */
    public void onUnload(Entity entity, ClientLevel level) {
        // Remembered when it was stranded, and its copy flies or walks on from there.
        if (stranded.remove(entity.getUUID(), entity)) return;
        live.remove(entity.getUUID());
        // Left with its level, not stopped being sent: says nothing of how far the server sends.
        if (!leaving && level == bound && rememberable(entity)) unlearnReach(entity);
        // Sent there until now: the server sends that kind at least this far.
        if (!leaving && !stranding && level == bound && rememberable(entity)) learnReach(entity);
        // Gone again before its copy reached it: that copy carries on from where it got to.
        Remembered joined = part(entity);
        // A guess that stood for it: the real one's own copy goes on from where it got to, below.
        boolean guessed = joined != null && SeedDraws.foreseen(joined.id);
        Entity joinedPuppet = joined != null && !guessed && mobs.get(joined.id) == joined ? joined.puppet : null;
        // The old level's mobs unload while the new one is already being read: they would
        // be filed under the new world.
        if (file == null || (bound != null && level != bound) || !rememberable(entity)) return;
        Entity mob = entity;
        FarConfig config = FarConfig.get();
        if (!config.shows(MobKinds.creature(mob.getType())) || !worthRemembering(mob, config)) return;
        boolean dead = dying(mob);
        if (!dead && (carriesPlayer(mob) || takenAway.contains(mob.getUUID()))) {
            forget(mob.getUUID());
            return;
        }
        if (dead || goneInSight(mob, level)) {
            // Taken away alive: its picture goes little by little, as below.
            if (!dead && GhostRenderer.pictured(mob)) Dissolve.leave(mob);
            forget(mob.getUUID());
            wentAway(mob.getUUID());
            return;
        }
        // Gone right next to us: killed, despawned, picked up - not out of range. Next to us is
        // well inside where this server sends that kind: a server that stops sending mobs at 24
        // blocks drops every one of them closer than 32, and none of them was remembered.
        if (selfKnown && Math.hypot(mob.getX() - selfX, mob.getZ() - selfZ) < goneNear(sent(mob.getType()), renderBlocks)) {
            // Its picture, which the mod drew, goes little by little; the game's own model as the game has it.
            if (GhostRenderer.pictured(mob)) Dissolve.leave(mob);
            forget(mob.getUUID());
            return;
        }
        CompoundTag tag = snapshot(mob, level);
        if (tag == null) return;
        // The game saves a pet's order to sit, which only the server knows: on this client it
        // always says no, and the copy would stand up. What the client sees goes in its place.
        if (sitting(mob)) tag.putBoolean(SITTING, true);
        // The body as the game drew it: a mob standing still turns it, not its yaw.
        float body = mob instanceof LivingEntity living ? living.yBodyRot : mob.getYRot();
        remember(new MobScan.Found(mob.getUUID(), EntityType.getKey(mob.getType()).toString(),
                mob.getX(), mob.getY(), mob.getZ(), body, tag, mob.hasCustomName(),
                mob.isPassenger() ? mob.getRootVehicle().getUUID() : riders.get(mob.getUUID())),
                level.dimension().identifier().toString(), worldOf(level));
        Remembered fresh = mobs.get(entity.getUUID());
        if (fresh != null) {
            fresh.tookOver = true;
            Dissolve.copies(entity, fresh.presence);
            OcclusionQueries.takesOver(fresh.id);
            fresh.underground = Underground.at(level, mob.getX(), mob.getY(), mob.getZ());
            if (mob instanceof LivingEntity living) fresh.head = living.yHeadRot;
            fresh.coast = MinecartCoast.of(mob, mob.isVehicle() || riders.containsValue(mob.getUUID()));
            if (joinedPuppet != null) {
                fresh.puppet = joinedPuppet;
                fresh.motion = joined.motion;
            }
            showNow(fresh, level, config);
            if (guessed) guesses.giveWay(joined, fresh);
        }
        metMore = true;
    }

    /**
     * Drawn from this frame on. The server's packets are read every frame, but the game ticks
     * every 50 ms: waiting for the next tick to choose and build the copy left the frames in
     * between with neither the real mob nor its copy. The next choice puts the list in order.
     */
    void showNow(Remembered mob, ClientLevel level, FarConfig config) {
        if (leaving || level != shownIn || TargetFps.most(config, creature(mob), 1) <= 0 || carried.contains(mob.id)) return;
        if (mob.underground() && Underground.hiding(level, config)) return;
        if (mob.puppet == null) {
            // A crowd unloaded at once (a teleport) is left to the ticks and their budget.
            if (config.optBackgroundBuild && builtCount >= BUILT_AT_ONCE && builtNow >= BUILD_BUDGET) return;
            long started = System.nanoTime();
            build(mob, level);
            builtNow += System.nanoTime() - started;
            builtCount++;
            if (mob.puppet == null) return;
        }
        mob.distance = distance(mob.x, mob.y, mob.z);
        // A crowd that left at once is added to the list in one go, not one copy of it per mob.
        arriving.add(mob);
    }

    /**
     * What a scan of the world found ({@link MobScan}): every mob of the chunks it read,
     * remembered as if met there. A mob remembered in those chunks and not found any more
     * is gone. Returns how many were found.
     */
    public int adopt(MobScan.Result scan) {
        if (file == null || bound == null) return 0;
        Set<UUID> found = new HashSet<>();
        for (MobScan.Found mob : scan.mobs()) found.add(mob.id());
        List<UUID> gone = new ArrayList<>();
        for (Remembered mob : mobs.values()) {
            if (mob.dimension.equals(scan.dimension()) && isHere(mob) && !found.contains(mob.id) && !live.containsKey(mob.id)
                    && scan.covers(mob.x, mob.z)) {
                gone.add(mob.id);
            }
        }
        gone.forEach(this::forget);
        // Farthest first: past the limit, the oldest go first, so the nearest stay.
        List<MobScan.Found> sorted = new ArrayList<>(scan.mobs());
        sorted.sort(Comparator.comparingDouble((MobScan.Found mob) -> distance(mob.x(), mob.y(), mob.z())).reversed());
        int count = 0;
        for (MobScan.Found mob : sorted) {
            if (live.containsKey(mob.id())) continue;
            dismissed.remove(mob.id());
            remember(mob, scan.dimension(), world);
            count++;
        }
        metMore = true;
        return count;
    }

    private void remember(MobScan.Found mob, String dimension, long world) {
        Remembered memory = new Remembered();
        memory.id = mob.id();
        memory.type = mob.type();
        memory.dimension = dimension;
        memory.world = world;
        memory.x = mob.x();
        memory.y = mob.y();
        memory.z = mob.z();
        memory.yaw = mob.yaw();
        // Already read: the copy takes over on the next tick, where the real one was. Its text
        // is made when the file is written, off the game's thread.
        memory.parsed = CompletableFuture.completedFuture(mob.nbt());
        memory.seenAt = System.currentTimeMillis();
        memory.named = mob.named();
        memory.vehicle = mob.vehicle();
        forget(memory.id);
        mobs.put(memory.id, memory);
        chooseSoon = true;
        dirty = true;
    }

    /**
     * The mobs met, the oldest first, past {@link #MAX_REMEMBERED}. Not counted, and never let go here:
     * the animals foreseen from the seed, as many as the server shares and this client foresees,
     * <i>Max Mobs</i> at most ({@link Foresight#wanted}), which this file never holds ({@link Foresight}
     * keeps its own); those the server shares, a few thousand at most, whose copy was made again at its
     * next word; and those drawn now. Let go as any other mob unloaded, distant mobs blinked over and
     * over in a world with many, the player standing still.
     */
    private void trim() {
        metMore = false;
        if (mobs.size() <= MAX_REMEMBERED) return;
        Set<UUID> kept = new HashSet<>(lastPack == null ? Set.of() : lastPack.mobs());
        for (Remembered mob : shown()) kept.add(mob.id);
        // Forgotten as any other: only taken out of the map, a copy stayed drawn for good, and
        // nothing could forget it any more (issue #502).
        pastLimit(mobs.keySet(), kept, MAX_REMEMBERED).forEach(this::forget);
    }

    /** Of the mobs remembered, the oldest first, those to let go to keep {@code most} besides the foreseen and the {@code kept}. */
    static List<UUID> pastLimit(Collection<UUID> remembered, Set<UUID> kept, int most) {
        List<UUID> met = new ArrayList<>();
        for (UUID id : remembered) {
            if (!SeedDraws.foreseen(id) && !kept.contains(id)) met.add(id);
        }
        return met.subList(0, Math.max(0, met.size() - most));
    }

    /**
     * Mobs, boats - a parked boat vanishes from far away just like an animal - other vehicles,
     * other mods' aircraft and cars among them ({@link Vehicles}), mannequins, the skinned
     * figures that Distant Friends stands far away as fake players, and the body parts of
     * another mod's chained mobs ({@link Segments}), which are not always mobs.
     */
    static boolean rememberable(Entity entity) {
        // Mannequins came in 1.21.9.
        //? if >=1.21.9 {
        return entity instanceof Mob || boat(entity) || entity instanceof Mannequin || Vehicles.is(entity) || Segments.chained(entity);
        //?} else
        /*return entity instanceof Mob || boat(entity) || Vehicles.is(entity) || Segments.chained(entity);*/
    }

    /** A boat or a raft, chest or not, other mods' boats built on the game's included. */
    static boolean boat(Entity entity) {
        // Every boat was one class before 1.21.2.
        //? if >=1.21.2 {
        return entity instanceof AbstractBoat;
        //?} else
        /*return entity instanceof net.minecraft.world.entity.vehicle.Boat;*/
    }

    /**
     * A vehicle of a kind never met before, whose id the list of mobs cannot know (an aircraft,
     * another mod's boat): from now on it is in that list, where the player chooses whether it
     * is shown ({@link FarConfig#adoptVehicle}). The game's boats are listed already.
     */
    private static void discover(Entity entity) {
        Vehicles.Kind kind = Vehicles.of(entity);
        if (kind == Vehicles.Kind.NONE) return;
        String id = EntityType.getKey(entity.getType()).toString();
        if (!MobKinds.isBoat(id)) FarConfig.adoptVehicle(id, kind == Vehicles.Kind.STEERED);
    }

    private static boolean worthRemembering(Entity mob, FarConfig config) {
        return config.showsMob(EntityType.getKey(mob.getType()).toString(), mob.hasCustomName());
    }

    /** Dead, its animation maybe still playing: it left by dying, not by walking out of range. */
    private static boolean dying(Entity entity) {
        return entity instanceof LivingEntity living && living.isDeadOrDying();
    }

    /** A mount under another player belongs to that player's copy. */
    private static boolean carriesPlayer(Entity entity) {
        for (Entity passenger : entity.getIndirectPassengers()) {
            if (passenger instanceof AbstractClientPlayer) return true;
        }
        return false;
    }

    /** A cat, wolf or parrot sitting where it was told to, as drawn. */
    private static boolean sitting(Entity entity) {
        return entity instanceof TamableAnimal pet && pet.isInSittingPose();
    }

    /**
     * The pose the single player server has a pet in, given to its copy and to its saved data,
     * which the copy is built from again next time. Nothing for any other mob, or no change.
     */
    private void sit(Remembered mob, @Nullable Boolean sitting) {
        if (sitting == null || !(mob.puppet instanceof TamableAnimal pet) || pet.isInSittingPose() == sitting) return;
        pet.setInSittingPose(sitting);
        CompoundTag read = tag(mob);
        if (read == null) return;
        // A tag of its own: the one it was read into is shared, and never changed.
        CompoundTag tag = read.copy();
        tag.putBoolean(SITTING, sitting);
        mob.nbt = null;
        mob.parsed = CompletableFuture.completedFuture(tag);
        dirty = true;
    }

    /** The mob as the game saves it: variants, colours, equipment, name, age. */
    private static @Nullable CompoundTag snapshot(Entity mob, ClientLevel level) {
        try {
            CompoundTag tag = EntityNbt.save(mob, level);
            MobCompats.saved(mob, tag);
            return tag;
        } catch (RuntimeException e) {
            unkept(mob.getType(), "its save failed", e);
            return null;
        }
    }

    /** The kinds a save or a copy failed for, said once each in the log. Render thread only. */
    private static final Set<EntityType<?>> UNKEPT = new HashSet<>();

    /**
     * A kind of mob or entity the mod could not keep far away. Said once: dropped without a
     * word, Shippy Ships' galleon just vanished past the render distance.
     */
    private static void unkept(@Nullable EntityType<?> type, String why, Exception error) {
        if (type == null || !UNKEPT.add(type)) return;
        LivingHorizonClient.LOGGER.warn("Living Horizon: {} is not drawn far away: {}", EntityType.getKey(type), why, error);
    }

    // --- Every tick --------------------------------------------------------------------

    /** Where the player is, for this tick. */
    private void enter(ClientLevel level, LocalPlayer self, int renderDistanceBlocks) {
        bound = level;
        if (shownIn != level) {
            showNone();
            shownIn = level;
        }
        world = worldOf(level);
        fr.clixmods.livinghorizon.compat.terrain.world.GroundMemory.at(world, SharedPositions.dimensionId(level.dimension()));
        selfX = self.getX();
        selfY = self.getY();
        selfZ = self.getZ();
        selfKnown = true;
        renderBlocks = renderDistanceBlocks;
        builtNow = 0;
        builtCount = 0;
    }

    /** Ticks since the game was paused, which {@link #clock} does not count: the copies stand still. */
    private int paused;

    /**
     * While the game is paused: the mobs drawn follow the settings, the same way and at the same pace as in
     * {@link #tick}, so that a distance or a number changed there shows. Those already there do not move.
     */
    void tickPaused(ClientLevel level, LocalPlayer self, int renderDistanceBlocks, FarConfig config, @Nullable SharedPositions pack) {
        enter(level, self, renderDistanceBlocks);
        adoptRead(false);
        if (!config.distantMobs && !config.distantEntities) {
            showNone();
            guesses.clear();
            return;
        }
        String dimension = level.dimension().identifier().toString();
        foresight.tick(Minecraft.getInstance(), level, self, world, config, pack, creaturesSeenWithin());
        applyPicked(dimension);
        applyWanted(dimension);
        // Twice a second: someone is watching a slider.
        int turn = paused++ % 10;
        if (turn == FORESEE_AT % 10) foresee(config, dimension);
        if (turn == 0 || chooseSoon) {
            if (turn == 0 && pack != null) sync(pack, config.optBackgroundBuild);
            hidingUnderground = Underground.hiding(level, config);
            if (turn == 0 && hidingUnderground) placeUnderground(level, dimension);
            choose(dimension, config);
        }
        List<Remembered> built = new ArrayList<>();
        List<Remembered> copies = shown();
        buildWaiting(level, self, copies, glance(copies), !Herd.holding(), config.optBackgroundBuild, built);
        // In what they ride from the start: no tick seats them.
        for (Remembered mob : built) if (mob.puppet instanceof LivingEntity && seat(mob) != null) ride(mob);
    }

    void tick(ClientLevel level, LocalPlayer self, int renderDistanceBlocks, FarConfig config,
              @Nullable SharedPositions pack) {
        enter(level, self, renderDistanceBlocks);
        clock++;
        riders.clear();
        for (var it = live.values().iterator(); it.hasNext(); ) {
            Entity entity = it.next();
            // Of a level left and never unloaded: drawn nowhere, least of all at its old place here.
            if (entity.level() != level) {
                it.remove();
                continue;
            }
            // Never in the world, or out of it without a word: another mod cancelled its arrival
            // after this one was told (a pig replaced by its own), and it would be drawn forever.
            if (!inWorld(level, entity)) {
                it.remove();
                part(entity);
                continue;
            }
            if (entity.isPassenger()) riders.put(entity.getUUID(), entity.getRootVehicle().getUUID());
        }
        adoptRead(false);
        if (metMore && clock % 20 == 0) trim();
        for (Told text; (text = told.poll()) != null; ) {
            // Still the data it was made from: changed since, the mob waits for the next save.
            if (text.mob().parsed == text.from() && text.mob().nbt == null) text.mob().nbt = text.nbt();
        }
        if (!config.distantMobs && !config.distantEntities) {
            showNone();
            // No copy walks any more: the real mobs they were walking to show at once.
            new ArrayList<>(joining.values()).forEach(this::handOver);
            guesses.clear();
            return;
        }
        String dimension = level.dimension().identifier().toString();
        if (Underground.hiding(level, config) != hidingUnderground) {
            hidingUnderground = !hidingUnderground;
            chooseSoon = true;
        }
        if (clock % STRAND_EVERY == 0) strand(level);
        foresight.tick(Minecraft.getInstance(), level, self, world, config, pack, creaturesSeenWithin());
        // Through a spyglass and back: the mobs where it looks are chosen first, and then no longer.
        if (self.isScoping() != scoping) {
            scoping = self.isScoping();
            chooseSoon = true;
        }
        // Through the spyglass, those where it looks are taken at once; otherwise once a second,
        // not at every batch found, which would go through thousands of mobs each time.
        boolean foreseeNow = scoping && clock % 5 == 0;
        long following = Profile.begin(Profile.Section.TICK_MOBS_FOLLOW);
        try {
            followServer(level, dimension);
        } finally {
            Profile.end(Profile.Section.TICK_MOBS_FOLLOW, following);
        }

        // Often: a copy of a mob that is not there any more is seen until it is forgotten.
        // The reach first: a host that lowers its "Entity Distance" drops mobs well inside it, whose
        // copies would be taken for gone before it came down.
        if (clock % RECONCILE_EVERY == 0) {
            learnReach();
            reconcile(level, dimension, renderDistanceBlocks);
        }
        applyPicked(dimension);
        applyWanted(dimension);
        // The guessed mobs: asked for a little before each second's choice, which then has them.
        if (clock % 20 == FORESEE_AT || foreseeNow) foresee(config, dimension);
        if (chooseIn > 0 && --chooseIn == 0) chooseSoon = true;
        if (clock % 20 == 0 || chooseSoon || foreseeNow) {
            long choosing = Profile.begin(Profile.Section.TICK_MOBS_CHOOSE);
            try {
                if (clock % 20 == 0) {
                    lastPack = pack;
                    if (pack != null) sync(pack, config.optBackgroundBuild);
                    if (hidingUnderground) placeUnderground(level, dimension);
                }
                choose(dimension, config);
            } finally {
                Profile.end(Profile.Section.TICK_MOBS_CHOOSE, choosing);
            }
        }
        if (clock % 1200 == 0 && dirty) save();

        Set<String> still = new HashSet<>(config.stillMobTypes);
        double pixelsPerRadian = config.optStillTiny ? pixelsPerRadian() : 0;

        long buildNanos = 0, groundNanos = 0, joiningStarted = System.nanoTime();
        guesses.tick(level, config);
        // Copies walking up to their real mob, before anything else.
        if (!joining.isEmpty()) {
            List<Remembered> arrived = new ArrayList<>();
            for (Map.Entry<Entity, Remembered> joined : joining.entrySet()) {
                Remembered mob = joined.getValue();
                // A guess out of view is not walked on for nobody: the real one is there at once.
                if (SeedDraws.foreseen(mob.id) && unseen(mob) || walkUp(mob, joined.getKey(), config)) arrived.add(mob);
            }
            arrived.forEach(this::handOver);
        }
        long motionNanos = System.nanoTime() - joiningStarted;

        // The copies, and their rows: one resting until a later tick is passed over without being
        // read (Glance). Not while easter egg 15 holds some, which turn every tick from the first.
        List<Remembered> copies = shown();
        Glance rows = glance(copies);
        boolean marks = !Herd.holding();
        boolean freeze = config.optFreezeHidden;
        long now = System.nanoTime();
        boolean background = config.optBackgroundBuild;
        long budget = System.nanoTime() + BUILD_BUDGET;
        int reads = 0;
        if (background) buildNanos += buildWaiting(level, self, copies, rows, marks, true, null);
        else lastBuilds = lastCandidates = 0;
        // Moving them is the whole of this loop but what is building and reading the ground: the
        // copies resting between two looks included, thousands of them far off.
        long loopStarted = System.nanoTime(), loopBuild = 0;
        List<Remembered> seated = new ArrayList<>();
        for (int row = 0; row < copies.size(); row++) {
            if (marks && rows.resting(row, clock)) continue;
            Remembered mob = copies.get(row);
            // Read again: the ticks it was passed over are owed to its clocks.
            mob.owed += rows.woken(row, clock);
            if (mob.gone || mob.handover != null) continue;
            if (mob.puppet == null && !mob.failed) {
                // The saved data is read on a background thread; the puppet is made here,
                // where the world is, as long as this tick's budget lasts.
                CompletableFuture<CompoundTag> parsed = reading(mob, background);
                if (parsed != null && parsed.isDone() && !background) {
                    long building = System.nanoTime();
                    build(mob, level);
                    long built = System.nanoTime() - building;
                    buildNanos += built;
                    loopBuild += built;
                }
            }
            if (mob.puppet == null) continue;
            // In its ride's copy: placed once the ride has moved, below. The mob's own fields first:
            // thousands of copies resting far off are never read themselves.
            if (mob.vehicle != null && mob.puppet instanceof LivingEntity && seat(mob) != null) {
                // Its ride moves it from now on: the ticks it rested before are made up first.
                catchUp(mob);
                looked.add(mob);
                seated.add(mob);
                continue;
            }
            if (mob.aboard) {
                if (mob.puppet instanceof LivingEntity rider && rider.isPassenger()) rider.stopRiding();
                mob.aboard = false;
            }
            // Too small or far to show its animation, standing with nothing left to walk or turn:
            // looked at again once in sixteen ticks, each on a tick of its own, and left untouched
            // meanwhile, its clocks made up when it is drawn as a model or looked at again
            // (catchUp). Thousands far off cost next to nothing then: only this mob is read, never
            // its copy. One that moves (the server's, one called back to its spot) is moved every
            // tick: once in sixteen, it went in jerks. One held by easter egg 15 turns every tick,
            // small on screen or not.
            if (mob.still && mob.settled && mob.motion != null && !mob.simulated && mob.handover == null
                    && !Herd.holds(mob.puppet) && ((clock + slot(mob)) & 15) != 0) {
                mob.owed++;
                // Until the tick of its next look, it is not even read.
                if (marks) rows.rest(row, clock, clock + 16 - ((clock + slot(mob)) & 15));
                continue;
            }
            // Not drawn for a moment (out of view, behind terrain, too small): it keeps its place, as
            // a position and nothing more, and is passed over like a resting one, its copy not even
            // read, until the frame draws it again (thaw) or its next look. Nobody sees it walk, and
            // thousands walking unseen were most of the tick. Held by easter egg 15 it turns all the
            // same, out of view too; one the server moves is put where the server has it, below.
            boolean undrawn = freeze && mob.motion != null && now - mob.drawnAt > FREEZE_AFTER
                    && mob.puppet instanceof LivingEntity && mob.motion.placed() && (marks || !Herd.holds(mob.puppet));
            if (undrawn && !mob.simulated && mob.handover == null) {
                mob.frozen = true;
                mob.owed++;
                if (marks) rows.rest(row, clock, clock + 16 - ((clock + slot(mob)) & 15));
                continue;
            }
            mob.frozen = false;
            // Looked at, and perhaps moved: its row is checked once every copy is where this tick puts it.
            looked.add(mob);
            catchUp(mob);
            if (mob.puppet instanceof LivingEntity living) {
                if (undrawn) {
                    // Moved by the server meanwhile: there when it shows again, not running there.
                    if (mob.simulated) mob.motion.jump(living, mob);
                    continue;
                }
                // A pet told to sit stays on its spot, as the real one does; so does a chain of
                // entities (an anaconda), whose links would each stroll their own way.
                boolean roam = !still.contains(mob.type) && !sitting(living) && mob.vehicle == null
                        && !Segments.chained(living);
                // A phantom or a ghast flies its own way, on no ground: nothing to read for it.
                boolean grounded = roam && MobFlight.of(mob.type) == null;
                long grounding = System.nanoTime();
                // Moved by the server's word: the blocks are read again around where it is now.
                MobPaths.Choice choice = mob.choice;
                if (choice != null && !choice.ground().around(mob.x, mob.z)) mob.choice = choice = null;
                // Read with part of the far world missing: read again, now that it may be there.
                boolean again = choice != null && !choice.complete() && clock >= mob.replanAt;
                if (choice == null && grounded && !mob.simulated && !mob.planning && mob.ground != null) {
                    // Saved with it: the ground it was last seen on, if it is still where it was.
                    MobPaths.Ground saved = MobPaths.Ground.load(mob.ground);
                    if (saved != null && saved.around(mob.x, mob.z) && walker(living)) {
                        mob.choice = choice = mob.saved = MobPaths.choose(saved, living.getBbWidth(), seed(mob));
                    } else {
                        mob.ground = null;
                    }
                }
                if ((choice == null || again) && grounded && !mob.simulated && !mob.planning && reads < READS_PER_TICK) {
                    reads++;
                    mob.planning = true;
                    if (choice == null) mob.replans = 0;
                    mob.replanAt = clock + Math.min(REPLAN_MAX, REPLAN_FIRST << Math.min(mob.replans++, 5));
                    double x = mob.x, y = mob.y, z = mob.z;
                    long seed = seed(mob);
                    CompletableFuture<MobPaths.Choice> read = walker(living)
                            ? MobPaths.plan(level, x, y, z, living.getBbWidth(), seed)
                            : CompletableFuture.completedFuture(MobPaths.free(x, y, z, seed));
                    read.whenComplete((found, error) -> {
                        mob.choice = found != null ? found : MobPaths.stand(x, y, z);
                        mob.planning = false;
                    });
                }
                // Read whole: kept with it, for the next time the world is entered.
                if (choice != null && choice != mob.saved && choice.complete() && walker(living)) {
                    mob.saved = choice;
                    mob.ground = choice.ground().save();
                    dirty = true;
                }
                groundNanos += System.nanoTime() - grounding;
                mob.still = isStill(living, mob, config, pixelsPerRadian);
                boolean tiny = mob.still;
                double handover = Math.max(24, Math.min(sent(type(mob)), renderDistanceBlocks));
                float home = MobMotion.home(Math.hypot(mob.x - selfX, mob.z - selfZ), handover);
                // Easter egg 15 holds a few copies still, turned to the player: their loop waits.
                if (Herd.turn(living)) {
                    motion(mob).held(living);
                } else {
                    motion(mob).tick(living, mob, choice, clock, roam, tiny, home);
                }
            } else {
                if (mob.coast != null) roll(level, mob);
                hold(mob.puppet, mob);
            }
        }
        for (Remembered mob : seated) ride(mob);
        checkRows();
        motionNanos += System.nanoTime() - loopStarted - loopBuild - groundNanos;
        Profile.record(Profile.Section.TICK_MOBS_BUILD, buildNanos);
        Profile.record(Profile.Section.TICK_MOBS_GROUND, groundNanos);
        Profile.record(Profile.Section.TICK_MOBS_MOTION, motionNanos);
    }

    /**
     * Makes the copies still missing, as long as this tick's budget lasts; those made go into {@code built}.
     * Those the spyglass looks at first, then those the player sees, the nearest first, then the
     * others: sorted out before the budget starts, which counts the building alone, however many
     * wait. Through the spyglass thousands may be in view: those it points at come first.
     *
     * @return the nanoseconds it took
     */
    private long buildWaiting(ClientLevel level, LocalPlayer self, List<Remembered> copies, Glance rows, boolean marks,
                              boolean background, @Nullable List<Remembered> built) {
        Vec3 sight = self.getViewVector(1f);
        List<Remembered> scoped = new ArrayList<>(), seen = new ArrayList<>(), unseen = new ArrayList<>();
        for (int row = 0; row < copies.size(); row++) {
            // Resting: built long ago, and not read for this either.
            if (marks && rows.resting(row, clock)) continue;
            Remembered mob = copies.get(row);
            if (mob.gone || mob.handover != null || mob.puppet != null || mob.failed) continue;
            if (foresight.inScope(mob.x, mob.y + 1, mob.z)) scoped.add(mob);
            else (seen(mob, sight) ? seen : unseen).add(mob);
        }
        lastBuilds = 0;
        lastCandidates = scoped.size() + seen.size() + unseen.size();
        long started = System.nanoTime(), budget = started + BUILD_BUDGET;
        building:
        for (List<Remembered> group : List.of(scoped, seen, unseen)) {
            for (Remembered mob : group) {
                if (System.nanoTime() >= budget) break building;
                CompletableFuture<CompoundTag> parsed = reading(mob, background);
                if (parsed == null || !parsed.isDone()) continue;
                build(mob, level);
                lastBuilds++;
                if (built != null) built.add(mob);
            }
        }
        return System.nanoTime() - started;
    }

    /** The copy of what a mob was last seen riding, when there is one to sit in. */
    private @Nullable Entity seat(Remembered mob) {
        if (mob.vehicle == null) return null;
        Remembered ride = mobs.get(mob.vehicle);
        return ride == null ? null : ride.puppet();
    }

    /**
     * A mob in its ride's copy: on board, as the game seats a passenger (sitting where it
     * sits), and wherever the ride goes - a minecart rolling on, a boat the server moves.
     */
    private void ride(Remembered mob) {
        Entity seat = seat(mob);
        if (seat == null || !(mob.puppet instanceof LivingEntity rider)) return;
        mob.aboard = true;
        if (rider.getVehicle() != seat) {
            rider.stopRiding();
            // Copies come and go: whoever sat there last is not this copy any more.
            seat.ejectPassengers();
            rider.startRiding(seat);
        }
        rider.setOldPosAndRot();
        if (rider.getVehicle() == seat) {
            seat.positionRider(rider);
        } else {
            rider.setPos(seat.getX(), seat.getY(), seat.getZ());
        }
        rider.tickCount++;
        mob.x = rider.getX();
        mob.y = rider.getY();
        mob.z = rider.getZ();
    }

    /** The tick in sixteen a resting copy is looked at again: one of its own, from its id. */
    private static int slot(Remembered mob) {
        if (mob.slot < 0) mob.slot = mob.id.hashCode() & 15;
        return mob.slot;
    }

    /**
     * Makes up the ticks a copy rested untouched ({@link MobMotion#rest}): its tick count, its
     * legs and its animation's clock, as if it had rested every one of them. Before anything reads
     * them: the renderer drawing it as a model, its next tick. Nothing for a copy up to date. On
     * the game's thread.
     */
    public void catchUp(Remembered mob) {
        // The ticks it was passed over since its rest was last counted (Glance).
        mob.owed += glance.owed(mob, clock);
        int owed = mob.owed;
        if (owed == 0) return;
        mob.owed = 0;
        if (mob.motion != null && mob.puppet instanceof LivingEntity puppet) mob.motion.rest(puppet, owed);
    }

    /**
     * Something ends a copy's rest before its next look (its real mob is back, the server moves
     * it): the tick reads it again, and the ticks it was passed over, up to {@code upTo}, are owed.
     */
    private void wake(Remembered mob, int upTo) {
        mob.owed += glance.woken(mob, upTo);
    }

    /**
     * The frame is about to draw a copy left where it was while nobody drew it: the tick reads it
     * again from the next one, and the ticks it stood are made up now, so that it is drawn as a
     * mob that stood there and walks on, not one caught in the middle of a step.
     */
    public void thaw(Remembered mob) {
        mob.frozen = false;
        wake(mob, clock);
        catchUp(mob);
    }

    private static long seed(Remembered mob) {
        return mob.id.getMostSignificantBits() ^ mob.id.getLeastSignificantBits();
    }

    static MobMotion motion(Remembered mob) {
        if (mob.motion == null) {
            mob.motion = new MobMotion(seed(mob), MobFlight.of(mob.type));
            // A new animation, never played: not settled until it has been.
            mob.settled = false;
            mob.owed = 0;
        }
        return mob.motion;
    }

    /**
     * A minecart that left rolling rolls on, as long as the server would move it: in a
     * chunk within its simulation distance of this player (other players are not counted).
     */
    private void roll(ClientLevel level, Remembered cart) {
        int cx = (int) Math.floor(cart.x) >> 4, cz = (int) Math.floor(cart.z) >> 4;
        int range = level.getServerSimulationDistance();
        if (Math.max(Math.abs(cx - ((int) Math.floor(selfX) >> 4)), Math.abs(cz - ((int) Math.floor(selfZ) >> 4))) > range) return;
        MinecartCoast coast = cart.coast;
        if (coast == null) return;
        MinecartCoast.Ground ground = (x, y, z) -> level.hasChunk(x >> 4, z >> 4) ? level.getBlockState(new BlockPos(x, y, z)) : null;
        if (!coast.tick(ground, cart)) cart.coast = null;
        dirty = true;
    }

    /** Where it is, facing where it faces: a boat or another vehicle, which has no animation. */
    private static void hold(Entity puppet, Remembered mob) {
        puppet.setOldPosAndRot();
        puppet.setPos(mob.x, mob.y, mob.z);
        puppet.setYRot(mob.yaw);
        puppet.tickCount++;
    }

    /** How many pixels a radian is across the screen, as the renderer counts them. */
    private static double pixelsPerRadian() {
        return DepthFar.pixelsPerRadian(Minecraft.getInstance());
    }

    /**
     * Whether a mob's animation is switched off: past the distance cap, or smaller on screen than
     * the minimum. Once still it resumes only above the minimum plus a quarter and a pixel.
     */
    private static boolean isStill(LivingEntity puppet, Remembered mob, FarConfig config, double pixelsPerRadian) {
        if (config.animationMaxDistance > 0 && mob.distance > config.animationMaxDistance) return true;
        if (pixelsPerRadian <= 0 || config.animationMinPixels <= 0) return false;
        double min = config.animationMinPixels;
        return apparentPixels(puppet, mob, config, pixelsPerRadian) < (mob.still ? min * 1.25 + 1 : min);
    }

    /** Roughly how tall a mob looks on screen, at the distance it was last sorted at. */
    private static double apparentPixels(LivingEntity puppet, Remembered mob, FarConfig config, double pixelsPerRadian) {
        double size = Math.max(0.5, Math.max(puppet.getBbHeight(), puppet.getBbWidth()));
        double apparent = size / Math.max(1, mob.distance) * pixelsPerRadian;
        return Math.max(apparent, config.minApparentPixels);
    }

    /**
     * Takes the server's word: where every mob it publishes around this client is now, as last
     * seen by whoever was near it. A mob this client has seen keeps the look it saved; one it
     * never met is built from its kind, variant and age. One the server stopped publishing where
     * it sent the mobs died: the server forgets a mob whose chunk is loaded without it.
     *
     * <p>The first message can bring thousands: what each is made of is read off the game's
     * thread ({@code background}), as saved mobs are, and its copy is made once it is read.
     */
    private void sync(SharedPositions pack, boolean background) {
        FarConfig config = FarConfig.get();
        Set<UUID> published = new HashSet<>();
        departed.values().removeIf(fresh -> pack.mobWords() >= fresh);
        List<Remembered> newcomers = new ArrayList<>();
        for (UUID id : pack.mobs()) {
            SharedPositions.MobReport report = pack.readMob(id);
            String type = report == null ? null : MobKinds.type(report.kind());
            String dimension = report == null ? null : report.dimension();
            if (type == null || dimension == null) continue;
            published.add(id);
            if (live.containsKey(id) || departed.containsKey(id)) continue;
            Double gone = dismissed.get(id);
            if (gone != null) {
                if (gone == report.x() + report.y() * 31 + report.z() * 961) continue;
                dismissed.remove(id);
            }

            Remembered mob = mobs.get(id);
            // Followed on the single player server, which knows better than the last report.
            if (mob != null && mob.simulated) continue;
            // An animal foreseen from the seed, which would not be drawn: not taken at all.
            if (mob == null && SeedDraws.foreseen(id) && !wantsForeseen(report, config)) continue;
            if (mob == null) {
                mob = new Remembered();
                mob.id = id;
                mob.type = type;
                mob.parsed = packTag(type, report, background);
                mob.packLook = packLook(report);
                mob.looked = report;
                mob.seenAt = System.currentTimeMillis();
                mobs.put(id, mob);
                if (!SeedDraws.foreseen(id)) newcomers.add(mob);
            } else if (!sameLook(mob, report) && builtFromPack(mob, report)
                    && !packLook(report).equals(mob.packLook)) {
                // Saddled, harnessed, given a chest since: built again.
                mob.nbt = null;
                mob.parsed = packTag(type, report, background);
                mob.packLook = packLook(report);
                mob.looked = report;
                mob.puppet = null;
                glance.forget(mob);
                mob.failed = false;
                dirty = true;
            } else if (mob.x == report.x() && mob.y == report.y() && mob.z == report.z()
                    && dimension.equals(mob.dimension) && isHere(mob) && mob.fromPack) {
                continue;
            }
            // A mob already drawn is not snapped to its new spot: it walks there (MobMotion).
            mob.fromPack = true;
            mob.world = world;
            mob.dimension = dimension;
            // Somewhere else now: whether it is underground there is found out again.
            mob.underground = null;
            mob.x = report.x();
            mob.y = report.y();
            mob.z = report.z();
            dirty = true;
        }
        List<UUID> dead = new ArrayList<>();
        for (Remembered mob : mobs.values()) {
            // Only where the server just sent the mobs around: one farther off is out of reach, not gone.
            if (mob.fromPack && isHere(mob) && !published.contains(mob.id) && !live.containsKey(mob.id)
                    && pack.covers(mob.dimension, mob.x, mob.z)) dead.add(mob.id);
        }
        for (UUID id : dead) {
            // A guess is dropped as its land is generated: it stays to meet the real mob there.
            if (!SeedDraws.foreseen(id) || !guesses.keep(mobs.get(id))) vanish(id);
        }
        if (bound != null) guesses.shared(newcomers, bound, config);
    }

    /**
     * The animals this client foresees that are worth remembering now ({@link Foresight#wanted}):
     * those not remembered yet become remembered mobs, built from their kind, variant and age as
     * the server's are; those it foresaw and no longer wants are forgotten. The server's own stay
     * as it says.
     */
    private void foreseen(List<PositionsMessage.Mob> wanted, String dimension) {
        // Those still wanted are marked with this round's number: no set of thousands to fill and look through.
        int round = ++foreseenRounds;
        for (PositionsMessage.Mob found : wanted) {
            UUID id = found.id();
            Remembered known = mobs.get(id);
            if (known != null) {
                known.wantedIn = round;
                continue;
            }
            if (live.containsKey(id) || dismissed.containsKey(id)) continue;
            String type = MobKinds.type(found.kind());
            if (type == null) continue;
            SharedPositions.MobReport report = new SharedPositions.MobReport(id, found.x(), found.y(), found.z(),
                    found.kind(), found.dimension(), found.baby(), found.variant(), null);
            Remembered mob = new Remembered();
            mob.id = id;
            mob.type = type;
            mob.parsed = packTag(type, report, FarConfig.get().optBackgroundBuild);
            mob.packLook = packLook(report);
            mob.looked = report;
            mob.seenAt = System.currentTimeMillis();
            mob.world = world;
            mob.dimension = dimension;
            mob.x = found.x();
            mob.y = found.y();
            mob.z = found.z();
            mob.foreseenHere = true;
            mob.wantedIn = round;
            mobs.put(id, mob);
            // Where the spyglass looks, drawn at once; otherwise at the next choice, within a second,
            // not a choice through thousands of mobs at every batch found.
            if (scoping) chooseSoon = true;
        }
        List<UUID> dropped = new ArrayList<>();
        for (Remembered mob : mobs.values()) {
            // One whose land just came in stays to meet the real mob there.
            if (mob.foreseenHere && !mob.fromPack && mob.wantedIn != round
                    && !(guesses.waits(mob) || mob.handover != null || generated(mob) && guesses.keep(mob))) dropped.add(mob.id);
        }
        dropped.forEach(this::forget);
    }

    /** The tick of each second the guessed mobs are asked for: worked out by the next ones, before the choice of tick 0. */
    private static final int FORESEE_AT = 18;
    /** The guessed mobs worth remembering, being worked out off the game's thread, and where the player was then. */
    private @Nullable CompletableFuture<List<PositionsMessage.Mob>> wanting;
    private String wantingIn = "";
    private long wantingWorld;
    private boolean wantedBroken;

    /**
     * The foreseen mobs worth remembering, worked out again only when what they depend on changed,
     * on the thread the mobs are chosen on: going through tens of thousands of them held the
     * game's thread several milliseconds a second ({@link Foresight#wanted}). One at a time: asked
     * again, if anything changed meanwhile, once the last answer is in.
     */
    private void foresee(FarConfig config, String dimension) {
        long started = Profile.begin(Profile.Section.TICK_MOBS_FORESEE);
        try {
            if (wanting != null) return;
            Foresight.Wanting asked = foresight.wantingIfChanged(selfX, selfY, selfZ, config);
            if (asked == null) return;
            if (!config.optChoiceThread || CHOOSER == null || chooserBroken || wantedBroken) {
                foreseen(Foresight.wanted(asked), dimension);
                return;
            }
            wantingIn = dimension;
            wantingWorld = world;
            wanting = CompletableFuture.supplyAsync(() -> Foresight.wanted(asked), CHOOSER);
        } finally {
            Profile.end(Profile.Section.TICK_MOBS_FORESEE, started);
        }
    }

    /** Takes the guessed mobs worked out off the game's thread, once a tick: nothing while it runs. */
    private void applyWanted(String dimension) {
        CompletableFuture<List<PositionsMessage.Mob>> done = wanting;
        if (done == null || !done.isDone()) return;
        wanting = null;
        List<PositionsMessage.Mob> wanted;
        try {
            wanted = done.join();
        } catch (RuntimeException e) {
            LivingHorizonClient.LOGGER.warn("Working out the guessed mobs failed: done on the game's thread from now on", e);
            wantedBroken = true;
            return;
        }
        // Another dimension or world since: of no use there.
        if (!wantingIn.equals(dimension) || wantingWorld != world) return;
        long started = Profile.begin(Profile.Section.TICK_MOBS_FORESEE);
        try {
            foreseen(wanted, dimension);
        } finally {
            Profile.end(Profile.Section.TICK_MOBS_FORESEE, started);
        }
    }

    /**
     * Whether the chunk of an animal foreseen from the seed is here: generated, with mobs of its
     * own, which the server stops foreseeing at its next share.
     */
    boolean generated(Remembered mob) {
        return bound != null && bound.getChunkSource().hasChunk((int) Math.floor(mob.x) >> 4, (int) Math.floor(mob.z) >> 4);
    }

    /** Whether an animal foreseen from the seed is worth remembering: shown, and not past the distance mobs are drawn at. */
    private boolean wantsForeseen(SharedPositions.MobReport report, FarConfig config) {
        if (!config.seedMobs) return false;
        int most = TargetFps.mobDistance(config);
        return most <= 0 || Math.hypot(report.x() - selfX, report.z() - selfZ) <= most + 64;
    }

    /** How the server says a mob looks, as one text. */
    private static String packLook(SharedPositions.MobReport report) {
        return report.variant() + "|" + report.baby() + "|" + report.extra();
    }

    /**
     * Whether the server says of a mob built from its word what it said last time: then its look
     * is not put into text again, every second, for each of thousands of mobs.
     */
    private static boolean sameLook(Remembered mob, SharedPositions.MobReport report) {
        SharedPositions.MobReport looked = mob.looked;
        if (looked != null && looked.variant() == report.variant() && looked.baby() == report.baby()
                && Objects.equals(looked.extra(), report.extra())) {
            return true;
        }
        // Only for a mob built from the server's word: whether another is, is worked out each time.
        if (mob.packLook != null && packLook(report).equals(mob.packLook)) {
            mob.looked = report;
            return true;
        }
        return false;
    }

    /** Whether a remembered mob was built from what the server said, not seen by this client. */
    private static boolean builtFromPack(Remembered mob, SharedPositions.MobReport report) {
        if (mob.packLook != null) return true;
        // Remembered before the server said what mobs wear.
        return mob.fromPack && mob.nbt != null && mob.nbt.equals(MobKinds.nbt(mob.type, report.variant(), report.baby()));
    }

    /** A mob known only from the server, read off the game's thread when {@code background}. */
    private static CompletableFuture<CompoundTag> packTag(String type, SharedPositions.MobReport report, boolean background) {
        // A kind, a variant and an age are a few bytes: read at once, never queued behind the
        // game's background executor, which world generation keeps busy (the copies of guessed
        // mobs waited there for minutes, under the spyglass too). Only what a mob wears may be long.
        String extra = report.extra();
        return background && extra != null && extra.length() > READ_AT_ONCE
                ? CompletableFuture.supplyAsync(() -> packTag(type, report), Util.backgroundExecutor())
                : CompletableFuture.completedFuture(packTag(type, report));
    }

    /** Its kind, variant and age, and what it wears; null when even its kind does not read. Any thread. */
    private static @Nullable CompoundTag packTag(String type, SharedPositions.MobReport report) {
        CompoundTag tag = parse(MobKinds.nbt(type, report.variant(), report.baby()));
        if (tag == null || report.extra() == null) return tag;
        CompoundTag extra = parse(report.extra());
        if (extra != null) tag.merge(extra);
        return tag;
    }

    /**
     * In a single player world, where the server has the remembered mobs it no longer sends:
     * those it still moves are followed by their copies, those that died there are forgotten.
     * Asked every {@link ServerMobs#EVERY} ticks; each answer is applied as it comes.
     */
    private void followServer(ClientLevel level, String dimension) {
        ServerMobs.Answer answer = serverMobs.answer();
        if (answer != null) {
            // Those the server moved at its last answer: their own animation again, unless it still moves them.
            // Only they and those it found are looked at, never the thousands of others.
            for (Remembered mob : followed) mob.simulated = false;
            followed.clear();
            for (Map.Entry<UUID, ServerMobs.Where> found : answer.found().entrySet()) {
                Remembered mob = mobs.get(found.getKey());
                if (mob == null || !mob.dimension.equals(dimension) || !isHere(mob)
                        || live.containsKey(mob.id) || mob.handover != null) {
                    continue;
                }
                ServerMobs.Where where = found.getValue();
                // The server moves it, or moved it: read again from this tick, which has not passed it over yet.
                wake(mob, clock - 1);
                mob.simulated = where.simulated();
                if (mob.simulated) followed.add(mob);
                double moved = Math.abs(where.x() - mob.x) + Math.abs(where.y() - mob.y) + Math.abs(where.z() - mob.z);
                if (moved > 0) {
                    mob.x = where.x();
                    mob.y = where.y();
                    mob.z = where.z();
                    dirty = true;
                }
                // Turned as the game drew it until the real one walks or turns: the server
                // works out a body of its own for a mob standing still.
                boolean turned = !Float.isNaN(mob.serverBody)
                        && (where.body() != mob.serverBody || where.head() != mob.serverHead);
                if (moved > 0.05 || turned) {
                    mob.yaw = where.body();
                    mob.head = where.head();
                }
                mob.serverBody = where.body();
                mob.serverHead = where.head();
                sit(mob, where.sitting());
                // A minecart rolls on between two answers from where the server has it, and
                // stops where the server no longer moves it.
                if (!where.simulated()) mob.coast = null;
            }
            for (UUID id : answer.gone()) {
                if (live.containsKey(id)) continue;
                // Died there: the positions the server shared before, read again, would bring its copy back.
                vanish(id);
                wentAway(id);
            }
        }
        if (clock % ServerMobs.EVERY != 0 || !serverMobs.idle()) return;
        IntegratedServer local = Minecraft.getInstance().getSingleplayerServer();
        if (local == null) return;
        List<ServerMobs.Asked> asked = new ArrayList<>();
        for (Remembered mob : mobs.values()) {
            // A mob guessed from the seed is none of the server's: never found, never asked about.
            if (mob.dimension.equals(dimension) && isHere(mob) && !SeedDraws.foreseen(mob.id) && !live.containsKey(mob.id)
                    && mob.handover == null) {
                asked.add(new ServerMobs.Asked(mob.id, mob.x, mob.y, mob.z, mob.simulated));
            }
        }
        if (!asked.isEmpty()) serverMobs.ask(local, level.dimension(), asked);
    }

    /**
     * Live mobs where this client holds no chunk. The game moves an entity only where it holds
     * the chunk, and the server sends nothing past the chunks it sent: only a mob this client
     * made itself gets there, such as a bird of Ambient Birds flying off, and it would hang
     * there, still, drawn by {@link fr.clixmods.livinghorizon.render.GhostRenderer} as long as
     * the level lasts. It is remembered as if the server had stopped sending it, and its copy
     * flies or walks on from there; once its chunk is back and the game moves it again, the copy
     * hands over to it, as to a mob sent again.
     */
    private void strand(ClientLevel level) {
        if (!stranded.isEmpty()) {
            List<Entity> back = new ArrayList<>();
            for (var it = stranded.values().iterator(); it.hasNext(); ) {
                Entity entity = it.next();
                if (entity.isRemoved() || entity.level() != level) {
                    it.remove();
                } else if (held(level, entity)) {
                    it.remove();
                    back.add(entity);
                }
            }
            back.forEach(this::onLoad);
        }
        List<Entity> out = new ArrayList<>();
        for (Entity entity : live.values()) {
            if (!entity.isRemoved() && entity.level() == level && !entity.isPassenger() && !entity.isVehicle()
                    && !held(level, entity)) {
                out.add(entity);
            }
        }
        stranding = true;
        try {
            for (Entity entity : out) {
                onUnload(entity, level);
                stranded.put(entity.getUUID(), entity);
            }
        } finally {
            stranding = false;
        }
    }

    /**
     * Whether this client holds the chunk an entity is in: the game moves it only there. Asked of
     * the chunk cache: the client's level says it has every chunk.
     */
    private static boolean held(ClientLevel level, Entity entity) {
        return level.getChunkSource().hasChunk(SectionPos.blockToSectionCoord(entity.getX()),
                SectionPos.blockToSectionCoord(entity.getZ()));
    }

    /**
     * How far this server sends each kind of mob: the farthest one of them it sends now,
     * if that is farther than any before. A mob carried or carrying is left out: the
     * server sends a whole stack as far as the farthest-seen of its riders.
     *
     * <p>It comes down when the server sends less far than it did: on LAN the host's game
     * sends as far as the host's "Entity Distance" slider says, which the host may lower. Then
     * several mobs of a kind stop being sent at once, well inside the reach, and the reach
     * comes down to the nearest of them, or the farthest of that kind still sent. Kept at its
     * height, the copies between the two distances would be hidden as too close, then forgotten.
     * Two at least: one alone may have despawned.
     */
    private void learnReach() {
        Map<MobCategory, Double> now = new EnumMap<>(MobCategory.class);
        for (Entity entity : live.values()) {
            if (entity.isPassenger() || entity.isVehicle()) continue;
            double across = Math.hypot(entity.getX() - selfX, entity.getZ() - selfZ);
            now.merge(entity.getType().getCategory(), across, Math::max);
        }
        for (Map.Entry<MobCategory, double[]> drop : dropped.entrySet()) {
            Double known = reach.get(drop.getKey());
            if (drop.getValue()[0] < 2 || known == null) continue;
            double lowered = Math.max(drop.getValue()[1], now.getOrDefault(drop.getKey(), 0.0));
            if (lowered < known) reach.put(drop.getKey(), lowered);
        }
        dropped.clear();
        for (Map.Entry<MobCategory, Double> sent : now.entrySet()) reach.merge(sent.getKey(), sent.getValue(), Math::max);
    }

    /**
     * The server sent this mob where it stops being sent: its kind is sent at least that far.
     * Sampled once a second only, the mobs sent showed less: walking away from mobs sent to 16
     * blocks, the farthest seen was 10, and the copies of mobs gone between the two were kept.
     */
    private void learnReach(Entity entity) {
        if (entity.isPassenger() || entity.isVehicle()) return;
        if (dying(entity)) return;
        LocalPlayer self = Minecraft.getInstance().player;
        if (self == null) return;
        double across = Math.hypot(entity.getX() - self.getX(), entity.getZ() - self.getZ());
        reach.merge(entity.getType().getCategory(), across, Math::max);
    }

    /**
     * A mob the server stopped sending well inside the reach of its kind, kept until the next
     * {@link #learnReach}: see there. Not one carried, dying, or gone close by (killed, picked
     * up), nor one a few blocks inside the reach, whose chunk was dropped before it was.
     */
    private void unlearnReach(Entity entity) {
        if (entity.isPassenger() || entity.isVehicle()) return;
        if (dying(entity)) return;
        MobCategory category = entity.getType().getCategory();
        Double known = reach.get(category);
        LocalPlayer self = Minecraft.getInstance().player;
        if (known == null || self == null) return;
        double across = Math.hypot(entity.getX() - self.getX(), entity.getZ() - self.getZ());
        if (across < 32 || across > known - REACH_SLACK) return;
        double[] seen = dropped.computeIfAbsent(category, c -> new double[]{0, Double.MAX_VALUE});
        seen[0]++;
        seen[1] = Math.min(seen[1], across);
    }

    /** How far inside the reach a mob may stop being sent without lowering it: its chunk dropped first. */
    private static final double REACH_SLACK = 24;

    /** Closer than this, in blocks across, a mob that stops being sent was killed, despawned or picked up. */
    private static final double GONE_NEAR = 32;
    /** How far inside where the server sends a kind a mob may still be when it is dropped: the player moved meanwhile. */
    private static final double GONE_EDGE = 8;

    /**
     * Closer than this, in blocks across, a mob of a kind the server sends this far (0 when not
     * known yet) was not dropped for being out of range: it is forgotten rather than remembered.
     * Never past where the server stops sending it, less a margin: that far, or its view distance
     * ({@code view}, {@link ServerView}) when shorter. With a render distance of two chunks every
     * mob stops at 32 blocks, and this client hears where it is a moment late: one walking out was
     * lost a little closer. Not known, nothing is forgotten for its distance alone: a copy left of
     * a mob that is not there is forgotten a few seconds later ({@link #reconcile}), and a dead one
     * never gets one.
     */
    static double goneNear(double sent, double view) {
        return Math.min(GONE_NEAR, Math.min(sent, view) - GONE_EDGE);
    }

    /**
     * How close to the player a copy of this kind of mob is forgotten when the real one is not
     * sent: there the server would send it, were it still there, so it moved on or died. That is
     * how far the server sends this kind (which follows the "Entity Distance" slider in a single
     * player world), within the server's view distance ({@link ServerView}: never Bobby's render
     * distance, whose far chunks hold no mobs), less a margin for a mob dropped at the edge. No
     * fixed floor: a server that sends animals to 16 blocks would lose every copy dropped there.
     * Not known yet, nothing is forgotten for being close. The simulation distance does not
     * shrink it: mobs past it still stand in the loaded chunks and are sent. A copy is drawn
     * however close: it is only kept while the real mob is not sent.
     */
    public double nearRange(Remembered mob) {
        return nearRange(type(mob));
    }

    private double nearRange(@Nullable EntityType<?> type) {
        double range = Math.min(sent(type), renderBlocks);
        return range - Math.min(16, range / 4);
    }

    /** Blocks round the player within which this server sends every animal, as far as it was seen to; 0 before any. */
    private double creaturesSeenWithin() {
        double range = Math.min(reach.getOrDefault(MobCategory.CREATURE, 0.0), renderBlocks);
        return range - Math.min(16, range / 4);
    }

    /** Ticks between two looks for copies of mobs that are not there any more. */
    static final int RECONCILE_EVERY = 5;
    /**
     * Looks in a row a copy is missing where the server would send its mob before it is forgotten:
     * half a second or so, time for the server to send the mob of a chunk just sent. Five looks a
     * second apart left a mob that was gone standing in front of the player for five seconds.
     */
    private static final int MISSING_CHECKS = 3;

    private void reconcile(ClientLevel level, String dimension, int renderDistanceBlocks) {
        List<Remembered> missing = new ArrayList<>();
        double bound = Math.max(24, renderBlocks);
        for (Remembered mob : mobs.values()) {
            // Past the render distance it is never in range: nothing more looked up for it.
            double dx = mob.x - selfX, dz = mob.z - selfZ, across = dx * dx + dz * dz;
            if (across >= bound * bound) {
                mob.missingChecks = 0;
                continue;
            }
            if (!mob.dimension.equals(dimension) || !isHere(mob) || live.containsKey(mob.id)
                    || stranded.containsKey(mob.id) || mob.handover != null) continue;
            boolean inRange = false;
            {
                double range = nearRange(type(mob));
                // Asked of the chunk cache: the client's level says it has every chunk.
                inRange = across < range * range
                        && level.getChunkSource().hasChunk((int) Math.floor(mob.x) >> 4, (int) Math.floor(mob.z) >> 4);
            }
            mob.missingChecks = inRange ? mob.missingChecks + 1 : 0;
            if (mob.missingChecks >= MISSING_CHECKS) missing.add(mob);
        }
        for (Remembered mob : missing) {
            if (mob.fromPack) dismissed.put(mob.id, mob.x + mob.y * 31 + mob.z * 961);
            if (SeedDraws.foreseen(mob.id)) guesses.missing(mob);
            else vanish(mob.id);
        }
    }

    /**
     * How far, in blocks across, the server sends mobs of a type. In a single player world
     * the answer is known: the type's tracking range scaled by the "Entity Distance" slider,
     * which the integrated server applies to what it sends, not only to what is drawn. On
     * another server, the farthest one of that kind it was seen sending.
     */
    private static double sent(@Nullable EntityType<?> type, Map<MobCategory, Double> reach) {
        if (type == null) return 0;
        int range = type.clientTrackingRange() * 16;
        IntegratedServer local = Minecraft.getInstance().getSingleplayerServer();
        if (local != null) return local.getScaledTrackingDistance(range);
        return Math.min(reach.getOrDefault(type.getCategory(), 0.0), range);
    }

    private double sent(@Nullable EntityType<?> type) {
        return sent(type, reach);
    }

    /** Milliseconds a change in the list of mobs may spend building the copies it shows. */
    private static final long CHANGE_BUDGET = 100;

    /**
     * The kinds shown far away were just changed in the list of mobs: drawn or left out from
     * this frame, not from the next tick, which never comes while the list pauses the game.
     */
    public void kindsChanged() {
        FarConfig config = FarConfig.get();
        ClientLevel level = bound;
        chooseSoon = true;
        if (level == null || file == null || (!config.distantMobs && !config.distantEntities)) return;
        choose(level.dimension().identifier().toString(), config);
        long until = System.nanoTime() + CHANGE_BUDGET * 1_000_000L;
        for (Remembered mob : shown()) {
            if (System.nanoTime() > until) break;
            if (mob.puppet != null || mob.failed || mob.gone || mob.handover != null) continue;
            CompletableFuture<CompoundTag> parsed = reading(mob, false);
            if (parsed != null && parsed.isDone()) build(mob, level);
        }
    }

    /**
     * Its saved data, being read: started now from its text if it was not, at once or off the
     * game's thread ({@link #read}). Null when it has neither text nor tag: it cannot be built.
     */
    private static @Nullable CompletableFuture<CompoundTag> reading(Remembered mob, boolean background) {
        if (mob.parsed == null && mob.nbt != null) mob.parsed = read(mob.nbt, background);
        if (mob.parsed == null) mob.failed = true;
        return mob.parsed;
    }

    /**
     * A mob's saved data, read: at once when short, otherwise on a background thread when
     * {@code background} (the game's own, busy with its world as it generates).
     */
    private static CompletableFuture<CompoundTag> read(String nbt, boolean background) {
        return background && nbt.length() > READ_AT_ONCE
                ? CompletableFuture.supplyAsync(() -> parse(nbt), Util.backgroundExecutor())
                : CompletableFuture.completedFuture(parse(nbt));
    }

    /** Whether a copy is in front of the player, across the ground, or right by them. */
    private boolean seen(Remembered mob, Vec3 sight) {
        double dx = mob.x - selfX, dz = mob.z - selfZ, length = Math.sqrt(dx * dx + dz * dz);
        double flat = Math.sqrt(sight.x * sight.x + sight.z * sight.z);
        return length < 16 || flat < 1e-3 || (dx * sight.x + dz * sight.z) / (length * flat) >= SEEN_COS;
    }

    /**
     * Finds out which mobs of this level stand underground where that is not known yet: from the
     * chunks loaded here, or else from the far world, a batch at a time. The guessed mobs are left
     * out: the world puts them on the surface.
     */
    private void placeUnderground(ClientLevel level, String dimension) {
        List<Remembered> far = new ArrayList<>();
        int checked = 0;
        for (Remembered mob : mobs.values()) {
            if (mob.underground != null || mob.undergroundAsking || !mob.dimension.equals(dimension) || !isHere(mob)
                    || SeedDraws.foreseen(mob.id)) continue;
            // Read from the blocks where its chunk is held, a few hundred a second at most.
            if (Footing.loaded(level, mob.x, mob.z)) {
                if (checked++ >= UNDERGROUND_CHECKS) continue;
                Boolean found = Underground.at(level, mob.x, mob.y, mob.z);
                if (found == null) continue;
                mob.underground = found;
                dirty = true;
                if (found) chooseSoon = true;
            } else if (far.size() < FAR_UNDERGROUND_READS
                    && (mob.undergroundAskedAt == 0 || clock - mob.undergroundAskedAt >= FAR_UNDERGROUND_RETRY)) {
                far.add(mob);
            }
        }
        if (far.isEmpty()) return;
        int[] xs = new int[far.size()], zs = new int[far.size()];
        double[] ys = new double[far.size()];
        for (int i = 0; i < far.size(); i++) {
            Remembered mob = far.get(i);
            xs[i] = Mth.floor(mob.x);
            zs[i] = Mth.floor(mob.z);
            ys[i] = mob.y;
            mob.undergroundAskedAt = clock;
            mob.undergroundAsking = true;
        }
        FarWorld.surfaces(xs, zs).whenComplete((surfaces, error) -> {
            for (int i = 0; i < far.size(); i++) {
                Remembered mob = far.get(i);
                // Moved by the server meanwhile: asked again where it is now.
                if (surfaces != null && mob.underground == null && mob.y == ys[i]
                        && Mth.floor(mob.x) == xs[i] && Mth.floor(mob.z) == zs[i]) {
                    mob.underground = Underground.far(surfaces[i], ys[i]);
                }
                mob.undergroundAsking = false;
            }
        });
    }

    /** The nearest few, in this dimension: the ones drawn until the next choice. */
    private void choose(String dimension, FarConfig config) {
        if (!config.optChoiceThread || CHOOSER == null || chooserBroken) {
            chooseSoon = false;
            chooseIn = 0;
            Choice choice = prepare(dimension, config);
            apply(choice, pick(choice), dimension);
            return;
        }
        // On a thread of its own: thousands of mobs filtered and sorted there, the result put in place
        // at a later tick. Done here, it held the game a few milliseconds once a second. One still
        // running: asked again at the next tick, never dropped (a mob just stopped being sent waits
        // for it to be drawn as a copy).
        if (pending != null) {
            chooseSoon = true;
            return;
        }
        chooseSoon = false;
        chooseIn = 0;
        Choice choice = prepare(dimension, config);
        pending = CompletableFuture.supplyAsync(() -> pick(choice), CHOOSER);
    }

    /** Puts the last choice made off the game's thread in place, once a tick: nothing while it runs. */
    private void applyPicked(String dimension) {
        CompletableFuture<Picked> done = pending;
        if (done == null || !done.isDone()) return;
        pending = null;
        Picked picked;
        try {
            picked = done.join();
        } catch (RuntimeException e) {
            LivingHorizonClient.LOGGER.warn("Choosing the distant mobs failed: chosen on the game's thread from now on", e);
            chooserBroken = true;
            chooseSoon = true;
            return;
        }
        apply(picked.choice, picked, dimension);
    }

    /**
     * What the choice reads, taken on the game's thread: every remembered mob, which mobs the server
     * sends and who rides what, the chunks the client holds round the player, and the settings.
     */
    private Choice prepare(String dimension, FarConfig config) {
        int number = ++snapshots;
        List<Remembered> all = new ArrayList<>(mobs.size());
        for (Remembered mob : mobs.values()) {
            mob.snapshotIn = number;
            all.add(mob);
        }
        // The few mobs the server sends, not the thousands remembered, are gone through.
        Set<UUID> sent = new HashSet<>();
        for (UUID id : live.keySet()) {
            Remembered mob = mobs.get(id);
            if (mob == null || mob.handover == null) sent.add(id);
        }
        Set<String> hidden = new HashSet<>(config.hiddenMobs);
        return new Choice(number, dimension, world, all, sent, new HashSet<>(carried), held(config), new HashSet<>(config.mobTypes),
                hidden, config.rememberNamedMobs, config.seedMobs, config.distantMobs, config.distantEntities,
                TargetFps.most(config, true, Integer.MAX_VALUE), TargetFps.most(config, false, Integer.MAX_VALUE), hidingUnderground, scoping,
                selfX, selfY, selfZ, renderBlocks, choices);
    }

    /** The chunks {@link #held} last found, never changed once made, and what it found them for. */
    private it.unimi.dsi.fastutil.longs.LongSet heldChunks = it.unimi.dsi.fastutil.longs.LongSets.EMPTY_SET;
    private @Nullable ClientLevel heldIn;
    private int heldX, heldZ, heldReach, heldAt;

    /**
     * The chunks a guessed mob may stand in and the client holds: within the render distance only.
     * Asked of the game once a second and when the player enters another chunk, not at every
     * choice: several a second while mobs come and go near the player, each asking for
     * thousands of chunks.
     */
    private it.unimi.dsi.fastutil.longs.LongSet held(FarConfig config) {
        ClientLevel level = bound;
        if (level == null || !config.seedMobs) return it.unimi.dsi.fastutil.longs.LongSets.EMPTY_SET;
        int cx = (int) Math.floor(selfX) >> 4, cz = (int) Math.floor(selfZ) >> 4, reach = (renderBlocks + 64 >> 4) + 1;
        if (level == heldIn && cx == heldX && cz == heldZ && reach == heldReach && clock - heldAt < 20) return heldChunks;
        it.unimi.dsi.fastutil.longs.LongOpenHashSet held = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        for (int x = cx - reach; x <= cx + reach; x++) {
            for (int z = cz - reach; z <= cz + reach; z++) {
                if (level.getChunkSource().hasChunk(x, z)) held.add(chunkKey(x, z));
            }
        }
        heldIn = level;
        heldX = cx;
        heldZ = cz;
        heldReach = reach;
        heldAt = clock;
        return heldChunks = held;
    }

    /** What one choice reads, copied on the game's thread so that another may choose from it. */
    private record Choice(int number, String dimension, long world, List<Remembered> all, Set<UUID> sent, Set<UUID> carried,
                          it.unimi.dsi.fastutil.longs.LongSet held, Set<String> wanted, Set<String> hidden, boolean named,
                          boolean seedMobs, boolean showMobs, boolean showEntities, int mostMobs, int mostEntities,
                          boolean underground, boolean scoping, double x, double y, double z, int renderBlocks, int last) {
    }

    /** A chunk's two coordinates as one number, for the set of chunks held. */
    private static long chunkKey(int x, int z) {
        return (long) x << 32 | z & 0xFFFFFFFFL;
    }

    /**
     * The mobs a choice picked, nearest first where there were more than allowed; the guesses among
     * them by chunk, and those whose land is known by now, to meet its real mobs ({@link GuessMeeting}).
     */
    private record Picked(Choice choice, List<Remembered> chosen, Long2ObjectMap<List<Remembered>> guesses, List<Remembered> landed) {
    }

    /**
     * What the mobs are sorted by where there are more than allowed: their distance, a tenth less for
     * one already chosen. Without it, those about as far as the last one allowed came and went at
     * every choice, as they or the player moved a block.
     */
    static double rank(double distance, boolean chosen) {
        return chosen ? distance * 0.9 : distance;
    }

    /**
     * Whether the mob at this place of the order is drawn, {@code most} at once: one already drawn up to
     * the last place, another only while a few are left. Mobs going from the game to the mod and back as
     * the player moves change how many places there are: the last ones went and came back each time.
     */
    static boolean taken(int place, boolean chosen, int most) {
        return place < (chosen ? most : most - most / 32);
    }

    /** Picks from a {@link Choice}: any thread, the game's world never asked. */
    private Picked pick(Choice c) {
        List<Remembered> creatures = new ArrayList<>(), others = new ArrayList<>(), landed = new ArrayList<>();
        // A chunk where a real mob is known, seen here or shared by the server, is generated: its
        // own animals are there, never those guessed. Without this a guess the server took for
        // unexplored (generated since its last save, or while nobody was in the dimension) stood
        // exactly on the real animal the chunk was born with, for good (issue #502).
        it.unimi.dsi.fastutil.longs.LongOpenHashSet real = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        if (c.seedMobs) {
            for (Remembered mob : c.all) {
                if (SeedDraws.foreseen(mob.id) || !mob.dimension.equals(c.dimension) || mob.world == null
                        || mob.world != c.world) continue;
                real.add(chunkKey((int) Math.floor(mob.x) >> 4, (int) Math.floor(mob.z) >> 4));
            }
        }
        for (Remembered mob : c.all) {
            if (!mob.dimension.equals(c.dimension) || mob.world == null || mob.world != c.world
                    || c.sent.contains(mob.id) || c.carried.contains(mob.id)) continue;
            // Named mobs are remembered whatever their kind; a hidden kind never shows.
            if (!c.wanted.contains(mob.type) && !(c.named && mob.named)) continue;
            if (!c.hidden.isEmpty() && (c.hidden.contains(mob.type) || c.hidden.contains(FarConfig.wholeMod(mob.type)))) continue;
            if (c.underground && mob.underground()) continue;
            boolean creature = creature(mob);
            if (!(creature ? c.showMobs : c.showEntities)) continue;
            double dx = mob.x - c.x, dy = mob.y - c.y, dz = mob.z - c.z;
            mob.distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            // Only a chunk within the render distance can be held: no lookup for those past it.
            if (SeedDraws.foreseen(mob.id)) {
                long chunk = chunkKey((int) Math.floor(mob.x) >> 4, (int) Math.floor(mob.z) >> 4);
                if (!c.seedMobs) continue;
                if (real.contains(chunk) || mob.distance < c.renderBlocks + 64 && c.held.contains(chunk)) {
                    // One drawn already stays a moment, to meet the real mob there: never one drawn anew.
                    if (mob.chosenIn != c.last || mob.puppet == null || !GuessMeeting.meets(mob)) continue;
                    landed.add(mob);
                }
            }
            (creature ? creatures : others).add(mob);
        }
        List<Remembered> chosen = new ArrayList<>(creatures.size() + others.size());
        for (List<Remembered> here : List.of(creatures, others)) {
            int most = Math.min(here == creatures ? c.mostMobs : c.mostEntities, here.size());
            // All of them drawn and no spyglass: no order to put them in. Otherwise the nearest,
            // where the spyglass looks first, however far: the player is looking for them there.
            if (most < here.size() || c.scoping) {
                ByDistance.sort(here, mob -> {
                    double rank = rank(mob.distance, mob.chosenIn == c.last);
                    return foresight.inScope(mob.x, mob.y + 0.5, mob.z) ? rank : rank + 1e9;
                });
            }
            for (int i = 0; i < most; i++) {
                Remembered mob = here.get(i);
                if (most == here.size() || taken(i, mob.chosenIn == c.last, most)) chosen.add(mob);
            }
        }
        Long2ObjectMap<List<Remembered>> guesses = new Long2ObjectOpenHashMap<>();
        for (Remembered mob : chosen) {
            if (SeedDraws.foreseen(mob.id)) {
                guesses.computeIfAbsent(SeedDraws.chunk(Mth.floor(mob.x) >> 4, Mth.floor(mob.z) >> 4), at -> new ArrayList<>()).add(mob);
            }
        }
        return new Picked(c, chosen, guesses, landed);
    }

    /** Puts a choice in place, on the game's thread: mobs met since it was copied are kept, those forgotten left out. */
    private void apply(Choice c, Picked picked, String dimension) {
        // Another dimension or world since: of no use.
        if (!c.dimension.equals(dimension) || c.world != world) return;
        List<Remembered> chosen = new ArrayList<>(picked.chosen.size());
        for (Remembered mob : picked.chosen) if (!mob.gone) chosen.add(mob);
        // Met after the copy was taken, and so not in it: kept until the next choice. Only while the
        // memory still holds it: one it let go without a word would be kept at every choice, forever.
        for (Remembered mob : shown()) {
            if (mob.snapshotIn != c.number && !mob.gone && mobs.get(mob.id) == mob) chosen.add(mob);
        }
        // Those no longer drawn let their copy go: marked by this choice's number, no set of thousands.
        int choice = ++choices;
        for (Remembered mob : chosen) mob.chosenIn = choice;
        for (Remembered mob : shown()) {
            if (mob.chosenIn == choice) continue;
            dissolve(mob);
            mob.puppet = null;
        }
        shown = Collections.unmodifiableList(chosen);
        // Its rows now, while every mob of it was just read.
        glance = glance.onto(shown);
        guesses.chosen(picked.guesses, picked.landed);
    }

    /** The thread mobs are chosen on: one, never more, low priority. Null where it could not start. */
    private static final java.util.concurrent.ExecutorService CHOOSER = chooser();
    private @Nullable CompletableFuture<Picked> pending;
    private boolean chooserBroken;
    private int snapshots;

    private static java.util.concurrent.@Nullable ExecutorService chooser() {
        try {
            return java.util.concurrent.Executors.newSingleThreadExecutor(task -> {
                Thread thread = new Thread(task, "Living Horizon mob choice");
                thread.setDaemon(true);
                thread.setPriority(Thread.NORM_PRIORITY - 1);
                return thread;
            });
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** A mob rather than another entity (a boat, a vehicle, a mannequin); one of a kind not known here is taken for a mob. */
    private static boolean creature(Remembered mob) {
        EntityType<?> type = type(mob);
        return type == null || MobKinds.creature(type);
    }

    /** A mob that walks on the ground, and so can fall: not one that flies or swims. */
    private static boolean walker(LivingEntity entity) {
        // 26.2 dropped the interface bees and parrots shared, the only two that had it.
        //? if >=26.2 {
        /*if (entity instanceof Bee || entity instanceof Parrot || entity.isNoGravity()) return false;
        *///?} else {
        if (entity instanceof FlyingAnimal || entity.isNoGravity()) return false;
        //?}
        MobCategory category = entity.getType().getCategory();
        return category != MobCategory.WATER_CREATURE && category != MobCategory.WATER_AMBIENT
                && category != MobCategory.UNDERGROUND_WATER_CREATURE && category != MobCategory.AXOLOTLS;
    }

    private static @Nullable EntityType<?> type(Remembered mob) {
        if (mob.entityType == null) mob.entityType = BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.tryParse(mob.type)).orElse(null);
        return mob.entityType;
    }

    /** Its saved data as a tag, read now if it was not yet; null when it does not read. Game's thread. */
    private static @Nullable CompoundTag tag(Remembered mob) {
        CompletableFuture<CompoundTag> parsed = mob.parsed;
        if (parsed == null) {
            if (mob.nbt == null) return null;
            mob.parsed = parsed = CompletableFuture.completedFuture(parse(mob.nbt));
        }
        try {
            return parsed.join();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static @Nullable CompoundTag parse(String nbt) {
        try {
            return TagParser.parseCompoundFully(nbt);
        } catch (Exception e) {
            return null;
        }
    }

    /** The copy of a remembered mob by its id, built now if its saved data is read; null without one. */
    private @Nullable Entity builtCopy(UUID id, ClientLevel level) {
        Remembered mob = mobs.get(id);
        if (mob == null || mob.failed) return null;
        // Its saved data read now if it was not yet: the part is being built and waits for it.
        if (mob.puppet == null && (mob.parsed == null || mob.parsed.isDone()) && tag(mob) != null) build(mob, level);
        return mob.puppet;
    }

    private void build(Remembered mob, ClientLevel level) {
        // A new copy, perhaps elsewhere: what the frame kept of the last one is of no use.
        glance.forget(mob);
        try {
            EntityType<?> type = type(mob);
            Entity entity = type == null ? null : Puppets.create(type, level);
            CompoundTag tag = mob.parsed == null ? null : mob.parsed.join();
            if (entity == null || tag == null) {
                mob.failed = true;
                return;
            }
            EntityNbt.load(entity, level, tag);
            MobCompats.loaded(entity, tag);
            Puppets.inWater(entity);
            if (entity instanceof LivingEntity living) {
                // A puppet never ticks, so a hit taken just before it was remembered would
                // leave it flashing red for good.
                living.hurtTime = 0;
                living.hurtDuration = 0;
                living.deathTime = 0;
                // Its saved data turns body and head to its yaw: they face as they were seen.
                living.setYRot(mob.yaw);
                living.yBodyRot = mob.yaw;
                living.yHeadRot = Float.isNaN(mob.head) ? mob.yaw : mob.head;
                living.yBodyRotO = living.yBodyRot;
                living.yHeadRotO = living.yHeadRot;
            }
            // Another mod's bird: wings out, drawn as that mod draws one flying.
            MobCompats.prepareCopy(mob.type, entity);
            // A body part of a chain: what its head hands it, and nobody saves (the anaconda's colour).
            Segments.inherit(entity, id -> builtCopy(id, level));
            MobMotion motion = mob.motion;
            if (motion != null && motion.placed()) {
                entity.setPos(motion.x(), motion.y(), motion.z());
            } else {
                entity.setPos(mob.x, mob.y, mob.z);
            }
            entity.setOldPosAndRot();
            mob.puppet = entity;
        } catch (Exception e) {
            unkept(type(mob), "its copy could not be made", e);
            mob.failed = true;
        }
    }

    /**
     * A second copy of a remembered mob, the same to look at (coat, variant) but with no
     * name and an id of its own, never remembered nor added to the level: something the mod
     * draws beside it. Null if its saved data was not read yet. Render thread only.
     */
    public @Nullable LivingEntity twin(Remembered mob, ClientLevel level) {
        CompletableFuture<CompoundTag> parsed = mob.parsed;
        EntityType<?> type = type(mob);
        if (mob.gone || parsed == null || !parsed.isDone() || type == null) return null;
        try {
            CompoundTag tag = parsed.join();
            if (tag == null || !(Puppets.create(type, level) instanceof LivingEntity twin)) return null;
            EntityNbt.load(twin, level, tag);
            MobCompats.loaded(twin, tag);
            Puppets.inWater(twin);
            twin.setUUID(UUID.randomUUID());
            twin.setCustomName(null);
            twin.hurtTime = 0;
            twin.hurtDuration = 0;
            twin.deathTime = 0;
            return twin;
        } catch (Exception e) {
            return null;
        }
    }

    private double distance(double x, double y, double z) {
        double dx = x - selfX, dy = y - selfY, dz = z - selfZ;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Forgets every mob, here and in the file. */
    public void forgetAll() {
        // What the file held is forgotten too, read or not.
        reading = null;
        forgottenWhileReading.clear();
        foresight.forgetAll();
        fr.clixmods.livinghorizon.compat.terrain.world.GroundMemory.forgetAll();
        for (Remembered mob : mobs.values()) mob.gone = true;
        mobs.clear();
        joining.clear();
        guesses.clear();
        dismissed.clear();
        departed.clear();
        takenAway.clear();
        showNone();
        dirty = true;
        save();
    }

    // --- File --------------------------------------------------------------------------

    /**
     * Writes the file off the game's thread: here, only what the file keeps of each mob is
     * copied; the text of their saved data is made and the file written on {@link SaveThread}.
     */
    private void save() {
        if (file == null) return;
        long started = Profile.begin(Profile.Section.SAVE_MOBS_COPY);
        List<Saving> kept;
        try {
            // Still being read: its mobs first, or the file would be written without them.
            adoptRead(true);
            dirty = false;
            kept = new ArrayList<>(mobs.size());
            for (Remembered mob : mobs.values()) {
                // Those foreseen from the seed are the server's to share again, not this client's to keep.
                if (!SeedDraws.foreseen(mob.id)) kept.add(new Saving(mob.saved(), mob, mob.nbt == null ? mob.parsed : null));
            }
        } finally {
            Profile.end(Profile.Section.SAVE_MOBS_COPY, started);
        }
        Path to = file;
        saving = SaveThread.run(() -> writeFile(to, kept));
    }

    /**
     * The tag a mob's text is made from, once read: null when it does not read, or is not read
     * by {@code deadline}, in nanoseconds (the game's workers stopped as it quits).
     */
    private static @Nullable CompoundTag tagOf(@Nullable CompletableFuture<CompoundTag> from, long deadline) {
        if (from == null) return null;
        try {
            return from.isDone() ? from.join() : from.get(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * The saved data a mob is written with: all of it but what never shows ({@link #UNSEEN}), in
     * a copy: the mob's own is never changed. Any thread; the save's, as it is a full copy.
     */
    static CompoundTag written(CompoundTag tag) {
        boolean unseen = false;
        for (String key : UNSEEN) unseen |= tag.contains(key);
        if (!unseen) return tag;
        CompoundTag kept = tag.copy();
        for (String key : UNSEEN) kept.remove(key);
        return kept;
    }

    /** On {@link SaveThread}: the mobs' texts, then the file. A mob whose data does not read is left out. */
    private void writeFile(Path to, List<Saving> kept) {
        long started = System.nanoTime();
        long bytes = -1;
        try {
            List<Remembered> written = new ArrayList<>(kept.size());
            for (Saving saving : kept) {
                Remembered copy = saving.copy();
                if (copy.nbt == null) {
                    CompoundTag tag = tagOf(saving.from(), started + TimeUnit.SECONDS.toNanos(SAVE_WAIT));
                    if (tag == null) continue;
                    copy.nbt = written(tag).toString();
                    told.add(new Told(saving.mob(), saving.from(), copy.nbt));
                }
                written.add(copy);
            }
            JsonStore.write(to, writer -> write(written, writer));
            bytes = Files.size(to);
        } catch (IOException | RuntimeException e) {
            LivingHorizonClient.LOGGER.warn("Could not write {}", to, e);
        } finally {
            Profile.record(Profile.Section.SAVE_MOBS, System.nanoTime() - started, bytes);
        }
    }
}
