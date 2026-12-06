package fr.clixmods.livinghorizon.compat;

import org.jspecify.annotations.Nullable;

/**
 * Voxy: its terrain's depth, written by its own depth blit under a shader pack that keeps it
 * apart ({@link VoxyLink}), our far figures into its depth for the pack's shadows, its fog's
 * limit on the entities, and its world ({@link VoxySource}).
 */
final class VoxyTerrain implements FarTerrainMod {
    private final VoxySource source = new VoxySource();

    @Override
    public String name() {
        return "Voxy";
    }

    @Override
    public String status() {
        return VoxyLink.status();
    }

    @Override
    public boolean usable() {
        return VoxyLink.linked();
    }

    /** Nothing to add: an unknown Voxy says so in its status. */
    @Override
    public @Nullable String whyNot() {
        return null;
    }

    /** Voxy's blit is not ours, and draws into a framebuffer with colour: all it might touch. */
    @Override
    public int glSave() {
        return FarDepth.GlState.needs(3, FarDepth.GlState.COLOUR | FarDepth.GlState.SCISSOR_BOX
                | FarDepth.GlState.READ_FRAMEBUFFER);
    }

    @Override
    public boolean merge(boolean late) throws ReflectiveOperationException {
        return FarDepth.mergeVoxy(late);
    }

    @Override
    public void picture(int w, int h, int[] size) throws ReflectiveOperationException {
        FarDepth.voxyPicture(w, h, size);
    }

    @Override
    public boolean wantsFigures() throws ReflectiveOperationException {
        return FarDepth.keepsOwnDepth();
    }

    @Override
    public void writeFigures() throws ReflectiveOperationException {
        FarDepth.intoVoxy();
    }

    @Override
    public LodSource source() {
        return source;
    }
}
