package fr.clixmods.livinghorizon.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import fr.clixmods.livinghorizon.render.impostor.ImpostorAtlas;
import fr.clixmods.livinghorizon.render.impostor.ImpostorKey;
import fr.clixmods.livinghorizon.render.impostor.StandingFigure;
import fr.clixmods.livinghorizon.track.BlockMemory;
import fr.clixmods.livinghorizon.track.MobKinds;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.AbstractSkullBlock;
import net.minecraft.world.level.block.BannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.time.Month;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The simplified image of a block drawn as an entity: one per look, a red banner of three
 * patterns, a chest's left half, whichever way it faces. Drawn by the game's own renderer from a
 * block entity made for it, so that a chest open or a bell ringing as it is baked is pictured at rest.
 *
 * @param base blocks from the bottom of its block to its origin: a banner on a wall hangs below it
 */
public record BlockPicture(ImpostorKey key, BlockEntity entity, float yaw, double base, double height) implements StandingFigure {
    /** Looks of one block that get images; one of more looks (a museum of banners) keeps its model past them. */
    static final int MOST_LOOKS = 64;

    /** What the game saves of its own blocks and never draws. */
    private static final List<String> UNSEEN = List.of("Items", "item", "Lock", "lock", "CustomName", "custom_name", "LootTable",
            "LootTableSeed", "loot_table", "loot_table_seed", "Target", "note_block_sound", "components", "is_waxed");
    /** What it saves of any block to find it again. */
    private static final List<String> PLACE = List.of("x", "y", "z", "id", "keepPacked");

    /** What a state says that its image does not show, or shows by turning. */
    private static final List<Property<?>> TURNS = List.of(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.ROTATION_16,
            BlockStateProperties.WATERLOGGED, BlockStateProperties.POWERED);

    /** Chests are presents for three days, chosen as the game starts: images of their own, or they would be kept all year. */
    private static final boolean CHRISTMAS = christmas(LocalDate.now());

    private static final Map<Block, Set<ImpostorKey>> LOOKS = new HashMap<>();
    private static final Map<Block, String> TYPES = new HashMap<>();

    static boolean christmas(LocalDate day) {
        return day.getMonth() == Month.DECEMBER && day.getDayOfMonth() >= 24 && day.getDayOfMonth() <= 26;
    }

    /** The image of a block, null for one that keeps its model. */
    static @Nullable BlockPicture of(BlockMemory.Placed block, ClientLevel level, boolean changing) {
        BlockState state = block.state();
        // One image a player, none shared, and their skin comes later: a head is two boxes.
        if (state.getBlock() instanceof AbstractSkullBlock skull && skull.getType() == SkullBlock.Types.PLAYER) return null;
        CompoundTag data = block.data(changing);
        if (data == null) return null;
        Identifier id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        // Another mod's renderer may not turn its block with its state: a look for each way it faces.
        boolean vanilla = id.getNamespace().equals("minecraft");
        String type = TYPES.computeIfAbsent(state.getBlock(), each -> MobKinds.BLOCK + id);
        ImpostorKey key = new ImpostorKey(type, look((vanilla ? unturned(state) : state).toString(), data, vanilla, CHRISTMAS));
        Set<ImpostorKey> looks = LOOKS.computeIfAbsent(state.getBlock(), each -> new HashSet<>());
        if (!looks.contains(key) && looks.size() >= MOST_LOOKS) return null;
        looks.add(key);
        BlockEntity entity = block.copy(level);
        if (entity == null) return null;
        boolean hung = state.getBlock() instanceof WallBannerBlock;
        return new BlockPicture(key, entity, vanilla ? yaw(state) : 0f, hung ? -1 : 0,
                hung || state.getBlock() instanceof BannerBlock ? 2 : 1);
    }

    /** What a block looks like, the same from one game to the next: its state and what is saved of it, less what never shows. */
    static long look(String state, CompoundTag data, boolean vanilla, boolean christmas) {
        CompoundTag seen = data.copy();
        PLACE.forEach(seen::remove);
        if (vanilla) UNSEEN.forEach(seen::remove);
        // The text of a tag has its names in order.
        String text = state + seen + (christmas ? "christmas" : "");
        long hash = 7;
        for (int i = 0; i < text.length(); i++) hash = hash * 31 + text.charAt(i);
        return hash;
    }

    /** The state facing the default way, dry. */
    static BlockState unturned(BlockState state) {
        BlockState still = state.getBlock().defaultBlockState();
        for (Property<?> property : TURNS) state = like(state, still, property);
        return state;
    }

    private static <T extends Comparable<T>> BlockState like(BlockState state, BlockState other,
                                                             Property<T> property) {
        return state.hasProperty(property) ? state.setValue(property, other.getValue(property)) : state;
    }

    /** The way a block of the game's faces, in degrees that grow as its renderer turns it. */
    static float yaw(BlockState state) {
        if (state.hasProperty(BlockStateProperties.ROTATION_16)) return state.getValue(BlockStateProperties.ROTATION_16) * 22.5f;
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return state.getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot();
        }
        return 0f;
    }

    @Override
    public double width() {
        return 1;
    }

    @Override
    public void draw(PoseStack pose, Sink sink, float facing) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(yaw - facing));
        pose.translate(-0.5, -base, -0.5);
        boolean drawn = BlockFigures.drawStill(entity, pose, sink);
        pose.popPose();
        if (!drawn) throw new ImpostorAtlas.LeftOut();
    }
}
