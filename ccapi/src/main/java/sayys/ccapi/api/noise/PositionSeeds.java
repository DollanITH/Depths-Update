package sayys.ccapi.api.noise;

/** Modern vanilla's {@code Mth#getSeed}: block coordinates mixed into a seed. */
final class PositionSeeds {
    private static final int X_MULTIPLIER = 3129871;
    private static final long Z_MULTIPLIER = 116129781L;
    private static final long SQUARE_MULTIPLIER = 42317861L;
    private static final long LINEAR_MULTIPLIER = 11L;
    private static final int DISCARDED_LOW_BITS = 16;

    private PositionSeeds() {}

    static long of(int x, int y, int z) {
        long seed = (long) (x * X_MULTIPLIER) ^ (long) z * Z_MULTIPLIER ^ (long) y;
        seed = seed * seed * SQUARE_MULTIPLIER + seed * LINEAR_MULTIPLIER;

        return seed >> DISCARDED_LOW_BITS;
    }
}
