package sayys.ccapi.api.feature;

import java.util.HashSet;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;

import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import sayys.ccapi.api.placement.BlockStateProvider;
import sayys.ccapi.api.placement.Feature;
import sayys.ccapi.api.placement.FeatureWrites;
import sayys.ccapi.api.placement.IntProvider;
import sayys.ccapi.api.placement.PlacedFeature;
import sayys.ccapi.api.placement.PlacementContext;

/**
 * Covers a patch of a cave's floor or ceiling with a ground block, such as moss or clay, and places vegetation on part
 * of it.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.feature.VegetationPatchFeature}.</p>
 */
public class VegetationPatchFeature implements Feature {
    private final Predicate<IBlockState> replaceable;
    private final BlockStateProvider groundState;
    private final PlacedFeature vegetationFeature;
    private final CaveSurface surface;
    private final IntProvider depth;
    private final float extraBottomBlockChance;
    private final int verticalRange;
    private final float vegetationChance;
    private final IntProvider xzRadius;
    private final float extraEdgeColumnChance;

    /**
     * Creates the feature.
     *
     * @param replaceable the blocks the ground may replace
     * @param vegetationFeature the vegetation, placed in front of covered surface blocks
     * @param surface the floor or the ceiling
     * @param depth how deep the ground is laid
     * @param extraBottomBlockChance the chance of one more ground block in a column
     * @param verticalRange how far the surface is searched from the origin's height
     * @param vegetationChance the chance of vegetation on a covered surface block
     * @param xzRadius the radius of the patch, sampled for X and Z apart
     * @param extraEdgeColumnChance the chance that a column of the patch's edge is covered
     */
    public VegetationPatchFeature(
        Predicate<IBlockState> replaceable,
        BlockStateProvider groundState,
        PlacedFeature vegetationFeature,
        CaveSurface surface,
        IntProvider depth,
        float extraBottomBlockChance,
        int verticalRange,
        float vegetationChance,
        IntProvider xzRadius,
        float extraEdgeColumnChance
    ) {
        this.replaceable = Objects.requireNonNull(replaceable, "replaceable");
        this.groundState = Objects.requireNonNull(groundState, "groundState");
        this.vegetationFeature = Objects.requireNonNull(vegetationFeature, "vegetationFeature");
        this.surface = Objects.requireNonNull(surface, "surface");
        this.depth = Objects.requireNonNull(depth, "depth");
        this.extraBottomBlockChance = extraBottomBlockChance;
        this.verticalRange = verticalRange;
        this.vegetationChance = vegetationChance;
        this.xzRadius = Objects.requireNonNull(xzRadius, "xzRadius");
        this.extraEdgeColumnChance = extraEdgeColumnChance;
    }

    @Override
    public boolean place(PlacementContext context, Random random, BlockPos origin) {
        int xRadius = this.xzRadius.sample(random) + 1;
        int zRadius = this.xzRadius.sample(random) + 1;
        Set<BlockPos> covered = this.placeGroundPatch(context, random, origin, xRadius, zRadius);

        for (BlockPos pos : covered) {
            if (this.vegetationChance > 0.0F && random.nextFloat() < this.vegetationChance) {
                this.placeVegetation(context, random, pos);
            }
        }

        return !covered.isEmpty();
    }

    /**
     * Lays the ground of the patch.
     *
     * @param origin the center of the patch
     * @param xRadius the radius along X
     * @param zRadius the radius along Z
     * @return the covered surface blocks
     */
    protected Set<BlockPos> placeGroundPatch(
        PlacementContext context,
        Random random,
        BlockPos origin,
        int xRadius,
        int zRadius
    ) {
        World world = context.world();
        EnumFacing inwards = this.surface.direction();
        EnumFacing outwards = inwards.getOpposite();
        Set<BlockPos> covered = new HashSet<>();

        for (int dx = -xRadius; dx <= xRadius; dx++) {
            boolean xEdge = dx == -xRadius || dx == xRadius;

            for (int dz = -zRadius; dz <= zRadius; dz++) {
                boolean zEdge = dz == -zRadius || dz == zRadius;
                boolean corner = xEdge && zEdge;
                boolean edge = (xEdge || zEdge) && !corner;

                if (corner
                    || edge
                        && (this.extraEdgeColumnChance == 0.0F || random.nextFloat() > this.extraEdgeColumnChance)) {
                    continue;
                }

                BlockPos pos = origin.add(dx, 0, dz);

                if (!context.isWritable(pos)) {
                    continue;
                }

                for (int offset = 0; world.isAirBlock(pos) && offset < this.verticalRange; offset++) {
                    pos = pos.offset(inwards);
                }

                for (int offset = 0; !world.isAirBlock(pos) && offset < this.verticalRange; offset++) {
                    pos = pos.offset(outwards);
                }

                BlockPos below = pos.offset(inwards);

                if (world.isAirBlock(pos) && isFaceSturdy(world, below, outwards)) {
                    int depth = this.depth.sample(random) + (this.extraBottomBlockChance > 0.0F
                        && random.nextFloat() < this.extraBottomBlockChance ? 1 : 0);

                    if (this.placeGround(world, random, below, depth)) {
                        covered.add(below);
                    }
                }
            }
        }

        return covered;
    }

    /**
     * Places the vegetation in front of a covered surface block.
     *
     * @param surfacePos the covered surface block
     * @return {@code true} if the vegetation was placed
     */
    protected boolean placeVegetation(PlacementContext context, Random random, BlockPos surfacePos) {
        return this.vegetationFeature.place(context, random, surfacePos.offset(this.surface.direction().getOpposite()));
    }

    private boolean placeGround(World world, Random random, BlockPos start, int depth) {
        BlockPos pos = start;

        for (int i = 0; i < depth; i++) {
            IBlockState state = this.groundState.getState(random, pos);
            IBlockState current = world.getBlockState(pos);

            // As in vanilla, a block already of the ground's kind is skipped without moving on.
            if (state.getBlock() != current.getBlock()) {
                if (!this.replaceable.test(current)) {
                    return i != 0;
                }

                world.setBlockState(pos, state, FeatureWrites.FLAGS);
                pos = pos.offset(this.surface.direction());
            }
        }

        return true;
    }

    /** Tests whether a block's face is a full, solid face, as modern vanilla's {@code isFaceSturdy}. */
    protected static boolean isFaceSturdy(World world, BlockPos pos, EnumFacing face) {
        return world.getBlockState(pos).getBlockFaceShape(world, pos, face) == BlockFaceShape.SOLID;
    }
}
