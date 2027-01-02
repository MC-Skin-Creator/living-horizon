package fr.clixmods.livinghorizon.compat.mob.mod;

import fr.clixmods.livinghorizon.compat.InstalledMod;
import fr.clixmods.livinghorizon.compat.VersionTable;
import fr.clixmods.livinghorizon.compat.mob.MobDrawCompat;
import fr.clixmods.livinghorizon.compat.mob.ReflectiveMobCompat;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

/**
 * Ragdollified lays a ragdoll where a mob dies and keeps the game from drawing the mob itself, which
 * the server still sends until its death animation ends. Past the game's entity distance it is the
 * mod that draws the mobs sent: the dead one showed beside its ragdoll for a second (issue #590).
 * What Ragdollified hides is left to the game, which draws none of it either.
 */
public final class RagdollifiedMobCompat extends ReflectiveMobCompat implements MobDrawCompat {
    private @Nullable RagdollifiedBodies bodies;

    public RagdollifiedMobCompat() {
        super("Ragdollified", "a mob that died far away may show beside its ragdoll");
    }

    @Override
    protected boolean link() throws ReflectiveOperationException {
        VersionTable.Chosen<RagdollifiedBodies> chosen =
                RagdollifiedBodies.VERSIONS.choose(InstalledMod.of("Ragdollified", "ragdollified"));
        if (chosen.renamed() != null) warn(chosen.renamed());
        bodies = chosen.reading();
        cover(LivingEntity.class);
        return true;
    }

    @Override
    public boolean leftToGame(Entity entity) {
        RagdollifiedBodies found = bodies;
        if (!working() || found == null || !(entity instanceof LivingEntity living)) return false;
        int id = entity.getId();
        try {
            if (!(living.isDeadOrDying() ? found.hidesDead(id) : found.hidesLiving(id))) return false;
        } catch (Throwable error) {
            fail(error);
            return false;
        }
        // A copy is in no world, and its number may be that of another entity the server sends.
        return entity.level().getEntity(id) == entity;
    }
}
