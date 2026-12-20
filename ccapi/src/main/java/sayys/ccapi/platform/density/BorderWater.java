package sayys.ccapi.platform.density;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.BlockSand;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import net.minecraftforge.common.util.Constants;
import sayys.ccapi.api.CCAPI;
import sayys.ccapi.api.height.SectionPos;

/**
 * Seals caves that open beside surface water across a chunk border. While a chunk generates, its carvers see only
 * its own blocks, so a cave can open beside the sea, a river or a lake of the next chunk; once a block update reaches
 * the water, it drains into the cave.
 *
 * <p>When a chunk populates, its neighbours in +X, +Z and +XZ exist. The population areas, from {@code 8} to
 * {@code 23} blocks into each chunk, tile the world and each crosses one border between chunks in X and one in Z, so
 * every border is checked once, before any feature changes a block there.</p>
 */
public final class BorderWater {
    private static final EnumFacing[] AROUND = {
        EnumFacing.DOWN,
        EnumFacing.UP,
        EnumFacing.NORTH,
        EnumFacing.SOUTH,
        EnumFacing.WEST,
        EnumFacing.EAST};

    private BorderWater() {}

    /**
     * Seals the openings beside surface water on the borders the population of a chunk crosses. Called by Caves
     * &amp; Cliffs API at the start of population.
     *
     * @param world the world
     * @param chunkX the populated chunk's X coordinate
     * @param chunkZ the populated chunk's Z coordinate
     */
    public static void seal(World world, int chunkX, int chunkZ) {
        if (!DensityCarver.INSTANCE.appliesTo(world) && !ModernCarving.INSTANCE.appliesTo(world)) {
            return;
        }

        int minY = CCAPI.getHeightInfo(world).minY() + 1;
        int maxY = CCAPI.getUnderground(world).seaLevel() - 1;
        int chunkMinX = SectionPos.sectionToBlockCoord(chunkX);
        int chunkMinZ = SectionPos.sectionToBlockCoord(chunkZ);
        int borderX = chunkMinX + SectionPos.SECTION_SIZE;
        int borderZ = chunkMinZ + SectionPos.SECTION_SIZE;

        // Population covers the blocks from the middle of the chunk to the middle of the next.
        for (int offset = SectionPos.SECTION_HALF_SIZE; offset < SectionPos.SECTION_HALF_SIZE
            + SectionPos.SECTION_SIZE; offset++) {
            sealPair(world, new BlockPos(borderX - 1, 0, chunkMinZ + offset), EnumFacing.EAST, minY, maxY);
            sealPair(world, new BlockPos(chunkMinX + offset, 0, borderZ - 1), EnumFacing.SOUTH, minY, maxY);
        }
    }

    /** Seals both sides of the border between a column and its neighbour in a direction. */
    private static void sealPair(World world, BlockPos column, EnumFacing towards, int minY, int maxY) {
        BlockPos other = column.offset(towards);
        int surfaceA = surfaceWaterBottom(world, column, minY, maxY);
        int surfaceB = surfaceWaterBottom(world, other, minY, maxY);

        for (int y = Math.min(surfaceA, surfaceB); y <= maxY; y++) {
            if (y >= surfaceA) {
                sealIfOpen(world, other.up(y), towards.getOpposite());
            }

            if (y >= surfaceB) {
                sealIfOpen(world, column.up(y), towards);
            }
        }
    }

    /**
     * The lowest Y of the water in a column that reaches its surface, as the heightmap sees it, below the sea level.
     *
     * @return the Y, or {@code Integer.MAX_VALUE} if the column has no such water
     */
    private static int surfaceWaterBottom(World world, BlockPos column, int minY, int maxY) {
        int top = world.getHeight(column.getX(), column.getZ()) - 1;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(column.getX(), top, column.getZ());

        // Ice may cover the water.
        while (pos.getY() > minY && world.getBlockState(pos).getMaterial() == Material.ICE) {
            pos.setY(pos.getY() - 1);
        }

        if (pos.getY() > maxY || world.getBlockState(pos).getMaterial() != Material.WATER) {
            return Integer.MAX_VALUE;
        }

        while (pos.getY() > minY && world.getBlockState(pos.down()).getMaterial() == Material.WATER) {
            pos.setY(pos.getY() - 1);
        }

        return pos.getY();
    }

    /** Fills an air block beside water with a solid block from around it. */
    private static void sealIfOpen(World world, BlockPos pos, EnumFacing water) {
        if (world.getBlockState(pos.offset(water)).getMaterial() != Material.WATER || !world.isAirBlock(pos)) {
            return;
        }

        world.setBlockState(
            pos,
            sealFor(world, pos, water),
            Constants.BlockFlags.SEND_TO_CLIENTS | Constants.BlockFlags.NO_OBSERVERS
        );
    }

    /** The first solid, opaque block below, above or beside a position that cannot fall; sand as sandstone. */
    private static IBlockState sealFor(World world, BlockPos pos, EnumFacing water) {
        for (EnumFacing side : AROUND) {
            if (side == water) {
                continue;
            }

            IBlockState state = world.getBlockState(pos.offset(side));
            Block block = state.getBlock();

            if (block == Blocks.SAND) {
                return state.getValue(BlockSand.VARIANT) == BlockSand.EnumType.RED_SAND
                    ? Blocks.RED_SANDSTONE.getDefaultState()
                    : Blocks.SANDSTONE.getDefaultState();
            }

            if (state.getMaterial().isSolid()
                && state.isOpaqueCube()
                && !(block instanceof BlockFalling)
                && !block.hasTileEntity(state)) {
                return state;
            }
        }

        return Blocks.STONE.getDefaultState();
    }
}
