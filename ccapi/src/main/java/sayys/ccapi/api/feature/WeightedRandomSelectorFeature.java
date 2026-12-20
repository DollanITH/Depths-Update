package sayys.ccapi.api.feature;

import java.util.List;
import java.util.Random;

import net.minecraft.util.math.BlockPos;

import sayys.ccapi.api.placement.Feature;
import sayys.ccapi.api.placement.PlacedFeature;
import sayys.ccapi.api.placement.PlacementContext;
import sayys.ccapi.api.placement.Weighted;

/**
 * Places one of several features, chosen by weight.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.feature.WeightedRandomSelectorFeature}.</p>
 *
 * @param features the features with their weights
 */
public record WeightedRandomSelectorFeature(List<Weighted<PlacedFeature>> features) implements Feature {
    public WeightedRandomSelectorFeature {
        features = List.copyOf(features);

        if (Weighted.totalWeight(features) == 0) {
            throw new IllegalArgumentException("Need a feature with a positive weight");
        }
    }

    @Override
    public boolean place(PlacementContext context, Random random, BlockPos origin) {
        return Weighted.choose(this.features, random).place(context, random, origin);
    }
}
