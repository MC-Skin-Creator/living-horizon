package fr.clixmods.livinghorizon.ui;

import fr.clixmods.livinghorizon.FarConfig;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The welcome message is shown to whoever has not read the current one, and only to them. */
class WelcomeScreenTest {
    @Test
    void showsTheMessageToAPlayerWhoNeverSawOne() {
        assertTrue(WelcomeScreen.due(new FarConfig().welcomeSeen));
    }

    @Test
    void showsANewerMessageOnceMore() {
        assertTrue(WelcomeScreen.due(WelcomeScreen.MESSAGE - 1));
    }

    @Test
    void leavesTheCurrentMessageReadOnceSeen() {
        assertFalse(WelcomeScreen.due(WelcomeScreen.MESSAGE));
    }
}
