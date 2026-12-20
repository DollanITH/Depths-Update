package sayys.ccapi.api.material;

import java.util.List;
import java.util.Objects;

import net.minecraft.block.state.IBlockState;
import org.jspecify.annotations.Nullable;

/**
 * A rule that decides what a block of base stone becomes in a new chunk, or leaves it to the next rule.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.material.rule.MaterialRule}. Register rules
 * with {@link MaterialRules}.</p>
 */
@FunctionalInterface
public interface MaterialRule {
    /**
     * Compiles the rule for a world.
     *
     * @param setup the world's setup
     * @return the evaluator
     */
    Evaluator compile(MaterialSetup setup);

    /** A compiled rule. */
    @FunctionalInterface
    interface Evaluator {
        /**
         * Decides a block.
         *
         * @param context the chunk's context
         * @param x the block X coordinate
         * @param y the block Y coordinate
         * @param z the block Z coordinate
         * @return the block, or {@code null} to leave it to the next rule
         */
        @Nullable
        IBlockState apply(MaterialContext context, int x, int y, int z);
    }

    /**
     * A rule that always answers with a block.
     *
     * @param state the block
     */
    static MaterialRule block(IBlockState state) {
        Objects.requireNonNull(state, "state");

        return setup -> (context, x, y, z) -> state;
    }

    /**
     * A rule that answers with another where a condition holds.
     *
     * @param then the rule where it holds
     */
    static MaterialRule ifTrue(MaterialCondition condition, MaterialRule then) {
        Objects.requireNonNull(condition, "condition");
        Objects.requireNonNull(then, "then");

        return setup -> {
            MaterialCondition.Test test = condition.compile(setup);
            Evaluator next = then.compile(setup);

            return (context, x, y, z) -> test.test(context, x, y, z) ? next.apply(context, x, y, z) : null;
        };
    }

    /** A rule that asks rules in turn, the first that answers winning. */
    static MaterialRule sequence(MaterialRule... rules) {
        List<MaterialRule> list = List.of(rules);

        return setup -> {
            Evaluator[] evaluators = list.stream().map(rule -> rule.compile(setup)).toArray(Evaluator[]::new);

            return (context, x, y, z) -> {
                for (Evaluator evaluator : evaluators) {
                    IBlockState state = evaluator.apply(context, x, y, z);

                    if (state != null) {
                        return state;
                    }
                }

                return null;
            };
        };
    }
}
