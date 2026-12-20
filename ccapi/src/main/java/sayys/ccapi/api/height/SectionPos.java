package sayys.ccapi.api.height;

/**
 * Conversions between block and section coordinates, as in modern vanilla's {@code SectionPos}.
 */
public final class SectionPos {
    /** The bits of a block coordinate inside its section. */
    public static final int SECTION_BITS = 4;

    /** The blocks of a section along each axis. */
    public static final int SECTION_SIZE = 1 << SECTION_BITS;

    /** The mask of a block coordinate's position inside its section. */
    public static final int SECTION_MASK = SECTION_SIZE - 1;

    /** Half the size of a section: the offset of its middle block. */
    public static final int SECTION_HALF_SIZE = SECTION_SIZE / 2;

    /** The highest position inside a section. */
    public static final int SECTION_MAX_INDEX = SECTION_SIZE - 1;

    /** The blocks of a section. */
    public static final int SECTION_BLOCK_COUNT = SECTION_SIZE * SECTION_SIZE * SECTION_SIZE;

    private SectionPos() {}

    /**
     * Returns the section coordinate holding a block coordinate.
     *
     * @return the section coordinate, rounded towards negative infinity
     */
    public static int blockToSectionCoord(int blockCoord) {
        return blockCoord >> SECTION_BITS;
    }

    /** Returns the lowest block coordinate of a section. */
    public static int sectionToBlockCoord(int sectionCoord) {
        return sectionCoord << SECTION_BITS;
    }

    /**
     * Returns the position of a block coordinate inside its section.
     *
     * @return the relative coordinate, {@code 0..15}
     */
    public static int sectionRelative(int blockCoord) {
        return blockCoord & SECTION_MASK;
    }
}
