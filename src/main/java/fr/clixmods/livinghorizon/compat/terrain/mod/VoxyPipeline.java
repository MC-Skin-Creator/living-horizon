package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.compat.InstalledMod;
import fr.clixmods.livinghorizon.compat.Links;
import fr.clixmods.livinghorizon.compat.VersionTable;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** What Voxy's renderer draws through: the pipeline in use and the viewport of the frame. */
abstract class VoxyPipeline {
    static final VersionTable<VoxyPipeline> VERSIONS = VersionTable.<VoxyPipeline>of("pipeline")
            .from("0.2.4", InUse::new)
            // Told by what those had, never by what is missing: a newer version that renames its pipeline is not one of them.
            .from("0.2.0", mod -> Links.optionalMethod(mod.find(VoxyLink.CORE + "IGetVoxyRenderSystem"), "getNullable") == null
                    ? new None() : null)
            .older(mod -> {
                mod.find(VoxyLink.CORE + "IGetVoxelCore");
                return new None();
            });

    /** The viewport of a frame: how large Voxy's picture is, and its matrices. {@code game} is the game's projection, as Voxy was handed it. */
    record View(Object viewport, int width, int height, Matrix4f game, Matrix4f modelView, Matrix4f voxy) {
    }

    /** The pipeline its renderer draws with; null in a version that has none. */
    abstract @Nullable Object of(Object renderer) throws ReflectiveOperationException;

    /** The viewport its renderer draws with; null when it has none now. */
    abstract @Nullable View view(Object renderer) throws ReflectiveOperationException;

    /** From 0.2.4. */
    private static final class InUse extends VoxyPipeline {
        private final Method viewport;
        private final Field pipeline, width, height, game, modelView, voxy;

        InUse(InstalledMod mod) throws ReflectiveOperationException {
            Class<?> system = mod.find(VoxyLink.CORE + "VoxyRenderSystem");
            Class<?> view = mod.find(VoxyLink.CORE + "rendering.Viewport");
            viewport = system.getMethod("getViewport");
            pipeline = system.getDeclaredField("pipeline");
            pipeline.setAccessible(true);
            width = view.getField("width");
            height = view.getField("height");
            game = view.getField("vanillaProjection");
            modelView = view.getField("modelView");
            voxy = view.getField("projection");
        }

        @Override
        @Nullable Object of(Object renderer) throws ReflectiveOperationException {
            return pipeline.get(renderer);
        }

        @Override
        @Nullable View view(Object renderer) throws ReflectiveOperationException {
            Object found = viewport.invoke(renderer);
            return found == null ? null : new View(found, width.getInt(found), height.getInt(found),
                    (Matrix4f) game.get(found), (Matrix4f) modelView.get(found), (Matrix4f) voxy.get(found));
        }
    }

    /** Before 0.2.4: it writes its terrain's depth into the game's itself, whatever the shader pack. */
    private static final class None extends VoxyPipeline {
        @Override
        @Nullable Object of(Object renderer) {
            return null;
        }

        @Override
        @Nullable View view(Object renderer) {
            return null;
        }
    }
}
