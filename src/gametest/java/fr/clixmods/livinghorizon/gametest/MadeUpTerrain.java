package fr.clixmods.livinghorizon.gametest;

import fr.clixmods.livinghorizon.compat.terrain.world.FarWorld;
import fr.clixmods.livinghorizon.compat.terrain.world.FarWorldSource;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;

/**
 * A far-terrain mod made up by a scenario, whose columns alone are left to say: the real ones
 * run only on some versions, and slowly without a graphics card. It is read once it {@link #stand}s in.
 */
public abstract class MadeUpTerrain implements FarWorldSource {
    /** Puts a far-terrain mod first in {@link FarWorld}'s list, and hands back the one it stands in for. */
    public static FarWorldSource stand(FarWorldSource source) {
        try {
            Field sources = FarWorld.class.getDeclaredField("SOURCES");
            sources.setAccessible(true);
            FarWorldSource[] list = (FarWorldSource[]) sources.get(null);
            FarWorldSource before = list[0];
            list[0] = source;
            return before;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("FarWorld.SOURCES: " + e, e);
        }
    }

    @Override
    public String name() {
        return "made up";
    }

    @Override
    public boolean loaded() {
        return true;
    }

    @Override
    public boolean available() {
        return true;
    }

    @Override
    public @Nullable String failure() {
        return null;
    }

    @Override
    public void clear() {
    }

    @Override
    public Object open() {
        return this;
    }

    @Override
    public double firstHit(Object world, double ax, double ay, double az, double dx, double dy, double dz, double from, double to) {
        return Double.NaN;
    }

    @Override
    public void fail(Throwable e) {
        throw new AssertionError("the made up terrain failed", e);
    }
}
