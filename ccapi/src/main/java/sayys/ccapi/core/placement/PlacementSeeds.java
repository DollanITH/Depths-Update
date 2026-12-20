package sayys.ccapi.core.placement;

import java.util.Random;

/**
 * Seeds of feature placement, after modern vanilla's {@code WorldgenRandom#setDecorationSeed} and
 * {@code #setFeatureSeed}: one seed per chunk, and from it one per feature, so that features do not share
 * randomness.
 */
public final class PlacementSeeds {
    private static final long STEP_STRIDE = 10_000L;

    private PlacementSeeds() {}

    /**
     * Returns the decoration seed of a chunk.
     *
     * @param worldSeed the world seed
     * @param blockX the lowest block X coordinate of the chunk
     * @param blockZ the lowest block Z coordinate of the chunk
     * @return the seed
     */
    public static long decorationSeed(long worldSeed, int blockX, int blockZ) {
        Random random = new Random(worldSeed);
        long xScale = random.nextLong() | 1L;
        long zScale = random.nextLong() | 1L;

        return blockX * xScale + blockZ * zScale ^ worldSeed;
    }

    /**
     * Returns the seed of a feature in a chunk.
     *
     * @param decorationSeed the decoration seed of the chunk
     * @param featureIndex the index of the feature, a stable number that tells features apart
     * @param step the ordinal of the feature's generation step
     * @return the seed
     */
    public static long featureSeed(long decorationSeed, int featureIndex, int step) {
        return decorationSeed + featureIndex + STEP_STRIDE * step;
    }
}
