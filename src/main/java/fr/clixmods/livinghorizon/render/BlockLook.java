package fr.clixmods.livinghorizon.render;

import fr.clixmods.livinghorizon.track.BlockMemory;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/** What one remembered block shows as an image: which, and how it was last drawn. */
public final class BlockLook {
    /** Milliseconds a look is kept before a block here is read again: a sign written on. */
    private static final long KEEP = 5000;
    /** A look changing twice within this many milliseconds is a machine at work, whose kind keeps its models. */
    private static final long RESTLESS_WITHIN = 60_000;
    private static final Set<Block> RESTLESS = new HashSet<>();

    private @Nullable BlockPicture picture;
    private boolean asked;
    private long askAgain, changed;

    /** Whether it was an image last frame, the view shown and its live tile, -1 for none. */
    boolean pictured;
    int view = -1, live = -1;

    /** The block's image, null for one that keeps its model; {@code here}: its chunk is held, and it may change. */
    @Nullable BlockPicture picture(BlockMemory.Placed block, ClientLevel level, boolean here) {
        long now = System.currentTimeMillis();
        if (asked && (!here || now < askAgain)) return picture;
        if (RESTLESS.contains(block.state().getBlock())) {
            picture = null;
        } else {
            BlockPicture seen = BlockPicture.of(block, level, here);
            if (picture != null && seen != null && !picture.key().equals(seen.key())) {
                if (changed != 0 && now - changed < RESTLESS_WITHIN) RESTLESS.add(block.state().getBlock());
                changed = now;
            }
            // The same look: the figure it was asked with stays.
            if (picture == null || seen == null || !picture.key().equals(seen.key())) picture = seen;
        }
        asked = true;
        // Each at a moment of its own: those met together are not all read again in one frame.
        askAgain = now + KEEP + (block.pos().hashCode() & 4095);
        return picture;
    }
}
