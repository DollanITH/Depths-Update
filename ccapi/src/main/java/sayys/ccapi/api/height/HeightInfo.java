package sayys.ccapi.api.height;

/**
 * The height of a dimension, as modern vanilla's {@code LevelHeightAccessor}: {@link #minY()} and {@link #maxY()} are
 * both inclusive. 1.12.2's {@code World#getHeight()} is {@code maxY() + 1}.
 */
public interface HeightInfo {
    /** Lowest block Y coordinate, inclusive. Vanilla: 0, modern Overworld: -64. */
    int minY();

    /** Number of blocks from {@link #minY()} to {@link #maxY()}. Vanilla: 256, modern Overworld: 384. */
    int height();

    /** Highest block Y coordinate, inclusive. Vanilla: 255, modern Overworld: 319. */
    default int maxY() {
        return minY() + height() - 1;
    }

    /**
     * First Y above the world, exclusive: {@code maxY() + 1}, what 1.12.2's {@code World#getHeight()} reports. Use it
     * where code loops {@code y < 256}.
     */
    default int topY() {
        return minY() + height();
    }

    /**
     * Clamps a Y coordinate into the world, from {@link #minY()} to {@link #maxY()}.
     *
     * @return the nearest Y inside the world
     */
    default int clamp(int y) {
        return Math.max(minY(), Math.min(maxY(), y));
    }

    /**
     * Logical height in blocks, counted from {@link #minY()}: the range portals and random teleports
     * stay within. Vanilla Nether: 128, otherwise usually {@link #height()}.
     *
     * @return the number of blocks
     */
    default int logicalHeight() {
        return height();
    }

    /** Y level at which entities start taking void damage. Default: -128. */
    int voidDamageLevel();

    /** Whether this dimension extends beyond vanilla [0, 256). */
    boolean isExtended();

    /**
     * Whether a block Y coordinate lies between {@link #minY()} and {@link #maxY()}, inclusive.
     *
     * @param y the block Y coordinate
     */
    boolean isInBounds(int y);

    /**
     * Index of the section holding a block Y in {@code Chunk#getBlockStorageArray()} and
     * {@code Chunk#getEntityLists()}. Use it instead of {@code y >> 4}, which is right only in vanilla dimensions.
     *
     * @param y the block Y coordinate
     * @return the index, or -1 outside the build bounds
     */
    default int sectionIndex(int y) {
        return isInBounds(y) ? y >> 4 : -1;
    }

    /**
     * Section Y (block Y divided by 16) held at an index of {@code Chunk#getBlockStorageArray()}, the
     * inverse of {@link #sectionIndex(int)}.
     *
     * @param index the array index
     * @return the section Y, or {@link Integer#MIN_VALUE} for an invalid index
     */
    default int sectionYAt(int index) {
        return index >= 0 && index < height() >> 4 ? index : Integer.MIN_VALUE;
    }
}
