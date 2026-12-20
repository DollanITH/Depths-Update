package sayys.ccapi.api.placement;

import java.util.Random;

/**
 * Random helpers of modern vanilla's {@code Mth}, so that distributions sample identically.
 */
final class PlacementRandom {
    private PlacementRandom() {}

    /**
     * Returns a uniform integer between two bounds, as {@code Mth#randomBetweenInclusive}.
     *
     * @param minInclusive the lowest value
     * @param maxInclusive the highest value, at least {@code minInclusive}
     */
    static int between(Random random, int minInclusive, int maxInclusive) {
        return random.nextInt(maxInclusive - minInclusive + 1) + minInclusive;
    }

    /**
     * Returns a uniform integer between two bounds, or the lower bound if the range is empty, as
     * {@code Mth#nextInt}.
     *
     * @param minInclusive the lowest value
     * @param maxInclusive the highest value
     */
    static int nextInt(Random random, int minInclusive, int maxInclusive) {
        return minInclusive >= maxInclusive
            ? minInclusive
            : random.nextInt(maxInclusive - minInclusive + 1) + minInclusive;
    }

    /**
     * Returns a uniform float from a lower bound to below an upper bound, as {@code Mth#randomBetween}.
     *
     * @param min the lowest value
     * @param maxExclusive the upper bound
     */
    static float between(Random random, float min, float maxExclusive) {
        return random.nextFloat() * (maxExclusive - min) + min;
    }

    /**
     * Returns a normally distributed float, as {@code Mth#normal}.
     *
     * @param deviation the standard deviation
     */
    static float normal(Random random, float mean, float deviation) {
        return mean + (float) random.nextGaussian() * deviation;
    }
}
