package sayys.ccapi.api.feature;

import java.util.Objects;
import java.util.Random;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import sayys.ccapi.api.Experimental;
import sayys.ccapi.api.placement.BlockPredicate;
import sayys.ccapi.api.placement.BlockStateProvider;
import sayys.ccapi.api.placement.EnvironmentScanPlacement;
import sayys.ccapi.api.placement.Feature;
import sayys.ccapi.api.placement.FeatureWrites;
import sayys.ccapi.api.placement.PlacementContext;
import sayys.ccapi.api.placement.WritableArea;

/**
 * A few joined ellipsoids in a 16 by 8 by 16 box: fluid below, air above, lined with a barrier block where the fluid
 * meets solid ground.
 *
 * <p>Mirrors modern vanilla {@code net.minecraft.world.level.levelgen.feature.LakeFeature}. Unlike 1.12.2's lakes it
 * does not sink to the ground first; place it with an {@link EnvironmentScanPlacement} for that. Water freezes over in
 * cold biomes.</p>
 *
 * @param barrier the block lining the lake, or air for none
 * @param canPlaceFeature the test every position of the lake's edge must pass
 * @param canReplaceWithAirOrFluid the test of the blocks the lake may replace with fluid or air
 * @param canReplaceWithBarrier the test of the blocks the barrier may replace
 */
@Experimental
public record LakeFeature(
    BlockStateProvider fluid,
    BlockStateProvider barrier,
    BlockPredicate canPlaceFeature,
    BlockPredicate canReplaceWithAirOrFluid,
    BlockPredicate canReplaceWithBarrier
) implements Feature {
    private static final int WIDTH = 16;
    private static final int HEIGHT = 8;
    /** The layer of the lake's box below which it holds fluid and from which it holds air. */
    private static final int FLUID_LEVEL = HEIGHT / 2;
    private static final int MIN_ORIGIN_ABOVE_BOTTOM = 4;
    private static final int MIN_BLOBS = 4;
    private static final int BLOB_COUNT_RANGE = 4;
    private static final double MIN_BLOB_WIDTH = 3.0;
    private static final double BLOB_WIDTH_RANGE = 6.0;
    private static final double MIN_BLOB_HEIGHT = 2.0;
    private static final double BLOB_HEIGHT_RANGE = 4.0;
    /** The layers a blob's middle keeps from the bottom and the top of the box. */
    private static final double BLOB_Y_MARGIN = 2.0;

    public LakeFeature {
        Objects.requireNonNull(fluid, "fluid");
        Objects.requireNonNull(barrier, "barrier");
        Objects.requireNonNull(canPlaceFeature, "canPlaceFeature");
        Objects.requireNonNull(canReplaceWithAirOrFluid, "canReplaceWithAirOrFluid");
        Objects.requireNonNull(canReplaceWithBarrier, "canReplaceWithBarrier");
    }

    /**
     * Returns modern vanilla's {@code lake_lava}: lava lined with stone, keeping the blocks features cannot replace
     * and, for the stone, leaves and logs.
     */
    public static LakeFeature lava() {
        return new LakeFeature(
            BlockStateProvider.simple(Blocks.LAVA.getDefaultState()),
            BlockStateProvider.simple(Blocks.STONE.getDefaultState()),
            BlockPredicate.alwaysTrue(),
            BlockPredicate.not(featuresCannotReplace()),
            BlockPredicate.not(lavaPoolStoneCannotReplace())
        );
    }

    /**
     * Modern vanilla's {@code features_cannot_replace} as far as 1.12.2 has it.
     *
     * @return the predicate
     */
    public static BlockPredicate featuresCannotReplace() {
        return BlockPredicate.matchesState(GeodeFeature.Materials::featuresCannotReplace);
    }

    /**
     * Modern vanilla's {@code lava_pool_stone_cannot_replace}: what features cannot replace, leaves and logs, as Forge
     * identifies them, so modded trees count.
     *
     * @return the predicate
     */
    public static BlockPredicate lavaPoolStoneCannotReplace() {
        return BlockPredicate.anyOf(featuresCannotReplace(), (world, pos) -> {
            IBlockState state = world.getBlockState(pos);

            return state.getBlock().isLeaves(state, world, pos) || state.getBlock().isWood(world, pos);
        });
    }

    @Override
    public boolean place(PlacementContext context, Random random, BlockPos origin) {
        if (origin.getY() <= context.getMinY() + MIN_ORIGIN_ABOVE_BOTTOM) {
            return false;
        }

        BlockPos corner = origin.add(-WIDTH / 2, -HEIGHT / 2, -WIDTH / 2);
        WritableArea area = context.area();

        if (area != null) {
            int shiftX = GeodeFeature.shift(corner.getX(), corner.getX() + WIDTH - 1, area.minX(), area.maxX());
            int shiftZ = GeodeFeature.shift(corner.getZ(), corner.getZ() + WIDTH - 1, area.minZ(), area.maxZ());

            if (shiftX == Integer.MIN_VALUE || shiftZ == Integer.MIN_VALUE) {
                return false;
            }

            corner = corner.add(shiftX, 0, shiftZ);
        }

        World world = context.world();
        boolean[] grid = shape(random);
        IBlockState fluidState = this.fluid.getState(random, corner);

        for (int x = 0; x < WIDTH; x++) {
            for (int z = 0; z < WIDTH; z++) {
                for (int y = 0; y < HEIGHT; y++) {
                    if (isEdge(grid, x, y, z)) {
                        BlockPos pos = corner.add(x, y, z);
                        IBlockState state = world.getBlockState(pos);

                        if (y >= FLUID_LEVEL && state.getMaterial().isLiquid()) {
                            return false;
                        }

                        if (y < FLUID_LEVEL && !state.getMaterial().isSolid() && state != fluidState) {
                            return false;
                        }

                        if (!this.canPlaceFeature.test(world, pos)) {
                            return false;
                        }
                    }
                }
            }
        }

        for (int x = 0; x < WIDTH; x++) {
            for (int z = 0; z < WIDTH; z++) {
                for (int y = 0; y < HEIGHT; y++) {
                    BlockPos pos = corner.add(x, y, z);

                    if (grid[index(x, y, z)] && this.canReplaceWithAirOrFluid.test(world, pos)) {
                        world.setBlockState(
                            pos,
                            y >= FLUID_LEVEL ? Blocks.AIR.getDefaultState() : fluidState,
                            FeatureWrites.FLAGS
                        );
                    }
                }
            }
        }

        IBlockState barrierState = this.barrier.getState(random, corner);

        if (barrierState.getMaterial() != Material.AIR) {
            for (int x = 0; x < WIDTH; x++) {
                for (int z = 0; z < WIDTH; z++) {
                    for (int y = 0; y < HEIGHT; y++) {
                        if (isEdge(grid, x, y, z) && (y < FLUID_LEVEL || random.nextInt(2) != 0)) {
                            BlockPos pos = corner.add(x, y, z);

                            if (world.getBlockState(pos).getMaterial().isSolid()
                                && this.canReplaceWithBarrier.test(world, pos)) {
                                world.setBlockState(pos, barrierState, FeatureWrites.FLAGS);
                            }
                        }
                    }
                }
            }
        }

        if (fluidState.getMaterial() == Material.WATER) {
            for (int x = 0; x < WIDTH; x++) {
                for (int z = 0; z < WIDTH; z++) {
                    BlockPos pos = corner.add(x, FLUID_LEVEL, z);

                    if (world.canBlockFreezeWater(pos) && this.canReplaceWithAirOrFluid.test(world, pos)) {
                        world.setBlockState(pos, Blocks.ICE.getDefaultState(), FeatureWrites.FLAGS);
                    }
                }
            }
        }

        return true;
    }

    /**
     * Draws the lake's shape: 4 to 7 ellipsoids inside the box, drawing from the random as 1.12.2 and modern vanilla
     * do.
     *
     * @return the cells inside the lake, indexed by {@link #index(int, int, int)}
     */
    static boolean[] shape(Random random) {
        boolean[] grid = new boolean[WIDTH * WIDTH * HEIGHT];
        int blobs = random.nextInt(BLOB_COUNT_RANGE) + MIN_BLOBS;

        for (int blob = 0; blob < blobs; blob++) {
            double sizeX = random.nextDouble() * BLOB_WIDTH_RANGE + MIN_BLOB_WIDTH;
            double sizeY = random.nextDouble() * BLOB_HEIGHT_RANGE + MIN_BLOB_HEIGHT;
            double sizeZ = random.nextDouble() * BLOB_WIDTH_RANGE + MIN_BLOB_WIDTH;
            double centerX = random.nextDouble() * (WIDTH - sizeX - 2.0) + 1.0 + sizeX / 2.0;
            double centerY = random.nextDouble() * (HEIGHT - sizeY - 2 * BLOB_Y_MARGIN) + BLOB_Y_MARGIN + sizeY / 2.0;
            double centerZ = random.nextDouble() * (WIDTH - sizeZ - 2.0) + 1.0 + sizeZ / 2.0;

            for (int x = 1; x < WIDTH - 1; x++) {
                for (int z = 1; z < WIDTH - 1; z++) {
                    for (int y = 1; y < HEIGHT - 1; y++) {
                        double relativeX = (x - centerX) / (sizeX / 2.0);
                        double relativeY = (y - centerY) / (sizeY / 2.0);
                        double relativeZ = (z - centerZ) / (sizeZ / 2.0);

                        if (relativeX * relativeX + relativeY * relativeY + relativeZ * relativeZ < 1.0) {
                            grid[index(x, y, z)] = true;
                        }
                    }
                }
            }
        }

        return grid;
    }

    /** The cell of a position in the box. */
    static int index(int x, int y, int z) {
        return (x * WIDTH + z) * HEIGHT + y;
    }

    /** Whether a cell lies outside the lake and next to it. */
    static boolean isEdge(boolean[] grid, int x, int y, int z) {
        return !grid[index(x, y, z)]
            && (x < WIDTH - 1 && grid[index(x + 1, y, z)]
                || x > 0 && grid[index(x - 1, y, z)]
                || z < WIDTH - 1 && grid[index(x, y, z + 1)]
                || z > 0 && grid[index(x, y, z - 1)]
                || y < HEIGHT - 1 && grid[index(x, y + 1, z)]
                || y > 0 && grid[index(x, y - 1, z)]);
    }
}
