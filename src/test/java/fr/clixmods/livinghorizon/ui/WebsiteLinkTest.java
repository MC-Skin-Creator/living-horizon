package fr.clixmods.livinghorizon.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The mod names its website by its own domain: on its button and in what each loader's mod list shows. */
class WebsiteLinkTest {
    private static final String SITE = "https://livinghorizon.app";
    private static final Path RESOURCES = Path.of("..", "..", "src", "main", "resources");

    @Test
    void theWebsiteButtonOpensTheSite() {
        assertEquals(SITE + "/#download", ProjectLink.WEBSITE.url);
    }

    @Test
    void everyLoaderNamesTheSite() throws IOException {
        for (String file : new String[]{"fabric.mod.json", "quilt.mod.json"}) {
            assertTrue(Files.readString(RESOURCES.resolve(file)).contains("\"homepage\": \"" + SITE + "\""), file);
        }
        for (String file : new String[]{"META-INF/mods.toml", "META-INF/neoforge.mods.toml"}) {
            assertTrue(Files.readString(RESOURCES.resolve(file)).contains("displayURL = \"" + SITE + "\""), file);
        }
    }
}
