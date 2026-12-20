package sayys.ccapi.api.placement;

import java.util.Random;
import java.util.function.Consumer;

import net.minecraft.util.math.BlockPos;

/**
 * A modifier that keeps or drops its position.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.placement.PlacementFilter}.</p>
 */
@FunctionalInterface
public interface PlacementFilter extends PlacementModifier {
    /**
     * Tests whether the feature goes to a position.
     *
     * @param context the world and its vertical extent
     * @param random the random of this placement
     * @return {@code true} to keep the position
     */
    boolean shouldPlace(PlacementContext context, Random random, BlockPos origin);

    @Override
    default void modify(PlacementContext context, Random random, BlockPos origin, Consumer<BlockPos> output) {
        if (this.shouldPlace(context, random, origin)) {
            output.accept(origin);
        }
    }
}
