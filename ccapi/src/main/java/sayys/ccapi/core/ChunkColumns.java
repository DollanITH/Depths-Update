package sayys.ccapi.core;

import sayys.ccapi.api.height.SectionPos;

/** The block columns of a chunk, as 1.12.2 indexes them in its height maps and biome arrays. */
public final class ChunkColumns {
    /** The columns of a chunk. */
    public static final int COUNT = SectionPos.SECTION_SIZE * SectionPos.SECTION_SIZE;

    private ChunkColumns() {}

    /**
     * Returns the index of a column, Z major and X minor.
     *
     * @param localX the column's X inside its chunk
     * @param localZ the column's Z inside its chunk
     * @return the index
     */
    public static int index(int localX, int localZ) {
        return localZ << SectionPos.SECTION_BITS | localX;
    }

    /**
     * Returns the index of the column holding a block.
     *
     * @param blockX the block's X coordinate
     * @param blockZ the block's Z coordinate
     * @return the index
     */
    public static int ofBlock(int blockX, int blockZ) {
        return index(SectionPos.sectionRelative(blockX), SectionPos.sectionRelative(blockZ));
    }
}
