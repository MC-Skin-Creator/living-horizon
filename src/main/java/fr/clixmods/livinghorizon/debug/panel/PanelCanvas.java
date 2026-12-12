package fr.clixmods.livinghorizon.debug.panel;

/**
 * What the debug panel draws on: the game's GUI in game, a picture in the tests, so that its
 * layout can be looked at, and checked to fit the screen, without starting the game. Nothing
 * in this package asks the game for anything else.
 */
public interface PanelCanvas {
    /** How tall a line of text is, in GUI pixels. */
    int lineHeight();

    /** How wide {@code text} is drawn, in GUI pixels. */
    int width(String text);

    /** A rectangle, top left corner and size. */
    void fill(int x, int y, int width, int height, int argb);

    /** Text, with the game's shadow. */
    void write(String text, int x, int y, int argb);
}
