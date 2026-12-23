package fr.clixmods.livinghorizon.compat.mob.mod;

import fr.clixmods.livinghorizon.compat.mob.MobDrawCompat;
import fr.clixmods.livinghorizon.compat.mob.ReflectiveMobCompat;

import org.jspecify.annotations.Nullable;

import java.lang.reflect.Method;

/**
 * GeckoLib 5 on 1.21.5 to 1.21.8 adds the light an entity is drawn in to its state only in its
 * hook on the game's own draw of an entity ({@code EntityRenderDispatcher.render}), and throws
 * without it when the state is drawn. The figures the mod draws through the renderer never go
 * there: the light is given to their state here, as that hook does. Does nothing to a state that
 * is not GeckoLib's (GeckoLib 4 has none, and from 26.1 it is {@code com.geckolib}, past 1.21.8).
 */
public final class GeckoLibMobCompat extends ReflectiveMobCompat implements MobDrawCompat {
    private @Nullable Class<?> geoState;
    private @Nullable Method add;
    private @Nullable Object packedLight;

    public GeckoLibMobCompat() {
        super("GeckoLib", "");
    }

    @Override
    protected boolean link() throws ReflectiveOperationException {
        Class<?> state;
        try {
            state = Class.forName("software.bernie.geckolib.renderer.base.GeoRenderState");
        } catch (ClassNotFoundException fourOrLater) {
            return false;
        }
        Object ticket = Class.forName("software.bernie.geckolib.constant.DataTickets").getField("PACKED_LIGHT").get(null);
        for (Method method : state.getMethods()) {
            if (method.getName().equals("addGeckolibData") && method.getParameterCount() == 2) {
                packedLight = ticket;
                add = method;
                geoState = state;
                return true;
            }
        }
        return false;
    }

    /** Draws through states alone: no hook that takes an entity. */
    @Override
    public boolean covers(Class<?> type) {
        return false;
    }

    /** Tells a GeckoLib state the light it is drawn in. Nothing to undo. */
    @Override
    public @Nullable Runnable drawing(Object state, int light) {
        if (!ready()) return null;
        Class<?> type = geoState;
        Method method = add;
        if (type == null || method == null || !type.isInstance(state)) return null;
        try {
            method.invoke(state, packedLight, light);
        } catch (ReflectiveOperationException | RuntimeException error) {
            fail(error);
        }
        return null;
    }
}
