package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.block.BlockPistonBase;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Pistons push blocks down to the bottom of the world. The upper bound already follows
 * {@code World#getHeight()}.
 */
@Mixin(BlockPistonBase.class)
public abstract class MixinBlockPistonBase {
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() >= @(0)")
    @ModifyExpressionValue(method = "canPush", at = @At("MIXINEXTRAS:EXPRESSION"))
    private static int ccapi$pushableMinY(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getMinY(world);
    }

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() != @(0)")
    @ModifyExpressionValue(method = "canPush", at = @At("MIXINEXTRAS:EXPRESSION"))
    private static int ccapi$pushDownMinY(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getMinY(world);
    }
}
