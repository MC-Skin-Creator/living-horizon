package fr.clixmods.livinghorizon.compat.terrain.mod;

import fr.clixmods.livinghorizon.compat.InstalledMod;
import fr.clixmods.livinghorizon.compat.VersionTable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** How Voxy lays its own depth out: which end is far, and its range. */
interface VoxyDepthLayout {
    /** OpenGL's usual one. */
    Layout OPENGL = new Layout(false, false);

    VersionTable<VoxyDepthLayout> VERSIONS = VersionTable.<VoxyDepthLayout>of("depth layout")
            .from("0.2.15", ByItsProperties::new)
            .older(mod -> pipeline -> OPENGL);

    /**
     * @param reversed  1 near and 0 far
     * @param zeroToOne from 0 to 1 as projected, not from -1 to 1
     */
    record Layout(boolean reversed, boolean zeroToOne) {
    }

    Layout of(Object pipeline) throws ReflectiveOperationException;

    /** From 0.2.15: its pipeline says it, since the game's own changed in 26.2. */
    final class ByItsProperties implements VoxyDepthLayout {
        private final Field properties;
        private final Method reversed, zeroToOne;

        ByItsProperties(InstalledMod mod) throws ReflectiveOperationException {
            Class<?> type = mod.find(VoxyLink.CORE + "RenderProperties");
            properties = mod.find(VoxyLink.CORE + "AbstractRenderPipeline").getField("properties");
            reversed = type.getMethod("isReverseZ");
            zeroToOne = type.getMethod("isZero2One");
        }

        @Override
        public Layout of(Object pipeline) throws ReflectiveOperationException {
            Object said = properties.get(pipeline);
            return said == null ? OPENGL : new Layout((boolean) reversed.invoke(said), (boolean) zeroToOne.invoke(said));
        }
    }
}
