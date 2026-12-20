package fr.clixmods.livinghorizon.compat.mob.mod;

import fr.clixmods.livinghorizon.compat.mob.MobCopyCompat;
import fr.clixmods.livinghorizon.compat.mob.ReflectiveMobCompat;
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
 * in the sky. The copy is put in its flying state, wings flapping.
 */
public final class GraveyardMobCompat extends ReflectiveMobCompat implements MobCopyCompat {
    /** Its birds, by type id. */
    private static final Set<String> BIRDS = Set.of("graveyard:crow", "graveyard:raven", "graveyard:magpie");

    private @Nullable EntityDataAccessor<Byte> flightState;
    private byte fly;

    public GraveyardMobCompat() {
        super("The Graveyard", "");
    }

    @Override
    @SuppressWarnings("unchecked")
    protected boolean link() throws ReflectiveOperationException {
        Class<?> corvid = Class.forName("com.lion.graveyard.entities.CorvidEntity");
        Field accessor = corvid.getDeclaredField("FLIGHT_STATE");
        accessor.setAccessible(true);
        Class<?> states = Class.forName("com.lion.graveyard.entities.CorvidEntity$FlightState");
        Field id = states.getDeclaredField("id");
        id.setAccessible(true);
        fly = id.getByte(states.getField("FLY").get(null));
        flightState = (EntityDataAccessor<Byte>) accessor.get(null);
        cover(corvid);
        return true;
    }

    @Override
    public @Nullable MobFlight flight(String type) {
        return BIRDS.contains(type) ? MobFlight.WHEEL : null;
    }

    /** Makes the copy of one of The Graveyard's birds fly. */
    @Override
    public void prepareCopy(String type, Entity copy) {
        if (!BIRDS.contains(type) || !working()) return;
        EntityDataAccessor<Byte> state = flightState;
        if (state == null) return;
        try {
            copy.getEntityData().set(state, fly);
        } catch (RuntimeException error) {
            fail(error);
        }
    }
}
