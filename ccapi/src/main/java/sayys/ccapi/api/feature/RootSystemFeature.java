package sayys.ccapi.api.feature;

import java.util.Objects;
import java.util.Random;
import java.util.function.Predicate;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import sayys.ccapi.api.placement.BlockPredicate;
import sayys.ccapi.api.placement.BlockStateProvider;
import sayys.ccapi.api.placement.Feature;
import sayys.ccapi.api.placement.FeatureWrites;
import sayys.ccapi.api.placement.Heightmap;
import sayys.ccapi.api.placement.PlacedFeature;
import sayys.ccapi.api.placement.PlacementContext;

/**
 * Grows a tree on the surface above a cave, with a column of root blocks down to the ceiling and hanging roots below
 * it, as the rooted azalea trees of lush caves.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.feature.RootSystemFeature}. The origin is a
 * position on the ceiling; without a place for the tree within {@code rootColumnMaxHeight} blocks above it, nothing is
 * placed.</p>
 *
 * @param requiredVerticalSpaceForTree the free blocks needed above the tree's position
 * @param levelTestDistance the distance of four test positions around the tree's position, {@code 0} for none
 * @param maxLevelDeviation how far below and above a test position the ground and free space are expected
 * @param rootRadius the spread of root blocks around the column
 * @param rootReplaceable the blocks root blocks may replace
 * @param rootPlacementAttempts the root blocks tried per height of the column
 * @param rootColumnMaxHeight how far up the tree is searched
 * @param hangingRootRadius the spread of hanging roots around the origin
 * @param hangingRootsVerticalSpan the vertical spread of hanging roots around the origin
 * @param hangingRootPlacementAttempts the hanging roots tried
 * @param allowedVerticalWaterForTree how many blocks above the ground may be water at the tree's position
 * @param allowedTreePosition tests the tree's position
 */
public record RootSystemFeature(
    PlacedFeature treeFeature,
    int requiredVerticalSpaceForTree,
    int levelTestDistance,
    int maxLevelDeviation,
    int rootRadius,
    Predicate<IBlockState> rootReplaceable,
    BlockStateProvider rootStateProvider,
    int rootPlacementAttempts,
    int rootColumnMaxHeight,
    int hangingRootRadius,
    int hangingRootsVerticalSpan,
    BlockStateProvider hangingRootStateProvider,
    int hangingRootPlacementAttempts,
    int allowedVerticalWaterForTree,
    BlockPredicate allowedTreePosition
) implements Feature {
    public RootSystemFeature {
        Objects.requireNonNull(treeFeature, "treeFeature");
        Objects.requireNonNull(rootReplaceable, "rootReplaceable");
        Objects.requireNonNull(rootStateProvider, "rootStateProvider");
        Objects.requireNonNull(hangingRootStateProvider, "hangingRootStateProvider");
        Objects.requireNonNull(allowedTreePosition, "allowedTreePosition");

        if (rootRadius < 1 || hangingRootRadius < 1 || hangingRootsVerticalSpan < 1) {
            throw new IllegalArgumentException("Radii and spans must be positive");
        }
    }

    @Override
    public boolean place(PlacementContext context, Random random, BlockPos origin) {
        if (!context.world().isAirBlock(origin)) {
            return false;
        }

        if (this.placeDirtAndTree(context, random, origin)) {
            this.placeRoots(context, random, origin);
        }

        return true;
    }

    private boolean spaceForTree(World world, BlockPos pos) {
        for (int i = 1; i <= this.requiredVerticalSpaceForTree; i++) {
            IBlockState state = world.getBlockState(pos.up(i));

            if (state.getMaterial() != Material.AIR
                && (i + 1 > this.allowedVerticalWaterForTree || state.getMaterial() != Material.WATER)) {
                return false;
            }
        }

        if (this.levelTestDistance > 0) {
            for (EnumFacing side : EnumFacing.Plane.HORIZONTAL) {
                BlockPos corner = pos.offset(side, this.levelTestDistance);

                if (world.isAirBlock(corner.down(this.maxLevelDeviation))
                    || !world.isAirBlock(corner.up(this.maxLevelDeviation))) {
                    return false;
                }
            }
        }

        return true;
    }

    private boolean placeDirtAndTree(PlacementContext context, Random random, BlockPos origin) {
        World world = context.world();
        int surface = context.getHeight(Heightmap.WORLD_SURFACE, origin.getX(), origin.getZ());
        BlockPos pos = origin;

        for (int y = 0; y < this.rootColumnMaxHeight; y++) {
            pos = pos.up();

            if (surface < pos.getY()) {
                return false;
            }

            if (this.allowedTreePosition.test(world, pos) && this.spaceForTree(world, pos)) {
                IBlockState below = world.getBlockState(pos.down());

                if (below.getMaterial() == Material.LAVA || !below.getMaterial().isSolid()) {
                    return false;
                }

                if (this.treeFeature.place(context, random, pos)) {
                    this.placeDirt(context, random, origin, origin.getY() + y);

                    return true;
                }
            }
        }

        return false;
    }

    private void placeDirt(PlacementContext context, Random random, BlockPos origin, int targetHeight) {
        World world = context.world();

        for (int y = origin.getY(); y < targetHeight; y++) {
            for (int i = 0; i < this.rootPlacementAttempts; i++) {
                BlockPos pos = new BlockPos(
                    origin.getX() + random.nextInt(this.rootRadius) - random.nextInt(this.rootRadius),
                    y,
                    origin.getZ() + random.nextInt(this.rootRadius) - random.nextInt(this.rootRadius)
                );

                if (context.isWritable(pos) && this.rootReplaceable.test(world.getBlockState(pos))) {
                    world.setBlockState(pos, this.rootStateProvider.getState(random, pos), FeatureWrites.FLAGS);
                }
            }
        }
    }

    private void placeRoots(PlacementContext context, Random random, BlockPos origin) {
        World world = context.world();

        for (int i = 0; i < this.hangingRootPlacementAttempts; i++) {
            BlockPos pos = origin.add(
                random.nextInt(this.hangingRootRadius) - random.nextInt(this.hangingRootRadius),
                random.nextInt(this.hangingRootsVerticalSpan) - random.nextInt(this.hangingRootsVerticalSpan),
                random.nextInt(this.hangingRootRadius) - random.nextInt(this.hangingRootRadius)
            );

            if (context.isWritable(pos) && world.isAirBlock(pos)) {
                IBlockState state = this.hangingRootStateProvider.getState(random, pos);
                BlockPos above = pos.up();

                if (SimpleBlockFeature.canSurvive(world, pos, state)
                    && world.getBlockState(above)
                        .getBlockFaceShape(world, above, EnumFacing.DOWN) == BlockFaceShape.SOLID) {
                    world.setBlockState(pos, state, FeatureWrites.FLAGS);
                }
            }
        }
    }
}
