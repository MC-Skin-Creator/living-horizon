package fr.clixmods.livinghorizon.track;

import net.minecraft.nbt.CompoundTag;
//? if >=1.21.5
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
//? if >=1.21.5
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
//? if >=1.21.2
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
//? if >=1.21.5
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.level.Level;
//? if >=1.21.6 {
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
//?}
import org.jspecify.annotations.Nullable;

import java.util.stream.Stream;

/**
 * An entity as the game saves it, and back. From 1.21.6 the game writes and reads entities
 * through value inputs and outputs that know the registries; before, straight into tags.
 */
public final class EntityNbt {
    private EntityNbt() {
    }

    /** The entity as the game saves it, without its type. */
    public static CompoundTag save(Entity entity, Level level) {
        fitHold(entity, level);
        //? if >=1.21.5 {
        Leashable.LeashData leash = unsavableLeash(entity, level);
        if (leash != null) {
            ((Leashable) entity).setLeashData(null);
        }
        try {
            return saveAsIs(entity, level);
        } finally {
            if (leash != null) {
                ((Leashable) entity).setLeashData(leash);
            }
        }
        //?} else {
        /*return saveAsIs(entity, level);
        *///?}
    }

    private static CompoundTag saveAsIs(Entity entity, Level level) {
        //? if >=1.21.6 {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        entity.saveWithoutId(output);
        return output.buildResult();
        //?} else {
        /*return entity.saveWithoutId(new CompoundTag());
        *///?}
    }

    //? if >=1.21.5 {
    /**
     * A leash the game cannot save. The client learns who holds a leash by the holder's network
     * id, and keeps that id alone until the holder is one of its entities: a trader llama whose
     * wandering trader is gone, or not sent yet. From 1.21.5 the game saves a leash by its
     * holder or the holder's saved place, and throws with neither ("Invalid LeashData had no
     * attachment"): the llama was never remembered and vanished past the render distance. Its
     * copy goes without the leash, which no one on this client holds anyway.
     */
    private static Leashable.LeashData unsavableLeash(Entity entity, Level level) {
        if (level.isClientSide() && entity instanceof Leashable leashable) {
            Leashable.LeashData leash = leashable.getLeashData();
            if (leash != null && leash.leashHolder == null && leash.delayedLeashInfo == null) {
                return leash;
            }
        }
        return null;
    }
    //?}

    /**
     * A chest boat or minecart has the game's own hold, 27 slots, until it is loaded from a
     * save, which sizes it again to what it says it holds. On the client it never is: another
     * mod's larger one keeps 27. Shippy Ships' galleon writes its 504 slots one by one from
     * that list, and threw at the 28th: never remembered, it vanished past the render
     * distance. The client never knows what a hold has in it (only an open menu does), so
     * there it is made again, empty, at its size. Never on a server, where it holds items.
     */
    private static void fitHold(Entity entity, Level level) {
        if (level.isClientSide() && entity instanceof ContainerEntity hold
                && hold.getItemStacks().size() < hold.getContainerSize()) {
            hold.clearItemStacks();
        }
    }

    /**
     * Gives an entity what a saved tag says of it, and the size that follows. Some mods' mobs
     * work their size out from their saved data in their tick (Ice and Fire's dragons, by
     * age), which a copy never runs: it kept the size of a newborn, and its pictures were cut
     * out of a model ten times larger.
     */
    public static void load(Entity entity, Level level, CompoundTag tag) {
        //? if >=1.21.6 {
        entity.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        //?} else {
        /*entity.load(tag);
        *///?}
        entity.refreshDimensions();
        if (level.isClientSide() && entity instanceof Display.TextDisplay display) {
            Component text = text(level, tag);
            if (text != null) display.setText(text);
        }
    }

    /** What a text display says: only a server's reads it from its saved data, a client's is left empty. */
    private static @Nullable Component text(Level level, CompoundTag tag) {
        if (!tag.contains("text")) return null;
        try {
            //? if >=1.21.5 {
            return ComponentSerialization.CODEC.parse(level.registryAccess().createSerializationContext(NbtOps.INSTANCE), tag.get("text"))
                    .result().orElse(null);
            //?} elif >=1.20.5 {
            /*return Component.Serializer.fromJson(tag.getString("text"), level.registryAccess());
            *///?} else
            /*return Component.Serializer.fromJson(tag.getString("text"));*/
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The entities of a saved chunk, their passengers on them, never added to the world. */
    public static Stream<Entity> chunkEntities(CompoundTag chunk, Level level) {
        //? if >=1.21.6 {
        return EntityType.loadEntitiesRecursive(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), chunk)
                .childrenListOrEmpty("Entities"), level, EntitySpawnReason.LOAD);
        //?} elif >=1.21.5 {
        /*return EntityType.loadEntitiesRecursive(chunk.getListOrEmpty("Entities"), level, EntitySpawnReason.LOAD);
        *///?} elif >=1.21.2 {
        /*return EntityType.loadEntitiesRecursive(chunk.getList("Entities", net.minecraft.nbt.Tag.TAG_COMPOUND), level,
                EntitySpawnReason.LOAD);
        *///?} else {
        /*return EntityType.loadEntitiesRecursive(chunk.getList("Entities", net.minecraft.nbt.Tag.TAG_COMPOUND), level);
        *///?}
    }
}
