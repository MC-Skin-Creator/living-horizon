package fr.clixmods.trailer.shots;

import fr.clixmods.trailer.Director;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundLightUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The light of the chunks round the player. Those of a place just reached may be drawn before
 * their light has come, black with everything on them, for as long as nothing changes there.
 */
final class Daylight {
    private Daylight() {
    }

    /** Sends the light of every chunk round the player again: they are drawn again with it. */
    static void again(String dimension) throws Exception {
        Director.server(server -> {
            ServerLevel level = Cast.level(server, dimension);
            for (ServerPlayer player : level.players()) {
                int reach = server.getPlayerList().getViewDistance() + 1, x = player.getBlockX() >> 4, z = player.getBlockZ() >> 4;
                for (int cx = x - reach; cx <= x + reach; cx++) {
                    for (int cz = z - reach; cz <= z + reach; cz++) {
                        if (!level.getChunkSource().hasChunk(cx, cz)) continue;
                        player.connection.send(new ClientboundLightUpdatePacket(new ChunkPos(cx, cz), level.getLightEngine(), null, null));
                    }
                }
            }
            return null;
        });
    }

    /** How many of the chunks this client holds have no daylight on their surface. */
    static int dark(Minecraft minecraft) {
        var level = minecraft.level;
        if (!level.dimensionType().hasSkyLight()) return 0;
        int reach = minecraft.options.renderDistance().get() + 1, dark = 0;
        int x = minecraft.player.getBlockX() >> 4, z = minecraft.player.getBlockZ() >> 4;
        for (int cx = x - reach; cx <= x + reach; cx++) {
            for (int cz = z - reach; cz <= z + reach; cz++) {
                if (level.getChunkSource().getChunk(cx, cz, ChunkStatus.FULL, false) == null) continue;
                int bx = (cx << 4) + 8, bz = (cz << 4) + 8;
                BlockPos open = new BlockPos(bx, level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz), bz);
                if (level.getBrightness(LightLayer.SKY, open) < 15) dark++;
            }
        }
        return dark;
    }
}
