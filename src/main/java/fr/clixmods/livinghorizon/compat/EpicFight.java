package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import fr.clixmods.livinghorizon.track.RestingPuppet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Optional;

/**
 * Epic Fight animates a player from its tick: its patch joins on {@code EntityJoinLevelEvent} and
 * its animator moves on {@code EntityTickEvent}, neither of which fires for an offline player's
 * puppet, which is never added to the level and lives by a tick of its own. Its model was drawn,
 * frozen in its first pose. Around that tick this calls Epic Fight's hooks as the level would.
 *
 * <p>Ticking is not enough to look alive. Epic Fight tells a remote player walks from its patch's
 * {@code dx}/{@code dz}, which only a server packet sets, so they are set from how far the puppet
 * moved. And a puppet sits, sleeps or rides only as it is drawn, with no seat, bed or vehicle Epic
 * Fight could read, so its motion is set from {@link RestingPuppet#look()}.
 *
 * <p>Reached by reflection, so that the mod loads without it; checked against Epic Fight 21.17
 * (NeoForge 1.21.1). Any failure, or an older version without these hooks, turns this off.
 */
final class EpicFight implements PuppetTickCompat {
    private boolean looked;
    private boolean working;

    private Method getPatch;
    private Class<?> clientPlayerPatch;
    private Method uninitialized;
    private Method eventListener;
    private Method registerEvent;
    private Object motionHook;
    private Object permanent;
    private Class<?> subscription;
    private Field dx;
    private Field dz;
    private Method onJoinLevel;
    private Method preTick;
    private Method postTick;
    private Object sit;
    private Object sleep;
    private Object mount;
    /** The motion event's methods, looked up once, on the first event: its class is not named in the API. */
    private @Nullable Class<?> eventType;
    private @Nullable Method inaction;
    private @Nullable Method setMotion;

    /** Only the puppets of players who logged off tick by a tick of their own. */
    @Override
    public boolean covers(Class<?> type) {
        return RestingPuppet.class.isAssignableFrom(type);
    }

    /** At the head of the puppet's tick, before it moves or keeps its old position. */
    @Override
    public void beforePuppetTick(RestingPuppet puppet) {
        if (!looked) find();
        if (!working) return;
        try {
            Object patch = patch(puppet);
            if (patch == null || (boolean) uninitialized.invoke(patch)) {
                // Joins once, as the level would; the listener goes on the patch it joined with.
                onJoinLevel.invoke(null, puppet, puppet.level(), false);
                patch = patch(puppet);
                if (patch != null && !(boolean) uninitialized.invoke(patch)) listen(puppet, patch);
            }
            if (patch != null) {
                // How far it moved last tick: Epic Fight walks it from that.
                dx.setDouble(patch, 0.0);
                dz.setDouble(patch, Math.hypot(puppet.getX() - puppet.xOld, puppet.getZ() - puppet.zOld));
            }
            preTick.invoke(null, puppet);
        } catch (Throwable error) {
            fail(error);
        }
    }

    /** At every end of the puppet's tick. */
    @Override
    public void afterPuppetTick(RestingPuppet puppet) {
        if (!working) return;
        try {
            postTick.invoke(null, puppet);
        } catch (Throwable error) {
            fail(error);
        }
    }

    /** Sets the puppet's motion from how it is drawn, unless Epic Fight plays an action. */
    private void listen(RestingPuppet puppet, Object patch) throws ReflectiveOperationException {
        Object listener = Proxy.newProxyInstance(subscription.getClassLoader(), new Class<?>[]{subscription},
                (self, method, args) -> switch (method.getName()) {
                    case "fire" -> {
                        Object motion = motion(puppet);
                        try {
                            if (working && motion != null) setMotion(args[0], motion);
                        } catch (Throwable error) {
                            // Never thrown into Epic Fight's own event: the integration turns off instead.
                            fail(error);
                        }
                        yield null;
                    }
                    case "hashCode" -> System.identityHashCode(self);
                    case "equals" -> self == args[0];
                    case "toString" -> "Living Horizon offline player motion";
                    default -> null;
                });
        registerEvent.invoke(eventListener.invoke(patch), motionHook, listener, permanent);
    }

    /** Sets the event's motion, unless Epic Fight plays an action of its own. */
    private void setMotion(Object event, Object motion) throws ReflectiveOperationException {
        Class<?> type = event.getClass();
        if (type != eventType) {
            Method set = null;
            for (Method candidate : type.getMethods()) {
                if (candidate.getName().equals("setMotion") && candidate.getParameterCount() == 1) set = candidate;
            }
            inaction = type.getMethod("inaction");
            setMotion = set;
            eventType = type;
        }
        Method set = setMotion, acting = inaction;
        if (set != null && acting != null && !(boolean) acting.invoke(event)) set.invoke(event, motion);
    }

    private @Nullable Object patch(RestingPuppet puppet) throws ReflectiveOperationException {
        return ((Optional<?>) getPatch.invoke(null, puppet, clientPlayerPatch)).orElse(null);
    }

    /** The motion its look stands for, or null when Epic Fight's own reading holds. */
    private @Nullable Object motion(RestingPuppet puppet) {
        return switch (puppet.look()) {
            case SIT -> sit;
            case BED -> sleep;
            case RIDE -> puppet.mount() instanceof PlayerRideableJumping ? mount : sit;
            case STAND -> null;
        };
    }

    private void find() {
        looked = true;
        try {
            Class<?> capabilities = Class.forName("yesman.epicfight.world.capabilities.EpicFightCapabilities");
            getPatch = capabilities.getMethod("getUnparameterizedEntityPatch", Entity.class, Class.class);
            clientPlayerPatch = Class.forName(
                    "yesman.epicfight.client.world.capabilites.entitypatch.player.AbstractClientPlayerPatch");
            uninitialized = clientPlayerPatch.getMethod("uninitialized");
            eventListener = clientPlayerPatch.getMethod("getEventListener");
            Class<?> hook = Class.forName("yesman.epicfight.api.event.EventHook");
            subscription = Class.forName("yesman.epicfight.api.event.subscription.DefaultEventSubscription");
            Class<?> identifier = Class.forName("yesman.epicfight.api.event.IdentifierProvider");
            registerEvent = eventListener.getReturnType().getMethod("registerEvent", hook, subscription, identifier);
            motionHook = Class.forName("yesman.epicfight.api.client.event.EpicFightClientEventHooks$Entity")
                    .getField("MODIFY_PLAYER_LIVING_MOTION_BASE").get(null);
            permanent = identifier.getMethod("permanent").invoke(null);
            dx = clientPlayerPatch.getField("dx");
            dz = clientPlayerPatch.getField("dz");
            Class<?> hooks = Class.forName("yesman.epicfight.api.event.impl.VanillaEntityEventHooks");
            onJoinLevel = hooks.getMethod("onJoinLevel", Entity.class, Level.class, boolean.class);
            preTick = hooks.getMethod("preTick", Entity.class);
            postTick = hooks.getMethod("postTick", Entity.class);
            Class<?> motions = Class.forName("yesman.epicfight.api.animation.LivingMotions");
            sit = motions.getField("SIT").get(null);
            sleep = motions.getField("SLEEP").get(null);
            mount = motions.getField("MOUNT").get(null);
            working = true;
        } catch (ReflectiveOperationException | LinkageError | ClassCastException error) {
            LivingHorizonClient.LOGGER.warn("Epic Fight found, but not the version this mod knows:"
                    + " offline players are not animated by it", error);
        }
    }

    private void fail(Throwable error) {
        if (!working) return;
        working = false;
        LivingHorizonClient.LOGGER.warn("Epic Fight found, but not the version this mod knows:"
                + " offline players are not animated by it", error);
    }
}
