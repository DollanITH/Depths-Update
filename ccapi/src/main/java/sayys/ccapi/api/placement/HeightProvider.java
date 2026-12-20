package sayys.ccapi.api.placement;

import java.util.List;
import java.util.Random;

import org.jspecify.annotations.Nullable;

/**
 * A distribution of Y coordinates between {@link VerticalAnchor}s.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.heightproviders.HeightProvider}, with the same
 * samples for the same random numbers. An empty range gives its lower bound and logs a warning.</p>
 */
public sealed interface HeightProvider {
    /**
     * Returns a constant height.
     *
     * @param value the height
     * @return the provider
     */
    static HeightProvider constant(VerticalAnchor value) {
        return new Constant(value);
    }

    /**
     * Returns a uniform distribution.
     *
     * @param minInclusive the lowest height
     * @param maxInclusive the highest height
     * @return the provider
     */
    static HeightProvider uniform(VerticalAnchor minInclusive, VerticalAnchor maxInclusive) {
        return new Uniform(minInclusive, maxInclusive);
    }

    /**
     * Returns a triangular distribution, most likely in the middle of the range.
     *
     * @param minInclusive the lowest height
     * @param maxInclusive the highest height
     * @return the provider
     */
    static HeightProvider triangle(VerticalAnchor minInclusive, VerticalAnchor maxInclusive) {
        return trapezoid(minInclusive, maxInclusive, 0);
    }

    /**
     * Returns a trapezoid distribution.
     *
     * @param minInclusive the lowest height
     * @param maxInclusive the highest height
     * @param plateau the width of the flat top
     * @return the provider
     */
    static HeightProvider trapezoid(VerticalAnchor minInclusive, VerticalAnchor maxInclusive, int plateau) {
        return new Trapezoid(minInclusive, maxInclusive, plateau);
    }

    /**
     * Returns a distribution biased towards the bottom of the range.
     *
     * @param minInclusive the lowest height
     * @param maxInclusive the highest height
     * @param inner the inner bias, at least 1
     * @return the provider
     */
    static HeightProvider biasedToBottom(VerticalAnchor minInclusive, VerticalAnchor maxInclusive, int inner) {
        return new BiasedToBottom(minInclusive, maxInclusive, inner);
    }

    /**
     * Returns a distribution strongly biased towards the bottom of the range.
     * As in modern vanilla, samples can exceed {@code maxInclusive} by up to {@code inner - 2}.
     *
     * @param minInclusive the lowest height
     * @param maxInclusive the highest height
     * @param inner the inner bias, at least 1
     * @return the provider
     */
    static HeightProvider veryBiasedToBottom(VerticalAnchor minInclusive, VerticalAnchor maxInclusive, int inner) {
        return new VeryBiasedToBottom(minInclusive, maxInclusive, inner);
    }

    /**
     * Returns a weighted choice between providers.
     *
     * @param entries the providers and their weights, with a positive total weight
     */
    static HeightProvider weighted(List<Weighted<HeightProvider>> entries) {
        return new WeightedList(entries);
    }

    /**
     * Samples a height.
     *
     * @param context the world's vertical extent
     * @return the Y coordinate
     */
    int sample(Random random, WorldGenerationContext context);

    /**
     * Tests whether the distribution has no height in a world: its lowest bound lies above its highest, as a range
     * below {@code y = 0} does in a world of vanilla height. {@link HeightRangePlacement} places nothing then; modern
     * vanilla samples the lowest bound instead.
     *
     * @param context the world's vertical extent
     * @return {@code true} if it is empty
     */
    default boolean isEmpty(WorldGenerationContext context) {
        return false;
    }

    /**
     * Returns the same distribution between other bounds, as the policy moves a range.
     *
     * @param minInclusive the new lowest height, or {@code null} to keep it
     * @param maxInclusive the new highest height, or {@code null} to keep it
     * @return the distribution, or {@code null} if this one has no bounds to move (constants and weighted lists)
     */
    default @Nullable HeightProvider withBounds(
        @Nullable VerticalAnchor minInclusive,
        @Nullable VerticalAnchor maxInclusive
    ) {
        return null;
    }

    private static int emptyRange(HeightProvider provider, int min) {
        EmptyHeightRanges.warn(provider);

        return min;
    }

    /** Whether the bounds of a range lie the wrong way round in a world. */
    private static boolean inverted(
        VerticalAnchor minInclusive,
        VerticalAnchor maxInclusive,
        WorldGenerationContext context
    ) {
        return minInclusive.resolveY(context) > maxInclusive.resolveY(context);
    }

    /**
     * A constant height.
     *
     * @param value the height
     */
    record Constant(VerticalAnchor value) implements HeightProvider {
        @Override
        public int sample(Random random, WorldGenerationContext context) {
            return this.value.resolveY(context);
        }
    }

    /**
     * A uniform distribution.
     *
     * @param minInclusive the lowest height
     * @param maxInclusive the highest height
     */
    record Uniform(VerticalAnchor minInclusive, VerticalAnchor maxInclusive) implements HeightProvider {
        @Override
        public HeightProvider withBounds(@Nullable VerticalAnchor minInclusive, @Nullable VerticalAnchor maxInclusive) {
            return new Uniform(
                minInclusive == null ? this.minInclusive : minInclusive,
                maxInclusive == null ? this.maxInclusive : maxInclusive
            );
        }

        @Override
        public boolean isEmpty(WorldGenerationContext context) {
            return inverted(this.minInclusive, this.maxInclusive, context);
        }

        @Override
        public int sample(Random random, WorldGenerationContext context) {
            int min = this.minInclusive.resolveY(context);
            int max = this.maxInclusive.resolveY(context);

            return min > max ? emptyRange(this, min) : PlacementRandom.between(random, min, max);
        }
    }

    /**
     * A trapezoid distribution, a triangle when {@code plateau} is 0.
     *
     * @param minInclusive the lowest height
     * @param maxInclusive the highest height
     * @param plateau the width of the flat top
     */
    record Trapezoid(VerticalAnchor minInclusive, VerticalAnchor maxInclusive, int plateau) implements HeightProvider {
        @Override
        public HeightProvider withBounds(@Nullable VerticalAnchor minInclusive, @Nullable VerticalAnchor maxInclusive) {
            return new Trapezoid(
                minInclusive == null ? this.minInclusive : minInclusive,
                maxInclusive == null ? this.maxInclusive : maxInclusive,
                this.plateau
            );
        }

        @Override
        public boolean isEmpty(WorldGenerationContext context) {
            return inverted(this.minInclusive, this.maxInclusive, context);
        }

        @Override
        public int sample(Random random, WorldGenerationContext context) {
            int min = this.minInclusive.resolveY(context);
            int max = this.maxInclusive.resolveY(context);

            if (min > max) {
                return emptyRange(this, min);
            }

            int range = max - min;

            if (this.plateau >= range) {
                return PlacementRandom.between(random, min, max);
            }

            int plateauStart = (range - this.plateau) / 2;
            int plateauEnd = range - plateauStart;

            return min + PlacementRandom.between(random, 0, plateauEnd) + PlacementRandom.between(
                random,
                0,
                plateauStart
            );
        }
    }

    /**
     * A distribution biased towards the bottom of the range.
     *
     * @param minInclusive the lowest height
     * @param maxInclusive the highest height
     * @param inner the inner bias, at least 1
     */
    record BiasedToBottom(VerticalAnchor minInclusive, VerticalAnchor maxInclusive, int inner)
        implements
            HeightProvider {
        public BiasedToBottom {
            if (inner < 1) {
                throw new IllegalArgumentException("Inner must be at least 1: " + inner);
            }
        }

        @Override
        public HeightProvider withBounds(@Nullable VerticalAnchor minInclusive, @Nullable VerticalAnchor maxInclusive) {
            return new BiasedToBottom(
                minInclusive == null ? this.minInclusive : minInclusive,
                maxInclusive == null ? this.maxInclusive : maxInclusive,
                this.inner
            );
        }

        @Override
        public boolean isEmpty(WorldGenerationContext context) {
            return inverted(this.minInclusive, this.maxInclusive, context);
        }

        @Override
        public int sample(Random random, WorldGenerationContext context) {
            int min = this.minInclusive.resolveY(context);
            int max = this.maxInclusive.resolveY(context);

            if (max - min - this.inner + 1 <= 0) {
                return emptyRange(this, min);
            }

            int limit = random.nextInt(max - min - this.inner + 1);

            return random.nextInt(limit + this.inner) + min;
        }
    }

    /**
     * A distribution strongly biased towards the bottom of the range.
     *
     * @param minInclusive the lowest height
     * @param maxInclusive the highest height
     * @param inner the inner bias, at least 1
     */
    record VeryBiasedToBottom(VerticalAnchor minInclusive, VerticalAnchor maxInclusive, int inner)
        implements
            HeightProvider {
        public VeryBiasedToBottom {
            if (inner < 1) {
                throw new IllegalArgumentException("Inner must be at least 1: " + inner);
            }
        }

        @Override
        public HeightProvider withBounds(@Nullable VerticalAnchor minInclusive, @Nullable VerticalAnchor maxInclusive) {
            return new VeryBiasedToBottom(
                minInclusive == null ? this.minInclusive : minInclusive,
                maxInclusive == null ? this.maxInclusive : maxInclusive,
                this.inner
            );
        }

        @Override
        public boolean isEmpty(WorldGenerationContext context) {
            return inverted(this.minInclusive, this.maxInclusive, context);
        }

        @Override
        public int sample(Random random, WorldGenerationContext context) {
            int min = this.minInclusive.resolveY(context);
            int max = this.maxInclusive.resolveY(context);

            if (max - min - this.inner + 1 <= 0) {
                return emptyRange(this, min);
            }

            int upperInclusive = PlacementRandom.nextInt(random, min + this.inner, max);
            int biasedUpperInclusive = PlacementRandom.nextInt(random, min, upperInclusive - 1);

            return PlacementRandom.nextInt(random, min, biasedUpperInclusive - 1 + this.inner);
        }
    }

    /**
     * A weighted choice between providers.
     *
     * @param entries the providers and their weights, with a positive total weight
     */
    record WeightedList(List<Weighted<HeightProvider>> entries) implements HeightProvider {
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
        public int sample(Random random, WorldGenerationContext context) {
            return Weighted.choose(this.entries, random).sample(random, context);
        }
    }
}
