package sayys.ccapi.api.feature;

import java.util.Objects;
import java.util.function.Predicate;

import net.minecraft.block.state.IBlockState;

import sayys.ccapi.api.placement.RuleTest;

/**
 * A block an ore replaces, and the block it places there.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.feature.BlockReplacement}.</p>
 *
 * @param target matches the blocks to replace
 * @param state the block placed there
 */
public record BlockReplacement(RuleTest target, IBlockState state) {
    public BlockReplacement {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(state, "state");
    }

    /**
     * Returns a replacement.
     *
     * @param target matches the blocks to replace
     * @param state the block placed there
     */
    public static BlockReplacement replace(RuleTest target, IBlockState state) {
        return new BlockReplacement(target, state);
    }

    /**
     * Returns a replacement of the blocks a block test matches, wherever they are.
     *
     * @param target matches the blocks to replace, such as a {@code BlockSet}
     * @param state the block placed there
     */
    public static BlockReplacement replace(Predicate<IBlockState> target, IBlockState state) {
        return new BlockReplacement(RuleTest.matches(target), state);
    }
}
