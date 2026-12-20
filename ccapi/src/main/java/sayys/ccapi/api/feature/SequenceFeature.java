package sayys.ccapi.api.feature;

import java.util.List;
import java.util.Random;

import net.minecraft.util.math.BlockPos;

import sayys.ccapi.api.placement.Feature;
import sayys.ccapi.api.placement.PlacedFeature;
import sayys.ccapi.api.placement.PlacementContext;

/**
 * Places several features in order at the same origin, each through its own placement modifiers, and stops at the
 * first that places nothing: a lake, then a block on its floor, places the block only where the lake came to be.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.feature.SequenceFeature}.</p>
 *
 * @param features the features, in order
 */
public record SequenceFeature(List<PlacedFeature> features) implements Feature {
    public SequenceFeature {
        features = List.copyOf(features);

        if (features.isEmpty()) {
            throw new IllegalArgumentException("Need at least one feature");
        }
    }

    /**
     * Creates the feature.
     *
     * @param features the features, in order
     */
    public static SequenceFeature of(PlacedFeature... features) {
        return new SequenceFeature(List.of(features));
    }

    @Override
    public boolean place(PlacementContext context, Random random, BlockPos origin) {
        for (PlacedFeature feature : this.features) {
            if (!feature.place(context, random, origin)) {
                return false;
            }
        }

        return true;
    }
}
