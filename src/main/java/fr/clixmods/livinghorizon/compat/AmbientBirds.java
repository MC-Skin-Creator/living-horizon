package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.LivingHorizonClient;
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
 * drawn wings out, and made old enough to be seen. Reached by reflection, so that the mod loads
 * without it; any failure turns this off.
 */
final class AmbientBirds implements CreatureCompat {
    /** Ticks a bird of Ambient Birds takes to fade in, counted from when it was made. */
    private static final int FADE_IN = 30;
    /** Its birds, by type id. */
    private static final Set<String> BIRDS = Set.of("ambientbirds:tit", "ambientbirds:crow", "ambientbirds:jay",
            "ambientbirds:bullfinch", "ambientbirds:sparrow", "ambientbirds:lark", "ambientbirds:seagull",
            "ambientbirds:owl", "ambientbirds:woodpecker");

    private @Nullable Class<?> bird;
    private volatile @Nullable MethodHandle markFlyby;
    private volatile boolean looked;

    @Override
    public boolean covers(Class<?> type) {
        if (!looked) find();
        Class<?> found = bird;
        return found != null && found.isAssignableFrom(type);
    }

    @Override
    public @Nullable MobFlight flight(String type) {
        return BIRDS.contains(type) ? MobFlight.WHEEL : null;
    }

    /** Makes the copy of a bird of Ambient Birds fly, facing the way it faces, and fully seen. */
    @Override
    public void prepareCopy(String type, Entity copy) {
        if (!BIRDS.contains(type)) return;
        if (!looked) find();
        MethodHandle handle = markFlyby;
        Class<?> found = bird;
        if (handle == null || found == null || !found.isInstance(copy)) return;
        try {
            double yaw = Math.toRadians(copy.getYRot());
            handle.invoke(copy, new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)));
            copy.tickCount = Math.max(copy.tickCount, FADE_IN);
        } catch (Throwable error) {
            LivingHorizonClient.LOGGER.warn("Ambient Birds found, but not the version this mod knows", error);
            markFlyby = null;
        }
    }

    private synchronized void find() {
        if (looked) return;
        try {
            bird = Class.forName("com.shareitt.ambientbirds.entity.BirdEntity");
            markFlyby = MethodHandles.publicLookup().findVirtual(bird, "markFlyby",
                    MethodType.methodType(void.class, Vec3.class));
        } catch (ReflectiveOperationException | LinkageError error) {
            LivingHorizonClient.LOGGER.warn("Ambient Birds found, but not the version this mod knows", error);
        } finally {
            looked = true;
        }
    }
}
