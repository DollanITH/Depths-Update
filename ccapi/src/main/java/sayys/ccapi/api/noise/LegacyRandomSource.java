package sayys.ccapi.api.noise;

/**
 * A source with the linear congruential generator of {@link java.util.Random}, not thread-safe.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.LegacyRandomSource}: for the same seed,
 * {@code nextInt}, {@code nextLong}, {@code nextFloat} and {@code nextDouble} equal those of
 * {@code java.util.Random}.</p>
 */
public final class LegacyRandomSource implements RandomSource {
    private static final int SEED_BITS = 48;
    private static final long MODULUS_MASK = (1L << SEED_BITS) - 1;
    private static final int FLOAT_BITS = 24;
    private static final int DOUBLE_HIGH_BITS = 26;
    private static final int DOUBLE_LOW_BITS = 27;
    private static final int POSITIVE_INT_BITS = Integer.SIZE - 1;
    private static final long MULTIPLIER = 25214903917L;
    private static final long INCREMENT = 11L;
    private static final float FLOAT_UNIT = 0x1.0p-24F;
    private static final double DOUBLE_UNIT = 0x1.0p-53;

    private final GaussianSampler gaussian = new GaussianSampler(this);
    private long seed;

    /** Creates a source. */
    public LegacyRandomSource(long seed) {
        this.setSeed(seed);
    }

    @Override
    public RandomSource fork() {
        return new LegacyRandomSource(this.nextLong());
    }

    @Override
    public PositionalRandomFactory forkPositional() {
        return new Positional(this.nextLong());
    }

    @Override
    public void setSeed(long seed) {
        this.seed = (seed ^ MULTIPLIER) & MODULUS_MASK;
        this.gaussian.reset();
    }

    private int next(int bits) {
        this.seed = this.seed * MULTIPLIER + INCREMENT & MODULUS_MASK;

        return (int) (this.seed >> SEED_BITS - bits);
    }

    @Override
    public int nextInt() {
        return this.next(Integer.SIZE);
    }

    @Override
    public int nextInt(int bound) {
        if (bound <= 0) {
            throw new IllegalArgumentException("Bound must be positive");
        }

        if ((bound & bound - 1) == 0) {
            return (int) ((long) bound * (long) this.next(POSITIVE_INT_BITS) >> POSITIVE_INT_BITS);
        }

        int sample;
        int modulo;

        do {
            sample = this.next(POSITIVE_INT_BITS);
            modulo = sample % bound;
        } while (sample - modulo + (bound - 1) < 0);

        return modulo;
    }

    @Override
    public long nextLong() {
        int upper = this.next(Integer.SIZE);
        int lower = this.next(Integer.SIZE);

        return ((long) upper << Integer.SIZE) + (long) lower;
    }

    @Override
    public boolean nextBoolean() {
        return this.next(1) != 0;
    }

    @Override
    public float nextFloat() {
        return this.next(FLOAT_BITS) * FLOAT_UNIT;
    }

    @Override
    public double nextDouble() {
        int upper = this.next(DOUBLE_HIGH_BITS);
        int lower = this.next(DOUBLE_LOW_BITS);

        return (((long) upper << 27) + (long) lower) * DOUBLE_UNIT;
    }

    @Override
    public double nextGaussian() {
        return this.gaussian.nextGaussian();
    }

    private record Positional(long seed) implements PositionalRandomFactory {
        @Override
        public RandomSource at(int x, int y, int z) {
            return new LegacyRandomSource(PositionalRandomFactory.seedOf(x, y, z) ^ this.seed);
        }

        @Override
        public RandomSource fromHashOf(String name) {
            return new LegacyRandomSource((long) name.hashCode() ^ this.seed);
        }

        @Override
        public RandomSource fromSeed(long seed) {
            return new LegacyRandomSource(seed);
        }
    }
}
