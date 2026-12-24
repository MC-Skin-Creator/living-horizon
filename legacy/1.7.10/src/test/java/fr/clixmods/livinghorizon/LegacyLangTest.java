package fr.clixmods.livinghorizon;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** Every language of the 1.7.10 port has every key of English, with the same %s, and nothing else. */
class LegacyLangTest {
    private static final List<String> LANGUAGES = Arrays.asList("en_US", "fr_FR", "de_DE", "es_ES", "it_IT", "pt_BR",
            "pl_PL", "tr_TR", "ru_RU", "uk_UA", "zh_CN", "zh_TW", "ja_JP", "ko_KR");
    private static final Pattern ARGUMENT = Pattern.compile("%(\\d+\\$)?s");

    private static Properties read(String code) throws IOException {
        InputStream in = LegacyLangTest.class.getResourceAsStream("/assets/livinghorizon/lang/" + code + ".lang");
        assertNotNull(in, "missing " + code + ".lang");
        Properties lang = new Properties();
        try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            lang.load(reader);
        }
        return lang;
    }

    @Test
    void everyLanguageHasEveryKey() throws IOException {
        Properties english = read("en_US");
        for (String code : LANGUAGES) {
            Properties lang = read(code);
            assertEquals(english.stringPropertyNames(), lang.stringPropertyNames(), code);
            for (String key : english.stringPropertyNames()) {
                assertFalse(lang.getProperty(key).trim().isEmpty(), code + " " + key);
                assertEquals(arguments(english.getProperty(key)), arguments(lang.getProperty(key)), code + " " + key);
            }
        }
    }

    private static int arguments(String text) {
        int count = 0;
        for (Matcher m = ARGUMENT.matcher(text); m.find(); ) count++;
        return count;
    }
}
