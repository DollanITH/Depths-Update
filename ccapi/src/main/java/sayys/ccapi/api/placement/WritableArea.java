package sayys.ccapi.api.placement;

import net.minecraft.util.math.BlockPos;

import sayys.ccapi.api.height.SectionPos;

/**
 * The columns a feature may read and write while a chunk is populated: the chunk and its neighbours in +X, +Z and +XZ,
 * less one column at each edge. Reaching outside makes further chunks generate, which Forge reports as cascading
 * worldgen lag.
 *
 * <p>{@link PlacedFeature} drops positions outside the area. Features of your own that reach far from their position
 * should stay inside it too, for example with {@link #distanceToEdge(BlockPos)}.</p>
 *
 * @param minX the lowest block X coordinate
 * @param minZ the lowest block Z coordinate
 * @param maxX the highest block X coordinate
 * @param maxZ the highest block Z coordinate
 */
public record WritableArea(int minX, int minZ, int maxX, int maxZ) {
    public WritableArea {
        if (maxX < minX || maxZ < minZ) {
            throw new IllegalArgumentException("Empty area: " + minX + ", " + minZ + " to " + maxX + ", " + maxZ);
        }
    }

    /**
     * Returns the area safe to change while a chunk is populated: its 2x2 loaded chunks without their outermost
     * columns, since 1.12.2 reads the neighbours of every changed block for observers, which would load the chunk
     * beyond.
     *
     * @param chunkX the populated chunk's X coordinate
     * @param chunkZ the populated chunk's Z coordinate
     */
    public static WritableArea ofPopulation(int chunkX, int chunkZ) {
        return withoutOutermostColumns(chunkX, chunkZ, chunkX + 1, chunkZ + 1);
    }

    /**
     * Returns the area safe to change by the {@linkplain FeatureReach#REGION region features} of a chunk: the 3x3
     * chunks around it without their outermost columns, for the same reason as {@link #ofPopulation}.
     *
     * @param chunkX the decorated chunk's X coordinate
     * @param chunkZ the decorated chunk's Z coordinate
     */
    public static WritableArea ofRegion(int chunkX, int chunkZ) {
        return withoutOutermostColumns(chunkX - 1, chunkZ - 1, chunkX + 1, chunkZ + 1);
    }

    private static WritableArea withoutOutermostColumns(int minChunkX, int minChunkZ, int maxChunkX, int maxChunkZ) {
        return new WritableArea(
            SectionPos.sectionToBlockCoord(minChunkX) + 1,
            SectionPos.sectionToBlockCoord(minChunkZ) + 1,
            SectionPos.sectionToBlockCoord(maxChunkX) + SectionPos.SECTION_MAX_INDEX - 1,
            SectionPos.sectionToBlockCoord(maxChunkZ) + SectionPos.SECTION_MAX_INDEX - 1
        );
    }

    /** Tests whether a position lies in the area, at any height. */
    public boolean contains(BlockPos pos) {
        return pos.getX() >= this.minX && pos.getX() <= this.maxX && pos.getZ() >= this.minZ && pos.getZ() <= this.maxZ;
    }

    /**
     * Returns how many blocks a feature at a position can reach horizontally without leaving the area.
     *
     * @return the distance to the nearest edge, negative outside the area
     */
    public int distanceToEdge(BlockPos pos) {
        return Math.min(
            Math.min(pos.getX() - this.minX, this.maxX - pos.getX()),
            Math.min(pos.getZ() - this.minZ, this.maxZ - pos.getZ())
        );
    }
}
