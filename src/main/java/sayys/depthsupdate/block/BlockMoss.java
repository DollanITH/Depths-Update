package sayys.depthsupdate.block;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockTallGrass;
import net.minecraft.block.IGrowable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import sayys.depthsupdate.registry.DeepslateRegistry;
import sayys.depthsupdate.registry.PlantRegistry;
import sayys.depthsupdate.util.BlockUtils;

/** Bone meal converts exposed, nearby natural terrain and adds vegetation. */
public class BlockMoss extends BlockSimple implements IGrowable {
    public BlockMoss() {
        super("moss_block", Material.GRASS, 0.1F, 0.1F, SoundType.PLANT);
        setHarvestLevel("hoe", 0);
    }

    @Override
    public boolean canGrow(World world, BlockPos pos, IBlockState state, boolean isClient) {
        return world.isValid(pos.up()) && world.isAirBlock(pos.up());
    }

    @Override
    public boolean canUseBonemeal(World world, Random random, BlockPos pos, IBlockState state) {
        return true;
    }

    @Override
    public void grow(World world, Random random, BlockPos pos, IBlockState state) {
        if (world.isRemote) return;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                BlockPos column = pos.add(dx, 0, dz);
                if (!world.isBlockLoaded(column)) continue;
                for (int dy = 2; dy >= -3; dy--) {
                    BlockPos target = column.up(dy);
                    BlockPos above = target.up();
                    if (!world.isValid(target) || !world.isValid(above) || !world.isAirBlock(above)) continue;
                    IBlockState ground = world.getBlockState(target);
                    Block block = ground.getBlock();
                    if (block != this && !isConvertible(block)) continue;
                    if (block != this) world.setBlockState(target, getDefaultState(), 3);
                    placeVegetation(world, random, above);
                    break;
                }
            }
        }
    }

    private static boolean isConvertible(Block block) {
        return block == Blocks.STONE || block == Blocks.DIRT || block == Blocks.GRASS
                || block == Blocks.GRAVEL || block == Blocks.SAND || block == Blocks.CLAY
                || block == Blocks.MYCELIUM || block == PlantRegistry.rooted_dirt
                || block == DeepslateRegistry.deepslate || block == DeepslateRegistry.tuff;
    }

    private static void placeVegetation(World world, Random random, BlockPos pos) {
        int choice = random.nextInt(100);
        IBlockState vegetation = null;
        if (choice < 25) {
            vegetation = Blocks.TALLGRASS.getDefaultState().withProperty(BlockTallGrass.TYPE, BlockTallGrass.EnumType.GRASS);
        } else if (choice < 50) {
            vegetation = PlantRegistry.moss_carpet.getDefaultState();
        } else if (choice < 55 && BlockUtils.isRegistered(PlantRegistry.azalea)) {
            vegetation = PlantRegistry.azalea.getDefaultState();
        } else if (choice < 57 && BlockUtils.isRegistered(PlantRegistry.flowering_azalea)) {
            vegetation = PlantRegistry.flowering_azalea.getDefaultState();
        }
        if (vegetation != null) world.setBlockState(pos, vegetation, 3);
    }
}
