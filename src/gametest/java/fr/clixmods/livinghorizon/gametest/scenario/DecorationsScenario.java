package fr.clixmods.livinghorizon.gametest.scenario;

import fr.clixmods.livinghorizon.FarConfig;
import fr.clixmods.livinghorizon.Simplification;
import fr.clixmods.livinghorizon.gametest.Scenario;
import fr.clixmods.livinghorizon.gametest.Scene;
import fr.clixmods.livinghorizon.render.BlockFigures;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.PolygonStats;
import fr.clixmods.livinghorizon.track.BlockMemory;
import fr.clixmods.livinghorizon.track.Decorations;
import fr.clixmods.livinghorizon.track.FarPlayerTracker;
import fr.clixmods.livinghorizon.track.MobMemory;
import fr.clixmods.livinghorizon.ui.MobList;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * What builders leave in the world, seen up close then from 100 blocks away, where the game draws
 * none of it: an armour stand, frames, a painting, displays and a cushion as copies, each where and
 * as its real one stood; chests, a banner, a head and other blocks drawn as entities by the mod.
 * A chest broken up close goes. The blocks are then compared, model against simplified image. Then from so far that their chunks are gone, and once more after
 * the world was closed and opened again there, from the file alone.
 *
 * <p>The game's fog hides everything past its render distance without a far terrain mod: from
 * there on, only what is handed to the game is counted.
 */
public final class DecorationsScenario implements Scenario {
    /** Blocks that their renderer alone draws, a double chest among them, three blocks apart. */
    private static final String[] BLOCKS = {"chest[facing=north]", "ender_chest[facing=north]", "red_shulker_box",
            "blue_banner[rotation=8]{patterns:[{pattern:\"minecraft:creeper\",color:\"yellow\"}]}", "skeleton_skull[rotation=8]", "bell[facing=north]", "decorated_pot[facing=north]",
            "chest[facing=north,type=left]", "green_wall_banner[facing=north]"};
    /** The double chest's other half. */
    private static final String OTHER_HALF = "chest[facing=north,type=right]";
    /** Those that stay: both halves of the double chest, not the one broken. */
    private static final int STAYING = BLOCKS.length + 1;
    private static final int FAR = -60, GONE = -400, CLOSE = -26;

    @Override
    public String name() {
        return "decorations";
    }

    @Override
    public void run(ClientGameTestContext context) {
        context.runOnClient(minecraft -> {
            minecraft.options.entityDistanceScaling().set(0.5);
            minecraft.options.renderDistance().set(12);
        });
        Scene.configure(context, config -> {
            config.hideOccludedMobs = false;
            // No far terrain here: past the render distance everything would stand in the void.
            config.onlyOverTerrain = false;
            // Listed as the game starts, which the defaults between scenarios leave out.
            FarConfig.adoptNewMobs(MobList.all());
        });
        TestWorldSave save;
        try (TestSingleplayerContext world = Scene.flatWorld(context)) {
            save = world.getWorldSave();
            int entities = place(world);
            context.waitTicks(100);
            Scene.screenshot(context, this, "near");
            Map<UUID, String> real = context.computeOnClient(minecraft -> {
                Map<UUID, String> there = new HashMap<>();
                for (Entity entity : minecraft.level.entitiesForRendering()) {
                    if (Decorations.is(entity)) there.put(entity.getUUID(), place(entity));
                }
                return there;
            });
            if (real.size() != entities) throw new AssertionError(real.size() + " decorations of " + entities + " in the world");
            known(context, STAYING + 1, "up close");

            // Broken up close: gone from the memory too, not drawn from afar.
            Scene.command(world, at(15, 40, "setblock ~ ~-1 ~ air"));
            context.waitTicks(40);
            known(context, STAYING, "with a chest broken");

            Scene.command(world, "tp @a 0 ~ " + FAR + " 0 0");
            context.waitTicks(200);
            context.runOnClient(minecraft -> minecraft.options.fov().set(30));
            Scene.configure(context, config -> config.distantBlocks = config.distantEntities = false);
            context.waitTicks(20);
            Scene.screenshot(context, this, "far-without");
            Scene.configure(context, config -> config.distantBlocks = config.distantEntities = true);
            context.waitTicks(60);
            Scene.screenshot(context, this, "far");
            drawn(context, STAYING, "from 100 blocks");
            String wrong = context.computeOnClient(minecraft -> {
                Map<UUID, String> copies = new HashMap<>();
                for (MobMemory.Remembered mob : FarPlayerTracker.get().mobs().shown()) {
                    if (mob.puppet() != null) copies.put(mob.id(), place(mob.puppet()));
                }
                StringBuilder differs = new StringBuilder();
                real.forEach((id, place) -> {
                    if (!place.equals(copies.get(id))) differs.append("\n  ").append(place).append(" copied as ").append(copies.get(id));
                });
                return differs.toString();
            });
            if (!wrong.isEmpty()) throw new AssertionError("decorations not copied as they were:" + wrong);

            pictured(context, world);
            imaged(context, world);

            Scene.command(world, "tp @a 0 ~ " + GONE + " 0 0");
            context.waitTicks(200);
            drawn(context, STAYING, "with their chunks gone");
        }
        try (TestSingleplayerContext world = save.open()) {
            context.waitTicks(200);
            known(context, STAYING, "in the world opened again");
            drawn(context, STAYING, "in the world opened again");
        }
    }

    /** Puts them all in a row facing the player, and says how many decorations that makes. */
    private static int place(TestSingleplayerContext world) {
        for (int i = 0; i < BLOCKS.length; i++) {
            // A banner on a wall hangs a block below its own.
            Scene.command(world, at(column(i), 40, "setblock ~ ~" + (BLOCKS[i].contains("wall_banner") ? 1 : 0) + " ~ " + BLOCKS[i]));
            if (BLOCKS[i].contains("type=left")) Scene.command(world, at(column(i) + 1, 40, "setblock ~ ~ ~ " + OTHER_HALF));
        }
        // Broken later.
        Scene.command(world, at(15, 40, "setblock ~ ~ ~ chest[facing=north]"));
        Scene.command(world, at(-12, 46, "fill ~ ~ ~ ~24 ~4 ~ stone"));
        String[] decorations = {
                "armor_stand ~-11.5 ~5 ~1 {Rotation:[180f,0f],ShowArms:1b,NoGravity:1b}",
                "item_frame ~-9.5 ~3 ~-0.5 {Facing:2b,Item:{id:\"minecraft:diamond\",count:1}}",
                "glow_item_frame ~-6.5 ~3 ~-0.5 {Facing:2b,Item:{id:\"minecraft:clock\",count:1}}",
                "painting ~-2.5 ~3 ~-0.5 {facing:2b,variant:\"minecraft:pool\"}",
                // A block's own name, from 26.3; "Name" is no longer read there.
                //? if >=26.3 {
                /*"block_display ~1.5 ~3 ~-1.5 {block_state:\"minecraft:gold_block\"}",
                *///?} else
                "block_display ~1.5 ~3 ~-1.5 {block_state:{Name:\"minecraft:gold_block\"}}",
                "item_display ~4.5 ~3.5 ~-1.5 {item:{id:\"minecraft:diamond_block\",count:1}}",
                "text_display ~8.5 ~3 ~-1.5 {text:'\"Living Horizon\"',Rotation:[180f,0f]}",
                //? if >=26.3
                /*"cushion ~11.5 ~5 ~0.5 {color:\"red\"}",*/
        };
        for (String decoration : decorations) Scene.command(world, "execute positioned 0 0 45.5 positioned over world_surface run summon " + decoration);
        return decorations.length;
    }

    /** Where across the row a block stands. */
    private static int column(int block) {
        return -12 + 3 * block;
    }

    /**
     * Just past where the game stops drawing them, on a large window: each block as a simplified
     * image, classic and octahedral, is as large as its model and of the same colours.
     */
    private void imaged(ClientGameTestContext context, TestSingleplayerContext world) {
        context.getInput().resizeWindow(2560, 1440);
        // The hearts move from one picture to the next.
        context.runOnClient(minecraft -> Scene.hideGui(minecraft, true));
        // Seen a little from above, as from a hill.
        Scene.command(world, "tp @a 0 ~10 " + CLOSE + " 0 7");
        Scene.configure(context, config -> config.distantBlocks = false);
        context.waitTicks(100);
        BufferedImage without = read(Scene.screenshot(context, this, "blocks-none"));
        BufferedImage models = null;
        for (Simplification mode : new Simplification[]{Simplification.OFF, Simplification.CLASSIC, Simplification.OCTAHEDRAL}) {
            Scene.configure(context, config -> {
                config.distantBlocks = true;
                config.impostorEntities = mode;
            });
            context.waitTicks(80);
            BufferedImage picture = read(Scene.screenshot(context, this, "blocks-" + mode.name().toLowerCase(java.util.Locale.ROOT)));
            int images = context.computeOnClient(minecraft -> BlockFigures.pictures());
            if (images != (mode == Simplification.OFF ? 0 : STAYING)) throw new AssertionError(images + " blocks as images with " + mode);
            if (models == null) {
                models = picture;
                continue;
            }
            StringBuilder wrong = new StringBuilder();
            for (int i = 0; i < BLOCKS.length; i++) {
                double[] model = seen(without, models, i), image = seen(without, picture, i);
                String line = String.format(java.util.Locale.ROOT, "%s: %.0f pixels of %.0f %.0f %.0f, its model %.0f of %.0f %.0f %.0f",
                        BLOCKS[i], image[0], image[1], image[2], image[3], model[0], model[1], model[2], model[3]);
                Scene.log("decorations " + mode + " " + line);
                boolean same = image[0] > model[0] * 0.7 && image[0] < model[0] * 1.4;
                for (int channel = 1; channel <= 3; channel++) same &= Math.abs(image[channel] - model[channel]) < 25;
                if (!same) wrong.append("\n  ").append(line);
            }
            if (!wrong.isEmpty()) throw new AssertionError("blocks unlike their models with " + mode + ":" + wrong);
        }
        context.runOnClient(minecraft -> Scene.hideGui(minecraft, false));
        context.getInput().resizeWindow(854, 480);
        context.waitTicks(20);
    }

    /**
     * How many pixels a block changed in its column of the picture, and their mean red, green and
     * blue: two blocks up from the lowest, since an armor stand stands higher over a chest.
     */
    private static double[] seen(BufferedImage without, BufferedImage with, int block) {
        double scale = with.getHeight() / 2.0 / Math.tan(Math.toRadians(15)) / (40.5 - CLOSE);
        // Looking south, east is on the left.
        int middle = (int) (with.getWidth() / 2.0 - (column(block) + 0.5) * scale), half = (int) (1.45 * scale);
        double[] seen = new double[4];
        int from = Math.max(0, middle - half), to = Math.min(with.getWidth(), middle + half), lowest = -1;
        for (int y = with.getHeight() - 1; y >= 0 && (lowest < 0 || y > lowest - 2.3 * scale); y--) {
            for (int x = from; x < to; x++) {
                int color = with.getRGB(x, y);
                if (color == without.getRGB(x, y)) continue;
                if (lowest < 0) lowest = y;
                seen[0]++;
                for (int channel = 1; channel <= 3; channel++) seen[channel] += color >> 24 - 8 * channel & 0xFF;
            }
        }
        for (int channel = 1; channel <= 3; channel++) seen[channel] /= Math.max(1, seen[0]);
        return seen;
    }

    private static BufferedImage read(Path picture) {
        try {
            return ImageIO.read(picture.toFile());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A command run on the ground there. */
    private static String at(int x, int z, String command) {
        return "execute positioned " + x + " 0 " + z + " positioned over world_surface run " + command;
    }

    /**
     * Where an entity is, how it is turned and, for a display, what it shows: a painting drifting off
     * its wall, or a display left empty, reads another.
     */
    private static String place(Entity entity) {
        String shows = "";
        // By reference: called by name, Stonecutter takes it for the call that draws a text, renamed in 26.1.
        if (entity instanceof Display.TextDisplay text) {
            shows = Optional.ofNullable(text.textRenderState()).map(Display.TextDisplay.TextRenderState::text).map(Component::getString).orElse("");
        }
        if (entity instanceof Display.BlockDisplay block) shows = block.blockRenderState().blockState().toString();
        if (entity instanceof Display.ItemDisplay item) shows = item.itemRenderState().itemStack().toString();
        return shows + ' ' + EntityType.getKey(entity.getType()) + String.format(java.util.Locale.ROOT, " at %.2f %.2f %.2f, turned %.0f %.0f",
                entity.getX(), entity.getY(), entity.getZ(), entity.getYRot(), entity.getXRot());
    }

    /** The armour stand alone becomes a picture, with <i>Simplified Entities</i> on. */
    private void pictured(ClientGameTestContext context, TestSingleplayerContext world) {
        Scene.command(world, "tp @a -11.5 ~ 0 0 -6");
        for (Simplification mode : new Simplification[]{Simplification.OFF, Simplification.OCTAHEDRAL}) {
            Scene.configure(context, config -> config.impostorEntities = mode);
            context.waitTicks(100);
            Scene.screenshot(context, this, "armor-stand-" + mode.name().toLowerCase(java.util.Locale.ROOT));
            int pictures = context.computeOnClient(minecraft -> PolygonStats.impostors());
            String of = context.computeOnClient(minecraft -> ImpostorAtlas.baked().stream()
                    .map(baked -> baked.key().type() + (baked.sheet().octahedral() ? " octahedral" : " classic")).sorted().toList().toString());
            Scene.log("decorations pictures drawn with Simplified Entities " + mode + ": " + pictures + ", baked " + of);
            if (pictures != (mode == Simplification.OFF ? 0 : 1)) throw new AssertionError(pictures + " pictures drawn with " + mode);
        }
    }

    private static void known(ClientGameTestContext context, int expected, String when) {
        int known = context.computeOnClient(minecraft -> FarPlayerTracker.get().mobs().blocks().known());
        Scene.log("decorations blocks known " + when + ": " + known);
        if (known != expected) throw new AssertionError(known + " blocks known " + when + ", not " + expected);
    }

    private static void drawn(ClientGameTestContext context, int expected, String when) {
        String of = context.computeOnClient(minecraft -> {
            StringBuilder shown = new StringBuilder();
            for (BlockMemory.Placed block : FarPlayerTracker.get().mobs().blocks().shown(minecraft.level)) shown.append(' ').append(block.state());
            return shown.toString();
        });
        int drawn = context.computeOnClient(minecraft -> BlockFigures.drawn());
        Scene.log("decorations blocks drawn " + when + ": " + drawn + " of" + of);
        if (drawn != expected) throw new AssertionError(drawn + " blocks drawn " + when + ", not " + expected);
    }
}
