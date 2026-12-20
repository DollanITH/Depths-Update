package sayys.ccapi.api.feature;

import java.util.Objects;
import java.util.Random;
import java.util.function.Predicate;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.template.Template;
import org.jspecify.annotations.Nullable;

import sayys.ccapi.api.Experimental;
import sayys.ccapi.api.placement.BlockPredicate;

/**
 * Changes or drops the blocks of a template as it is placed, as modern vanilla's {@code StructureProcessor}.
 *
 * <p>{@link TemplateFeature} and {@link FossilFeature} run their processors in order, each on what the one before
 * returned.</p>
 */
@FunctionalInterface
@Experimental
public interface TemplateProcessor {
    /**
     * Processes a block of a template.
     *
     * @param pos the position the block goes to
     * @param block the block from the template, or from the processor before
     * @param random the random of the placement
     * @return the block to place, or {@code null} to leave the position as it is
     */
    Template.@Nullable BlockInfo process(World world, BlockPos pos, Template.BlockInfo block, Random random);

    /**
     * Returns a processor keeping each block with a chance, so that the rest of the template decays.
     *
     * @param integrity the chance a block is kept, from 0 to 1
     * @throws IllegalArgumentException if the chance is outside 0 to 1
     */
    static TemplateProcessor integrity(float integrity) {
        if (!(integrity >= 0.0F && integrity <= 1.0F)) {
            throw new IllegalArgumentException("Integrity must be from 0 to 1: " + integrity);
        }

        return (world, pos, block, random) -> random.nextFloat() > integrity ? null : block;
    }

    /**
     * Returns a processor that keeps positions holding protected blocks as they are.
     *
     * @param isProtected the test of the position in the world
     */
    static TemplateProcessor protect(BlockPredicate isProtected) {
        Objects.requireNonNull(isProtected, "isProtected");

        return (world, pos, block, random) -> isProtected.test(world, pos) ? null : block;
    }

    /**
     * Returns a processor that places another block for the template's blocks that match.
     *
     * @param match the test of the template's block
     * @param replacement the block placed instead
     */
    static TemplateProcessor replace(Predicate<IBlockState> match, IBlockState replacement) {
        Objects.requireNonNull(match, "match");
        Objects.requireNonNull(replacement, "replacement");

        return (world, pos, block, random) -> match.test(block.blockState)
            ? new Template.BlockInfo(block.pos, replacement, null)
            : block;
    }
}
