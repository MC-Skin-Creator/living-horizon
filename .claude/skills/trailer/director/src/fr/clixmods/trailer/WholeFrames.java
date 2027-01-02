package fr.clixmods.trailer;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Frames drawn only once all their terrain is there, near and far. Renderers let a mod that records ask for
 * it, under the name of "flawless frames": as the game starts, each of them (Sodium, Voxy) hands over a
 * switch through this entry point.
 */
public final class WholeFrames implements Consumer<Function<String, Consumer<Boolean>>> {
    private static final List<Consumer<Boolean>> RENDERERS = new CopyOnWriteArrayList<>();

    @Override
    public void accept(Function<String, Consumer<Boolean>> renderer) {
        RENDERERS.add(renderer.apply("lhdirector"));
    }

    /** The game's thread. */
    static void want(boolean on) {
        RENDERERS.forEach(renderer -> renderer.accept(on));
    }

    static int renderers() {
        return RENDERERS.size();
    }
}
