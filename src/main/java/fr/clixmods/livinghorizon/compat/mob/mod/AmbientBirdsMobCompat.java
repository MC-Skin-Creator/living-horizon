package fr.clixmods.livinghorizon.compat.mob.mod;

import fr.clixmods.livinghorizon.compat.mob.MobCopyCompat;
import fr.clixmods.livinghorizon.compat.mob.ReflectiveMobCompat;
import fr.clixmods.livinghorizon.track.MobFlight;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Set;

/**
 * Ambient Birds (Cmetanochkaa; Fabric, 1.21.2 to 1.21.10) adds birds that this client alone sees:
 * they perch round the player and fly off in flocks. Far away they wheel in the sky, wings out
 * ({@link MobFlight#WHEEL}). The mod draws a copy of one, made from its saved data, which keeps
 * none of its flight: it would be drawn perched, and invisible, since a bird fades in over its
 * first ticks. The copy is told it flies past, as Ambient Birds tells its flocks, so that it is
 * drawn wings out, and made old enough to be seen.
 */
public final class AmbientBirdsMobCompat extends ReflectiveMobCompat implements MobCopyCompat {
    /** Ticks a bird of Ambient Birds takes to fade in, counted from when it was made. */
    private static final int FADE_IN = 30;
    /** Its birds, by type id. */
    private static final Set<String> BIRDS = Set.of("ambientbirds:tit", "ambientbirds:crow", "ambientbirds:jay",
            "ambientbirds:bullfinch", "ambientbirds:sparrow", "ambientbirds:lark", "ambientbirds:seagull",
            "ambientbirds:owl", "ambientbirds:woodpecker");

    private @Nullable MethodHandle markFlyby;

    public AmbientBirdsMobCompat() {
        super("Ambient Birds", "");
    }

    @Override
    protected boolean link() throws ReflectiveOperationException {
        Class<?> bird = Class.forName("com.shareitt.ambientbirds.entity.BirdEntity");
        markFlyby = MethodHandles.publicLookup().findVirtual(bird, "markFlyby", MethodType.methodType(void.class, Vec3.class));
        cover(bird);
        return true;
    }

    @Override
    public @Nullable MobFlight flight(String type) {
        return BIRDS.contains(type) ? MobFlight.WHEEL : null;
    }

    /** Makes the copy of a bird of Ambient Birds fly, facing the way it faces, and fully seen. */
    @Override
    public void prepareCopy(String type, Entity copy) {
        if (!BIRDS.contains(type) || !working()) return;
        MethodHandle handle = markFlyby;
        if (handle == null) return;
        try {
            double yaw = Math.toRadians(copy.getYRot());
            handle.invoke(copy, new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)));
            copy.tickCount = Math.max(copy.tickCount, FADE_IN);
        } catch (Throwable error) {
            fail(error);
        }
    }
}
