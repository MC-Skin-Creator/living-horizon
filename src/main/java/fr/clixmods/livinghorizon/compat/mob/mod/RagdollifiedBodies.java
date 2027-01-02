package fr.clixmods.livinghorizon.compat.mob.mod;

import fr.clixmods.livinghorizon.compat.InstalledMod;
import fr.clixmods.livinghorizon.compat.VersionTable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/**
 * Which entities Ragdollified keeps the game from drawing, their ragdoll being there instead, asked by
 * their id: what each range of its versions asks itself before the game draws one.
 */
abstract class RagdollifiedBodies {
    static final String MANAGER = "com.raiiiden.ragdollified.client.ClientRagdollManager";

    static final VersionTable<RagdollifiedBodies> VERSIONS = VersionTable.<RagdollifiedBodies>of("ragdolls")
            .from("2.0", Kept::new)
            .from("0.8", Living::new)
            .older(DeadOnly::new);

    private final MethodHandle dead;

    /** @param dead what its manager calls whether a dead entity's ragdoll stands for it */
    RagdollifiedBodies(InstalledMod mod, String dead) throws ReflectiveOperationException {
        this.dead = question(mod, dead);
    }

    static MethodHandle question(InstalledMod mod, String name) throws ReflectiveOperationException {
        return MethodHandles.publicLookup().findStatic(mod.find(MANAGER), name, MethodType.methodType(boolean.class, int.class));
    }

    /** Whether the ragdoll of this entity, dead, stands for it. */
    final boolean hidesDead(int id) throws Throwable {
        return (boolean) dead.invokeExact(id);
    }

    /** Whether this entity, alive, is hidden behind a ragdoll: knocked down by one of its add-ons. */
    abstract boolean hidesLiving(int id) throws Throwable;

    /** From 0.8: a living mob may be a ragdoll for a while. */
    private static class Living extends RagdollifiedBodies {
        private final MethodHandle living;

        Living(InstalledMod mod) throws ReflectiveOperationException {
            this(mod, "hasRagdollFor");
        }

        Living(InstalledMod mod, String dead) throws ReflectiveOperationException {
            super(mod, dead);
            living = question(mod, "isEntityExplicitlyHidden");
        }

        @Override
        final boolean hidesLiving(int id) throws Throwable {
            return (boolean) living.invokeExact(id);
        }
    }

    /** From 2.0: a dead entity stays hidden once its ragdoll is gone. */
    private static final class Kept extends Living {
        Kept(InstalledMod mod) throws ReflectiveOperationException {
            super(mod, "shouldHideCorpse");
        }
    }

    private static final class DeadOnly extends RagdollifiedBodies {
        DeadOnly(InstalledMod mod) throws ReflectiveOperationException {
            super(mod, "hasRagdollFor");
        }

        @Override
        boolean hidesLiving(int id) {
            return false;
        }
    }
}
