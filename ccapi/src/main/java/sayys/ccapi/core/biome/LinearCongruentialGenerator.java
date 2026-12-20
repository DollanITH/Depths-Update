package sayys.ccapi.core.biome;

/**
 * Step of the 64-bit linear congruential generator modern vanilla uses for seeded hashing.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.util.LinearCongruentialGenerator}.</p>
 */
public final class LinearCongruentialGenerator {
    private static final long MULTIPLIER = 6364136223846793005L;
    private static final long INCREMENT = 1442695040888963407L;

    private LinearCongruentialGenerator() {}

    /**
     * Advances a value and mixes in another.
     *
     * @param value the current value
     * @param addend the value to mix in
     * @return the next value
     */
    public static long next(long value, long addend) {
        return value * (value * MULTIPLIER + INCREMENT) + addend;
    }
}
