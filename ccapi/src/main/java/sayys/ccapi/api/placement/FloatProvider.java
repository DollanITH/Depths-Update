package sayys.ccapi.api.placement;

import java.util.Random;

/**
 * A distribution of floats, sampled with a random.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.util.valueproviders.FloatProvider} and its implementations, which
 * sample identically for the same sequence of random numbers.</p>
 */
public sealed interface FloatProvider {
    /**
     * Returns a constant.
     *
     * @return the provider
     */
    static FloatProvider constant(float value) {
        return new Constant(value);
    }

    /**
     * Returns a uniform distribution.
     *
     * @param minInclusive the lowest value
     * @param maxExclusive the upper bound
     * @return the provider
     */
    static FloatProvider uniform(float minInclusive, float maxExclusive) {
        return new Uniform(minInclusive, maxExclusive);
    }

    /**
     * Returns a normal distribution clamped to a range.
     *
     * @param deviation the standard deviation
     * @param min the lowest value
     * @param max the highest value
     * @return the provider
     */
    static FloatProvider clampedNormal(float mean, float deviation, float min, float max) {
        return new ClampedNormal(mean, deviation, min, max);
    }

    /**
     * Returns a trapezoid distribution, a triangle when {@code plateau} is 0.
     *
     * @param min the lowest value
     * @param max the highest value
     * @param plateau the width of the flat middle
     * @return the provider
     */
    static FloatProvider trapezoid(float min, float max, float plateau) {
        return new Trapezoid(min, max, plateau);
    }

    /** Samples a value. */
    float sample(Random random);

    /** Returns the lowest value this provider samples. */
    float min();

    /** Returns the highest value this provider samples, or its exclusive upper bound. */
    float max();

    /** A constant. */
    record Constant(float value) implements FloatProvider {
        @Override
        public float sample(Random random) {
            return this.value;
        }

        @Override
        public float min() {
            return this.value;
        }

        @Override
        public float max() {
            return this.value;
        }
    }

    /**
     * A uniform distribution.
     *
     * @param min the lowest value
     * @param max the upper bound
     */
    record Uniform(float min, float max) implements FloatProvider {
        public Uniform {
            if (max <= min) {
                throw new IllegalArgumentException("Max must be larger than min: [" + min + ", " + max + "]");
            }
        }

        @Override
        public float sample(Random random) {
            return PlacementRandom.between(random, this.min, this.max);
        }
    }

    /**
     * A normal distribution clamped to a range.
     *
     * @param deviation the standard deviation
     * @param min the lowest value
     * @param max the highest value
     */
    record ClampedNormal(float mean, float deviation, float min, float max) implements FloatProvider {
        public ClampedNormal {
            if (max < min) {
                throw new IllegalArgumentException("Max must be at least min: [" + min + ", " + max + "]");
            }
        }

        @Override
        public float sample(Random random) {
            return Math.clamp(PlacementRandom.normal(random, this.mean, this.deviation), this.min, this.max);
        }
    }

    /**
     * A trapezoid distribution.
     *
     * @param min the lowest value
     * @param max the highest value
     * @param plateau the width of the flat middle
     */
    record Trapezoid(float min, float max, float plateau) implements FloatProvider {
        public Trapezoid {
            if (max < min) {
                throw new IllegalArgumentException("Max must be at least min: [" + min + ", " + max + "]");
            }

            if (plateau > max - min) {
                throw new IllegalArgumentException("Plateau can be at most " + (max - min) + ": " + plateau);
            }
        }

        @Override
        public float sample(Random random) {
            float range = this.max - this.min;
            float plateauStart = (range - this.plateau) / 2.0F;
            float plateauEnd = range - plateauStart;

            return this.min + random.nextFloat() * plateauEnd + random.nextFloat() * plateauStart;
        }
    }
}
