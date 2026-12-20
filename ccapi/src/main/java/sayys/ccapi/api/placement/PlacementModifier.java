package sayys.ccapi.api.placement;

import java.util.Random;
import java.util.function.Consumer;

import net.minecraft.util.math.BlockPos;

/**
 * One step of placing a feature: turns a position into zero or more positions.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.placement.PlacementModifier}.</p>
 */
@FunctionalInterface
public interface PlacementModifier {
    /**
     * Turns a position into the positions this modifier yields.
     *
     * @param context the world and its vertical extent
     * @param random the random of this placement
     * @param output receives the resulting positions
     */
    void modify(PlacementContext context, Random random, BlockPos origin, Consumer<BlockPos> output);
}
