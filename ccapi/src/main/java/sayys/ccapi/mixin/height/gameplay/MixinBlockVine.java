package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.block.BlockVine;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Vines spread up to the top and down to one block above the bottom of the world.
 */
@Mixin(BlockVine.class)
public abstract class MixinBlockVine {
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() < @(255)")
    @ModifyExpressionValue(method = "updateTick", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$spreadUpTopY(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getTopY(world) - 1;
    }

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() > @(1)")
    @ModifyExpressionValue(method = "updateTick", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$spreadDownMinY(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getMinY(world) + original;
    }
}
