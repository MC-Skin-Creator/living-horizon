package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.render.Posture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.Entity;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.IdentityHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Entity Model Features (Traben), which the Fresh Animations pack draws its models through. A
 * pack may give a kind of mob several models (a ram with horns, a sheep without), picked for each
 * mob from its id and the pack's rules, as Entity Texture Features picks textures. Which one a
 * mob wears goes into its impostor's key ({@link #modelVariant}): left out, two sheep of one look but
 * two models shared a picture, and a picture of a walk baked from the other one showed horns on a
 * sheep without as it walked.
 *
 * <p>A pack's {@code is_riding} reads the entity, never its render state: a figure drawn seated by
 * the mod on nothing the game knows of (a far player on its mount, a player who logged off sitting)
 * would stand up.
 * {@code EmfMathMixin} asks {@link #animatesSeated} instead; the entity never says it rides.
 * Reached through the public parts of EMF and ETF.
 */
final class EmfLink extends ReflectiveCompat implements LookCompat, DrawCompat {
    private static final String ROOT = "traben.entity_model_features.";

    private @Nullable MethodHandle rootOf, tester, suffix;
    /** EMF's state of the entity it is animating now, and that state's entity; null if not found. */
    private volatile @Nullable MethodHandle animated, animatedEntity;
    private @Nullable Class<?> emfModel;
    /** Each renderer's model's picker of variants, or {@link #NONE} for one without. */
    private final Map<Object, Object> testers = new IdentityHashMap<>();
    private static final Object NONE = new Object();

    EmfLink() {
        super("Entity Model Features", "");
    }

    /** Whether EMF's classes are there; the adapter is made only then, as EMF is found by its classes. */
    static boolean installed() {
        return CreatureCompats.hasClass(ROOT + "models.IEMFModel");
    }

    @Override
    protected boolean link() throws ReflectiveOperationException {
        Class<?> root, picker;
        try {
            emfModel = Class.forName(ROOT + "models.IEMFModel");
            root = Class.forName(ROOT + "models.parts.EMFModelPartRoot");
            picker = Class.forName("traben.entity_texture_features.ETFApi$ETFVariantSuffixProvider");
        } catch (ClassNotFoundException absent) {
            // No EMF, or no ETF under it: nothing to do.
            return false;
        }
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();
        rootOf = lookup.findVirtual(emfModel, "emf$getEMFRootModel", MethodType.methodType(root));
        tester = lookup.findGetter(root, "variantTester", picker);
        suffix = lookup.findVirtual(picker, "getSuffixForEntity", MethodType.methodType(int.class, Entity.class));
        try {
            Class<?> state = Class.forName(ROOT + "models.animation.state.EMFEntityRenderState");
            animated = lookup.findStatic(Class.forName(ROOT + "models.animation.state.EMFState"), "state",
                    MethodType.methodType(state));
            animatedEntity = lookup.findVirtual(state, "emfEntity",
                    MethodType.methodType(Class.forName(ROOT + "utils.EMFEntity")));
        } catch (ReflectiveOperationException renamed) {
            // Its models' variants still read: seated figures only stand up.
            warn(renamed);
        }
        return true;
    }

    /** Whether the entity EMF is animating now is one the mod draws seated, riding nothing. */
    @Override
    public boolean animatesSeated() {
        MethodHandle now = animated, entityOf = animatedEntity;
        if (now == null || entityOf == null || !ready()) return false;
        try {
            Object state = now.invoke();
            // EMF's entity is the entity itself, which its mixin gives EMF's interface.
            return state != null && entityOf.invoke(state) instanceof Entity entity && Posture.drawnSeated(entity);
        } catch (Throwable error) {
            animated = null;
            warn(error);
            return false;
        }
    }

    /**
     * Which of its pack's models {@code entity} wears: 0 without EMF, or for a kind its pack gives
     * one model; otherwise the number EMF picks for it, from its id and the pack's rules.
     */
    @Override
    @SuppressWarnings("rawtypes")
    public int modelVariant(Entity entity) {
        if (!working()) return 0;
        MethodHandle root = rootOf, test = tester, pick = suffix;
        Class<?> model = emfModel;
        if (root == null || test == null || pick == null || model == null) return 0;
        try {
            Object renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
            if (!(renderer instanceof LivingEntityRenderer living)) return 0;
            Object picker = testers.get(renderer);
            if (picker == null) {
                Object shape = living.getModel();
                // A model the pack does not change has no root of EMF's: one model, no variants.
                Object top = model.isInstance(shape) ? root.invoke(shape) : null;
                Object found = top == null ? null : test.invoke(top);
                testers.put(renderer, picker = found == null ? NONE : found);
            }
            return picker == NONE ? 0 : (int) pick.invoke(picker, entity);
        } catch (Throwable error) {
            fail(error);
            return 0;
        }
    }

    /**
     * Whether the entity EMF is animating now is one the mod draws seated, riding nothing: asked by
     * EMF as it reads whether the entity rides. False without EMF.
     */
    public static boolean animatesSeated() {
        if (!looked) find();
        MethodHandle now = animated, entityOf = animatedEntity;
        if (now == null || entityOf == null) return false;
        try {
            Object state = now.invoke();
            // EMF's entity is the entity itself, which its mixin gives EMF's interface.
            return state != null && entityOf.invoke(state) instanceof Entity entity && Posture.drawnSeated(entity);
        } catch (Throwable error) {
            broken(error);
            animated = null;
            return false;
        }
    }

    /** Resource packs were reloaded: their models, and the pickers of their variants, are new. */
    @Override
    public void reloaded() {
        testers.clear();
    }
}
