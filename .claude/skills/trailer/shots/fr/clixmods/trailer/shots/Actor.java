package fr.clixmods.trailer.shots;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import fr.clixmods.trailer.Director;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.TagValueInput;

import java.util.ArrayList;
import java.util.List;

/**
 * A player close to the camera, played on this client alone: they stand or walk where the shot has
 * them, a spyglass raised or a horse under them. Those far away are the mod's ({@link Online}).
 */
final class Actor extends RemotePlayer {
    private final Path3 path;
    private final double speed, from, start, pitch, turn, raise;
    private final Mount mount;
    private int ticks;

    private Actor(ClientLevel level, JsonObject json, double start, int who) {
        super(level, new GameProfile(Online.id(json.get("skin").getAsInt(), 100 + who), json.get("name").getAsString()));
        this.start = start;
        path = new Path3(json.getAsJsonArray("path"));
        speed = json.get("speed").getAsDouble();
        from = json.has("from") ? json.get("from").getAsDouble() : 0;
        pitch = json.has("pitch") ? json.get("pitch").getAsDouble() : 0;
        turn = json.has("turn") ? json.get("turn").getAsDouble() : 0;
        raise = json.has("raise") ? json.get("raise").getAsDouble() : Double.POSITIVE_INFINITY;
        if (json.has("gear")) {
            json.getAsJsonObject("gear").entrySet().forEach(e -> setItemSlot(EquipmentSlot.byName(e.getKey()),
                    new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(e.getValue().getAsString())))));
        }
        // Every layer of the skin: the hat, the jacket, the sleeves.
        getEntityData().set(DATA_PLAYER_MODE_CUSTOMISATION, (byte) 0x7f);
        mount = json.has("mount") ? new Mount(level, path, speed, from, new double[]{0, 0}, start, json.getAsJsonObject("mount"), 0) : null;
        if (mount != null) {
            mount.setTamed(true);
            mount.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
        }
    }

    /** The game's thread. */
    static List<Actor> enter(ClientLevel level, List<JsonObject> actors, double start) {
        List<Actor> entered = new ArrayList<>();
        for (int i = 0; i < actors.size(); i++) {
            Actor actor = new Actor(level, actors.get(i), start, i);
            actor.setId(-770000 - i);
            actor.begin();
            level.addEntity(actor);
            if (actor.mount != null) {
                actor.mount.setId(-771000 - i);
                level.addEntity(actor.mount);
                actor.startRiding(actor.mount, true, false);
            }
            entered.add(actor);
        }
        return entered;
    }

    /** As the take begins: they have been there for however long its first picture took to come, on their way already. */
    void begin() {
        ticks = 0;
        place();
        setOldPosAndRot();
        yBodyRotO = yBodyRot;
        yHeadRotO = yHeadRot;
        if (mount != null) mount.begin();
    }

    static void leave(List<Actor> actors) throws Exception {
        Director.client(minecraft -> {
            for (Actor actor : actors) {
                actor.stopRiding();
                if (actor.mount != null) minecraft.level.removeEntity(actor.mount.getId(), RemovalReason.DISCARDED);
                minecraft.level.removeEntity(actor.getId(), RemovalReason.DISCARDED);
            }
            return null;
        });
    }

    /** Whatever the entity distance: a take without the game's own mobs still has them. */
    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }

    private double[] now() {
        double[] p = path.at(from + speed * (start + ticks / 20.0));
        if (Double.isNaN(p[1])) p[1] = height(level(), p[0], p[2], Math.toRadians(p[3]), speed);
        return p;
    }

    private static double height(Level level, double x, double z, double yaw, double speed) {
        if (speed == 0) return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
        double sum = 0;
        for (int k = -3; k <= 3; k++) {
            sum += level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x - Math.sin(yaw) * k * 0.5), (int) Math.floor(z + Math.cos(yaw) * k * 0.5));
        }
        return sum / 7;
    }

    private void place() {
        double[] p = now();
        float yaw = (float) (p[3] + turn);
        if (mount == null) setPos(p[0], p[1], p[2]);
        setYRot(yaw);
        setXRot((float) pitch);
        setYHeadRot(yaw);
        setYBodyRot((float) p[3]);
    }

    @Override
    public void tick() {
        ticks++;
        place();
        if (start + ticks / 20.0 >= raise && !isUsingItem()) {
            setLivingEntityFlag(1, true);
            startUsingItem(InteractionHand.MAIN_HAND);
            // The arm is up from one frame to the next: the pack would leave the spyglass where it was for one.
            Director.unsettled();
        }
        super.tick();
        place();
    }

    /**
     * A horse near the camera, of this client alone too, on a way of its own: under a rider, or running
     * with the others. {@code slot}: blocks behind the first, and to its right.
     */
    static final class Mount extends Horse {
        private final Path3 path;
        private final double speed, from, start;
        private final double[] slot;
        private int ticks;

        Mount(ClientLevel level, Path3 path, double speed, double from, double[] slot, double start, JsonObject json, int which) {
            super(EntityTypes.HORSE, level);
            this.path = path;
            this.speed = speed;
            this.from = from;
            this.slot = slot;
            this.start = start;
            CompoundTag tag = new CompoundTag();
            JsonArray coats = json.has("coats") ? json.getAsJsonArray("coats") : null;
            tag.putInt("Variant", coats == null ? 0 : coats.get(which % coats.size()).getAsInt());
            load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
            begin();
            // Not all on the same foot.
            tickCount = which * 7;
            for (int i = 0; i < which * 3; i++) walkAnimation.update(1, 0.4f, 1);
        }

        void begin() {
            ticks = 0;
            at();
            setOldPosAndRot();
            yBodyRotO = yBodyRot;
            yHeadRotO = yHeadRot;
        }

        private void at() {
            double s = from + speed * (start + ticks / 20.0) - slot[0];
            double[] p = path.at(s);
            double yaw = Math.toRadians(p[3]);
            double x = p[0] - Math.cos(yaw) * slot[1], z = p[2] - Math.sin(yaw) * slot[1];
            setPos(x, Double.isNaN(p[1]) ? height(level(), x, z, yaw, speed) : p[1], z);
            setYRot((float) p[3]);
            setYBodyRot((float) p[3]);
            setYHeadRot((float) p[3]);
        }

        @Override
        public void tick() {
            ticks++;
            at();
            super.tick();
            at();
        }
    }

    /** The horses of a group, near the camera; the game's thread. */
    static List<Mount> herd(ClientLevel level, JsonObject json, double start) {
        List<Mount> horses = new ArrayList<>();
        JsonArray slots = json.getAsJsonArray("slots");
        for (int i = 0; i < slots.size(); i++) {
            Mount horse = new Mount(level, new Path3(json.getAsJsonArray("path")), json.get("speed").getAsDouble(),
                    json.has("from") ? json.get("from").getAsDouble() : 0, Cast.numbers(slots.get(i).getAsJsonArray()), start, json, i);
            horse.setId(-772000 - i);
            level.addEntity(horse);
            horses.add(horse);
        }
        return horses;
    }

    static void gone(List<Mount> horses) throws Exception {
        Director.client(minecraft -> {
            for (Mount horse : horses) minecraft.level.removeEntity(horse.getId(), RemovalReason.DISCARDED);
            return null;
        });
    }
}
