package fr.clixmods.livinghorizon.debug;

import fr.clixmods.livinghorizon.debug.panel.Panel;
import fr.clixmods.livinghorizon.debug.panel.Panel.Block;
import fr.clixmods.livinghorizon.debug.panel.Panel.Row;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * What the mod has to say about itself, one subject at a time. Every view of it is made by going
 * through these, never through a list of its own: the debug panel has a page for each, the F3 screen
 * an entry for each ({@link DebugHudEntry}), and the performance log ({@link PerfLog}) writes them all.
 * A subject added here has to say what it shows ({@link #blocks}) to compile, and is then in every
 * view at once; {@code DebugTopicTest} checks that each has something to show in each of them, and
 * a name in every language.
 */
public enum DebugTopic {
    /** The distant mobs: what became of each in the last frame, in the colours of their boxes. */
    MOBS("mobs", "living_horizon_mobs", EnumSet.of(Reads.STATE)) {
        @Override
        List<Block> blocks(DebugPages.Lang lang, DebugPages.Facts facts) {
            return List.of(Block.flowing(null, DebugPages.mobs(lang, facts.readings())),
                    Block.table(null, DebugPages.marks(lang, facts.readings()), false, true, false, true));
        }
    },
    /** What is drawn in their place: polygons, birds, simplified images and the video memory they take. */
    IMPOSTORS("impostors", "fake_entities", EnumSet.of(Reads.PICTURES)) {
        @Override
        List<Block> blocks(DebugPages.Lang lang, DebugPages.Facts facts) {
            return DebugPages.pictures(lang, facts.readings().pictures());
        }

        @Override
        public boolean shownFromTheStart() {
            return true;
        }
    },
    /** The far terrain's depth and reads, and which optimisations are on. */
    TERRAIN("terrain", "living_horizon_terrain", EnumSet.of(Reads.STATE)) {
        @Override
        List<Block> blocks(DebugPages.Lang lang, DebugPages.Facts facts) {
            return List.of(Block.flowing(null, DebugPages.terrain(lang, facts.readings())),
                    Block.table(lang.get(DebugPages.KEY + "hud.opts"), DebugPages.options(lang, facts.readings()), false, false));
        }
    },
    /** What each section of the mod costs. */
    COSTS("costs", "living_horizon_costs", EnumSet.of(Reads.COSTS)) {
        @Override
        List<Block> blocks(DebugPages.Lang lang, DebugPages.Facts facts) {
            return DebugPages.costs(lang, facts.readings());
        }

        // A table's columns do not line up in F3's plain lines: each number says what it is instead.
        @Override
        List<Row> lines(DebugPages.Lang lang, DebugPages.Facts facts) {
            List<Row> rows = new ArrayList<>();
            for (ProfileLines.Line line : ProfileLines.lines(lang, facts.readings().costs(), facts.readings().allocatedKilobytes())) {
                rows.add(Row.of(line.content(), DebugPages.severityColor(line.severity())));
            }
            return rows;
        }
    },
    /** The frames that took far longer than usual, and what the mod was doing in them. */
    SPIKES("spikes", "living_horizon_spikes", EnumSet.of(Reads.SPIKES)) {
        @Override
        List<Block> blocks(DebugPages.Lang lang, DebugPages.Facts facts) {
            return DebugPages.spikes(lang, facts.summary(), facts.spikes(), facts.now());
        }
    };

    /** What a subject is made from, read from the game only while it is shown: each costs a little. */
    enum Reads {
        /** The mobs and the far terrain: a loop over every copy. */
        STATE,
        /** The simplified images and their video memory. */
        PICTURES,
        /** Each section's times. */
        COSTS,
        /** The slowest frames of the last half minute. */
        SPIKES
    }

    private final String name, entry;
    private final Set<Reads> reads;

    DebugTopic(String name, String entry, Set<Reads> reads) {
        this.name = name;
        this.entry = entry;
        this.reads = reads;
    }

    /** What the subject shows, in blocks: the panel's page. */
    abstract List<Block> blocks(DebugPages.Lang lang, DebugPages.Facts facts);

    /** The same as plain lines, for the F3 screen and the log: the blocks' rows, one after the other. */
    List<Row> lines(DebugPages.Lang lang, DebugPages.Facts facts) {
        List<Row> rows = new ArrayList<>();
        for (Block block : blocks(lang, facts)) {
            if (block.title() != null) rows.add(Row.of(block.title(), DebugPages.GREY));
            rows.addAll(block.rows());
        }
        return rows;
    }

    Set<Reads> reads() {
        return reads;
    }

    /** Whether the F3 screen shows it before the player chose anything there. */
    public boolean shownFromTheStart() {
        return false;
    }

    /** The path of its F3 entry's id, kept in the player's choice of F3 lines: never changed once released. */
    String entry() {
        return entry;
    }

    /** The key of its name on the panel. */
    String pageKey() {
        return DebugPages.KEY + "panel.page." + name;
    }

    /** The key of its title in the F3 screen, which starts with the mod's name. */
    String titleKey() {
        return DebugPages.KEY + "f3.title." + name;
    }

    /** The subject {@code by} pages further, round and round. */
    DebugTopic turn(int by) {
        return values()[Math.floorMod(ordinal() + by, values().length)];
    }

    /** The panel's pages: every subject, with the blocks of {@code shown} alone. */
    static List<Panel.Page> pages(DebugPages.Lang lang, DebugPages.Facts facts, @Nullable DebugTopic shown) {
        List<Panel.Page> pages = new ArrayList<>(values().length);
        for (DebugTopic topic : values()) {
            pages.add(new Panel.Page(lang.get(topic.pageKey()), topic == shown ? topic.blocks(lang, facts) : List.of()));
        }
        return pages;
    }
}
