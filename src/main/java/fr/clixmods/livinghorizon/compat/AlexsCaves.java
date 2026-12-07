package fr.clixmods.livinghorizon.compat;

/**
 * Alex's Caves (Forge 1.20.1; its Continued port on Fabric, Forge and NeoForge 26.x): its vespers,
 * gloomoths and subterranodons left in the air keep flying far away, wings spread
 * ({@link FlyerCompat}).
 */
final class AlexsCaves extends FlyerCompat {
    static final String PACKAGE = "com.github.alexmodguy.alexscaves.";

    AlexsCaves() {
        super("Alex's Caves", "its flyers fold their wings far away", 5f);
    }

    @Override
    protected boolean link() throws ReflectiveOperationException {
        // A flyer of every version, there to tell a version this mod knows.
        FlyProgress.Pose vesper = FlyProgress.of(Class.forName(PACKAGE + "server.entity.living.VesperEntity"));
        if (vesper == null) throw new NoSuchFieldException("VesperEntity.flyProgress");
        return true;
    }

    /** Its flyers only: its classes that keep a {@code flyProgress}. */
    @Override
    public boolean covers(Class<?> type) {
        return super.covers(type) && type.getName().startsWith(PACKAGE) && FlyProgress.of(type) != null;
    }
}
