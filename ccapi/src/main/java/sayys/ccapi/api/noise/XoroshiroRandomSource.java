package sayys.ccapi.api.noise;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * A Xoroshiro128++ source, not thread-safe.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.XoroshiroRandomSource}, including how a
 * 64-bit seed is upgraded to 128 bits and how positional factories derive seeds from positions and names, so a
 * seed gives the same numbers as in vanilla.</p>
 */
public final class XoroshiroRandomSource implements RandomSource {
    private static final long GOLDEN_RATIO_64 = -7046029254386353131L;
    private static final long SILVER_RATIO_64 = 7640891576956012809L;
    private static final long STAFFORD_13_FIRST_MULTIPLIER = -4658895280553007687L;
    private static final long STAFFORD_13_SECOND_MULTIPLIER = -7723592293110705685L;
    private static final int STAFFORD_13_FIRST_SHIFT = 30;
    private static final int STAFFORD_13_SECOND_SHIFT = 27;
    private static final int STAFFORD_13_LAST_SHIFT = 31;
    private static final int RESULT_ROTATION = 17;
    private static final int LOW_ROTATION = 49;
    private static final int LOW_SHIFT = 21;
    private static final int HIGH_ROTATION = 28;
    private static final int FLOAT_BITS = 24;
    private static final int DOUBLE_BITS = 53;
    private static final float FLOAT_UNIT = 0x1.0p-24F;
    private static final double DOUBLE_UNIT = 0x1.0p-53;

    private final GaussianSampler gaussian = new GaussianSampler(this);
    private long seedLo;
    private long seedHi;

    /** Creates a source from a 64-bit seed. */
    public XoroshiroRandomSource(long seed) {
        this.setSeed(seed);
    }

    /**
     * Creates a source from a 128-bit state.
     *
     * @param seedLo the low half
     * @param seedHi the high half
     */
    public XoroshiroRandomSource(long seedLo, long seedHi) {
        this.setState(seedLo, seedHi);
    }

    private void setState(long seedLo, long seedHi) {
        boolean zero = (seedLo | seedHi) == 0L;
        this.seedLo = zero ? GOLDEN_RATIO_64 : seedLo;
        this.seedHi = zero ? SILVER_RATIO_64 : seedHi;
    }

    static long mixStafford13(long z) {
        z = (z ^ z >>> STAFFORD_13_FIRST_SHIFT) * STAFFORD_13_FIRST_MULTIPLIER;
        z = (z ^ z >>> STAFFORD_13_SECOND_SHIFT) * STAFFORD_13_SECOND_MULTIPLIER;

        return z ^ z >>> STAFFORD_13_LAST_SHIFT;
    }

    static long[] hashOf(String name) {
        try {
            ByteBuffer hash = ByteBuffer.wrap(
                MessageDigest.getInstance("MD5").digest(name.getBytes(StandardCharsets.UTF_8))
            );

            return new long[]{hash.getLong(), hash.getLong()};
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("MD5 is unavailable", e);
        }
    }

    @Override
    public RandomSource fork() {
        return new XoroshiroRandomSource(this.nextLong(), this.nextLong());
    }

    @Override
    public PositionalRandomFactory forkPositional() {
        return new Positional(this.nextLong(), this.nextLong());
    }

    @Override
    public void setSeed(long seed) {
        long lowBits = seed ^ SILVER_RATIO_64;
        long highBits = lowBits + GOLDEN_RATIO_64;
        this.setState(mixStafford13(lowBits), mixStafford13(highBits));
        this.gaussian.reset();
    }

    @Override
    public long nextLong() {
        long low = this.seedLo;
        long high = this.seedHi;
        long result = Long.rotateLeft(low + high, RESULT_ROTATION) + low;
        high ^= low;
        this.seedLo = Long.rotateLeft(low, LOW_ROTATION) ^ high ^ high << LOW_SHIFT;
        this.seedHi = Long.rotateLeft(high, HIGH_ROTATION);

        return result;
    }

    @Override
    public int nextInt() {
        return (int) this.nextLong();
    }

    @Override
    public int nextInt(int bound) {
        if (bound <= 0) {
            throw new IllegalArgumentException("Bound must be positive");
        }

        long multiplied = Integer.toUnsignedLong(this.nextInt()) * bound;
        long fraction = Integer.toUnsignedLong((int) multiplied);

        if (fraction < bound) {
            int unbiasedStart = Integer.remainderUnsigned(~bound + 1, bound);

            while (fraction < unbiasedStart) {
                multiplied = Integer.toUnsignedLong(this.nextInt()) * bound;
                fraction = Integer.toUnsignedLong((int) multiplied);
            }
        }

        return (int) (multiplied >> Integer.SIZE);
    }

    @Override
    public boolean nextBoolean() {
        return (this.nextLong() & 1L) != 0L;
    }

    @Override
    public float nextFloat() {
        return this.nextBits(FLOAT_BITS) * FLOAT_UNIT;
    }

    @Override
    public double nextDouble() {
        return this.nextBits(DOUBLE_BITS) * DOUBLE_UNIT;
    }

    @Override
    public double nextGaussian() {
        return this.gaussian.nextGaussian();
    }

    @Override
    public void consumeCount(int rounds) {
        for (int i = 0; i < rounds; i++) {
            this.nextLong();
        }
    }

    private long nextBits(int bits) {
        return this.nextLong() >>> 64 - bits;
    }

    private record Positional(long seedLo, long seedHi) implements PositionalRandomFactory {
        @Override
        public RandomSource at(int x, int y, int z) {
            return new XoroshiroRandomSource(PositionalRandomFactory.seedOf(x, y, z) ^ this.seedLo, this.seedHi);
        }

        @Override
        public RandomSource fromHashOf(String name) {
            long[] hash = hashOf(name);

            return new XoroshiroRandomSource(hash[0] ^ this.seedLo, hash[1] ^ this.seedHi);
        }

        @Override
        public RandomSource fromSeed(long seed) {
            return new XoroshiroRandomSource(seed ^ this.seedLo, seed ^ this.seedHi);
        }
    }
}
