package sayys.ccapi.api.placement;

import java.util.Random;

import net.minecraft.util.math.BlockPos;

/**
 * Keeps a position with a chance of one in {@code chance}.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.placement.RarityFilter}.</p>
 *
 * @param chance the average number of tries per kept position, at least 1
 */
public record RarityFilter(int chance) implements PlacementFilter {
    public RarityFilter {
        if (chance < 1) {
            throw new IllegalArgumentException("Chance must be at least 1: " + chance);
        }
    }

    /**
     * Returns a filter keeping a position on average once every {@code chance} tries.
     *
     * @param chance the average number of tries per kept position
     */
    public static RarityFilter onAverageOnceEvery(int chance) {
        return new RarityFilter(chance);
    }

    @Override
    public boolean shouldPlace(PlacementContext context, Random random, BlockPos origin) {
        return random.nextFloat() < 1.0F / this.chance;
    }
}
