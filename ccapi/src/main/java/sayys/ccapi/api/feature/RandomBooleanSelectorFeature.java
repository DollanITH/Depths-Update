package sayys.ccapi.api.feature;

import java.util.Objects;
import java.util.Random;

import net.minecraft.util.math.BlockPos;

import sayys.ccapi.api.placement.Feature;
import sayys.ccapi.api.placement.PlacedFeature;
import sayys.ccapi.api.placement.PlacementContext;

/**
 * Places one of two features, chosen with a random boolean.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.feature.RandomBooleanSelectorFeature}.</p>
 *
 * @param featureTrue the feature placed on {@code true}
 * @param featureFalse the feature placed on {@code false}
 */
public record RandomBooleanSelectorFeature(PlacedFeature featureTrue, PlacedFeature featureFalse) implements Feature {
    public RandomBooleanSelectorFeature {
        Objects.requireNonNull(featureTrue, "featureTrue");
        Objects.requireNonNull(featureFalse, "featureFalse");
    }

    @Override
    public boolean place(PlacementContext context, Random random, BlockPos origin) {
        return (random.nextBoolean() ? this.featureTrue : this.featureFalse).place(context, random, origin);
    }
}
