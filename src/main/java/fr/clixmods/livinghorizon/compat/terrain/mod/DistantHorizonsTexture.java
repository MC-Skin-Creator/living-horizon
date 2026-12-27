package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.compat.InstalledMod;
import fr.clixmods.livinghorizon.compat.Links;
import fr.clixmods.livinghorizon.compat.VersionTable;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Where Distant Horizons keeps the depth of its terrain: a texture of its own with OpenGL, one of the
 * game's where it draws through Blaze3D (from 26.1, without a shader pack), which each range of its
 * versions gives another way.
 */
abstract class DistantHorizonsTexture {
    /** For Minecraft before 26.1, the versions from 3.0 to 3.2 have no Blaze3D renderer: read as those before them. */
    static final VersionTable<DistantHorizonsTexture> VERSIONS = VersionTable.<DistantHorizonsTexture>of("depth texture")
            .from("3.3", ByItsApi::new)
            .from("3.0", ByItsRenderer::new)
            .older(OpenGlOnly::new);

    private final MethodHandle openGlName;

    /** @param openGlName what its API calls the texture it draws into with OpenGL */
    DistantHorizonsTexture(InstalledMod mod, String openGlName) throws ReflectiveOperationException {
        this.openGlName = Links.call(renderProxy(mod).getMethod(openGlName));
    }

    static Class<?> renderProxy(InstalledMod mod) throws ClassNotFoundException {
        return mod.find(DistantHorizonsLink.API + "interfaces.render.IDhApiRenderProxy");
    }

    /** The OpenGL name of the texture it draws into with OpenGL itself; 0 when it does not. */
    final int openGl(Object proxy) throws Throwable {
        Object result = (Object) openGlName.invokeExact(proxy);
        return DistantHorizonsLink.success(result) && DistantHorizonsLink.payload(result) instanceof Integer id && id > 0 ? id : 0;
    }

    /** The game's texture it draws into through Blaze3D; null when there is none. */
    abstract @Nullable Object blaze(Object proxy) throws Throwable;

    /** The game's view of {@link #blaze}, which works with Vulkan as with OpenGL; null when there is none. */
    @Nullable Object view(Object proxy) throws Throwable {
        return null;
    }

    /** Whether this version ever gives a {@link #view}. */
    boolean givesViews() {
        return false;
    }

    /** From 3.3 (API 7.1): both by its API, Blaze3D's through a wrapper of the texture, its view and its sampler. */
    private static final class ByItsApi extends DistantHorizonsTexture {
        private final MethodHandle wrapper, wrapped;

        ByItsApi(InstalledMod mod) throws ReflectiveOperationException {
            super(mod, "getDhDepthTextureGlId");
            wrapper = Links.call(renderProxy(mod).getMethod("getDhDepthTextureBlazeWrapper"));
            wrapped = Links.call(mod.find(DistantHorizonsLink.API + "interfaces.IDhApiUnsafeWrapper").getMethod("getWrappedMcObject"));
        }

        private @Nullable Object wrapped(Object proxy, int index) throws Throwable {
            Object result = (Object) wrapper.invokeExact(proxy);
            Object found = DistantHorizonsLink.success(result) ? DistantHorizonsLink.payload(result) : null;
            return found != null && (Object) wrapped.invokeExact(found) instanceof Object[] objects && objects.length > index
                    ? objects[index] : null;
        }

        @Override
        @Nullable Object blaze(Object proxy) throws Throwable {
            return wrapped(proxy, 0);
        }

        @Override
        @Nullable Object view(Object proxy) throws Throwable {
            return wrapped(proxy, 1);
        }

        @Override
        boolean givesViews() {
            return true;
        }
    }

    /**
     * From 3.0 to 3.2, from 26.1: its API says nothing of Blaze3D's, read from the fields of its renderer
     * (one object, a static field), the wrapper it holds and the game's texture in it. Not API.
     */
    private static final class ByItsRenderer extends DistantHorizonsTexture {
        private final MethodHandle renderer, wrapper, texture;

        ByItsRenderer(InstalledMod mod) throws ReflectiveOperationException {
            super(mod, "getDhDepthTextureId");
            Class<?> type = mod.find("com.seibel.distanthorizons.common.render.blaze.BlazeDhMetaRenderer");
            Field held = type.getField("dhDepthTextureWrapper");
            renderer = Links.getStatic(type.getField("INSTANCE"));
            wrapper = Links.get(held, Object.class);
            texture = Links.get(held.getType().getField("texture"), Object.class);
        }

        @Override
        @Nullable Object blaze(Object proxy) throws Throwable {
            Object found = (Object) renderer.invokeExact();
            Object own = found == null ? null : (Object) wrapper.invokeExact(found);
            return own == null ? null : (Object) texture.invokeExact(own);
        }
    }

    private static final class OpenGlOnly extends DistantHorizonsTexture {
        OpenGlOnly(InstalledMod mod) throws ReflectiveOperationException {
            super(mod, "getDhDepthTextureId");
        }

        @Override
        @Nullable Object blaze(Object proxy) {
            return null;
        }
    }

    /** The class of the last texture asked for its OpenGL name, and its {@code glId}; null with Vulkan. */
    private static @Nullable Class<?> glIdOwner;
    private static @Nullable MethodHandle glId;

    /** The OpenGL name of one of the game's textures; 0 when there is none, or it has none (Vulkan). */
    static int glId(@Nullable Object texture) throws Throwable {
        if (texture == null) return 0;
        Class<?> type = texture.getClass();
        if (type != glIdOwner) {
            // Looked up once per class of texture, not on every frame.
            glIdOwner = type;
            Method method = Links.optionalMethod(type, "glId");
            glId = method == null ? null : Links.call(method);
        }
        return glId == null ? 0 : (int) (Object) glId.invokeExact(texture);
    }
}
