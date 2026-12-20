package sayys.ccapi.api.placement;

import java.util.Objects;
import java.util.Random;
import java.util.function.Consumer;

import net.minecraft.util.math.BlockPos;

/**
 * Moves a position by sampled offsets.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.placement.OffsetPlacement}.</p>
 *
 * @param x the X offset
 * @param y the Y offset
 * @param z the Z offset
 */
public record OffsetPlacement(IntProvider x, IntProvider y, IntProvider z) implements PlacementModifier {
    public OffsetPlacement {
        Objects.requireNonNull(x, "x");
        Objects.requireNonNull(y, "y");
        Objects.requireNonNull(z, "z");
    }

    /**
     * Returns a modifier moving positions by sampled offsets.
     *
     * @param x the X offset
     * @param y the Y offset
     * @param z the Z offset
     */
    public static OffsetPlacement of(IntProvider x, IntProvider y, IntProvider z) {
        return new OffsetPlacement(x, y, z);
    }

    /**
     * Returns a modifier moving positions vertically.
     *
     * @param y the Y offset
     */
    public static OffsetPlacement vertical(IntProvider y) {
        return of(IntProvider.constant(0), y, IntProvider.constant(0));
    }

    @Override
    public void modify(PlacementContext context, Random random, BlockPos origin, Consumer<BlockPos> output) {
        output.accept(origin.add(this.x.sample(random), this.y.sample(random), this.z.sample(random)));
    }
}
