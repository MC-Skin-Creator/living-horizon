package fr.clixmods.livinghorizon;

import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Property;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every setting of the screen is named and explained in English, under the key the newer versions use. */
class SettingsTest {
    /** Forge's configuration asks the game folder, which FML sets as the game starts. */
    private static void load(File folder) throws Exception {
        java.lang.reflect.Field home = Class.forName("cpw.mods.fml.relauncher.FMLInjectionData")
                .getDeclaredField("minecraftHome");
        home.setAccessible(true);
        home.set(null, folder);
        Settings.load(new File(folder, "livinghorizon.cfg"));
    }

    @Test
    void everySettingHasItsNameAndTooltip(@TempDir File folder) throws Exception {
        load(folder);
        Properties english = new Properties();
        try (InputStreamReader in = new InputStreamReader(
                SettingsTest.class.getResourceAsStream("/assets/livinghorizon/lang/en_US.lang"), StandardCharsets.UTF_8)) {
            english.load(in);
        }
        int settings = 0;
        for (String name : Settings.config().getCategoryNames()) {
            ConfigCategory category = Settings.config().getCategory(name);
            assertTrue(english.containsKey(category.getLanguagekey()), category.getLanguagekey());
            for (Property property : category.getOrderedValues()) {
                assertEquals("livinghorizon.options." + property.getName(), property.getLanguageKey());
                assertTrue(english.containsKey(property.getLanguageKey()), property.getLanguageKey());
                assertTrue(english.containsKey(property.getLanguageKey() + ".tooltip"), property.getLanguageKey());
                settings++;
            }
        }
        assertEquals(13, settings);
    }

    @Test
    void theDefaultsAreTheNewerVersions(@TempDir File folder) throws Exception {
        load(folder);
        assertEquals(512, Settings.maxDistantMobs);
        assertEquals(40, Settings.impostorDistance);
        assertEquals(10, Settings.impostorPixels);
    }

    @Test
    void whatTheScreenChangesIsSavedAndReadBack(@TempDir File folder) throws Exception {
        load(folder);
        Settings.impostorDistance = 0;
        Settings.skyBirds = false;
        Settings.birdDensity = 250;
        Settings.save();
        Settings.impostorDistance = 40;
        Settings.skyBirds = true;
        Settings.birdDensity = 100;
        Settings.load(new File(folder, "livinghorizon.cfg"));
        assertEquals(0, Settings.impostorDistance);
        assertEquals(false, Settings.skyBirds);
        assertEquals(250, Settings.birdDensity);
    }
}
