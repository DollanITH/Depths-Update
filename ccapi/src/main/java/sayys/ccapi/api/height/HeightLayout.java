package sayys.ccapi.api.height;

/**
 * The part of a dimension's height settings that decides how chunks are stored. It locks into the world save once used,
 * unlike the sea, lava and void levels.
 *
 * <p>{@link #maxY()} is the highest block, inclusive; 1.12.2's {@code World#getHeight()} is {@code maxY() + 1}.</p>
 *
 * @param minY the lowest block Y coordinate, a multiple of 16
 * @param height the number of blocks from {@code minY} up, a multiple of 16
 * @param logicalHeight the logical height in blocks counted from {@code minY}, which limits portal
 *     placement and random teleports like {@code logical_height} in modern vanilla
 */
public record HeightLayout(int minY, int height, int logicalHeight) {
    /** Vanilla 1.12.2 layout of the Overworld and the End: blocks 0 to 255. */
    public static final HeightLayout VANILLA = new HeightLayout(0, 256, 256);

    /** Vanilla 1.12.2 layout of the Nether: blocks 0 to 255, logical top below 128. */
    public static final HeightLayout VANILLA_NETHER = new HeightLayout(0, 256, 128);

    /** Modern Overworld layout: blocks -64 to 319. */
    public static final HeightLayout MODERN_OVERWORLD = new HeightLayout(-64, 384, 384);

    /**
     * Validates the layout.
     *
     * @throws IllegalArgumentException if any constraint is violated
     */
    public HeightLayout {
        if (minY % SectionPos.SECTION_SIZE != 0) {
            throw new IllegalArgumentException("minY must be a multiple of 16, got " + minY);
        }

        if (height <= 0 || height % SectionPos.SECTION_SIZE != 0) {
            throw new IllegalArgumentException("height must be a positive multiple of 16, got " + height);
        }

        if (logicalHeight < 0 || logicalHeight > height) {
            throw new IllegalArgumentException(
                "logical height must be within [0, " + height + "], got " + logicalHeight
            );
        }
    }

    /**
     * Creates a layout whose logical height is its whole height.
     *
     * @param minY the lowest block Y coordinate
     * @param height the number of blocks from {@code minY} up
     */
    public static HeightLayout of(int minY, int height) {
        return new HeightLayout(minY, height, height);
    }

    /** Highest block Y coordinate, inclusive: {@code minY + height - 1}. */
    public int maxY() {
        return this.minY + this.height - 1;
    }

    /**
     * Tests whether every block of another layout lies within this one.
     *
     * @return {@code true} if this layout contains {@code other}
     */
    public boolean covers(HeightLayout other) {
        return this.minY <= other.minY && this.maxY() >= other.maxY();
    }
}
