package fr.clixmods.livinghorizon.track;

import net.minecraft.nbt.CompoundTag;

/** A mob's variant read from its saved data, the game's side of {@link MobKinds}, which stays plain Java. */
public final class SavedVariant {
    private SavedVariant() {
    }

    /** The number of a mob's variant, from its saved data, as {@link MobKinds#nbt} writes it back; 0 for a kind with none. */
    public static int of(String type, CompoundTag saved) {
        String field = MobKinds.variantField(type);
        if (field == null) return 0;
        //? if >=1.21.5 {
        return MobKinds.named(type) ? MobKinds.variant(type, saved.getStringOr(field, "")) : saved.getIntOr(field, 0) & 2047;
        //?} else
        /*return MobKinds.named(type) ? MobKinds.variant(type, saved.getString(field)) : saved.getInt(field) & 2047;*/
    }
}
