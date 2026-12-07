package fr.clixmods.livinghorizon.compat;

import fr.clixmods.livinghorizon.LivingHorizonClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.Entity;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/**
 * Entity Model Features (Traben), which the Fresh Animations pack draws its models through. A
 * pack may give a kind of mob several models (a ram with horns, a sheep without), picked for each
 * mob from its id and the pack's rules, as Entity Texture Features picks textures. Which one a
 * mob wears goes into its impostor's key ({@link #variant}): left out, two sheep of one look but
 * two models shared a picture, and a picture of a walk baked from the other one showed horns on a
 * sheep without as it walked.
 *
 * <p>EMF also plays an entity's animations less often the farther it stands from the player,
 * once in {@code distance / 20} frames by default (its <i>Animation LOD</i>), keeping the last
 * pose in between. The figures this mod draws stand hundreds of blocks away, one frame in 25 at
 * 500 blocks: they slid along with their limbs still, then snapped to a new pose (issue #331).
 * {@code EmfLodMixin} asks {@link #animatesFigure} and plays them every frame, as up close.
 *
 * <p>Reached by reflection, through the public parts of EMF and ETF, so that the mod loads
 * without them; any failure turns it off, said once in the log.
 */
public final class EmfLink {
    private static final String ROOT = "traben.entity_model_features.";

    private static @Nullable MethodHandle rootOf, tester, suffix;
    private static @Nullable Class<?> emfModel;
    /** Each renderer's model's picker of variants, or {@link #NONE} for one without. */
    private static final Map<Object, Object> TESTERS = new IdentityHashMap<>();
    private static final Object NONE = new Object();
    private static boolean looked, logged;

    /** Where EMF says which entity it animates: from 3.3, then from 2.x to 3.2. */
    private static final String[][] ANIMATED = {
            {ROOT + "models.animation.state.EMFState", "emfEntity"},
            {ROOT + "models.animation.EMFAnimationEntityContext", "getEMFEntity"},
    };
    private static @Nullable MethodHandle animated;
    /** The entities extracted for a figure this frame and the one before: render thread only. */
    private static Set<Entity> drawn = identitySet(), before = identitySet();
    /** How many times EMF was told to play a figure: the {@code emf} game test reads it. */
    private static long played;

    private EmfLink() {
    }

    /**
     * Which of its pack's models {@code entity} wears: 0 without EMF, or for a kind its pack gives
     * one model; otherwise the number EMF picks for it, from its id and the pack's rules.
     */
    @SuppressWarnings("rawtypes")
    public static int variant(Entity entity) {
        if (!looked) find();
        MethodHandle root = rootOf, test = tester, pick = suffix;
        Class<?> model = emfModel;
        if (root == null || test == null || pick == null || model == null) return 0;
        try {
            Object renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity);
            if (!(renderer instanceof LivingEntityRenderer living)) return 0;
            Object picker = TESTERS.get(renderer);
            if (picker == null) {
                Object shape = living.getModel();
                // A model the pack does not change has no root of EMF's: one model, no variants.
                Object top = model.isInstance(shape) ? root.invoke(shape) : null;
                Object found = top == null ? null : test.invoke(top);
                TESTERS.put(renderer, picker = found == null ? NONE : found);
            }
            return picker == NONE ? 0 : (int) pick.invoke(picker, entity);
        } catch (Throwable error) {
            broken(error);
            rootOf = null;
            return 0;
        }
    }

    /** A new frame: the figures of two frames ago are forgotten. */
    public static void beginFrame() {
        if (drawn.isEmpty() && before.isEmpty()) return;
        Set<Entity> old = before;
        before = drawn;
        drawn = old;
        drawn.clear();
    }

    /** This entity is about to be extracted for a figure, or for an impostor's picture. */
    public static void drawn(Entity entity) {
        if (!looked) find();
        if (animated != null) drawn.add(entity);
    }

    /**
     * Whether EMF is animating one of the mod's figures: then it plays it this frame rather than
     * keep its last pose. Iris's shadow pass keeps EMF's own choice, as the game's entities do.
     */
    public static boolean animatesFigure() {
        MethodHandle current = animated;
        if (current == null || (drawn.isEmpty() && before.isEmpty())) return false;
        try {
            Object entity = current.invokeExact();
            if (!(entity instanceof Entity figure) || !(drawn.contains(figure) || before.contains(figure))) return false;
        } catch (Throwable error) {
            broken(error);
            animated = null;
            return false;
        }
        if (IrisLink.shadowPass()) return false;
        played++;
        return true;
    }

    /** How many times EMF was told to play a figure every frame. */
    public static long played() {
        return played;
    }

    /** Resource packs were reloaded: their models, and the pickers of their variants, are new. */
    public static void reloaded() {
        TESTERS.clear();
    }

    private static void find() {
        looked = true;
        for (String[] where : ANIMATED) {
            try {
                Class<?> owner = Class.forName(where[0]);
                animated = MethodHandles.publicLookup().unreflect(owner.getMethod(where[1]))
                        .asType(MethodType.methodType(Object.class));
                break;
            } catch (ReflectiveOperationException | LinkageError ignored) {
                // No EMF, or another version of it: the next place.
            }
        }
        try {
            emfModel = Class.forName(ROOT + "models.IEMFModel");
            Class<?> root = Class.forName(ROOT + "models.parts.EMFModelPartRoot");
            Class<?> picker = Class.forName("traben.entity_texture_features.ETFApi$ETFVariantSuffixProvider");
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            rootOf = lookup.findVirtual(emfModel, "emf$getEMFRootModel", MethodType.methodType(root));
            tester = lookup.findGetter(root, "variantTester", picker);
            suffix = lookup.findVirtual(picker, "getSuffixForEntity", MethodType.methodType(int.class, Entity.class));
        } catch (ClassNotFoundException absent) {
            // No EMF: nothing to do.
        } catch (ReflectiveOperationException | LinkageError error) {
            broken(error);
        }
    }

    private static Set<Entity> identitySet() {
        return Collections.newSetFromMap(new IdentityHashMap<>());
    }

    private static void broken(Throwable error) {
        if (logged) return;
        logged = true;
        LivingHorizonClient.LOGGER.warn("Entity Model Features found, but not the version this mod knows", error);
    }
}
