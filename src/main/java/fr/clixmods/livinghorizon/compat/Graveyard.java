package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.track.MobFlight;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.Entity;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.util.Set;

/**
 * The Graveyard's crows, ravens and magpies ({@code CorvidEntity}; every version), which fly about
 * graveyards and perch on gravestones. Far away they wheel over where they were met
 * ({@link MobFlight#WHEEL}). They play the animation of the flight state the server sends them,
 * which is not saved: a copy, made from saved data, kept the first one, idle, and was drawn perched
 * in the sky. The copy is put in its flying state, wings flapping. Reached by reflection, so that
 * the mod loads without it; any failure turns this off.
 */
final class Graveyard implements CreatureCompat {
    /** Its birds, by type id. */
    private static final Set<String> BIRDS = Set.of("graveyard:crow", "graveyard:raven", "graveyard:magpie");

    private @Nullable Class<?> corvid;
    private volatile @Nullable EntityDataAccessor<Byte> flightState;
    private byte fly;
    private volatile boolean looked;

    @Override
    public boolean covers(Class<?> type) {
        if (!looked) find();
        Class<?> found = corvid;
        return found != null && found.isAssignableFrom(type);
    }

    @Override
    public @Nullable MobFlight flight(String type) {
        return BIRDS.contains(type) ? MobFlight.WHEEL : null;
    }

    /** Makes the copy of one of The Graveyard's birds fly. Does nothing to any other mob. */
    @Override
    public void prepareCopy(String type, Entity copy) {
        if (!BIRDS.contains(type)) return;
        if (!looked) find();
        Class<?> found = corvid;
        EntityDataAccessor<Byte> state = flightState;
        if (found == null || state == null || !found.isInstance(copy)) return;
        try {
            copy.getEntityData().set(state, fly);
        } catch (RuntimeException error) {
            LivingHorizonClient.LOGGER.warn("The Graveyard found, but not the version this mod knows", error);
            flightState = null;
        }
    }

    @SuppressWarnings("unchecked")
    private synchronized void find() {
        if (looked) return;
        try {
            Class<?> type = Class.forName("com.lion.graveyard.entities.CorvidEntity");
            Field accessor = type.getDeclaredField("FLIGHT_STATE");
            accessor.setAccessible(true);
            Class<?> states = Class.forName("com.lion.graveyard.entities.CorvidEntity$FlightState");
            Field id = states.getDeclaredField("id");
            id.setAccessible(true);
            fly = id.getByte(states.getField("FLY").get(null));
            flightState = (EntityDataAccessor<Byte>) accessor.get(null);
            corvid = type;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            LivingHorizonClient.LOGGER.warn("The Graveyard found, but not the version this mod knows", error);
        } finally {
            looked = true;
        }
    }
}
