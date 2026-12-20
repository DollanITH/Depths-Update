package sayys.ccapi.api.placement;

import java.util.Random;

import net.minecraft.util.math.BlockPos;

/**
 * Keeps a position with a probability.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.placement.RandomChancePlacement}.</p>
 *
 * @param chance the probability, from 0 to 1
 */
public record RandomChancePlacement(float chance) implements PlacementFilter {
    public RandomChancePlacement {
        if (!(chance >= 0.0F && chance <= 1.0F)) {
            throw new IllegalArgumentException("Chance must lie within 0 and 1: " + chance);
        }
    }

    /**
     * Returns a filter keeping a position with a probability.
     *
     * @param chance the probability, from 0 to 1
     */
    public static RandomChancePlacement of(float chance) {
        return new RandomChancePlacement(chance);
    }

    @Override
    public boolean shouldPlace(PlacementContext context, Random random, BlockPos origin) {
        return random.nextFloat() < this.chance;
    }
}
