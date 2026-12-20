package sayys.ccapi.core;

import java.util.Random;

import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.height.DepthFill;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.api.underground.UndergroundSettings;

/**
 * Completes a chunk of a generator that only fills {@code 0..255} below {@code y = 0}: every column with terrain near
 * {@code y = 0} gets its base block down to a bedrock floor at the bottom of the world. Works on the generator's
 * buffer before its carvers run as well as on the finished chunk, with the same result for the same blocks.
 */
public final class DeepFillColumns {
    /** The most layers a bedrock floor has: one section. */
    private static final int MAX_FLOOR_LAYERS = SectionPos.SECTION_SIZE;

    private DeepFillColumns() {}

    /**
     * The blocks of one chunk.
     *
     * @param <T> the block type
     */
    public interface Blocks<T> {
        /**
         * Returns the block at a position of the chunk.
         *
         * @param x the X coordinate inside the chunk
         * @param y the Y coordinate
         * @param z the Z coordinate inside the chunk
         * @return the block, air where there is none
         */
        T get(int x, int y, int z);

        /**
         * Sets the block at a position of the chunk.
         *
         * @param x the X coordinate inside the chunk
         * @param y the Y coordinate
         * @param z the Z coordinate inside the chunk
         * @param block the block
         */
        void set(int x, int y, int z, T block);

        /**
         * Tests whether a block is air.
         *
         * @param block the block
         * @return {@code true} for air
         */
        boolean isAir(T block);

        /**
         * Tests whether a block is bedrock.
         *
         * @param block the block
         * @return {@code true} for bedrock
         */
        boolean isBedrock(T block);

        /**
         * Tests whether a block is solid.
         *
         * @param block the block
         * @return {@code true} for a solid block
         */
        boolean isSolid(T block);
    }

    /**
     * Returns the seed of the bedrock pattern of a chunk.
     *
     * @param chunkX the chunk X coordinate
     * @param chunkZ the chunk Z coordinate
     * @return the seed
     */
    public static long seed(int chunkX, int chunkZ) {
        return ChunkSeeds.mix(chunkX, chunkZ);
    }

    /**
     * Fills a chunk below {@code y = 0}. Columns that are empty near {@code y = 0}, as in void or sky worlds, are left
     * alone. Unless the generator's floor is kept, bedrock in the lowest layers above {@code y = 0}, the floor of the
     * generator, becomes the column's base block, so that the floor lies only at the bottom of the world.
     *
     * @param blocks the blocks of the chunk
     * @param chunkX the chunk X coordinate
     * @param chunkZ the chunk Z coordinate
     * @param minY the bottom of the world
     * @param topY the top of the world, exclusive
     * @param floor the bedrock floor
     * @param keepGeneratorFloor whether bedrock the generator placed above {@code y = 0} stays
     * @param bedrock the bedrock block
     * @param filler the block to fill with, or {@code null} for each column's base block
     * @param stone the base block of columns without a solid block
     * @param <T> the block type
     */
    public static <T> void fill(
        Blocks<T> blocks,
        int chunkX,
        int chunkZ,
        int minY,
        int topY,
        UndergroundSettings.BedrockFloor floor,
        boolean keepGeneratorFloor,
        T bedrock,
        @Nullable T filler,
        T stone
    ) {
        Random rand = new Random(seed(chunkX, chunkZ));

        for (int x = 0; x < SectionPos.SECTION_SIZE; x++) {
            for (int z = 0; z < SectionPos.SECTION_SIZE; z++) {
                int columnX = x;
                int columnZ = z;

                if (!DepthFill.columnHasTerrain(y -> !blocks.isAir(blocks.get(columnX, y, columnZ)))) {
                    continue;
                }

                T base = filler != null ? filler : columnBase(blocks, x, z, topY, stone);

                for (int y = 0; y < DeepFill.BEDROCK_LAYERS && !keepGeneratorFloor; y++) {
                    if (blocks.isBedrock(blocks.get(x, y, z))) {
                        blocks.set(x, y, z, base);
                    }
                }

                for (int y = minY; y < 0; y++) {
                    blocks.set(x, y, z, DeepFill.floorAt(y, minY, rand, floor, rand, bedrock, base));
                }
            }
        }
    }

    /**
     * Places a bedrock floor at the bottom of a chunk, in every column that has a block at the bottom of the world.
     *
     * @param blocks the blocks of the chunk
     * @param chunkX the chunk X coordinate
     * @param chunkZ the chunk Z coordinate
     * @param minY the bottom of the world
     * @param floor the bedrock floor
     * @param bedrock the bedrock block
     * @param <T> the block type
     */
    public static <T> void placeFloor(
        Blocks<T> blocks,
        int chunkX,
        int chunkZ,
        int minY,
        UndergroundSettings.BedrockFloor floor,
        T bedrock
    ) {
        Random rand = new Random(seed(chunkX, chunkZ));

        for (int x = 0; x < SectionPos.SECTION_SIZE; x++) {
            for (int z = 0; z < SectionPos.SECTION_SIZE; z++) {
                if (blocks.isAir(blocks.get(x, minY, z))) {
                    continue;
                }

                for (int y = minY; y < minY + MAX_FLOOR_LAYERS; y++) {
                    if (DeepFill.floorAt(y, minY, rand, floor, rand, bedrock, null) == bedrock) {
                        blocks.set(x, y, z, bedrock);
                    }
                }
            }
        }
    }

    /** First solid block above the bedrock floor, the material the column's generator builds with; stone if none. */
    private static <T> T columnBase(Blocks<T> blocks, int x, int z, int topY, T stone) {
        for (int y = 0; y < topY; y++) {
            T block = blocks.get(x, y, z);

            if (!blocks.isBedrock(block) && blocks.isSolid(block)) {
                return block;
            }
        }

        return stone;
    }
}
