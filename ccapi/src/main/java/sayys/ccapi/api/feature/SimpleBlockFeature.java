package sayys.ccapi.api.feature;

import java.util.Objects;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockDoublePlant;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import sayys.ccapi.api.placement.BlockStateProvider;
import sayys.ccapi.api.placement.Feature;
import sayys.ccapi.api.placement.FeatureWrites;
import sayys.ccapi.api.placement.PlacementContext;

/**
 * Places one block, if it can stay there.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.feature.SimpleBlockFeature}. Survival is tested
 * with {@code canBlockStay} for plants and {@code canPlaceBlockAt} for other blocks; a full block survives anywhere.
 * Double plants get their upper half where the block above is free.</p>
 *
 * @param scheduleTick whether to schedule an update of the placed block, for blocks that settle on their own
 */
public record SimpleBlockFeature(BlockStateProvider toPlace, boolean scheduleTick) implements Feature {
    public SimpleBlockFeature {
        Objects.requireNonNull(toPlace, "toPlace");
    }

    /** Returns the feature without scheduled ticks. */
    public static SimpleBlockFeature of(BlockStateProvider toPlace) {
        return new SimpleBlockFeature(toPlace, false);
    }

    /**
     * Tests whether a block can stay at a position, with {@code canBlockStay} for plants and {@code canPlaceBlockAt}
     * for other blocks.
     *
     * @param state the block
     */
    static boolean canSurvive(World world, BlockPos pos, IBlockState state) {
        Block block = state.getBlock();

        if (block instanceof BlockBush bush && !(block instanceof BlockDoublePlant)) {
            return bush.canBlockStay(world, pos, state);
        }

        // Unlike modern vanilla's canSurvive, canPlaceBlockAt also requires a replaceable position.
        return state.isFullCube() || block.canPlaceBlockAt(world, pos);
    }

    @Override
    public boolean place(PlacementContext context, Random random, BlockPos origin) {
        World world = context.world();
        IBlockState state = this.toPlace.getState(random, origin);
        Block block = state.getBlock();

        if (!canSurvive(world, origin, state)) {
            return false;
        }

        if (block instanceof BlockDoublePlant) {
            BlockPos above = origin.up();

            if (!world.isAirBlock(above) && !world.getBlockState(above).getBlock().isReplaceable(world, above)) {
                return false;
            }

            world.setBlockState(
                origin,
                state.withProperty(BlockDoublePlant.HALF, BlockDoublePlant.EnumBlockHalf.LOWER),
                FeatureWrites.FLAGS
            );
            world.setBlockState(
                above,
                state.withProperty(BlockDoublePlant.HALF, BlockDoublePlant.EnumBlockHalf.UPPER),
                FeatureWrites.FLAGS
            );
        } else {
            world.setBlockState(origin, state, FeatureWrites.FLAGS);
        }

        if (this.scheduleTick) {
            world.scheduleUpdate(origin, world.getBlockState(origin).getBlock(), 1);
        }

        return true;
    }
}
