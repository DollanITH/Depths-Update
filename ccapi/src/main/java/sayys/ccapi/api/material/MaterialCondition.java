package sayys.ccapi.api.material;

import java.util.Objects;
import java.util.function.Predicate;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;

import sayys.ccapi.api.noise.Noise;
import sayys.ccapi.api.noise.NormalNoise;
import sayys.ccapi.api.noise.PositionalRandomFactory;
import sayys.ccapi.api.placement.VerticalAnchor;

/**
 * A condition of a {@link MaterialRule}, tested per block.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.material.condition.MaterialCondition}, with the
 * conditions the underground needs; the surface ones (floor, ceiling, steep, water) are left out, as classic terrain
 * keeps 1.12.2's surface.</p>
 */
@FunctionalInterface
public interface MaterialCondition {
    /**
     * Compiles the condition for a world.
     *
     * @param setup the world's setup
     * @return the test
     */
    Test compile(MaterialSetup setup);

    /** A compiled condition. */
    @FunctionalInterface
    interface Test {
        /**
         * Tests a block.
         *
         * @param context the chunk's context
         * @param x the block X coordinate
         * @param y the block Y coordinate
         * @param z the block Z coordinate
         * @return {@code true} if the condition holds
         */
        boolean test(MaterialContext context, int x, int y, int z);
    }

    /**
     * True where the biome at the block is one of a set: the 3D biome in dimensions that have them, so cave biomes can
     * have stone of their own.
     *
     * @return the condition
     */
    static MaterialCondition biome(Predicate<Biome> biomes) {
        Objects.requireNonNull(biomes, "biomes");

        return setup -> (context, x, y, z) -> biomes.test(context.biome(x, y, z));
    }

    /**
     * True where the block being decided is one of a set, as it is before the rules, such as stone but not another
     * mod's base stone.
     *
     * @return the condition
     */
    static MaterialCondition block(Predicate<IBlockState> blocks) {
        Objects.requireNonNull(blocks, "blocks");

        return setup -> (context, x, y, z) -> blocks.test(context.block());
    }

    /**
     * True where a noise, sampled at the block, lies in a range, as modern vanilla's {@code noiseCondition3d}.
     *
     * @param id the noise's id, which seeds it
     * @param min the lowest value, inclusive
     * @param max the highest value, inclusive
     * @return the condition
     */
    static MaterialCondition noise3d(ResourceLocation id, NormalNoise noise, double min, double max) {
        return setup -> {
            Noise sampled = setup.density().noise(id, noise);

            return (context, x, y, z) -> {
                double value = sampled.get(x, y, z);

                return value >= min && value <= max;
            };
        };
    }

    /**
     * True where a noise, sampled at the block's column at {@code y = 0}, lies in a range, as modern vanilla's
     * {@code noiseCondition2d}.
     *
     * @param id the noise's id, which seeds it
     * @param min the lowest value, inclusive
     * @param max the highest value, inclusive
     * @return the condition
     */
    static MaterialCondition noise2d(ResourceLocation id, NormalNoise noise, double min, double max) {
        return setup -> {
            Noise sampled = setup.density().noise(id, noise);

            return (context, x, y, z) -> {
                double value = sampled.get(x, 0.0, z);

                return value >= min && value <= max;
            };
        };
    }

    /**
     * True at and below one height and false at and above another, with a chance falling linearly between them,
     * drawn per block from a named positional random, as modern vanilla's {@code verticalGradient}.
     *
     * @param randomName the name of the random, such as {@code minecraft:deepslate}
     * @param trueAtAndBelow the height up to which it always holds
     * @param falseAtAndAbove the height from which it never holds
     * @return the condition
     */
    static MaterialCondition verticalGradient(
        ResourceLocation randomName,
        VerticalAnchor trueAtAndBelow,
        VerticalAnchor falseAtAndAbove
    ) {
        Objects.requireNonNull(randomName, "randomName");

        return setup -> {
            int low = trueAtAndBelow.resolveY(setup.generation());
            int high = falseAtAndAbove.resolveY(setup.generation());
            PositionalRandomFactory random = setup.random(randomName);

            return (context, x, y, z) -> {
                if (y <= low) {
                    return true;
                }

                if (y >= high) {
                    return false;
                }

                double probability = 1.0 - (double) (y - low) / (high - low);

                return random.at(x, y, z).nextFloat() < probability;
            };
        };
    }

    /**
     * True at and above a height.
     *
     * @param anchor the height
     * @return the condition
     */
    static MaterialCondition yAtOrAbove(VerticalAnchor anchor) {
        return setup -> {
            int min = anchor.resolveY(setup.generation());

            return (context, x, y, z) -> y >= min;
        };
    }

    /**
     * True where another condition is false.
     *
     * @return the negated condition
     */
    static MaterialCondition not(MaterialCondition condition) {
        Objects.requireNonNull(condition, "condition");

        return setup -> {
            Test test = condition.compile(setup);

            return (context, x, y, z) -> !test.test(context, x, y, z);
        };
    }
}
