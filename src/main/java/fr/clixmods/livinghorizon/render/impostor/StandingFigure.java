package fr.clixmods.livinghorizon.render.impostor;

/**
 * A figure that is no entity but stands in the world as one does, a chest: pictured as entities
 * are, octahedral when its kind is, its tiles sized from its height and width and baked again
 * larger when it reaches past them.
 */
public interface StandingFigure extends ImpostorFigure {
    /** Blocks from its origin, under its middle, to its top. */
    double height();

    /** Blocks across, the larger of its two sides. */
    double width();

    @Override
    default double worldSize() {
        return ImpostorViews.worldSize(height(), width());
    }

    @Override
    default float feet() {
        return ImpostorAtlas.FEET;
    }

    @Override
    default float elevation() {
        return 0f;
    }
}
