package fr.clixmods.livinghorizon.debug;

import fr.clixmods.livinghorizon.debug.panel.Panel;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every subject of the debug panel is in every view of it: a page of the panel, an F3 entry, a group of lines. */
class DebugTopicTest {
    @Test
    void everySubjectHasAPageAndLinesOfItsOwn() throws IOException {
        DebugPages.Lang lang = PanelFixtures.lang("en_us");
        for (DebugTopic topic : DebugTopic.values()) {
            List<Panel.Page> pages = PanelFixtures.panel(lang, false, topic).pages();
            assertEquals(DebugTopic.values().length, pages.size());
            assertFalse(pages.get(topic.ordinal()).blocks().isEmpty(), topic + " has an empty page");
            assertFalse(topic.lines(lang, PanelFixtures.facts()).isEmpty(), topic + " has no line for F3");
        }
    }

    @Test
    void thePageOfTheSimplifiedImagesSaysWhatTheF3LinesSay() throws IOException {
        DebugPages.Lang lang = PanelFixtures.lang("en_us");
        StringBuilder page = new StringBuilder();
        for (Panel.Block block : PanelFixtures.panel(lang, false, DebugTopic.IMPOSTORS).pages().get(DebugTopic.IMPOSTORS.ordinal()).blocks()) {
            for (Panel.Row row : block.rows()) page.append(String.join(" ", row.cells())).append('\n');
        }
        for (Panel.Row row : DebugTopic.IMPOSTORS.lines(lang, PanelFixtures.facts())) {
            assertTrue(page.toString().contains(String.join(" ", row.cells())), "only in F3: " + String.join(" ", row.cells()));
        }
        // The polygons, the images and their memory, the card's, and the error once it is used up.
        for (String part : new String[]{"1234567", "2345", "4096", "12288", "1234"}) {
            assertTrue(page.toString().contains(part), part + " is missing from:\n" + page);
        }
    }

    @Test
    void everySubjectHasANameInEveryLanguage() throws IOException {
        for (String language : PanelFixtures.languages()) {
            DebugPages.Lang lang = PanelFixtures.lang(language);
            for (DebugTopic topic : DebugTopic.values()) {
                assertFalse(lang.get(topic.pageKey()).startsWith("livinghorizon."), language + ": " + topic.pageKey());
                assertFalse(lang.get(topic.titleKey()).startsWith("livinghorizon."), language + ": " + topic.titleKey());
            }
        }
    }

    @Test
    void theF3EntriesKeepTheirIds() {
        // Kept in the player's own file of F3 lines: a new name would turn theirs off.
        Set<String> entries = new HashSet<>();
        for (DebugTopic topic : DebugTopic.values()) assertTrue(entries.add(topic.entry()), topic.entry() + " twice");
        assertTrue(entries.containsAll(Set.of("living_horizon_mobs", "living_horizon_terrain", "living_horizon_costs", "fake_entities")));
    }

    @Test
    void thePagesGoRound() {
        DebugTopic[] all = DebugTopic.values();
        assertEquals(all[0], all[all.length - 1].turn(1));
        assertEquals(all[all.length - 1], all[0].turn(-1));
    }
}
