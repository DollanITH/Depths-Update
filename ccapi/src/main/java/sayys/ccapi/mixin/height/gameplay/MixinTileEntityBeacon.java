package sayys.ccapi.mixin.height.gameplay;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBeacon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Beacon beams are traced up to the top of the world, so a block above {@code y = 255} blocks them.
 */
@Mixin(TileEntityBeacon.class)
public abstract class MixinTileEntityBeacon {
    @ModifyConstant(method = "updateSegmentColors", constant = @Constant(intValue = 256))
    private int ccapi$beamTopY(int original) {
        return HeightManager.getTopY(((TileEntity) (Object) this).getWorld());
    }
}
