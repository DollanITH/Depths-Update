package sayys.ccapi.platform.biome;

import net.minecraft.init.Biomes;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.fml.common.Loader;

import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.core.ChunkColumns;
import sayys.ccapi.platform.compat.ReidColumnBiomes;

/**
 * Reads and writes the 2D biomes of chunk columns, wherever the chunk stores them: in vanilla's
 * {@code byte[256]}, or in the integer biomes of RoughlyEnoughIDs, which leaves the byte array a dummy.
 */
public final class ColumnBiomes {
    private static final String REID = "jeid";

    private static volatile Boolean reid;

    private ColumnBiomes() {}

    /**
     * Returns the 2D biome of a column.
     *
     * @param chunk the chunk
     * @param localX the column's X coordinate within the chunk
     * @param localZ the column's Z coordinate within the chunk
     * @return the biome, plains for unknown ids
     */
    public static Biome get(Chunk chunk, int localX, int localZ) {
        int id = isReid()
            ? ReidColumnBiomes.get(chunk, localX, localZ)
            : chunk.getBiomeArray()[ChunkColumns.index(localX, localZ)] & 0xFF;

        return Biome.getBiome(id, Biomes.PLAINS);
    }

    /**
     * Returns the 2D biomes of all columns of a chunk.
     *
     * @param chunk the chunk
     * @return the biomes, indexed {@code z << 4 | x}
     */
    public static Biome[] getAll(Chunk chunk) {
        Biome[] biomes = new Biome[ChunkColumns.COUNT];

        for (int z = 0; z < SectionPos.SECTION_SIZE; z++) {
            for (int x = 0; x < SectionPos.SECTION_SIZE; x++) {
                biomes[ChunkColumns.index(x, z)] = get(chunk, x, z);
            }
        }

        return biomes;
    }

    /**
     * Sets the 2D biome of a column.
     *
     * @param chunk the chunk
     * @param localX the column's X coordinate within the chunk
     * @param localZ the column's Z coordinate within the chunk
     * @param biome the biome
     */
    public static void set(Chunk chunk, int localX, int localZ, Biome biome) {
        int id = Biome.getIdForBiome(biome);

        if (isReid()) {
            ReidColumnBiomes.set(chunk, localX, localZ, id);
        } else {
            chunk.getBiomeArray()[ChunkColumns.index(localX, localZ)] = (byte) (id & 0xFF);
        }
    }

    private static boolean isReid() {
        Boolean present = reid;

        if (present == null) {
            present = Loader.isModLoaded(REID);
            reid = present;
        }

        return present;
    }
}
