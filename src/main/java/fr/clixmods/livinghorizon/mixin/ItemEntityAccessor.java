package fr.clixmods.livinghorizon.mixin;

//? if <1.21.2 {
/*import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/^*
 * How old an item on the ground is and where it is in its turn, to picture it from every side: before
 * 1.21.2 the renderer reads them from the item itself ({@code render/impostor/ItemFigure}).
 ^/
@Mixin(ItemEntity.class)
public interface ItemEntityAccessor {
    @Accessor("age")
    void livinghorizon$age(int age);

    @Mutable
    @Accessor("bobOffs")
    void livinghorizon$offset(float offset);
}
*///?}
