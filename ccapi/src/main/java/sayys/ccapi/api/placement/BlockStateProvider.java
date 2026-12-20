package sayys.ccapi.api.placement;

import java.util.List;
import java.util.Objects;
import java.util.Random;

import net.minecraft.block.properties.IProperty;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;

/**
 * Chooses the block a feature places at a position.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider}
 * and its simple, weighted and randomized-integer implementations.</p>
 */
@FunctionalInterface
public interface BlockStateProvider {
    /**
     * Returns the block for a position.
     *
     * @return the block state
     */
    IBlockState getState(Random random, BlockPos pos);

    /**
     * Returns a provider of one block.
     *
     * @param state the block state
     */
    static BlockStateProvider simple(IBlockState state) {
        Objects.requireNonNull(state, "state");

        return (random, pos) -> state;
    }

    /**
     * Returns a weighted choice of blocks.
     *
     * @param entries the blocks and their weights, with a positive total weight
     * @return the provider
     */
    static BlockStateProvider weighted(List<Weighted<IBlockState>> entries) {
        List<Weighted<IBlockState>> copy = List.copyOf(entries);

        if (Weighted.totalWeight(copy) == 0) {
            throw new IllegalArgumentException("Weighted list is empty");
        }

        return (random, pos) -> Weighted.choose(copy, random);
    }

    /**
     * Returns another provider's block with an integer property set to a sampled value, as modern vanilla sets the
     * age of cave vines. Blocks without the property are returned unchanged.
     *
     * @param propertyName the name of the integer property
     */
    static BlockStateProvider randomizedInt(BlockStateProvider source, String propertyName, IntProvider values) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(propertyName, "propertyName");
        Objects.requireNonNull(values, "values");

        return (random, pos) -> {
            IBlockState state = source.getState(random, pos);

            for (IProperty<?> property : state.getPropertyKeys()) {
                if (property instanceof PropertyInteger integer && property.getName().equals(propertyName)) {
                    return state.withProperty(integer, values.sample(random));
                }
            }

            return state;
        };
    }
}
