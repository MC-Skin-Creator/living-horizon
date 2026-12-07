package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Method;

/**
 * GeckoLib 5 on 1.21.5 to 1.21.8 adds the light an entity is drawn in to its state only in its
 * hook on the game's own draw of an entity ({@code EntityRenderDispatcher.render}), and throws
 * without it when the state is drawn. The figures the mod draws through the renderer never go
 * there: the light is given to their state here, as that hook does. Reached by reflection, so
 * that the mod loads without GeckoLib; any failure turns this off. Does nothing to a state that
 * is not GeckoLib's (GeckoLib 4 has none).
 */
final class GeckoLib implements DrawCompat {
    private @Nullable Class<?> geoState;
    private @Nullable Method add;
    private @Nullable Object packedLight;
    private boolean looked;

    /** Draws through states alone: no hook that takes an entity. */
    @Override
    public boolean covers(Class<?> type) {
        return false;
    }

    /** Tells a GeckoLib state the light it is drawn in. Nothing to undo. */
    @Override
    public @Nullable Runnable drawing(Object state, int light) {
        if (!looked) find();
        Class<?> type = geoState;
        Method method = add;
        if (type == null || method == null || !type.isInstance(state)) return null;
        try {
            method.invoke(state, packedLight, light);
        } catch (ReflectiveOperationException | RuntimeException error) {
            LivingHorizonClient.LOGGER.warn("GeckoLib found, but not the version this mod knows", error);
            add = null;
        }
        return null;
    }

    private void find() {
        looked = true;
        try {
            Class<?> state = Class.forName("software.bernie.geckolib.renderer.base.GeoRenderState");
            Object ticket = Class.forName("software.bernie.geckolib.constant.DataTickets").getField("PACKED_LIGHT").get(null);
            for (Method method : state.getMethods()) {
                if (method.getName().equals("addGeckolibData") && method.getParameterCount() == 2) {
                    packedLight = ticket;
                    add = method;
                    geoState = state;
                    return;
                }
            }
        } catch (ClassNotFoundException fourOrLater) {
            // GeckoLib 4 has no state of its own; from 26.1 it is com.geckolib, past 1.21.8.
        } catch (ReflectiveOperationException | LinkageError error) {
            LivingHorizonClient.LOGGER.warn("GeckoLib found, but not the version this mod knows", error);
        }
    }
}
