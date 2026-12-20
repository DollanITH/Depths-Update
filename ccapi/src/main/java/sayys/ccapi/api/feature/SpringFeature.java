package sayys.ccapi.api.feature;

import java.util.Objects;
import java.util.Random;
import java.util.function.Predicate;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import sayys.ccapi.api.Experimental;
import sayys.ccapi.api.placement.Feature;
import sayys.ccapi.api.placement.FeatureWrites;
import sayys.ccapi.api.placement.PlacementContext;

/**
 * A fluid source in a wall, floor or ceiling of rock, flowing out of its open sides.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.feature.SpringFeature}. Unlike 1.12.2's own
 * springs, it can open in any rock given to it.</p>
 *
 * @param fluid the fluid's block, in its flowing form so that it flows on: {@code Blocks.FLOWING_WATER}
 * @param validBlocks the rock the spring opens in
 * @param requiresBlockBelow whether the block below must be such rock, or may be open
 * @param rockCount how many of the four sides and the block below must be such rock
 * @param holeCount how many of them must be air
 */
@Experimental
public record SpringFeature(
    IBlockState fluid,
    Predicate<IBlockState> validBlocks,
    boolean requiresBlockBelow,
    int rockCount,
    int holeCount
) implements Feature {
    private static final EnumFacing[] OPENINGS = {
        EnumFacing.WEST,
        EnumFacing.EAST,
        EnumFacing.NORTH,
        EnumFacing.SOUTH,
        EnumFacing.DOWN};

    public SpringFeature {
        Objects.requireNonNull(fluid, "fluid");
        Objects.requireNonNull(validBlocks, "validBlocks");

        if (rockCount < 0 || holeCount < 0 || rockCount + holeCount > OPENINGS.length) {
            throw new IllegalArgumentException(
                "Rock and hole counts must add up to at most "
                    + OPENINGS.length
                    + ": "
                    + rockCount
                    + " and "
                    + holeCount
            );
        }
    }

    /**
     * Creates a spring as modern vanilla's in the Overworld: rock below and on three sides, and one open side.
     *
     * @param fluid the fluid's block, in its flowing form
     * @param validBlocks the rock the spring opens in
     */
    public SpringFeature(IBlockState fluid, Predicate<IBlockState> validBlocks) {
        this(fluid, validBlocks, true, 4, 1);
    }

    @Override
    public boolean place(PlacementContext context, Random random, BlockPos origin) {
        if (!context.isWritableWithSides(origin)) {
            return false;
        }

        World world = context.world();
        IBlockState current = world.getBlockState(origin);

        if (!this.isRock(world, origin.up())
            || this.requiresBlockBelow && !this.isRock(world, origin.down())
            || !world.isAirBlock(origin) && !this.validBlocks.test(current)) {
            return false;
        }

        int rocks = 0;
        int holes = 0;

        for (EnumFacing facing : OPENINGS) {
            BlockPos side = origin.offset(facing);

            if (this.isRock(world, side)) {
                rocks++;
            }

            if (world.isAirBlock(side)) {
                holes++;
            }
        }

        if (rocks != this.rockCount || holes != this.holeCount) {
            return false;
        }

        world.setBlockState(origin, this.fluid, FeatureWrites.FLAGS);
        world.scheduleUpdate(origin, this.fluid.getBlock(), 0);

        return true;
    }

    private boolean isRock(World world, BlockPos pos) {
        return this.validBlocks.test(world.getBlockState(pos));
    }
}
