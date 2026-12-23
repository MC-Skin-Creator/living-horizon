package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.GhostRenderer;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorKey;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;

import java.util.ArrayList;
import java.util.List;

/**
 * Players online pictured in their posture ({@code impostorPlayerPostures}): three 40 blocks off,
 * standing, crouching and swimming, past Simplification Distance. Every posture of each is baked
 * ahead, and each is drawn as the picture of the posture it is in.
 */
public final class PlayerPosturesScenario implements Scenario {
    private static final String[] NAMES = {"Standing", "Crouching", "Swimming"};
    private static final Pose[] POSES = {Pose.STANDING, Pose.CROUCHING, Pose.SWIMMING};
    private static final List<Entity> LIVE = new ArrayList<>();

    @Override
    public String name() {
        return "playerpostures";
    }

    @Override
    public void run(ClientGameTestContext context) {
        Scene.configure(context, config -> {
            config.impostorPlayers = Simplification.OCTAHEDRAL;
            config.impostorPlayerPostures = true;
            config.impostorDistance = 16;
            config.impostorPixels = 0;
            config.hideOccludedMobs = false;
        });
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            Scene.command(world, "tp @a 0.5 -60 0.5 0 0");
            context.waitTicks(20);
            context.runOnClient(minecraft -> {
                LIVE.clear();
                for (int i = 0; i < NAMES.length; i++) LIVE.add(PlayerSizeScenario.online(minecraft, NAMES[i], (i - 1) * 3 + 0.5, 40.5));
            });
            // Fifteen sheets: baked over a few seconds, the frame's bake budget allowing.
            context.waitTicks(40);
            for (int t = 0; t < 60 && context.computeOnClient(minecraft -> ImpostorAtlas.waiting()) > 0; t++) context.waitTicks(20);
            context.runOnClient(minecraft -> Scene.log("playerpostures after waiting=" + ImpostorAtlas.waiting() + " sheets="
                    + ImpostorAtlas.sheets() + " bakes=" + ImpostorAtlas.bakes() + " failed=" + ImpostorAtlas.failed()
                    + " baked=" + ImpostorAtlas.baked().size()));
            pose(context);
            Scene.screenshot(context, this, "postures");
            int[] counts = context.computeOnClient(minecraft -> {
                int ready = 0, pictured = 0, right = 0;
                for (int i = 0; i < LIVE.size(); i++) {
                    Entity player = LIVE.get(i);
                    ImpostorKey key = ImpostorKey.of(player);
                    int expected = i == 0 ? ImpostorKey.STANDING : i == 1 ? ImpostorKey.CROUCHING : ImpostorKey.SWIMMING;
                    if (key.posture() == expected) right++;
                    if (GhostRenderer.pictured(player)) pictured++;
                    for (int posture : ImpostorKey.PLAYER_POSTURES) {
                        if (ImpostorAtlas.sheet(ImpostorKey.inPosture(key, posture)) != null) ready++;
                    }
                }
                Scene.log("playerpostures right=" + right + " pictured=" + pictured + " sheets=" + ready
                        + " of " + LIVE.size() * ImpostorKey.PLAYER_POSTURES.length);
                return new int[]{right, pictured, ready};
            });
            Scene.screenshotAtlas(context, this);
            context.runOnClient(minecraft -> LIVE.forEach(Entity::discard));
            if (counts[0] != NAMES.length) throw new AssertionError("playerpostures: " + counts[0] + " players keyed in their posture");
            if (counts[2] != NAMES.length * ImpostorKey.PLAYER_POSTURES.length) {
                throw new AssertionError("playerpostures: " + counts[2] + " posture sheets baked ahead");
            }
        }
    }

    /** Their poses again: a player's tick would stand them up. */
    private static void pose(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            for (int i = 0; i < LIVE.size(); i++) LIVE.get(i).setPose(POSES[i]);
        });
        context.waitTick();
        context.runOnClient(minecraft -> {
            for (int i = 0; i < LIVE.size(); i++) LIVE.get(i).setPose(POSES[i]);
        });
    }
}
