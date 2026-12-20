package sayys.ccapi.api.placement;

import java.util.Objects;
import java.util.Random;

import net.minecraft.util.math.BlockPos;

/**
 * Keeps a position that a block predicate matches.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.placement.BlockPredicateFilter}.</p>
 */
public record BlockPredicateFilter(BlockPredicate predicate) implements PlacementFilter {
    public BlockPredicateFilter {
        Objects.requireNonNull(predicate, "predicate");
    }

    /** Returns a filter keeping positions a predicate matches. */
    public static BlockPredicateFilter forPredicate(BlockPredicate predicate) {
        return new BlockPredicateFilter(predicate);
    }

    @Override
    public boolean shouldPlace(PlacementContext context, Random random, BlockPos origin) {
        return this.predicate.test(context.world(), origin);
    }
}
