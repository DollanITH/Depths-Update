package sayys.ccapi.mixin.height;

import net.minecraft.block.BlockFalling;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Falling blocks fall, and land when instant falling is on, down to the bottom of the world instead of {@code y = 0}:
 * the two zero bounds of {@code checkFallable}. Worlds of vanilla height keep vanilla's bounds.
 */
@Mixin(BlockFalling.class)
public abstract class MixinBlockFalling {
    @ModifyConstant(
        method = "checkFallable",
        constant = @Constant(intValue = 0, expandZeroConditions = Constant.Condition.GREATER_THAN_OR_EQUAL_TO_ZERO)
    )
    private int ccapi$fallFloor(int original, World worldIn, BlockPos pos) {
        return HeightManager.getMinY(worldIn);
    }

    @ModifyConstant(
        method = "checkFallable",
        constant = @Constant(intValue = 0, expandZeroConditions = Constant.Condition.GREATER_THAN_ZERO)
    )
    private int ccapi$teleportFloor(int original, World worldIn, BlockPos pos) {
        return HeightManager.getMinY(worldIn);
    }
}
