package sayys.ccapi.api.placement;

import java.util.Random;
import java.util.function.Consumer;

import net.minecraft.util.math.BlockPos;

/**
 * A modifier that repeats its position.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.placement.RepeatingPlacement}.</p>
 */
@FunctionalInterface
public interface RepeatingPlacement extends PlacementModifier {
    /**
     * Returns how many times to repeat a position.
     *
     * @param random the random of this placement
     * @return the count
     */
    int count(Random random, BlockPos origin);

    @Override
    default void modify(PlacementContext context, Random random, BlockPos origin, Consumer<BlockPos> output) {
        int count = this.count(random, origin);

        for (int i = 0; i < count; i++) {
            output.accept(origin);
        }
    }
}
