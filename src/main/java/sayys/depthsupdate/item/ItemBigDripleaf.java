package sayys.depthsupdate.item;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import sayys.depthsupdate.block.BlockBigDripleaf;
import sayys.depthsupdate.block.BlockBigDripleafStem;
import sayys.depthsupdate.registry.PlantRegistry;

public class ItemBigDripleaf extends ItemBlock {
    public ItemBigDripleaf(Block block) { super(block); }

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, EnumHand hand,
            EnumFacing side, float hitX, float hitY, float hitZ) {
        IBlockState clicked = world.getBlockState(pos);
        BlockPos head = clicked.getBlock() == PlantRegistry.big_dripleaf ? pos
                : clicked.getBlock() == PlantRegistry.big_dripleaf_stem
                ? ((BlockBigDripleafStem) PlantRegistry.big_dripleaf_stem).findHead(world, pos) : null;
        if (head == null) return super.onItemUse(player, world, pos, hand, side, hitX, hitY, hitZ);
        BlockPos target = head.up();
        ItemStack stack = player.getHeldItem(hand);
        if (!world.isValid(target) || !world.isAirBlock(target) || !player.canPlayerEdit(target, side, stack)) {
            return EnumActionResult.FAIL;
        }
        if (!world.isRemote) {
            ((BlockBigDripleaf) PlantRegistry.big_dripleaf).grow(world, world.rand, head, world.getBlockState(head));
            if (!player.capabilities.isCreativeMode) stack.shrink(1);
        }
        return EnumActionResult.SUCCESS;
    }
}
