package sayys.ccapi.api.placement;

import java.util.Objects;
import java.util.Random;
import java.util.function.Consumer;

import net.minecraft.util.math.BlockPos;

/**
 * Moves a position to a sampled height.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.placement.HeightRangePlacement}.</p>
 *
 * @param height the height distribution
 */
public record HeightRangePlacement(HeightProvider height) implements PlacementModifier {
    public HeightRangePlacement {
        Objects.requireNonNull(height, "height");
    }

    /**
     * Returns a modifier sampling heights from a distribution.
     *
     * @param height the distribution
     */
    public static HeightRangePlacement of(HeightProvider height) {
        return new HeightRangePlacement(height);
    }

    /**
     * Returns a modifier sampling heights uniformly.
     *
     * @param minInclusive the lowest height
     * @param maxInclusive the highest height
     */
    public static HeightRangePlacement uniform(VerticalAnchor minInclusive, VerticalAnchor maxInclusive) {
        return of(HeightProvider.uniform(minInclusive, maxInclusive));
    }

    /**
     * Returns a modifier sampling heights from a triangular distribution.
     *
     * @param minInclusive the lowest height
     * @param maxInclusive the highest height
     */
    public static HeightRangePlacement triangle(VerticalAnchor minInclusive, VerticalAnchor maxInclusive) {
        return of(HeightProvider.triangle(minInclusive, maxInclusive));
    }

    @Override
    public void modify(PlacementContext context, Random random, BlockPos origin, Consumer<BlockPos> output) {
        // A range outside the world's height, such as one below y = 0 at vanilla height, places nothing.
        if (this.height.isEmpty(context.generation())) {
            EmptyHeightRanges.warn(this.height);

            return;
        }

        output.accept(new BlockPos(origin.getX(), this.height.sample(random, context.generation()), origin.getZ()));
    }
}
