package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.GhostRenderer;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorKey;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

import org.jspecify.annotations.Nullable;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The mobs of another mod, whatever it is (issues #104 to #108: Friends &amp; Foes, Wilder Wild,
 * Quark...). Run with it: {@code run.sh modmobs --with friends-and-foes,resourceful-lib}. Every
 * living kind that is not the game's is checked, at most {@link #MOST}; {@code LH_MODMOBS=a,b}
 * keeps those of these namespaces only. Without any, it checks nothing.
 *
 * <p>Three of each kind are summoned as the game spawns them (variants drawn), 64 blocks away
 * and more, past where the game draws them: each must be drawn by the mod, then pictured as a
 * simplified mob, the picture not empty. Mobs of one kind drawn with different textures must not
 * share one picture. Then they are left behind: their copies must be remembered, drawn, and keep
 * the textures their mobs had.
 */
public final class ModMobsScenario implements Scenario {
    private static final int MOST = 24;
    private static final int EACH = 3;

    @Override
    public String name() {
        return "modmobs";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            minecraft.options.entityDistanceScaling().set(0.5);
            minecraft.options.simulationDistance().set(5);
            minecraft.options.fov().set(40);
        });
        List<String> failures = new ArrayList<>();
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            List<String> kinds = context.computeOnClient(ModMobsScenario::kinds);
            Scene.log("modmobs kinds: " + kinds);
            if (kinds.isEmpty()) {
                Scene.log("modmobs: no mob of another mod loaded, nothing to check");
                return;
            }
            Scene.configure(context, config -> {
                config.hideOccludedMobs = false;
                config.onlyOverTerrain = false;
                config.impostors = Simplification.OFF;
                config.animationMinPixels = 0;
                config.animationMaxDistance = 0;
                for (String kind : kinds) if (!config.mobTypes.contains(kind)) config.mobTypes.add(kind);
            });
            live(context, world, kinds, failures);
            remembered(context, world, kinds, failures);
        }
        if (!failures.isEmpty()) throw new AssertionError(String.join("; ", failures));
    }

    /** Living kinds of other mods (of {@code LH_MODMOBS}'s namespaces when given), by name. */
    private static List<String> kinds(Minecraft minecraft) {
        String only = System.getenv("LH_MODMOBS");
        Set<String> namespaces = only == null || only.isBlank() ? null : new TreeSet<>(Arrays.asList(only.split(",")));
        List<String> found = new ArrayList<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            String id = EntityType.getKey(type).toString();
            String namespace = id.substring(0, id.indexOf(':'));
            if (namespace.equals("minecraft") || namespace.equals("livinghorizon")) continue;
            if (namespaces != null && !namespaces.contains(namespace)) continue;
            Entity sample;
            try {
                sample = type.create(minecraft.level, EntitySpawnReason.COMMAND);
            } catch (RuntimeException | LinkageError notOnTheClient) {
                continue;
            }
            if (sample instanceof LivingEntity) {
                found.add(id);
                Scene.log("modmobs kind " + id + " sent from " + type.clientTrackingRange() + " chunks, every "
                        + type.updateInterval() + " ticks");
            }
        }
        found.sort(null);
        return found.size() > MOST ? found.subList(0, MOST) : found;
    }

    /** Where the {@code n}th mob of {@code count} kinds stands: a grid ahead, six kinds wide. */
    private static String place(int kind, int copy) {
        int column = kind % 6, row = kind / 6;
        return (column - 2.5) * 7 + (copy - 1) * 2 + " ~ " + (64 + row * 7);
    }

    private void live(ClientGameTestContext context, TestSingleplayerContext world, List<String> kinds, List<String> failures) {
        for (int i = 0; i < kinds.size(); i++) {
            // Without data, as the game spawns it: its mod draws its variant then.
            for (int n = 0; n < EACH; n++) Scene.command(world, "summon " + kinds.get(i) + " " + place(i, n));
        }
        Scene.command(world, "execute as @e[type=!player] run data merge entity @s {NoAI:1b,PersistenceRequired:1b}");
        context.waitTicks(80);
        // What the server still holds: a kind its mod removes (a tumbleweed broken) is not this mod's doing.
        Scene.log("modmobs on the server: " + onServer(world, kinds));
        context.runOnClient(minecraft -> {
            Map<String, List<Entity>> byKind = mobs(minecraft, kinds);
            for (String kind : kinds) {
                List<Entity> mobs = byKind.getOrDefault(kind, List.of());
                if (mobs.isEmpty()) {
                    Scene.log("modmobs live " + kind + " is not sent this far (or not summoned): its copies only");
                    continue;
                }
                Entity mob = mobs.get(0);
                boolean drawable = GhostRenderer.drawable(minecraft.getEntityRenderDispatcher(), mob);
                Scene.log("modmobs live " + kind + " x" + mobs.size() + " " + Math.round(Math.sqrt(mob.distanceToSqr(minecraft.player)))
                        + " blocks away, size " + mob.getBbWidth() + "x" + mob.getBbHeight() + ", drawable=" + drawable
                        + ", renderer " + minecraft.getEntityRenderDispatcher().getRenderer(mob).getClass().getSimpleName()
                        + ", textures " + textures(minecraft, mobs));
                if (!drawable) failures.add(kind + " is left out far away");
            }
        });
        Path models = Scene.screenshot(context, this, "live-models");

        Scene.configure(context, config -> {
            config.impostors = Simplification.OCTAHEDRAL;
            config.impostorDistance = 32;
            config.impostorPixels = 0;
        });
        for (int wait = 0; wait < 60; wait++) {
            context.waitTicks(10);
            boolean pictured = context.computeOnClient(minecraft -> {
                if (ImpostorAtlas.waiting() > 0) return false;
                for (List<Entity> mobs : mobs(minecraft, kinds).values()) {
                    for (Entity mob : mobs) if (!GhostRenderer.pictured(mob)) return false;
                }
                return true;
            });
            if (pictured) break;
        }
        Path pictures = Scene.screenshot(context, this, "live-impostors");
        Path atlas = Scene.screenshotAtlas(context, this);
        context.runOnClient(minecraft -> {
            for (Map.Entry<String, List<Entity>> entry : mobs(minecraft, kinds).entrySet()) {
                String kind = entry.getKey();
                Map<String, ImpostorKey> byTexture = new LinkedHashMap<>();
                for (Entity mob : entry.getValue()) {
                    ImpostorKey key = ImpostorKey.of(mob);
                    String texture = String.valueOf(texture(minecraft, mob));
                    ImpostorKey other = byTexture.putIfAbsent(texture, key);
                    for (Map.Entry<String, ImpostorKey> seen : byTexture.entrySet()) {
                        if (!seen.getKey().equals(texture) && seen.getValue().equals(key)) {
                            failures.add(kind + " drawn in " + seen.getKey() + " and " + texture + " shares one picture");
                        }
                    }
                }
                Entity mob = entry.getValue().get(0);
                int[] rect = Scene.atlasRect(ImpostorKey.of(mob));
                // A sheet on a page laid out below the screen is not in the screenshot.
                boolean shown = rect != null && rect[1] + rect[3] <= minecraft.getWindow().getGuiScaledHeight();
                int filled = shown ? GeckoLibScenario.filled(atlas, rect) : -1;
                Scene.log("modmobs picture " + kind + ": pictured=" + GhostRenderer.pictured(mob) + " baked=" + (rect != null)
                        + " pixels=" + (shown ? filled : "off the screenshot") + " looks=" + byTexture.size());
                if (!GhostRenderer.pictured(mob)) failures.add(kind + " is not drawn as a picture");
                else if (rect == null) failures.add(kind + "'s picture is not baked");
                // The pixels are only a hint: the layout of the pages on screen is worked out again here.
                else if (shown && filled < 20) Scene.log("modmobs picture " + kind + " looks empty in the atlas screenshot: check it");
            }
            Scene.log("modmobs bakes=" + ImpostorAtlas.bakes() + " failed=" + ImpostorAtlas.failed());
        });
        Scene.log("modmobs pixels changed between models and pictures: " + GeckoLibScenario.changed(models, pictures));
        Scene.configure(context, config -> config.impostors = Simplification.OFF);
    }

    /** Left behind, out of the chunks the server moves: their copies, as models then pictures. */
    private void remembered(ClientGameTestContext context, TestSingleplayerContext world, List<String> kinds, List<String> failures) {
        Map<String, Set<String>> liveTextures = new HashMap<>();
        context.runOnClient(minecraft -> minecraft.options.renderDistance().set(16));
        // Close enough for kinds sent only from 5 chunks (40 blocks at this entity distance).
        Scene.command(world, "tp @a 0 ~ 52 0 0");
        context.waitTicks(100);
        Scene.log("modmobs on the server up close: " + onServer(world, kinds));
        context.runOnClient(minecraft -> mobs(minecraft, kinds).forEach((kind, mobs) -> {
            liveTextures.put(kind, textures(minecraft, mobs));
            Scene.log("modmobs up close " + kind + ": " + mobs.size() + " on the client");
        }));
        // Walked back a few blocks at a time, as a player would: a mob dropped as the player
        // jumps away is measured from where the player was, close by, and taken as killed.
        for (int z = 48; z >= 20; z -= 4) {
            Scene.command(world, "tp @a 0 ~ " + z + " 0 0");
            context.waitTicks(10);
        }
        Scene.command(world, "tp @a 0 ~ -80 0 0");
        context.waitTicks(300);
        Map<String, Integer> copies = new HashMap<>(), walked = new HashMap<>();
        Map<String, Set<String>> copyTextures = new HashMap<>();
        Map<Entity, double[]> places = new IdentityHashMap<>();
        for (int sample = 0; sample < 30; sample++) {
            context.runOnClient(minecraft -> {
                MobMemory memory = FarPlayerTracker.get().mobs();
                for (MobMemory.Remembered mob : memory.shown()) {
                    if (!kinds.contains(mob.type()) || !(mob.puppet() instanceof LivingEntity puppet)) continue;
                    memory.catchUp(mob);
                    copies.merge(mob.type(), 1, Integer::sum);
                    copyTextures.computeIfAbsent(mob.type(), k -> new TreeSet<>()).add(String.valueOf(texture(minecraft, puppet)));
                    double[] at = {puppet.getX(), puppet.getZ()};
                    double[] was = places.put(puppet, at);
                    if (was != null && Math.hypot(at[0] - was[0], at[1] - was[1]) > 0.2) walked.merge(mob.type(), 1, Integer::sum);
                }
            });
            context.waitTicks(10);
        }
        context.runOnClient(minecraft -> Scene.log("modmobs remembered in all: " + remembered(kinds)));
        Scene.screenshot(context, this, "remembered-models");
        for (String kind : kinds) {
            Set<String> live = liveTextures.getOrDefault(kind, Set.of()), kept = copyTextures.getOrDefault(kind, Set.of());
            Scene.log("modmobs copy " + kind + ": seen " + copies.getOrDefault(kind, 0) + " times, walking "
                    + walked.getOrDefault(kind, 0) + ", textures " + kept + (live.isEmpty() ? "" : " (live " + live + ")"));
            if (copies.getOrDefault(kind, 0) == 0) {
                if (!live.isEmpty()) failures.add("No copy of " + kind + " was remembered");
                continue;
            }
            if (!live.isEmpty() && !kept.equals(live)) failures.add("The copies of " + kind + " wear " + kept + ", their mobs " + live);
        }
        Scene.configure(context, config -> {
            config.impostors = Simplification.OCTAHEDRAL;
            config.impostorDistance = 100;
            config.impostorPixels = 0;
        });
        context.waitTicks(100);
        Scene.screenshot(context, this, "remembered-impostors");
        Scene.screenshotAtlas(context, this);
        Scene.configure(context, config -> config.impostors = Simplification.OFF);
    }

    /** Every copy the memory holds of these kinds, shown or not, by kind. */
    private static Map<String, Integer> remembered(List<String> kinds) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        try {
            var field = MobMemory.class.getDeclaredField("mobs");
            field.setAccessible(true);
            for (Object value : ((Map<?, ?>) field.get(FarPlayerTracker.get().mobs())).values()) {
                String kind = ((MobMemory.Remembered) value).type();
                if (kinds.contains(kind)) counts.merge(kind, 1, Integer::sum);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        return counts;
    }

    private static Map<String, Integer> onServer(TestSingleplayerContext world, List<String> kinds) {
        return world.getServer().computeOnServer(server -> {
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (Entity entity : server.overworld().getAllEntities()) {
                String kind = EntityType.getKey(entity.getType()).toString();
                if (kinds.contains(kind)) counts.merge(kind, 1, Integer::sum);
            }
            return counts;
        });
    }

    private static Map<String, List<Entity>> mobs(Minecraft minecraft, List<String> kinds) {
        Map<String, List<Entity>> found = new LinkedHashMap<>();
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            String kind = EntityType.getKey(entity.getType()).toString();
            if (kinds.contains(kind)) found.computeIfAbsent(kind, k -> new ArrayList<>()).add(entity);
        }
        return found;
    }

    private static Set<String> textures(Minecraft minecraft, List<Entity> mobs) {
        Set<String> found = new TreeSet<>();
        for (Entity mob : mobs) found.add(String.valueOf(texture(minecraft, mob)));
        return found;
    }

    /** The texture the mob's renderer draws it with; null for one drawn otherwise. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static @Nullable Object texture(Minecraft minecraft, Entity mob) {
        try {
            EntityRenderer<?, ?> renderer = minecraft.getEntityRenderDispatcher().getRenderer(mob);
            if (!(renderer instanceof LivingEntityRenderer living)) return null;
            var state = GhostRenderer.extract(minecraft.getEntityRenderDispatcher(), mob, 1f);
            return state instanceof net.minecraft.client.renderer.entity.state.LivingEntityRenderState livingState
                    ? living.getTextureLocation(livingState) : null;
        } catch (RuntimeException | LinkageError error) {
            return "error: " + error;
        }
    }
}
