package fr.clixmods.livinghorizon.render.impostor;

import fr.clixmods.livinghorizon.compat.mob.MobCompats;
import fr.clixmods.livinghorizon.render.GhostRenderer;
import fr.clixmods.livinghorizon.track.Puppets;
import fr.clixmods.livinghorizon.track.RestingPuppet;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
//? if >=1.21.9
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
//? if >=1.21.2 {
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
//?}
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
//? if >=1.20.5
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.RecordComponent;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * What decides which picture a figure gets: its type, and everything about it that
 * changes how it looks - skin, variant, colour, size, profession, what it wears. Two
 * figures with the same key share one sheet: every pig of one skin, every zombie with
 * the same helmet and sword.
 *
 * <p>What a figure carries and never shows is left out: where its bed is, who owns it,
 * when its anger ends, its name, how worn its armour is. So is what keeps changing on it, a counter or a flag
 * that comes and goes (a dolphin drying, a spider climbing, a zombie raising its arms):
 * it is learnt per kind of mob, from the figures seen changing it again and again.
 * Counted in, it gave the same figure a new sheet every few seconds, and a crowd of them
 * more sheets than the pages hold, baked over and over.
 *
 * @param type       the entity type's id
 * @param appearance a hash of the rest
 * @param posture    how the figure's picture is baked: {@link #STANDING}, {@link #SEATED} or {@link #LYING}
 */
public record ImpostorKey(String type, long appearance, int posture) {
    /** The id of the players' type: their sheets, and riders', are filed apart and never kept on disk. */
    public static final String PLAYER = "minecraft:player";

    /** Postures a figure's picture is baked in: standing, as most are, seated, or lying down. */
    public static final int STANDING = 0, SEATED = 1, LYING = 2, CROUCHING = 3, SWIMMING = 4;
    /** Every posture a player may be pictured in, with {@code impostorPlayerPostures}. */
    public static final int[] PLAYER_POSTURES = {STANDING, CROUCHING, SWIMMING, SEATED, LYING};

    /** A figure standing: every mob, the mod's own figures, the sheets kept on disk. */
    public ImpostorKey(String type, long appearance) {
        this(type, appearance, STANDING);
    }

    /**
     * Milliseconds a figure's key is kept before it is worked out again, and up to {@link #SPREAD}
     * more, depending on the figure: keys worked out together, the whole crowd at once, are not
     * all worked out again in the same frame.
     */
    private static final long KEEP = 5000, SPREAD = 4095;

    /** Figures whose key is kept before those not drawn for a while are forgotten. */
    private static final int KNOWN_MOST = 4096;

    /** Milliseconds within which a value changing twice on one figure is taken as restless. */
    private static final long RESTLESS_WITHIN = 60_000;

    /** When a value of a figure last changed, and which of its bits. */
    record Change(long when, long bits) {
    }

    /**
     * A figure's key, the values it was worked out from, and when each of them last changed.
     */
    private record Known(ImpostorKey key, long when, Map<Integer, Object> values, Map<Integer, Change> changes) {
    }

    private static final Map<Entity, Known> KNOWN = new IdentityHashMap<>();
    /** How many figures {@link #KNOWN} may hold before it is looked through: twice what it kept the last time. */
    private static int knownLimit = KNOWN_MOST;

    /**
     * Per kind of mob, the bits of each synched value seen changing on one figure again and
     * again, -1 for the whole value: left out of its key. Kept with the sheets on disk
     * ({@link ImpostorDisk}), so that a key worked out in the next game is the same.
     */
    private static final Map<String, Map<Integer, Long>> RESTLESS = new HashMap<>();
    /** Bumped whenever {@link #RESTLESS} learns something, to know when to save it. */
    private static int learnt;

    /** Identity hashes in a value's text, which change from one game to the next. */
    private static final Pattern IDENTITY = Pattern.compile("@[0-9a-f]{4,}");

    /** Names the game draws differently: upside down, in rainbow colours, as Toast. */
    private static final Set<String> SPECIAL_NAMES = Set.of("Dinnerbone", "Grumm", "jeb_", "Toast");

    /**
     * Synched data that changes all the time and never the picture: health, air, score, the
     * arrows stuck in it... Counted in, a hurt player or a mob holding its breath would ask
     * for a new sheet every few seconds.
     */
    private static final List<EntityDataAccessor<?>> IGNORED = List.of(
            Entity.DATA_AIR_SUPPLY_ID, Entity.DATA_CUSTOM_NAME_VISIBLE, Entity.DATA_SILENT, Entity.DATA_NO_GRAVITY,
            Entity.DATA_TICKS_FROZEN);
    private static final List<EntityDataAccessor<?>> IGNORED_LIVING = List.of(
            LivingEntity.DATA_LIVING_ENTITY_FLAGS, LivingEntity.DATA_HEALTH_ID, LivingEntity.DATA_EFFECT_PARTICLES,
            LivingEntity.DATA_EFFECT_AMBIENCE_ID, LivingEntity.DATA_ARROW_COUNT_ID, LivingEntity.DATA_STINGER_COUNT_ID);
    private static final List<EntityDataAccessor<?>> IGNORED_PLAYER = List.of(
            Player.DATA_PLAYER_ABSORPTION_ID, Player.DATA_SCORE_ID);

    /** The shared flags that change nothing on the picture: on fire, sprinting, glowing. */
    private static final int UNSEEN_FLAGS = 1 | 1 << 3 | 1 << 6;

    /**
     * The height each key of a flying figure ({@link #seenFrom}) is pictured from, as an index
     * of {@link ImpostorViews#HEIGHTS}. A few per look of a phantom, a ghast, a vehicle or a
     * rider on one; {@link #seenFrom} puts a key back each time it is asked for.
     */
    private static final Map<ImpostorKey, Seen> HEIGHTS = new HashMap<>();

    /** A flying figure's own key, and the height it is pictured from. */
    private record Seen(ImpostorKey figure, int height) {
    }

    /** Mixed into the key of a figure pictured from a height, so that it never meets the same figure standing. */
    private static final long HEIGHT_SALT = 0x5EE7F20L;

    /**
     * The key of a flying figure's pictures seen from one of {@link ImpostorViews#HEIGHTS}
     * (its index): the figure's own key, at that height. The same in every game, as the
     * figure's own is.
     */
    public static ImpostorKey seenFrom(ImpostorKey key, int height) {
        ImpostorKey seen = new ImpostorKey(key.type, key.appearance * 31 + HEIGHT_SALT * (height + 1));
        HEIGHTS.putIfAbsent(seen, new Seen(key, height));
        return seen;
    }

    /**
     * The picture of its walk each key of a walking figure ({@link #frame}) is baked in, 1 to
     * {@link ImpostorWalk#FRAMES}, and the key of its resting picture. {@link #frame} puts a key
     * back each time it is asked for.
     */
    private static final Map<ImpostorKey, Walk> WALKS = new HashMap<>();
    /** Mixed into the key of a picture of a walk, so that it never meets the figure at rest. */
    private static final long WALK_SALT = 0x3A1C57E9L;

    /** A picture of a walk: the figure's resting key, and which picture of its walk. */
    public record Walk(ImpostorKey rest, int frame) {
    }

    /**
     * The key of picture {@code frame} of a walking figure's walk ({@link ImpostorWalk}): its own
     * key for 0, the resting picture it already has. The same in every game, as the figure's own
     * is, so the pictures of a walk are kept on disk as any mob's are.
     */
    public static ImpostorKey frame(ImpostorKey key, int frame) {
        ImpostorKey walking = frameKey(key, frame);
        if (frame != 0) WALKS.putIfAbsent(walking, new Walk(key, frame));
        return walking;
    }

    /** The key {@link #frame} gives, without noting what it is a picture of: to look a picture up, not to bake it. */
    public static ImpostorKey frameKey(ImpostorKey key, int frame) {
        if (frame == 0) return key;
        return new ImpostorKey(key.type, key.appearance * 31 + WALK_SALT * (frame + 1), key.posture);
    }

    /** The walk this key is a picture of, null for a figure at rest. */
    public static @Nullable Walk walk(ImpostorKey key) {
        return WALKS.get(key);
    }

    /**
     * Degrees the camera looks down on this key's figure from, as it is baked: NaN for a
     * figure pictured standing, the way most are, level with it and from its feet.
     */
    public static float elevation(ImpostorKey key) {
        Seen seen = HEIGHTS.get(key);
        if (seen == null) {
            // A picture of a movement is seen from the height its resting picture is.
            Walk walk = WALKS.get(key);
            if (walk != null) seen = HEIGHTS.get(walk.rest());
        }
        return seen == null ? Float.NaN : ImpostorViews.HEIGHTS[seen.height];
    }

    /**
     * The key of a figure: its look, worked out at most every few seconds, since figures
     * hardly ever change; and its posture, which changes often, every time.
     */
    public static ImpostorKey of(Entity entity) {
        Puppets.skin(entity);
        ImpostorKey key = look(entity);
        int posture = posture(entity);
        return posture == STANDING ? key : new ImpostorKey(key.type, key.appearance, posture);
    }

    /**
     * The key of a rider and its mount baked together: both their looks, where the rider sits
     * on it and the way it turns, to a sixteenth of a block and fifteen degrees. Filed as a
     * player's, never kept on disk.
     */
    public static ImpostorKey riding(Entity rider, Entity mount, Vec3 seat, float yaw) {
        long hash = look(mount).appearance * 31 + look(rider).appearance;
        hash = hash * 31 + Math.round(seat.x * 16);
        hash = hash * 31 + Math.round(seat.y * 16);
        hash = hash * 31 + Math.round(seat.z * 16);
        hash = hash * 31 + Math.round(Mth.wrapDegrees(yaw) / 15f);
        return new ImpostorKey(PLAYER, hash * 31 + type(mount).hashCode());
    }

    /**
     * A player who logged off: sitting on the ground or in a bed. A player online, with
     * {@code impostorPlayerPostures} (from 1.21.2, where the states carry it): asleep, swimming or
     * crouching as they are. Standing otherwise.
     */
    public static int posture(Entity entity) {
        if (!(entity instanceof RestingPuppet puppet)) {
            //? if >=1.21.2 {
            if (entity instanceof net.minecraft.world.entity.player.Player player
                    && fr.clixmods.livinghorizon.FarConfig.get().impostorPlayerPostures && !player.isFallFlying()) {
                if (player.getPose() == net.minecraft.world.entity.Pose.SLEEPING) return LYING;
                if (player.isVisuallySwimming()) return SWIMMING;
                if (player.isCrouching()) return CROUCHING;
            }
            //?}
            return STANDING;
        }
        return switch (puppet.look()) {
            case SIT -> SEATED;
            case BED -> LYING;
            default -> STANDING;
        };
    }

    /** The same figure baked in another posture. */
    public static ImpostorKey inPosture(ImpostorKey key, int posture) {
        return key.posture == posture ? key : new ImpostorKey(key.type, key.appearance, posture);
    }

    private static ImpostorKey look(Entity entity) {
        long now = System.currentTimeMillis();
        Known known = KNOWN.get(entity);
        if (entity instanceof ItemEntity item) return dropped(item, known, now);
        if (known != null && now - known.when < KEEP + (System.identityHashCode(entity) & SPREAD)) return known.key;
        if (KNOWN.size() > knownLimit) {
            // Only the figures not asked for since their key was last kept: a copy let go, a mob gone.
            // Cleared whole, thousands of figures on screen were all worked out again every second.
            KNOWN.values().removeIf(old -> now - old.when > 2 * (KEEP + SPREAD));
            knownLimit = Math.max(KNOWN_MOST, KNOWN.size() * 2);
        }
        Map<Integer, Object> values = values(entity);
        Map<Integer, Change> changes = known == null ? new HashMap<>() : known.changes;
        if (known != null && learn(RESTLESS, type(entity), known.values, values, changes, now)) learnt++;
        ImpostorKey key = compute(entity, values);
        KNOWN.put(entity, new Known(key, now, values, changes));
        return key;
    }

    /**
     * The key of an item on the ground: what it is, and how many models its stack is drawn as. Read again
     * only once the server sends another stack for it, and nothing learnt from that: one growing as others
     * join it changes every few seconds, and taken as restless it gave every item one picture.
     */
    private static ImpostorKey dropped(ItemEntity item, @Nullable Known known, long now) {
        ItemStack stack = item.getItem();
        if (known != null && known.values.get(0) == stack) return known.key;
        ImpostorKey key = new ImpostorKey(type(item), item(stack) * 31 + ItemFigure.models(stack.getCount()));
        KNOWN.put(item, new Known(key, now, Map.of(0, stack), Map.of()));
        return key;
    }

    /** A sheet thrown away: the height its key is pictured from, or the walk it shows, goes with it. */
    public static void forget(ImpostorKey key) {
        HEIGHTS.remove(key);
        WALKS.remove(key);
        DERIVED.remove(key);
        // An octahedral key let go is made again, and filed again, the next time it is asked for.
        if (OCTAHEDRAL.remove(key) != null) DERIVED.values().removeIf(derived -> derived.key.equals(key));
    }

    /** Mixed into the key of an octahedral picture, so that it never meets the classic one. */
    private static final long OCTA_SALT = 0x0C7A4ED5L;

    /**
     * What an octahedral key ({@link #octahedral(ImpostorKey, int, boolean, boolean)}) is the
     * picture of: the classic key it stands for, its grid, whether for the mod's shader or a
     * shader pack, and whether with normal maps.
     */
    public record Octahedral(ImpostorKey classic, int grid, boolean shader, boolean normals) {
    }

    private static final Map<ImpostorKey, Octahedral> OCTAHEDRAL = new HashMap<>();

    /**
     * The key of the octahedral pictures of {@code key}, baked this way: a key of its own, so that
     * a figure's classic and octahedral sheets live side by side, in the pages and on disk, and
     * switching Octahedral Mode, its grid or its normal maps bakes nothing already baked.
     */
    public static ImpostorKey octahedral(ImpostorKey key, int grid, boolean shader, boolean normals) {
        int variant = grid | (shader ? 1 << 8 : 0) | (normals ? 1 << 9 : 0);
        // Asked for every picture drawn, every frame: the key made the last time, while it is baked this way.
        Derived last = DERIVED.get(key);
        if (last != null && last.variant == variant) return last.key;
        ImpostorKey octa = new ImpostorKey(key.type, key.appearance * 31 + OCTA_SALT * (variant + 1), key.posture);
        OCTAHEDRAL.putIfAbsent(octa, new Octahedral(key, grid, shader, normals));
        DERIVED.put(key, new Derived(variant, octa));
        return octa;
    }

    /** The octahedral key last made from a classic one, and how it is baked ({@link #octahedral(ImpostorKey, int, boolean, boolean)}). */
    private record Derived(int variant, ImpostorKey key) {
    }

    private static final Map<ImpostorKey, Derived> DERIVED = new HashMap<>();

    /** What an octahedral key stands for, null for a classic one. */
    public static @Nullable Octahedral octahedral(ImpostorKey key) {
        return OCTAHEDRAL.get(key);
    }

    /** What {@link #figure} found on its way to the figure: a step of its walk, a height it is seen from. */
    record Figure(ImpostorKey key, boolean walking, boolean flying) {
    }

    /** The figure {@code key} is a picture of: at rest, standing, however the picture is baked. */
    static Figure figure(ImpostorKey key) {
        boolean walking = false, flying = false;
        while (true) {
            Octahedral octa = OCTAHEDRAL.get(key);
            Walk walk = WALKS.get(key);
            Seen seen = HEIGHTS.get(key);
            if (octa == null && walk == null && seen == null) return new Figure(inPosture(key, STANDING), walking, flying);
            key = octa != null ? octa.classic() : walk != null ? walk.rest() : seen.figure();
            walking |= octa == null && walk != null;
            flying |= octa == null && walk == null;
        }
    }

    /** The classic key an octahedral one stands for; the key itself for a classic one. */
    public static ImpostorKey classic(ImpostorKey key) {
        Octahedral octa = OCTAHEDRAL.get(key);
        return octa == null ? key : octa.classic();
    }

    public static void forgetAll() {
        KNOWN.clear();
        HEIGHTS.clear();
        TEXTURES.clear();
        FIRST_TEXTURES.clear();
        WALKS.clear();
        OCTAHEDRAL.clear();
        DERIVED.clear();
    }

    /** What has been learnt to leave out, a copy: by kind of mob, then by synched value. */
    public static Map<String, Map<Integer, Long>> restless() {
        Map<String, Map<Integer, Long>> copy = new HashMap<>();
        RESTLESS.forEach((type, masks) -> copy.put(type, new HashMap<>(masks)));
        return copy;
    }

    /** Takes back what an earlier game learnt, on top of what this one has. */
    public static void restore(Map<String, Map<Integer, Long>> saved) {
        saved.forEach((type, masks) -> masks.forEach((id, mask) ->
                RESTLESS.computeIfAbsent(type, ignoredType -> new HashMap<>()).merge(id, mask, (x, y) -> x | y)));
        KNOWN.clear();
    }

    /** Changes whenever something new is learnt. */
    public static int learnt() {
        return learnt;
    }

    private static String type(Entity entity) {
        return EntityType.getKey(entity.getType()).toString();
    }

    /** The synched values of a figure that may show on its picture, by id. */
    private static Map<Integer, Object> values(Entity entity) {
        Map<Integer, Object> values = new HashMap<>();
        List<SynchedEntityData.DataValue<?>> all = entity.getEntityData().getNonDefaultValues();
        if (all == null) return values;
        for (SynchedEntityData.DataValue<?> value : all) {
            if (ignored(entity, value.id())) continue;
            Object data = seen(entity, value.id(), value.value());
            if (data != null) values.put(value.id(), data);
        }
        return values;
    }

    /**
     * What of a synched value may show on the picture, or null for nothing. Judged by its
     * type, which every version and every mod's mobs share: a position, a time, an owner or
     * a name never changes how a figure is drawn, a carried block does.
     */
    private static @Nullable Object seen(Entity entity, int id, @Nullable Object data) {
        if (data instanceof Optional<?> optional) {
            Object inside = optional.orElse(null);
            if (inside instanceof Component name) return special(name);
            return inside instanceof BlockState ? inside : null;
        }
        if (data instanceof Component name) return special(name);
        // A variant the server sends (a pig's, a wolf's) is a new object in every world: by name,
        // the sheet baked in one world is found again in the next. A sound variant, picked at
        // random, is heard and never seen.
        if (data instanceof Holder<?> holder) {
            Object name = holder.unwrapKey().<Object>map(Object::toString).orElse(holder);
            return name.toString().contains("sound_variant") ? null : name;
        }
        if (data instanceof Long || data instanceof BlockPos || data instanceof UUID) return null;
        // The parrots on a player's shoulders; on a mob, the id of another entity.
        if (data instanceof OptionalInt) return entity instanceof Player ? data : null;
        if (id == Entity.DATA_SHARED_FLAGS_ID.id() && data instanceof Byte flags) return (byte) (flags & ~UNSEEN_FLAGS);
        return data;
    }

    private static @Nullable String special(Component name) {
        String plain = ChatFormatting.stripFormatting(name.getString());
        return plain != null && SPECIAL_NAMES.contains(plain) ? plain : null;
    }

    /**
     * Compares a figure's values with those of its last key: a value changing again within
     * {@link #RESTLESS_WITHIN} is restless for its whole kind of mob, in {@code restless}, the
     * bits that changed both times for a number or flags, all of it otherwise. Whether
     * anything new was learnt.
     */
    static boolean learn(Map<String, Map<Integer, Long>> restless, String type, Map<Integer, Object> before,
                         Map<Integer, Object> after, Map<Integer, Change> changes, long now) {
        boolean any = false;
        Set<Integer> ids = new HashSet<>(before.keySet());
        ids.addAll(after.keySet());
        for (int id : ids) {
            Object was = before.get(id), is = after.get(id);
            if (Objects.equals(was, is)) continue;
            Long a = bits(was), b = bits(is);
            long changed = a != null && b != null ? a ^ b : -1L;
            Change last = changes.get(id);
            if (last != null && now - last.when < RESTLESS_WITHIN) {
                Map<Integer, Long> masks = restless.computeIfAbsent(type, ignoredType -> new HashMap<>());
                long mask = masks.getOrDefault(id, 0L), more = mask | changed | last.bits;
                if (more != mask) {
                    masks.put(id, more);
                    any = true;
                }
            }
            changes.put(id, new Change(now, changed));
        }
        return any;
    }

    /** A number or flags as bits, 0 for a value at its default; null for anything else. */
    static @Nullable Long bits(@Nullable Object data) {
        if (data == null) return 0L;
        if (data instanceof Boolean flag) return flag ? 1L : 0L;
        if (data instanceof Byte number) return number & 0xFFL;
        if (data instanceof Integer number) return number & 0xFFFFFFFFL;
        return null;
    }

    private static ImpostorKey compute(Entity entity, Map<Integer, Object> values) {
        String type = type(entity);
        Map<Integer, Long> restless = RESTLESS.getOrDefault(type, Map.of());
        long hash = 17;
        // A player's skin, and from 1.21.9 a mannequin's: it comes from its profile, looked up
        // after the figure is made, and none of its synched values change when it arrives. A
        // mannequin's sheet is kept on disk, so its skin is hashed the same in every game. A
        // skin was its texture alone before 1.20.2.
        //? if >=1.21.9 {
        if (entity instanceof ClientAvatarEntity avatar) hash = hash * 31 + stable(avatar.getSkin());
        //?} elif >=1.20.2 {
        /*if (entity instanceof AbstractClientPlayer player) hash = hash * 31 + player.getSkin().hashCode();
        *///?} else
        /*if (entity instanceof AbstractClientPlayer player) hash = hash * 31 + player.getSkinTextureLocation().hashCode();*/
        // A player Minecraft Comes Alive draws as a villager: its look, which MCA keeps apart.
        int mca = MobCompats.lookHash(entity);
        if (mca != 0) hash = hash * 31 + mca;
        hash = hash(hash, values, restless);
        // Its size, to about 6%: some mods' mobs take it from a value that keeps changing and
        // is left out (Ice and Fire's dragons grow with their age, which ticks up). Two of one
        // look but not one size would share a sheet baked for one of them.
        hash = hash * 31 + size(entity.getBbWidth());
        hash = hash * 31 + size(entity.getBbHeight());
        if (entity instanceof LivingEntity living) {
            for (EquipmentSlot slot : EquipmentSlot.values()) hash = hash * 31 + item(living.getItemBySlot(slot));
        }
        long worn = MobCompats.dressesTextures(entity) ? worn(entity, type, hash) : own(entity, type, hash);
        if (worn != 0) hash = hash * 31 + worn;
        // Which of a pack's models it wears, through Entity Model Features: a ram with horns or not.
        int model = MobCompats.modelVariant(entity);
        return new ImpostorKey(type, model == 0 ? hash : hash * 31 + 0x6D0DE1L * model);
    }

    /**
     * The texture the game's renderer draws each look with, by the look's key: the texture that
     * Entity Texture Features' variants stand in for. Empty for a figure drawn otherwise.
     */
    private static final Map<ImpostorKey, Optional<Identifier>> TEXTURES = new HashMap<>();

    /**
     * A hash of the texture Entity Texture Features dresses a mob in, when a pack gives its kind
     * more than one and it wears another than the game's; 0 otherwise, and without ETF. Picked
     * from the mob's id, it shows nowhere in its synched values: left out, every far cow of a pack
     * of random cows was pictured in the texture of the first one baked. By the texture's name,
     * the same in every game, so that the sheet is found again on disk.
     */
    private static long worn(Entity entity, String type, long look) {
        if (!(entity instanceof LivingEntity) || !MobCompats.dressesTextures(entity)) return 0;
        if (TEXTURES.size() > 4096) TEXTURES.clear();
        Identifier texture = TEXTURES.computeIfAbsent(new ImpostorKey(type, look), ignored -> Optional.ofNullable(texture(entity)))
                .orElse(null);
        if (texture == null) return 0;
        Identifier worn = MobCompats.wornTexture(entity, texture);
        return worn.equals(texture) ? 0 : worn.toString().hashCode();
    }

    /**
     * The id under {@link #RESTLESS} that marks a kind whose mobs of one look are drawn in
     * textures of their own, picked from what no synched value shows: Quark dresses a cow, a pig
     * or a chicken by its id. No synched value has a negative id; kept on disk with the rest.
     */
    static final int TEXTURE_PER_MOB = -1;

    /** The texture first seen for each look, when no mod is known to dress it: to learn {@link #TEXTURE_PER_MOB}. */
    private static final Map<ImpostorKey, String> FIRST_TEXTURES = new HashMap<>();

    /**
     * When no mod is known to dress it (Entity Texture Features): a hash of the texture a mob is
     * drawn in, once two mobs of its kind and look have been seen drawn in different ones; 0
     * otherwise. Left out, every far cow of Quark's was pictured in the texture of the first one baked.
     */
    private static long own(Entity entity, String type, long look) {
        if (!(entity instanceof LivingEntity)) return 0;
        Identifier texture = texture(entity);
        if (texture == null) return 0;
        if (FIRST_TEXTURES.size() > 4096) FIRST_TEXTURES.clear();
        if (learnTexture(RESTLESS, FIRST_TEXTURES, type, look, texture.toString())) learnt++;
        return textureHash(RESTLESS, type, texture.toString());
    }

    /**
     * Notes the texture a mob of this kind and look is drawn in; true when it is the first sign
     * that its kind is drawn in textures of its own, which is then marked in {@code restless}.
     */
    static boolean learnTexture(Map<String, Map<Integer, Long>> restless, Map<ImpostorKey, String> first,
                                String type, long look, String texture) {
        String seen = first.putIfAbsent(new ImpostorKey(type, look), texture);
        if (seen == null || seen.equals(texture)) return false;
        Map<Integer, Long> masks = restless.computeIfAbsent(type, ignoredType -> new HashMap<>());
        return masks.put(TEXTURE_PER_MOB, 1L) == null;
    }

    /** The texture's part of the key: its name's hash for a kind drawn in textures of their own, else 0. */
    static long textureHash(Map<String, Map<Integer, Long>> restless, String type, String texture) {
        return restless.getOrDefault(type, Map.of()).containsKey(TEXTURE_PER_MOB) ? texture.hashCode() : 0;
    }

    /** The texture a mob's renderer draws it with; null for one that is not drawn that way. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static @Nullable Identifier texture(Entity entity) {
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        try {
            //? if >=1.21.2 {
            if (!(dispatcher.getRenderer(entity) instanceof LivingEntityRenderer renderer)) return null;
            return GhostRenderer.extract(dispatcher, entity, 1f) instanceof LivingEntityRenderState state
                    ? renderer.getTextureLocation(state) : null;
            //?} else
            /*return ((net.minecraft.client.renderer.entity.EntityRenderer) dispatcher.getRenderer(entity)).getTextureLocation(entity);*/
        } catch (RuntimeException | LinkageError error) {
            // Another mod's renderer, asked for an entity in no world: its texture is not known.
            return null;
        }
    }

    /** A size in blocks, in steps of about 6%: the same step for sizes a little apart. */
    static long size(float blocks) {
        return Math.round(Math.log(Math.max(blocks, 0.01f)) * 16);
    }

    /**
     * {@code hash} with a figure's synched values added, those {@code restless} names left out:
     * the restless bits of a number or flags, or the whole of any other value.
     */
    static long hash(long hash, Map<Integer, Object> values, Map<Integer, Long> restless) {
        // In the order of the ids: the same values always give the same key.
        for (int id : values.keySet().stream().sorted().toList()) {
            Object data = values.get(id);
            long mask = restless.getOrDefault(id, 0L);
            Long bits = bits(data);
            long seen;
            if (bits != null) {
                // A restless bit is left out, and a value with nothing else set counts as unset.
                seen = bits & ~mask;
                if (seen == 0) continue;
            } else {
                if (mask != 0) continue;
                seen = stable(data);
            }
            hash = hash * 31 + id;
            hash = hash * 31 + seen;
        }
        return hash;
    }

    /**
     * A hash of a value that is the same from one game to the next, which a hash code often
     * is not (an enum's, a registry entry's, an object's identity): the sheets saved on disk
     * are found again by it. Records are hashed through their parts, registry entries by
     * name, anything else by its text.
     */
    private static long stable(@Nullable Object value) {
        if (value == null) return 0;
        if (value instanceof Number || value instanceof Boolean || value instanceof String || value instanceof Character) {
            return value.hashCode();
        }
        if (value instanceof Enum<?> constant) return constant.name().hashCode();
        if (value instanceof Optional<?> optional) return optional.isPresent() ? 31 + stable(optional.get()) : 0;
        if (value instanceof OptionalInt optional) return optional.isPresent() ? 31 + optional.getAsInt() : 0;
        if (value instanceof Holder<?> holder) {
            Optional<?> name = holder.unwrapKey();
            return name.isPresent() ? name.get().toString().hashCode() : stable(holder.value());
        }
        if (value instanceof Record record) {
            try {
                long hash = 7;
                for (RecordComponent part : record.getClass().getRecordComponents()) {
                    hash = hash * 31 + stable(part.getAccessor().invoke(record));
                }
                return hash;
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // Not readable from here: its text then.
            }
        }
        return text(value);
    }

    private static long text(Object value) {
        return IDENTITY.matcher(String.valueOf(value)).replaceAll("").hashCode();
    }

    /**
     * What an item worn or held looks like: the item and its data, but not how worn it is. A
     * helmet in the sun loses durability every few seconds, which would ask for a new sheet
     * each time.
     */
    private static long item(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        long hash = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString().hashCode();
        //? if >=1.20.5 {
        if (stack.has(DataComponents.DAMAGE)) {
            stack = stack.copy();
            stack.remove(DataComponents.DAMAGE);
        }
        return stack.getComponentsPatch().isEmpty() ? hash : hash * 31 + text(stack.getComponentsPatch());
        //?} else {
        /*net.minecraft.nbt.CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains("Damage")) {
            tag = tag.copy();
            tag.remove("Damage");
        }
        return tag == null ? hash : hash * 31 + text(tag);
        *///?}
    }

    /** Ids are only unique along one line of classes: each list is checked for its own class. */
    private static boolean ignored(Entity entity, int id) {
        return listed(IGNORED, id)
                || entity instanceof LivingEntity && listed(IGNORED_LIVING, id)
                || entity instanceof Player && listed(IGNORED_PLAYER, id)
                || entity instanceof AbstractVillager && AbstractVillager.DATA_UNHAPPY_COUNTER.id() == id;
    }

    private static boolean listed(List<EntityDataAccessor<?>> accessors, int id) {
        for (EntityDataAccessor<?> accessor : accessors) {
            if (accessor.id() == id) return true;
        }
        return false;
    }
}
