package sayys.ccapi.api.height;

/**
 * Conversions to and from quart coordinates, as in modern vanilla's {@code QuartPos}. A quart is a cell
 * of 4 blocks along each axis, the resolution at which modern vanilla stores biomes.
 */
public final class QuartPos {
    /** Number of quarts along each axis of a section. */
    public static final int SECTION_SIZE = 4;

    private QuartPos() {}

    /**
     * Returns the quart coordinate holding a block coordinate.
     *
     * @return the quart coordinate, rounded towards negative infinity
     */
    public static int fromBlock(int blockCoord) {
        return blockCoord >> 2;
    }

    /** Returns the lowest block coordinate of a quart. */
    public static int toBlock(int quartCoord) {
        return quartCoord << 2;
    }

    /** Returns the lowest quart coordinate of a section. */
    public static int fromSection(int sectionCoord) {
        return sectionCoord << 2;
    }

    /**
     * Returns the section coordinate holding a quart coordinate.
     *
     * @return the section coordinate, rounded towards negative infinity
     */
    public static int toSection(int quartCoord) {
        return quartCoord >> 2;
    }
}
