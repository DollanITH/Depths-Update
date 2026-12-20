package sayys.ccapi.platform.compat;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.Chunk;
import tff.reid.api.BiomeApi;

import sayys.ccapi.core.ChunkColumns;

/**
 * Column biomes of chunks under RoughlyEnoughIDs, through its API. Loaded only when RoughlyEnoughIDs is present.
 */
public final class ReidColumnBiomes {
    private ReidColumnBiomes() {}

    /**
     * Returns the biome id of a column.
     *
     * @param chunk the chunk
     * @param localX the column's X coordinate within the chunk
     * @param localZ the column's Z coordinate within the chunk
     * @return the biome id
     */
    public static int get(Chunk chunk, int localX, int localZ) {
        return BiomeApi.INSTANCE.getBiomeAccessor(chunk)
            .getBiomeId(new BlockPos(ChunkColumns.index(localX, chunk.x), 0, ChunkColumns.index(localZ, chunk.z)));
    }

    /**
     * Sets the biome id of a column.
     *
     * @param chunk the chunk
     * @param localX the column's X coordinate within the chunk
     * @param localZ the column's Z coordinate within the chunk
     * @param id the biome id
     */
    public static void set(Chunk chunk, int localX, int localZ, int id) {
        BiomeApi.INSTANCE.updateBiome(
            chunk,
            new BlockPos(ChunkColumns.index(localX, chunk.x), 0, ChunkColumns.index(localZ, chunk.z)),
            id
        );
    }
}
