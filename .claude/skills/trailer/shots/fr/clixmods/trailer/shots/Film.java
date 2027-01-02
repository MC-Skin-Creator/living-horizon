package fr.clixmods.trailer.shots;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.trailer.Director;
import fr.clixmods.trailer.Pose;
import fr.clixmods.trailer.Script;
import fr.clixmods.trailer.Take;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Films one take as the storyboard wrote it: where the camera goes, who moves and how, what is
 * followed on the picture, the hour, the mods' settings. Seconds are the shot's: a take may start in
 * the middle of one, and lies over the others of the same shot frame by frame.
 */
public final class Film implements Script {
    /** What the storyboard asks for. */
    private record Asked(JsonObject a, String dimension, Track track, Track player, double start, double lead, int frames, int fps) {
        static Asked of(JsonObject a) {
            return new Asked(a, a.has("dimension") ? a.get("dimension").getAsString() : "overworld", Track.from(a.getAsJsonObject("track")),
                    a.has("player") ? Track.from(a.getAsJsonObject("player")) : null, a.get("start").getAsDouble(), number(a, "lead", 1), a.get("frames").getAsInt(), a.get("fps").getAsInt());
        }

        /** When it begins to play: some way before the first frame that is kept. */
        double before() {
            return start - lead;
        }

        double seconds() {
            return frames / (double) fps;
        }

        double number(String key, double otherwise) {
            return number(a, key, otherwise);
        }

        private static double number(JsonObject a, String key, double otherwise) {
            return a.has(key) ? a.get(key).getAsDouble() : otherwise;
        }

        List<JsonObject> list(String key) {
            List<JsonObject> out = new ArrayList<>();
            if (a.has(key)) a.getAsJsonArray(key).forEach(e -> out.add(e.getAsJsonObject()));
            return out;
        }

        int chunks() {
            return a.has("chunks") ? a.get("chunks").getAsInt() : Stage.CHUNKS;
        }
    }

    @Override
    public Object run(JsonObject a) throws Exception {
        Asked asked = Asked.of(a);
        String dimension = asked.dimension;
        set(asked);
        Resting.nobody();
        // The cast first, then the camera: nobody is moved out of this client's sight under its eyes.
        List<Cast.Mover> movers = movers(asked);
        Stage.go(asked.track.at(asked.before()), dimension);
        int stops = meet(asked);
        Director.client(minecraft -> {
            Stage.distances(minecraft, asked.chunks(), asked.number("entities", 1));
            return null;
        });
        List<Online> online = Online.join(asked.list("online"), dimension);
        Director.server(server -> {
            online.forEach(player -> player.at(Cast.level(server, dimension), asked.before()));
            return null;
        });
        int gone = Copies.renew(dimension);
        if (a.has("resting")) {
            // They are there a while before the camera: what they do then is what they do of themselves.
            Resting.rest(asked.list("resting"), dimension);
            Thread.sleep((long) (1000 * asked.number("live", 45)));
        }
        Followed followed = new Followed(a.getAsJsonObject("marks"), online);
        Director.server(server -> {
            followed.find(Cast.level(server, dimension));
            return null;
        });
        Director.whole(true);
        String settled = settle(asked, movers, followed);
        List<Actor> actors = Director.client(minecraft -> Actor.enter(minecraft.level, asked.list("actors"), asked.before()));
        List<Actor.Mount> horses = !a.has("horses") ? List.of()
                : Director.client(minecraft -> Actor.herd(minecraft.level, a.getAsJsonObject("horses"), asked.before()));
        if (a.has("resting")) {
            Director.client(minecraft -> {
                Resting.direct(asked.list("resting"));
                return null;
            });
        }
        Rolling rolling = new Rolling(asked, movers, online, followed, actors, horses);
        try {
            JsonObject report = Director.roll(rolling);
            report.addProperty("settled", settled + ", " + gone + " copies of nobody forgotten, " + stops + " stops to meet the cast, "
                    + Meeting.strangers(dimension).size() + " never met");
            String mobs = Director.client(minecraft -> FarPlayerTracker.get().mobs().stats().toString());
            report.addProperty("mobs", mobs);
            if (!rolling.doubles.isEmpty()) report.add("doubles", rolling.doubles);
            return report;
        } finally {
            Director.whole(false);
            Actor.leave(actors);
            Actor.gone(horses);
            Online.leave(online);
            if (a.has("resting")) Resting.leave();
            if (a.has("flocks")) Flocks.leave();
            Eggs.leave();
            Director.hideHud(true);
            Director.client(minecraft -> {
                Stage.distances(minecraft, asked.chunks(), 1);
                return null;
            });
        }
    }

    /** The hour, the mods' settings and the game's. */
    private static void set(Asked asked) throws Exception {
        JsonObject a = asked.a;
        if (a.has("codec")) System.setProperty("lh.director.codec", a.get("codec").getAsString());
        if (a.has("time")) Stage.hour(asked.dimension, a.get("time").getAsInt());
        if (a.has("commands")) for (JsonElement command : a.getAsJsonArray("commands")) Director.command(command.getAsString());
        Settings.apply(a.getAsJsonObject("settings"), !a.has("voxy") || a.get("voxy").getAsBoolean(), !a.has("voxyFog") || a.get("voxyFog").getAsBoolean());
        Director.client(minecraft -> {
            // Everybody is met before the take's own entity distance: nearer than it the server sends nobody.
            Stage.distances(minecraft, asked.chunks(), 1);
            Stage.clouds(minecraft, a.has("cloudsAt") ? a.get("cloudsAt").getAsFloat() : Float.NaN);
            // Spores and ash an arm's length from the lens are blots as wide as a house a mile away.
            minecraft.options.particles().set(a.has("particles") ? ParticleStatus.ALL : ParticleStatus.MINIMAL);
            return null;
        });
        Director.hideHud(!a.has("names") || !a.get("names").getAsBoolean());
    }

    /** Those the server walks, each where it starts from. */
    private static List<Cast.Mover> movers(Asked asked) throws Exception {
        List<Cast.Mover> movers = new ArrayList<>();
        for (JsonObject mover : asked.list("movers")) {
            // Its whole way: where the server moves nothing, a copy goes its own.
            Cast.load(mover.getAsJsonArray("path"), asked.dimension);
            movers.add(new Cast.Mover(mover));
        }
        place(asked, movers);
        return movers;
    }

    private static void place(Asked asked, List<Cast.Mover> movers) throws Exception {
        Director.server(server -> {
            movers.forEach(mover -> mover.at(Cast.level(server, asked.dimension), asked.before()));
            return null;
        });
    }

    /** Goes to see those this client never met, then back; how many stops it took. */
    private static int meet(Asked asked) throws Exception {
        int stops = 0;
        for (int round = 0; round < 3; round++) {
            Thread.sleep(1500);
            if (Meeting.strangers(asked.dimension).isEmpty()) break;
            stops += Meeting.all(asked.dimension);
            Stage.go(asked.track.at(asked.before()), asked.dimension);
        }
        return stops;
    }

    /** Until the land is drawn, in its light, and the copies followed stand where the server has their mobs. */
    private static String settle(Asked asked, List<Cast.Mover> movers, Followed followed) throws Exception {
        String dimension = asked.dimension;
        double least = asked.number("settle", 3);
        long begun = System.nanoTime(), until = begun + 40_000_000_000L;
        int dark = Director.client(Daylight::dark);
        Daylight.again(dimension);
        Thread.sleep((long) (least * 1000));
        double off = 0;
        while (System.nanoTime() < until) {
            Copies.jump(dimension);
            off = Director.client(followed::off);
            if (off < 1.5 && Copies.built() && Director.client(Daylight::dark) == 0 && Director.client(minecraft -> Stage.terrain()).startsWith("built")) break;
            Thread.sleep(200);
        }
        // They looked about them meanwhile: in their pose again, for as long as a body takes to follow its head.
        for (int k = 0; k < 6 && !movers.isEmpty(); k++) {
            place(asked, movers);
            Thread.sleep(200);
        }
        // Those that came up late, once more.
        Copies.jump(dimension);
        return String.format(java.util.Locale.ROOT, "in %.1f s, %d chunks without light of the %d at first, the copies %.1f blocks off at most",
                (System.nanoTime() - begun) / 1e9, Director.client(Daylight::dark), dark, off);
    }

    /** The take as the director plays it. */
    private static final class Rolling implements Take {
        private final Asked asked;
        private final JsonObject a;
        private final List<Cast.Mover> movers;
        private final List<Online> online;
        private final Followed followed;
        private final List<Actor> actors;
        private final List<Actor.Mount> horses;
        private final List<JsonObject> flocks, eggs;
        /** Asked for with the name of a kind: every figure of it, halfway through. */
        final JsonArray doubles = new JsonArray();
        private boolean sent;
        /** The moment being drawn, and how often it was. */
        private double drawn = Double.NaN;
        private int times;

        Rolling(Asked asked, List<Cast.Mover> movers, List<Online> online, Followed followed, List<Actor> actors, List<Actor.Mount> horses) {
            this.asked = asked;
            this.a = asked.a;
            this.movers = movers;
            this.online = online;
            this.followed = followed;
            this.actors = actors;
            this.horses = horses;
            this.flocks = asked.list("flocks");
            this.eggs = asked.list("eggs");
        }

        @Override
        public double seconds() {
            return asked.seconds();
        }

        @Override
        public Pose pose(double t) {
            return asked.track.at(asked.start + t);
        }

        @Override
        public Pose player(double t) {
            return asked.player == null ? pose(t) : asked.player.at(asked.start + t);
        }

        @Override
        public Path file() {
            return Path.of(a.get("file").getAsString());
        }

        @Override
        public int fps() {
            return asked.fps;
        }

        @Override
        public int width() {
            return a.get("width").getAsInt();
        }

        @Override
        public int height() {
            return a.get("height").getAsInt();
        }

        @Override
        public double lead() {
            return asked.lead;
        }

        @Override
        public double shaderTime() {
            return a.has("clouds") ? a.get("clouds").getAsDouble() + asked.before() : Double.NaN;
        }

        @Override
        public float near() {
            // Until "nearFrom" the lens may still have something close to it.
            return asked.start + drawn < asked.number("nearFrom", -1e9) ? Float.NaN : (float) asked.number("near", Double.NaN);
        }

        @Override
        public int patience() {
            return a.has("patience") ? a.get("patience").getAsInt() : 6;
        }

        @Override
        public boolean depth(int frame) {
            if (!a.has("depth")) return false;
            for (JsonElement range : a.getAsJsonArray("depth")) {
                JsonArray r = range.getAsJsonArray();
                if (frame >= r.get(0).getAsInt() && frame < r.get(1).getAsInt()) return true;
            }
            return false;
        }

        @Override
        public void serverTick(MinecraftServer server, double t) {
            ServerLevel level = Cast.level(server, asked.dimension);
            movers.forEach(mover -> mover.at(level, asked.start + t));
            online.forEach(player -> player.at(level, asked.start + t));
            if (!online.isEmpty()) Online.share(server);
        }

        @Override
        public void frame(Minecraft minecraft, double t) {
            // At the lead's first frame: they are on their way when the film begins.
            if (!sent) {
                actors.forEach(Actor::begin);
                horses.forEach(Actor.Mount::begin);
                if (!flocks.isEmpty()) Flocks.send(minecraft, flocks, asked.start + t);
                Eggs.send(minecraft, eggs, asked.start + t);
            }
            sent = true;
            Eggs.keep(eggs);
            // The pack mixes a frame with those before it: what goes by the lens leaves its edges on the land behind,
            // a ladder of them. Drawn this many times more, the clock stopped, a frame is itself.
            times = t == drawn ? times + 1 : 1;
            drawn = t;
            if (times <= asked.number("again", 0) - 2) Director.unsettled();
            // By the names of their marks: from when, the body and the head.
            if (!a.has("poses")) return;
            a.getAsJsonObject("poses").entrySet().forEach(e -> {
                double[] pose = Cast.numbers(e.getValue().getAsJsonArray());
                if (asked.start + t >= pose[0]) Copies.turn(followed.id(e.getKey()), (float) pose[1], (float) pose[2]);
            });
        }

        @Override
        public Map<String, Vec3> marks(Minecraft minecraft, double t, float partialTick) {
            if (a.has("doubles") && doubles.isEmpty() && t > asked.seconds() / 2) doubles.addAll(Doubles.list(minecraft, a.get("doubles").getAsString()));
            return followed.at(minecraft, partialTick);
        }
    }
}
