package sayys.ccapi.platform.density;

import net.minecraft.block.material.Material;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkPrimer;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.carver.FluidMarks;
import sayys.ccapi.api.height.SectionPos;
import sayys.ccapi.core.ChunkColumns;
import sayys.ccapi.platform.registry.Registries;

/**
 * The water of each column of a chunk before carving, as the range from its lowest to its highest water block: the
 * ocean water of a column is one run, so the range does not overstate it. The fluid that carving guards mark counts as
 * water too.
 */
record WaterColumns(int[] low, int[] high) {
    /** No water beside a carved block, nor this many blocks above it. */
    static final int SUPPORT_DEPTH = 3;

    /**
     * Reads the water of a chunk and the fluid the carving guards mark in it.
     *
     * @return the water, or {@code null} if the chunk holds none and nothing is marked
     */
    static @Nullable WaterColumns scan(World world, int chunkX, int chunkZ, ChunkPrimer primer, int minY, int maxY) {
        return withMarks(scan(primer, minY, maxY), Registries.CARVING_GUARDS.marks(world, chunkX, chunkZ));
    }

    /**
     * Adds marked fluid to the water of a chunk, each column's range widened to span both.
     *
     * @return the water, or {@code null} if there is none and nothing is marked
     */
    static @Nullable WaterColumns withMarks(@Nullable WaterColumns water, FluidMarks marks) {
        if (marks.isEmpty()) {
            return water;
        }

        int[] low = new int[ChunkColumns.COUNT];
        int[] high = new int[ChunkColumns.COUNT];

        for (int column = 0; column < ChunkColumns.COUNT; column++) {
            low[column] = Math.min(water == null ? Integer.MAX_VALUE : water.low[column], marks.low(column));
            high[column] = Math.max(water == null ? Integer.MIN_VALUE : water.high[column], marks.high(column));
        }

        return new WaterColumns(low, high);
    }

    /**
     * Reads the water of a chunk.
     *
     * @return the water, or {@code null} if the chunk holds none
     */
    static @Nullable WaterColumns scan(ChunkPrimer primer, int minY, int maxY) {
        int[] low = new int[ChunkColumns.COUNT];
        int[] high = new int[ChunkColumns.COUNT];
        boolean any = false;

        for (int x = 0; x < SectionPos.SECTION_SIZE; x++) {
            for (int z = 0; z < SectionPos.SECTION_SIZE; z++) {
                int column = ChunkColumns.index(x, z);
                low[column] = Integer.MAX_VALUE;
                high[column] = Integer.MIN_VALUE;

                for (int y = minY; y <= maxY; y++) {
                    if (primer.getBlockState(x, y, z).getMaterial() == Material.WATER) {
                        low[column] = Math.min(low[column], y);
                        high[column] = y;
                        any = true;
                    }
                }
            }
        }

        return any ? new WaterColumns(low, high) : null;
    }

    /** Whether a block of the chunk held water. */
    boolean contains(int x, int y, int z) {
        int column = ChunkColumns.index(x, z);

        return this.low[column] <= y && y <= this.high[column];
    }

    /** No water beside the block, nor within {@link #SUPPORT_DEPTH} blocks above it, inside the chunk. */
    boolean isSafe(int x, int y, int z) {
        for (int neighbourX = Math.max(x - 1, 0); neighbourX <= Math.min(
            x + 1,
            SectionPos.SECTION_MAX_INDEX
        ); neighbourX++) {
            for (int neighbourZ = Math.max(z - 1, 0); neighbourZ <= Math.min(
                z + 1,
                SectionPos.SECTION_MAX_INDEX
            ); neighbourZ++) {
                int column = ChunkColumns.index(neighbourX, neighbourZ);

                if (this.low[column] <= y + SUPPORT_DEPTH && this.high[column] >= y - 1) {
                    return false;
                }
            }
        }

        return true;
    }
}
