package fr.clixmods.livinghorizon.ambient;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Where the mod's bats may fly: blocks with nothing in them to bump into, and no water.
 *
 * <p>A bat crosses a block in three ticks or more, and a block is read only as it enters one: most
 * ticks read nothing. A chunk this client does not hold reads as air, as the game gives it.
 */
final class BatAir {
    /** A bat's height, a little under the game's 0.9 so that one hanging fits under its ceiling. */
    static final double TALL = 0.85;

    /** Whether one block is open to a bat. */
    @FunctionalInterface
    interface Blocks {
        boolean open(int x, int y, int z);
    }

    private final Blocks blocks;

    BatAir(Blocks blocks) {
        this.blocks = blocks;
    }

    BatAir(ClientLevel level) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        this.blocks = (x, y, z) -> {
            BlockState block = level.getBlockState(at.set(x, y, z));
            return block.isAir() || block.getFluidState().isEmpty() && block.getCollisionShape(level, at).isEmpty();
        };
    }

    /** Whether a bat fits with its feet there. */
    boolean open(double x, double y, double z) {
        int bx = Mth.floor(x), by = Mth.floor(y), bz = Mth.floor(z), head = Mth.floor(y + TALL);
        return blocks.open(bx, by, bz) && (head == by || blocks.open(bx, head, bz));
    }

    /** Whether a bat at the first place, which is open, may go to the second: nothing is read within the same blocks. */
    boolean leads(double x, double y, double z, double toX, double toY, double toZ) {
        return Mth.floor(x) == Mth.floor(toX) && Mth.floor(z) == Mth.floor(toZ) && Mth.floor(y) == Mth.floor(toY)
                && Mth.floor(y + TALL) == Mth.floor(toY + TALL) || open(toX, toY, toZ);
    }

    /**
     * Turns bat {@code i} back from what its next step would take it into: off a wall sideways, off
     * water or a ceiling up or down. In a corner it goes back the way it came, or stays for a tick.
     */
    void turn(double x, double y, double z, double[] vx, double[] vy, double[] vz, int i) {
        double dx = vx[i], dy = vy[i], dz = vz[i];
        if (leads(x, y, z, x + dx, y + dy, z + dz)) return;
        if (!leads(x, y, z, x + dx, y, z)) vx[i] = -dx;
        if (!leads(x, y, z, x, y + dy, z)) vy[i] = -dy;
        if (!leads(x, y, z, x, y, z + dz)) vz[i] = -dz;
        if (leads(x, y, z, x + vx[i], y + vy[i], z + vz[i])) return;
        boolean back = leads(x, y, z, x - dx, y - dy, z - dz);
        vx[i] = back ? -dx : 0;
        vy[i] = back ? -dy : 0;
        vz[i] = back ? -dz : 0;
    }
}
