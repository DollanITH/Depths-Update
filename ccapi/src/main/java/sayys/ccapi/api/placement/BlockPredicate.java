package sayys.ccapi.api.placement;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import sayys.ccapi.api.CCAPI;

/**
 * A test of a position in a world, used by placement modifiers to find or check where features go.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate}. Offsets
 * are applied with {@link #offset(int, int, int)} instead of a parameter of each predicate.</p>
 */
@FunctionalInterface
public interface BlockPredicate {
    /**
     * Tests a position.
     *
     * @return {@code true} if the position matches
     */
    boolean test(World world, BlockPos pos);

    /**
     * Returns a predicate testing the position at an offset from the tested one.
     *
     * @param x the X offset
     * @param y the Y offset
     * @param z the Z offset
     */
    default BlockPredicate offset(int x, int y, int z) {
        return (world, pos) -> this.test(world, pos.add(x, y, z));
    }

    /** Returns a predicate matching every position. */
    static BlockPredicate alwaysTrue() {
        return (world, pos) -> true;
    }

    /**
     * Returns a predicate matching the block state at the position.
     *
     * @param test the test of the block state
     */
    static BlockPredicate matchesState(Predicate<IBlockState> test) {
        return (world, pos) -> test.test(world.getBlockState(pos));
    }

    /** Returns a predicate matching positions holding one of the given blocks. */
    static BlockPredicate matchesBlocks(Block... blocks) {
        Set<Block> set = Set.of(blocks);

        return matchesState(state -> set.contains(state.getBlock()));
    }

    /** Returns a predicate matching air, as {@code Block#isAir} defines it. */
    static BlockPredicate air() {
        return (world, pos) -> {
            IBlockState state = world.getBlockState(pos);

            return state.getBlock().isAir(state, world, pos);
        };
    }

    /**
     * Returns a predicate matching solid blocks: blocks whose material is solid, the 1.12.2 counterpart of
     * modern vanilla's {@code BlockState#isSolid}.
     */
    static BlockPredicate solid() {
        return matchesState(state -> state.getMaterial().isSolid());
    }

    /** Returns a predicate matching blocks that placing another block replaces, such as air, fluids and grass. */
    static BlockPredicate replaceable() {
        return (world, pos) -> world.getBlockState(pos).getBlock().isReplaceable(world, pos);
    }

    /** Returns a predicate matching positions without a fluid. */
    static BlockPredicate noFluid() {
        return matchesState(state -> !state.getMaterial().isLiquid());
    }

    /**
     * Returns a predicate matching blocks whose material blocks movement, which also stops fluids from flowing:
     * 1.12.2's counterpart of modern vanilla's {@code blocks_motion} and {@code blocks_fluid_flow}.
     */
    static BlockPredicate blocksMotion() {
        return matchesState(state -> state.getMaterial().blocksMovement());
    }

    /**
     * Returns a predicate matching blocks with a full, solid face in a direction.
     *
     * @param direction the face
     */
    static BlockPredicate hasSturdyFace(EnumFacing direction) {
        return (world, pos) -> world.getBlockState(pos)
            .getBlockFaceShape(world, pos, direction) == BlockFaceShape.SOLID;
    }

    /** Returns a predicate matching positions where a block can be placed. */
    static BlockPredicate wouldSurvive(Block block) {
        return block::canPlaceBlockAt;
    }

    /** Returns a predicate matching positions inside the world's height. */
    static BlockPredicate insideWorld() {
        return (world, pos) -> CCAPI.getHeightInfo(world).isInBounds(pos.getY());
    }

    /**
     * Returns a predicate matching positions within a height range.
     *
     * @param minInclusive the lowest Y
     * @param maxInclusive the highest Y
     */
    static BlockPredicate heightRange(VerticalAnchor minInclusive, VerticalAnchor maxInclusive) {
        return (world, pos) -> {
            WorldGenerationContext context = WorldGenerationContext.of(world);

            return pos.getY() >= minInclusive.resolveY(context) && pos.getY() <= maxInclusive.resolveY(context);
        };
    }

    /** Returns a predicate matching positions that every given predicate matches. */
    static BlockPredicate allOf(BlockPredicate... predicates) {
        List<BlockPredicate> list = List.of(predicates);

        return (world, pos) -> {
            for (BlockPredicate predicate : list) {
                if (!predicate.test(world, pos)) {
                    return false;
                }
            }

            return true;
        };
    }

    /** Returns a predicate matching positions that at least one given predicate matches. */
    static BlockPredicate anyOf(BlockPredicate... predicates) {
        List<BlockPredicate> list = List.of(predicates);

        return (world, pos) -> {
            for (BlockPredicate predicate : list) {
                if (predicate.test(world, pos)) {
                    return true;
                }
            }

            return false;
        };
    }

    /**
     * Returns a predicate matching positions another predicate does not match.
     *
     * @return the negated predicate
     */
    static BlockPredicate not(BlockPredicate predicate) {
        return (world, pos) -> !predicate.test(world, pos);
    }
}
