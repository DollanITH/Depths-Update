package sayys.ccapi.api.feature;

import java.util.List;
import java.util.Random;

import net.minecraft.util.math.BlockPos;

import sayys.ccapi.api.placement.Feature;
import sayys.ccapi.api.placement.PlacedFeature;
import sayys.ccapi.api.placement.PlacementContext;

/**
 * Places one of several features, each equally likely.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.feature.SimpleRandomSelectorFeature}.</p>
 */
public record SimpleRandomSelectorFeature(List<PlacedFeature> features) implements Feature {
    public SimpleRandomSelectorFeature {
        features = List.copyOf(features);

        if (features.isEmpty()) {
            throw new IllegalArgumentException("Need at least one feature");
        }
    }

    @Override
    public boolean place(PlacementContext context, Random random, BlockPos origin) {
        return this.features.get(random.nextInt(this.features.size())).place(context, random, origin);
    }
}
