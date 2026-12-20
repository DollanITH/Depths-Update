package sayys.ccapi.api.noise;

/**
 * A source of random numbers for world generation, with forks and positional factories.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.util.RandomSource}. {@link XoroshiroRandomSource} and
 * {@link LegacyRandomSource} produce the same sequences as their vanilla counterparts for the same seed.</p>
 */
public interface RandomSource {
    /** Creates a Xoroshiro128++ source, the kind modern vanilla seeds its world generation noises with. */
    static RandomSource xoroshiro(long seed) {
        return new XoroshiroRandomSource(seed);
    }

    /** Creates a source with the linear congruential generator of {@link java.util.Random}. */
    static RandomSource legacy(long seed) {
        return new LegacyRandomSource(seed);
    }

    /** Creates an independent source seeded from this one. */
    RandomSource fork();

    /** Creates a factory of sources for positions and names, seeded from this one. */
    PositionalRandomFactory forkPositional();

    /** Reseeds this source. */
    void setSeed(long seed);

    /** Returns a random integer. */
    int nextInt();

    /**
     * Returns a random integer from {@code 0} to below a bound.
     *
     * @param bound the bound, positive
     */
    int nextInt(int bound);

    /**
     * Returns a random integer from {@code min} to {@code maxInclusive}.
     *
     * @param min the lowest value
     * @param maxInclusive the highest value
     */
    default int nextIntBetweenInclusive(int min, int maxInclusive) {
        return this.nextInt(maxInclusive - min + 1) + min;
    }

    /** Returns a random long. */
    long nextLong();

    /** Returns a random boolean. */
    boolean nextBoolean();

    /** Returns a random float from {@code 0} to below {@code 1}. */
    float nextFloat();

    /** Returns a random double from {@code 0} to below {@code 1}. */
    double nextDouble();

    /** Returns a normally distributed double with mean {@code 0} and deviation {@code 1}. */
    double nextGaussian();

    /**
     * Skips random integers.
     *
     * @param rounds the number of integers to skip
     */
    default void consumeCount(int rounds) {
        for (int i = 0; i < rounds; i++) {
            this.nextInt();
        }
    }
}
