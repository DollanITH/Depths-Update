package sayys.ccapi.api.placement;

import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;

/**
 * A test of a block about to be replaced, such as an ore's target ({@link sayys.ccapi.api.feature.BlockReplacement}).
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest}. In place of
 * block tags, {@link #matches(Predicate)} takes any block test, such as a {@link sayys.ccapi.api.util.BlockSet}. Unlike
 * a {@link BlockPredicate}, it sees only the block it is given.</p>
 *
 * <pre>{@code
 * // 26.4's ice cave ores turn calcite and packed ice into stone only from y = 4 up.
 * RuleTest.allOf(RuleTest.matches(iceCaveRock), RuleTest.heightRange(4, 2031))
 * }</pre>
 */
@FunctionalInterface
public interface RuleTest {
    /**
     * Tests a block.
     *
     * @param state the block's state
     * @param random the random of the feature testing it
     * @return {@code true} if the block matches
     */
    boolean test(IBlockState state, BlockPos pos, Random random);

    /** Returns a test matching every block, vanilla's {@code always_true}. */
    static RuleTest alwaysTrue() {
        return (state, pos, random) -> true;
    }

    /**
     * Returns a test matching the blocks a block test matches, vanilla's {@code tag_match}.
     *
     * @param test the block test, such as a {@code BlockSet}
     */
    static RuleTest matches(Predicate<IBlockState> test) {
        Objects.requireNonNull(test, "test");

        return (state, pos, random) -> test.test(state);
    }

    /** Returns a test matching every state of a block, vanilla's {@code block_match}. */
    static RuleTest matchesBlock(Block block) {
        Objects.requireNonNull(block, "block");

        return (state, pos, random) -> state.getBlock() == block;
    }

    /** Returns a test matching one state, vanilla's {@code blockstate_match}. */
    static RuleTest matchesState(IBlockState target) {
        Objects.requireNonNull(target, "target");

        return (state, pos, random) -> state == target;
    }

    /**
     * Returns a test matching every state of a block with a chance, vanilla's {@code random_block_match}. It draws
     * from the random only for the block it names.
     *
     * @param probability the chance, from 0 to 1
     */
    static RuleTest randomBlockMatch(Block block, float probability) {
        Objects.requireNonNull(block, "block");
        requireProbability(probability);

        return (state, pos, random) -> state.getBlock() == block && random.nextFloat() < probability;
    }

    /**
     * Returns a test matching one state with a chance, vanilla's {@code random_blockstate_match}. It draws from the
     * random only for the state it names.
     *
     * @param probability the chance, from 0 to 1
     */
    static RuleTest randomStateMatch(IBlockState target, float probability) {
        Objects.requireNonNull(target, "target");
        requireProbability(probability);

        return (state, pos, random) -> state == target && random.nextFloat() < probability;
    }

    /**
     * Returns a test matching blocks within a height range, vanilla's {@code height_match}. The bounds are absolute
     * Y values, as vanilla's, not anchors: vanilla writes {@code 2031} and {@code -2032} for "no bound".
     *
     * @param minInclusive the lowest Y
     * @param maxInclusive the highest Y
     */
    static RuleTest heightRange(int minInclusive, int maxInclusive) {
        return (state, pos, random) -> pos.getY() >= minInclusive && pos.getY() <= maxInclusive;
    }

    /**
     * Returns a test matching blocks that every given test matches, in order, vanilla's {@code all_of}. It stops at
     * the first test that fails, so later tests draw nothing then.
     */
    static RuleTest allOf(RuleTest... tests) {
        List<RuleTest> list = List.of(tests);

        return (state, pos, random) -> {
            for (RuleTest test : list) {
                if (!test.test(state, pos, random)) {
                    return false;
                }
            }

            return true;
        };
    }

    /**
     * Returns a test matching blocks that at least one given test matches, in order, vanilla's {@code any_of}. It
     * stops at the first test that matches.
     */
    static RuleTest anyOf(RuleTest... tests) {
        List<RuleTest> list = List.of(tests);

        return (state, pos, random) -> {
            for (RuleTest test : list) {
                if (test.test(state, pos, random)) {
                    return true;
                }
            }

            return false;
        };
    }

    /**
     * Returns a test matching blocks another test does not match, vanilla's {@code not}.
     *
     * @return the negated test
     */
    static RuleTest not(RuleTest test) {
        Objects.requireNonNull(test, "test");

        return (state, pos, random) -> !test.test(state, pos, random);
    }

    private static void requireProbability(float probability) {
        if (!(probability >= 0.0F && probability <= 1.0F)) {
            throw new IllegalArgumentException("Probability must lie within 0 and 1: " + probability);
        }
    }
}
