package sayys.ccapi.api.placement;

import java.util.Objects;
import java.util.Random;

import net.minecraft.util.math.BlockPos;

/**
 * Repeats a position a sampled number of times.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.placement.CountPlacement}.</p>
 *
 * @param count the number of repetitions
 */
public record CountPlacement(IntProvider count) implements RepeatingPlacement {
    public CountPlacement {
        Objects.requireNonNull(count, "count");
    }

    /**
     * Returns a modifier repeating a position a sampled number of times.
     *
     * @param count the number of repetitions
     */
    public static CountPlacement of(IntProvider count) {
        return new CountPlacement(count);
    }

    /**
     * Returns a modifier repeating a position a fixed number of times.
     *
     * @param count the number of repetitions
     */
    public static CountPlacement of(int count) {
        return of(IntProvider.constant(count));
    }

    @Override
    public int count(Random random, BlockPos origin) {
        return this.count.sample(random);
    }
}
