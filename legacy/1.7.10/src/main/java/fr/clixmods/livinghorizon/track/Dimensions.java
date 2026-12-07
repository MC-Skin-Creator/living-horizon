package fr.clixmods.livinghorizon.track;

/**
 * A dimension's name in the messages, from its number: the game's three by the ids the newer
 * versions use, any other one by its number, which a 1.7.10 server gives each dimension of a
 * mod for good.
 */
public final class Dimensions {
    private Dimensions() {
    }

    public static String id(int dimension) {
        switch (dimension) {
            case 0:
                return "minecraft:overworld";
            case -1:
                return "minecraft:the_nether";
            case 1:
                return "minecraft:the_end";
            default:
                return "livinghorizon:dimension_" + dimension;
        }
    }
}
