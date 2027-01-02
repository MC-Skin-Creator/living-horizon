package fr.clixmods.livinghorizon.render.impostor;

//? if <1.21.2
/*import fr.clixmods.livinghorizon.mixin.ItemEntityAccessor;*/
//? if >=1.21.2
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;

/**
 * An item on the ground as a figure to picture. The game draws it turning and bobbing, several times
 * its box in size, and a stack as up to five models: what that makes of it, for its picture to be baked
 * from one side after the other, standing still, and shown turning and bobbing as the model does.
 */
public final class ItemFigure {
    /** Blocks the model takes above the item's feet, its bobbing left out, and across. */
    private static final float HEIGHT = 0.7f, WIDTH = 0.6f;
    /** Blocks it bobs, up and down. */
    private static final float BOB = 0.1f;

    private ItemFigure() {
    }

    /** How tall a figure is drawn: an item's model, its box for anything else. */
    public static float height(Entity entity) {
        return entity instanceof ItemEntity ? HEIGHT : entity.getBbHeight();
    }

    /** How wide, the same way. */
    public static float width(Entity entity) {
        return entity instanceof ItemEntity ? WIDTH : entity.getBbWidth();
    }

    /** How many models the game draws a stack of this many as. */
    static int models(int count) {
        if (count <= 1) return 1;
        return count <= 16 ? 2 : count <= 32 ? 3 : count <= 48 ? 4 : 5;
    }

    /** The ticks the game turns and bobs an item by. */
    private static float age(ItemEntity item, float partialTick) {
        //? if >=1.21.2 {
        return item.tickCount + partialTick;
        //?} else
        /*return item.getAge() + partialTick;*/
    }

    /** The way an item faces, in degrees, as a mob's body does. */
    public static float yaw(ItemEntity item, float partialTick) {
        return yaw(age(item, partialTick), item.bobOffs);
    }

    static float yaw(float age, float offset) {
        return Mth.wrapDegrees((float) -Math.toDegrees(age / 20f + offset));
    }

    /** Blocks an item is above the height it is pictured at. */
    public static double lift(ItemEntity item, float partialTick) {
        return lift(age(item, partialTick), item.bobOffs);
    }

    static double lift(float age, float offset) {
        return Math.sin(age / 10f + offset) * BOB;
    }

    /** The age, in ticks, at which an item of {@link #offset} faces {@code yaw}, halfway through its bobbing. */
    static float age(float yaw) {
        return (float) Math.toRadians(yaw) * 20f;
    }

    /** What goes with {@link #age(float)}. */
    static float offset(float yaw) {
        return (float) Math.toRadians(yaw) * -2f;
    }

    //? if >=1.21.2 {
    /** Turns an item's state to face {@code yaw} for the view being baked. */
    static void turn(ItemEntityRenderState state, float yaw) {
        state.ageInTicks = age(yaw);
        state.bobOffset = offset(yaw);
    }
    //?} else {
    /*/^* Turns an item itself to face {@code yaw} for the view being baked, a whole tick extracted at its end. ^/
    static void turn(ItemEntity item, float yaw) {
        int age = Math.round(age(yaw)) - 1;
        ((ItemEntityAccessor) item).livinghorizon$age(age);
        // The turn exact, the bobbing within a hundredth of a block.
        ((ItemEntityAccessor) item).livinghorizon$offset((float) -Math.toRadians(yaw) - (age + 1) / 20f);
    }

    /^* What puts back an item turned view by view. ^/
    static Runnable back(ItemEntity item) {
        int age = item.getAge();
        float offset = item.bobOffs;
        return () -> {
            ((ItemEntityAccessor) item).livinghorizon$age(age);
            ((ItemEntityAccessor) item).livinghorizon$offset(offset);
        };
    }
    *///?}
}
