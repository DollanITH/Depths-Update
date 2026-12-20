package sayys.ccapi.api.placement;

import java.util.List;
import java.util.Random;

/**
 * A distribution of integers, sampled with a random.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.util.valueproviders.IntProvider} and its implementations, which
 * sample identically for the same sequence of random numbers.</p>
 */
public sealed interface IntProvider {
    /**
     * Returns a constant.
     *
     * @return the provider
     */
    static IntProvider constant(int value) {
        return new Constant(value);
    }

    /**
     * Returns a uniform distribution.
     *
     * @param minInclusive the lowest value
     * @param maxInclusive the highest value
     * @return the provider
     */
    static IntProvider uniform(int minInclusive, int maxInclusive) {
        return new Uniform(minInclusive, maxInclusive);
    }

    /**
     * Returns a distribution biased towards its lowest value.
     *
     * @param minInclusive the lowest value
     * @param maxInclusive the highest value
     * @return the provider
     */
    static IntProvider biasedToBottom(int minInclusive, int maxInclusive) {
        return new BiasedToBottom(minInclusive, maxInclusive);
    }

    /**
     * Returns a distribution strongly biased towards its lowest value.
     *
     * @param minInclusive the lowest value
     * @param maxInclusive the highest value
     * @return the provider
     */
    static IntProvider veryBiasedToBottom(int minInclusive, int maxInclusive) {
        return new VeryBiasedToBottom(minInclusive, maxInclusive);
    }

    /**
     * Returns a trapezoid distribution, a triangle when {@code plateau} is 0.
     *
     * @param minInclusive the lowest value
     * @param maxInclusive the highest value
     * @param plateau the width of the flat top
     * @return the provider
     */
    static IntProvider trapezoid(int minInclusive, int maxInclusive, int plateau) {
        return new Trapezoid(minInclusive, maxInclusive, plateau);
    }

    /**
     * Returns another provider clamped to a range.
     *
     * @param minInclusive the lowest value
     * @param maxInclusive the highest value
     */
    static IntProvider clamped(IntProvider source, int minInclusive, int maxInclusive) {
        return new Clamped(source, minInclusive, maxInclusive);
    }

    /**
     * Returns a weighted choice between providers.
     *
     * @param entries the providers and their weights, with a positive total weight
     */
    static IntProvider weighted(List<Weighted<IntProvider>> entries) {
        return new WeightedList(entries);
    }

    /**
     * Returns a normal distribution clamped to a range, truncated towards zero.
     *
     * @param deviation the standard deviation
     * @param minInclusive the lowest value
     * @param maxInclusive the highest value
     * @return the provider
     */
    static IntProvider clampedNormal(float mean, float deviation, int minInclusive, int maxInclusive) {
        return new ClampedNormal(mean, deviation, minInclusive, maxInclusive);
    }

    /** Samples a value. */
    int sample(Random random);

    /** Returns the lowest value this provider samples. */
    int minInclusive();

    /** Returns the highest value this provider samples. */
    int maxInclusive();

    private static void checkRange(int minInclusive, int maxInclusive) {
        if (maxInclusive < minInclusive) {
            throw new IllegalArgumentException(
                "Max must be at least min, min: " + minInclusive + ", max: " + maxInclusive
            );
        }
    }

    /** A constant. */
    record Constant(int value) implements IntProvider {
        @Override
        public int sample(Random random) {
            return this.value;
        }

        @Override
        public int minInclusive() {
            return this.value;
        }

        @Override
        public int maxInclusive() {
            return this.value;
        }
    }

    /**
     * A uniform distribution.
     *
     * @param minInclusive the lowest value
     * @param maxInclusive the highest value
     */
    record Uniform(int minInclusive, int maxInclusive) implements IntProvider {
        public Uniform {
            checkRange(minInclusive, maxInclusive);
        }

        @Override
        public int sample(Random random) {
            return PlacementRandom.between(random, this.minInclusive, this.maxInclusive);
        }
    }

    /**
     * A distribution biased towards its lowest value.
     *
     * @param minInclusive the lowest value
     * @param maxInclusive the highest value
     */
    record BiasedToBottom(int minInclusive, int maxInclusive) implements IntProvider {
        public BiasedToBottom {
            checkRange(minInclusive, maxInclusive);
        }

        @Override
        public int sample(Random random) {
            return this.minInclusive + random.nextInt(random.nextInt(this.maxInclusive - this.minInclusive + 1) + 1);
        }
    }

    /**
     * A distribution strongly biased towards its lowest value.
     *
     * @param minInclusive the lowest value
     * @param maxInclusive the highest value
     */
    record VeryBiasedToBottom(int minInclusive, int maxInclusive) implements IntProvider {
        public VeryBiasedToBottom {
            checkRange(minInclusive, maxInclusive);
        }

        @Override
        public int sample(Random random) {
            return this.minInclusive + random.nextInt(
                random.nextInt(random.nextInt(this.maxInclusive - this.minInclusive + 1) + 1) + 1
            );
        }
    }

    /**
     * A trapezoid distribution, a triangle when {@code plateau} is 0.
     *
     * @param minInclusive the lowest value
     * @param maxInclusive the highest value
     * @param plateau the width of the flat top
     */
    record Trapezoid(int minInclusive, int maxInclusive, int plateau) implements IntProvider {
        /**
         * Validates the range and plateau.
         *
         * @throws IllegalArgumentException if the plateau is negative or wider than the range
         */
        public Trapezoid {
            checkRange(minInclusive, maxInclusive);

            if (plateau < 0 || plateau > maxInclusive - minInclusive) {
                throw new IllegalArgumentException("Plateau must lie within 0 and the range: " + plateau);
            }
        }

        @Override
        public int sample(Random random) {
            if (this.plateau == 0 && this.maxInclusive == -this.minInclusive) {
                return random.nextInt(this.maxInclusive + 1) - random.nextInt(this.maxInclusive + 1);
            }

            int range = this.maxInclusive - this.minInclusive;

            if (this.plateau == range) {
                return PlacementRandom.between(random, this.minInclusive, this.maxInclusive);
            }

            int plateauStart = (range - this.plateau) / 2;
            int plateauEnd = range - plateauStart;

            return this.minInclusive + PlacementRandom.between(random, 0, plateauEnd) + PlacementRandom.between(
                random,
                0,
                plateauStart
            );
        }
    }

    /**
     * Another provider clamped to a range.
     *
     * @param min the lowest value of the clamp
     * @param max the highest value of the clamp
     */
    record Clamped(IntProvider source, int min, int max) implements IntProvider {
        public Clamped {
            checkRange(min, max);
        }

        @Override
        public int sample(Random random) {
            return Math.clamp(this.source.sample(random), this.min, this.max);
        }

        @Override
        public int minInclusive() {
            return Math.max(this.min, this.source.minInclusive());
        }

        @Override
        public int maxInclusive() {
            return Math.min(this.max, this.source.maxInclusive());
        }
    }

    /**
     * A normal distribution clamped to a range, truncated towards zero.
     *
     * @param deviation the standard deviation
     * @param minInclusive the lowest value
     * @param maxInclusive the highest value
     */
    record ClampedNormal(float mean, float deviation, int minInclusive, int maxInclusive) implements IntProvider {
        public ClampedNormal {
            checkRange(minInclusive, maxInclusive);
        }

        @Override
        public int sample(Random random) {
            return (int) Math.clamp(
                PlacementRandom.normal(random, this.mean, this.deviation),
                (float) this.minInclusive,
                (float) this.maxInclusive
            );
        }
    }

    /**
     * A weighted choice between providers.
     *
     * @param entries the providers and their weights, with a positive total weight
     */
    record WeightedList(List<Weighted<IntProvider>> entries) implements IntProvider {
        /**
         * Copies and validates the entries.
         *
         * @throws IllegalArgumentException if the total weight is 0
         */
        public WeightedList {
            entries = List.copyOf(entries);

            if (Weighted.totalWeight(entries) == 0) {
                throw new IllegalArgumentException("Weighted list is empty");
            }
        }

        @Override
        public int sample(Random random) {
            return Weighted.choose(this.entries, random).sample(random);
        }

        @Override
        public int minInclusive() {
            return this.entries.stream().mapToInt(entry -> entry.value().minInclusive()).min().orElseThrow();
        }

        @Override
        public int maxInclusive() {
            return this.entries.stream().mapToInt(entry -> entry.value().maxInclusive()).max().orElseThrow();
        }
    }
}
