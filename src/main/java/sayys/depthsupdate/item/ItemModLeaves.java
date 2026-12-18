package sayys.depthsupdate.item;

import net.minecraft.block.BlockLeaves;
import net.minecraft.item.ItemLeaves;
import net.minecraft.item.ItemStack;

public class ItemModLeaves extends ItemLeaves
{

    public ItemModLeaves(BlockLeaves block) {
        super(block);
    }

    @Override
    public int getMetadata(int damage)
    {
        return damage | 4;
    }

    @Override
    public String getTranslationKey(ItemStack stack)
    {
        return super.getTranslationKey();
    }
}
