package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.compat.Links;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * Distant Horizons' terrain laid into the game's picture inside the world's pass, from 3.4.1 on
 * 26.4 ({@code BlazeDhMcCompositeRenderer}): a quad on the far plane, tested against the game's
 * depth, so that its terrain lands only where the game left sky. It runs at the start of the
 * translucent step, after the entities, where the depth merged around them already holds its
 * terrain: it then drew nothing there, and the far terrain was gone from the screen.
 *
 * <p>{@link #early} lays it in just before the merge, through its own call, which then does
 * nothing (it draws once per frame, {@code compositePending}). The entities are drawn over it as
 * they would be over the sky. With the game's <i>Improved Fog</i>, the sky is laid again after
 * the entities ({@code blitSky}) over every pixel still empty: {@link #skyAgain} lets Distant
 * Horizons draw once more over that sky, as it does without this mod. Its look is the same.
 *
 * <p>Reached by reflection: an older Distant Horizons draws its terrain otherwise and has none of
 * this, and a renamed one turns the merge off rather than its terrain.
 */
public final class DistantHorizonsComposite {
    private static final String CLASS = "com.seibel.distanthorizons.common.render.blaze.apply.BlazeDhMcCompositeRenderer";

    private static boolean looked;
    private static @Nullable Object instance;
    private static @Nullable MethodHandle intoPass;
    private static @Nullable MethodHandle pendingGet, pendingSet;
    private static boolean broken;
    private static String why = "not looked at yet";
    /** It was laid in early this frame: {@link #skyAgain} gives it back its own call. */
    private static boolean laidEarly;
    /** Frames it was laid in early, for the game tests and {@code /livinghorizon lod}. */
    private static long laid;

    private DistantHorizonsComposite() {
    }

    /** A new frame: nothing laid in yet. Before the world's pass, every frame. */
    public static void frame() {
        laidEarly = false;
    }

    /** Whether this Distant Horizons lays its terrain into the world's pass, in a way this class knows. */
    public static boolean known() {
        look();
        return instance != null;
    }

    /** Frames Distant Horizons' terrain was laid in before the merge. */
    public static long laid() {
        return laid;
    }

    /** Why the merge stays off, for {@code /livinghorizon lod}. */
    public static String why() {
        return why;
    }

    /**
     * In the world's pass, just before the far terrain's depth is merged: Distant Horizons'
     * terrain laid into the picture now, if it has one waiting this frame. False when it failed:
     * the merge must not go in, or its terrain would be lost.
     */
    public static boolean early(Object pass) {
        look();
        if (broken) return false;
        if (instance == null) return true;
        try {
            if (!(boolean) pendingGet.invoke(instance)) return true;
            intoPass.invoke(instance, pass);
            laidEarly = true;
            laid++;
            return true;
        } catch (Throwable e) {
            fail("its call threw " + e, e);
            return false;
        }
    }

    /**
     * The game lays its sky again over every empty pixel, after the entities and before Distant
     * Horizons' own call: the terrain laid early is covered there. That call draws it again, over
     * the new sky, as without this mod; the merged pixels are not empty, and keep what they got.
     */
    public static void skyAgain() {
        if (!laidEarly || broken || instance == null) return;
        laidEarly = false;
        try {
            pendingSet.invoke(instance, true);
        } catch (Throwable e) {
            fail("its flag could not be set again: " + e, e);
        }
    }

    private static synchronized void look() {
        if (looked) return;
        looked = true;
        Class<?> type = Links.optionalClass(CLASS);
        // Its build for 26.3 has the class too, emptied: it draws its terrain before the entities there.
        if (type == null || type.getDeclaredMethods().length == 0) {
            why = "Distant Horizons draws its terrain before the entities";
            return;
        }
        try {
            Field field = type.getField("INSTANCE");
            if (!Modifier.isStatic(field.getModifiers())) throw new NoSuchFieldException("INSTANCE is not static");
            Object found = field.get(null);
            Method draw = null;
            for (Method method : type.getMethods()) {
                if (method.getName().equals("tryRenderIntoMcRenderPass") && method.getParameterCount() == 1) draw = method;
            }
            if (draw == null) throw new NoSuchMethodException("tryRenderIntoMcRenderPass");
            Field pending = type.getDeclaredField("compositePending");
            pending.setAccessible(true);
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            intoPass = lookup.unreflect(draw).asType(MethodType.methodType(void.class, Object.class, Object.class));
            pendingGet = lookup.unreflectGetter(pending).asType(MethodType.methodType(boolean.class, Object.class));
            pendingSet = lookup.unreflectSetter(pending).asType(MethodType.methodType(void.class, Object.class, boolean.class));
            instance = found;
            why = "Distant Horizons' terrain laid in before the merge";
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            fail("Distant Horizons found, but not the version this mod knows: " + e, e);
        }
    }

    private static void fail(String reason, Throwable e) {
        broken = true;
        instance = null;
        why = reason;
        LivingHorizonClient.LOGGER.warn("Distant Horizons lays its terrain into the game's pass in a way this mod does not know:"
                + " distant mobs are not hidden behind its terrain, which is left as it draws it", e);
    }
}
