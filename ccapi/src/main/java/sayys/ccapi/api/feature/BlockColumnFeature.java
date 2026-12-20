package sayys.ccapi.api.feature;

import java.util.List;
import java.util.Objects;
import java.util.Random;

import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

import sayys.ccapi.api.placement.BlockPredicate;
import sayys.ccapi.api.placement.BlockStateProvider;
import sayys.ccapi.api.placement.Feature;
import sayys.ccapi.api.placement.FeatureWrites;
import sayys.ccapi.api.placement.IntProvider;
import sayys.ccapi.api.placement.PlacementContext;

/**
 * Places a column of layers in a direction, such as cave vines with their head, shortened where it runs out of room.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.feature.BlockColumnFeature}. With
 * {@code prioritizeTip}, the base layers lose blocks first, so the tip survives.</p>
 *
 * @param layers the layers from the origin outwards
 * @param direction the direction the column grows in
 * @param allowedPlacement tests the positions after the origin
 * @param prioritizeTip whether the last layers keep their blocks when the column is shortened
 */
public record BlockColumnFeature(
    List<Layer> layers,
    EnumFacing direction,
    BlockPredicate allowedPlacement,
    boolean prioritizeTip
) implements Feature {
    public BlockColumnFeature {
        layers = List.copyOf(layers);
        Objects.requireNonNull(direction, "direction");
        Objects.requireNonNull(allowedPlacement, "allowedPlacement");
    }

    /**
     * Returns a column of one layer, upwards through air.
     *
     * @return the feature
     */
    public static BlockColumnFeature simple(IntProvider height, BlockStateProvider state) {
        return new BlockColumnFeature(List.of(new Layer(height, state)), EnumFacing.UP, BlockPredicate.air(), false);
    }

    @Override
    public boolean place(PlacementContext context, Random random, BlockPos origin) {
        int layerCount = this.layers.size();
        int[] heights = new int[layerCount];
        int totalHeight = 0;

        for (int i = 0; i < layerCount; i++) {
            heights[i] = this.layers.get(i).height().sample(random);
            totalHeight += heights[i];
        }

        if (totalHeight == 0) {
            return false;
        }

        BlockPos next = origin.offset(this.direction);

        for (int y = 0; y < totalHeight; y++) {
            if (!this.allowedPlacement.test(context.world(), next)) {
                truncate(heights, totalHeight, y, this.prioritizeTip);
                break;
            }

            next = next.offset(this.direction);
        }

        BlockPos pos = origin;

        for (int i = 0; i < layerCount; i++) {
            Layer layer = this.layers.get(i);

            for (int y = 0; y < heights[i]; y++) {
                context.world().setBlockState(pos, layer.state().getState(random, pos), FeatureWrites.FLAGS);
                pos = pos.offset(this.direction);
            }
        }

        return true;
    }

    private static void truncate(int[] heights, int totalHeight, int newHeight, boolean prioritizeTip) {
        int toRemove = totalHeight - newHeight;
        int step = prioritizeTip ? 1 : -1;
        int start = prioritizeTip ? 0 : heights.length - 1;
        int end = prioritizeTip ? heights.length : -1;

        for (int i = start; i != end && toRemove > 0; i += step) {
            int removed = Math.min(heights[i], toRemove);
            toRemove -= removed;
            heights[i] -= removed;
        }
    }

    /**
     * One layer of a column.
     *
     * @param height the number of blocks
     */
    public record Layer(IntProvider height, BlockStateProvider state) {
        public Layer {
            Objects.requireNonNull(height, "height");
            Objects.requireNonNull(state, "state");
        }
    }
}
