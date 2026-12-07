package fr.clixmods.livinghorizon.compat;

/**
 * Alex's Mobs (Forge 1.20.1; its Continued port on Fabric, Forge and NeoForge 26.x): its birds and
 * other flyers left in the air keep flying far away, wings spread ({@link FlyerCompat}). Its long
 * mobs need nothing here: their chains are told apart by shape ({@code track/Segments}).
 */
final class AlexsMobs extends FlyerCompat {
    static final String PACKAGE = "com.github.alexthe666.alexsmobs.";

    AlexsMobs() {
        super("Alex's Mobs", "its flyers fold their wings far away", 5f);
    }

    @Override
    protected boolean link() throws ReflectiveOperationException {
        // A flyer of every version, there to tell a version this mod knows.
        FlyProgress.Pose crow = FlyProgress.of(Class.forName(PACKAGE + "entity.EntityCrow"));
        if (crow == null) throw new NoSuchFieldException("EntityCrow.flyProgress");
        return true;
    }

    /** Its flyers only: its classes that keep a {@code flyProgress}. */
    @Override
    public boolean covers(Class<?> type) {
        return super.covers(type) && type.getName().startsWith(PACKAGE) && FlyProgress.of(type) != null;
    }
}
