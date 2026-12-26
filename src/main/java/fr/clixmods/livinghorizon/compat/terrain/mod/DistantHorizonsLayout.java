package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.compat.InstalledMod;
import fr.clixmods.livinghorizon.compat.Links;
import fr.clixmods.livinghorizon.compat.VersionTable;
import fr.clixmods.livinghorizon.compat.terrain.FarTerrainFade;
import fr.clixmods.livinghorizon.render.DepthFar;

import java.lang.invoke.MethodHandle;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * How Distant Horizons lays its depth out: which end is far, and whether it runs from -1 to 1 or from
 * 0 to 1. It differs between its OpenGL and Blaze3D renderers.
 */
interface DistantHorizonsLayout {
    VersionTable<DistantHorizonsLayout> VERSIONS = VersionTable.<DistantHorizonsLayout>of("depth layout")
            .from("3.3.2", ByItsApi::new)
            .from("3.1", ByItsRenderer::new)
            .older(mod -> new Usual());

    /** The depth where it drew nothing: 0 when reversed, else 1. */
    float nothing(Object proxy) throws Throwable;

    /**
     * Whether it runs from -1 to 1. Before 3.3.2 nothing says so: the range is the one the game sets
     * OpenGL to, 0 to 1 from 26.2.
     */
    default boolean signed(Object proxy) throws Throwable {
        return !DepthFar.REVERSED;
    }

    /**
     * The depth its fade takes for sky in the game's. Before 3.3.2 it reads the game's depth as if it were
     * laid out as its own: with OpenGL up to Minecraft 26.1, 3.3.0 and 3.3.1 lay theirs reversed and the game
     * does not, so that they take the game's sky for ground, and what stands at 0 for sky.
     */
    default float sky(Object proxy) throws Throwable {
        return nothing(proxy);
    }

    /** From 3.3.2 its API says both. */
    final class ByItsApi implements DistantHorizonsLayout {
        private final MethodHandle range, name, direction, farDepth;

        ByItsApi(InstalledMod mod) throws ReflectiveOperationException {
            Class<?> proxy = DistantHorizonsTexture.renderProxy(mod);
            range = Links.call(proxy.getMethod("getDepthRange"));
            name = Links.call(Enum.class.getMethod("name"));
            direction = Links.call(proxy.getMethod("getDepthDirection"));
            farDepth = Links.get(mod.find(DistantHorizonsLink.API + "enums.config.EDhApiDepthDirection").getField("farDepth"), float.class);
        }

        @Override
        public float nothing(Object proxy) throws Throwable {
            return (float) farDepth.invokeExact((Object) direction.invokeExact(proxy));
        }

        @Override
        public boolean signed(Object proxy) throws Throwable {
            return "NEG_ONE_TO_POS_ONE".equals((Object) name.invokeExact((Object) range.invokeExact(proxy)));
        }

        /** Its fade asks how the game's depth is laid out. */
        @Override
        public float sky(Object proxy) {
            return FarTerrainFade.gameSky();
        }
    }

    /** From 3.1 to 3.3.1 its renderer's definition says which end is far. Not API. */
    final class ByItsRenderer implements DistantHorizonsLayout {
        private final MethodHandle definition, direction, farDepth;

        ByItsRenderer(InstalledMod mod) throws ReflectiveOperationException {
            String core = DistantHorizonsLink.CORE;
            Class<?> type = mod.find(core + "wrapperInterfaces.render.AbstractDhRenderApiDefinition");
            Method depth = type.getMethod("getRenderDepth");
            direction = Links.call(depth);
            farDepth = Links.get(depth.getReturnType().getField("farDepth"), float.class);
            definition = Links.getStatic(heldIn(mod.find(core + "util.RenderUtil"), type));
        }

        /** Named RENDER_API_DEF, then RENDER_DEF from 3.3: found by its type. */
        private static Field heldIn(Class<?> owner, Class<?> type) throws NoSuchFieldException {
            for (Field field : owner.getDeclaredFields()) {
                if (field.getType() == type && Modifier.isStatic(field.getModifiers())) return field;
            }
            throw new NoSuchFieldException("no " + type.getSimpleName() + " in " + owner.getName());
        }

        @Override
        public float nothing(Object proxy) throws Throwable {
            Object found = (Object) definition.invokeExact();
            Object end = found == null ? null : (Object) direction.invokeExact(found);
            return end == null ? 1.0f : (float) farDepth.invokeExact(end);
        }
    }

    /** Before 3.1: OpenGL's usual one, nothing at 1. */
    final class Usual implements DistantHorizonsLayout {
        @Override
        public float nothing(Object proxy) {
            return 1.0f;
        }
    }
}
