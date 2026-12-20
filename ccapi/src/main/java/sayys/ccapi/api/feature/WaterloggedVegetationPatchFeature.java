package sayys.ccapi.api.feature;

import java.util.HashSet;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import sayys.ccapi.api.placement.BlockStateProvider;
import sayys.ccapi.api.placement.FeatureWrites;
import sayys.ccapi.api.placement.IntProvider;
import sayys.ccapi.api.placement.PlacedFeature;
import sayys.ccapi.api.placement.PlacementContext;

/**
 * A {@link VegetationPatchFeature} that turns the enclosed part of its patch into a pool with the vegetation growing in
 * the water.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.feature.WaterloggedVegetationPatchFeature}.
 * 1.12.2 has no waterlogged states, so a {@link Waterlogger} decides how the vegetation holds water, for example with
 * Fluidlogged API.</p>
 */
public class WaterloggedVegetationPatchFeature extends VegetationPatchFeature {
    private static final EnumFacing[] EXPOSED_SIDES = {
        EnumFacing.NORTH,
        EnumFacing.EAST,
        EnumFacing.SOUTH,
        EnumFacing.WEST,
        EnumFacing.DOWN};

    private final Waterlogger waterlogger;

    /**
     * Creates the feature.
     *
     * @param replaceable the blocks the ground may replace
     * @param vegetationFeature the vegetation, placed in the water
     * @param surface the floor or the ceiling
     * @param depth how deep the ground is laid
     * @param extraBottomBlockChance the chance of one more ground block in a column
     * @param verticalRange how far the surface is searched from the origin's height
     * @param vegetationChance the chance of vegetation on a block of water
     * @param xzRadius the radius of the patch, sampled for X and Z apart
     * @param extraEdgeColumnChance the chance that a column of the patch's edge is covered
     * @param waterlogger receives each vegetation block placed in the water
     */
    public WaterloggedVegetationPatchFeature(
        Predicate<IBlockState> replaceable,
        BlockStateProvider groundState,
        PlacedFeature vegetationFeature,
        CaveSurface surface,
        IntProvider depth,
        float extraBottomBlockChance,
        int verticalRange,
        float vegetationChance,
        IntProvider xzRadius,
        float extraEdgeColumnChance,
        Waterlogger waterlogger
    ) {
        super(
            replaceable,
            groundState,
            vegetationFeature,
            surface,
            depth,
            extraBottomBlockChance,
            verticalRange,
            vegetationChance,
            xzRadius,
            extraEdgeColumnChance
        );
        this.waterlogger = Objects.requireNonNull(waterlogger, "waterlogger");
    }

    @Override
    protected Set<BlockPos> placeGroundPatch(
        PlacementContext context,
        Random random,
        BlockPos origin,
        int xRadius,
        int zRadius
    ) {
        Set<BlockPos> covered = super.placeGroundPatch(context, random, origin, xRadius, zRadius);
        Set<BlockPos> water = new HashSet<>();
        World world = context.world();

        for (BlockPos pos : covered) {
            if (!isExposed(world, pos)) {
                water.add(pos);
            }
        }

        for (BlockPos pos : water) {
            world.setBlockState(pos, Blocks.WATER.getDefaultState(), FeatureWrites.FLAGS);
        }

        return water;
    }

    @Override
    protected boolean placeVegetation(PlacementContext context, Random random, BlockPos waterPos) {
        if (!super.placeVegetation(context, random, waterPos.down())) {
            return false;
        }

        this.waterlogger.waterlog(context.world(), waterPos);

        return true;
    }

    private static boolean isExposed(World world, BlockPos pos) {
        for (EnumFacing side : EXPOSED_SIDES) {
            if (!isFaceSturdy(world, pos.offset(side), side.getOpposite())) {
                return true;
            }
        }

        return false;
    }

    /** Waterlogs the vegetation a pool's water was replaced with. */
    @FunctionalInterface
    public interface Waterlogger {
        /** Leaves the vegetation as placed. */
        Waterlogger NONE = (world, pos) -> {};

        /**
         * Waterlogs the block at a position.
         *
         * @param pos the position of the vegetation, where the water was
         */
        void waterlog(World world, BlockPos pos);
    }
}
