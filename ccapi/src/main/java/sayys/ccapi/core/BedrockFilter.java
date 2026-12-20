package sayys.ccapi.core;

/**
 * Drops the bedrock a vanilla generator writes into its {@code ChunkPrimer} while a chunk generates, so that Caves &
 * Cliffs API can place its own floor or ceiling instead: the floor at {@code y = 0..4} and the Nether's ceiling at
 * {@code y = 123..127}. The filter applies to the generating thread only.
 */
public final class BedrockFilter {
    /** Highest Y of vanilla's bedrock floor. */
    public static final int FLOOR_TOP = 4;
    /** Lowest Y of the Nether's bedrock ceiling. */
    public static final int CEILING_BOTTOM = 123;
    /** Highest Y of the Nether's bedrock ceiling. */
    public static final int CEILING_TOP = 127;

    private static final ThreadLocal<int[]> STATE = ThreadLocal.withInitial(() -> new int[2]);

    private BedrockFilter() {}

    /**
     * Starts filtering.
     *
     * @param floor whether to drop vanilla's floor
     * @param ceiling whether to drop the Nether's ceiling
     */
    public static void begin(boolean floor, boolean ceiling) {
        int[] state = STATE.get();
        state[0] = floor ? 1 : 0;
        state[1] = ceiling ? 1 : 0;
    }

    /** Starts filtering vanilla's floor. */
    public static void begin() {
        begin(true, false);
    }

    /** Stops filtering. */
    public static void end() {
        begin(false, false);
    }

    /**
     * Pauses filtering while Caves & Cliffs API places its own bedrock.
     *
     * @return the state to give {@link #resume(long)}
     */
    public static long suspend() {
        int[] state = STATE.get();
        long saved = (long) state[0] << 1 | state[1];
        end();

        return saved;
    }

    /**
     * Resumes filtering after {@link #suspend()}.
     *
     * @param saved the state {@code suspend} returned
     */
    public static void resume(long saved) {
        begin((saved & 2) != 0, (saved & 1) != 0);
    }

    /**
     * Tests whether filtering is on at all.
     *
     * @return {@code true} if a floor or ceiling is filtered
     */
    public static boolean active() {
        int[] state = STATE.get();

        return state[0] != 0 || state[1] != 0;
    }

    /**
     * Tests whether bedrock written at a height is dropped.
     *
     * @param y the Y coordinate
     * @return {@code true} if the filter drops it
     */
    public static boolean filters(int y) {
        int[] state = STATE.get();

        return state[0] != 0 && y >= 0 && y <= FLOOR_TOP || state[1] != 0 && y >= CEILING_BOTTOM && y <= CEILING_TOP;
    }
}
