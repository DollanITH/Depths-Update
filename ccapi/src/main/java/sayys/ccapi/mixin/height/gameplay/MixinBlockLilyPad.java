package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.block.BlockLilyPad;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Lily pads stay on water anywhere in the world height, such as aquifer lakes below {@code y = 0}.
 */
@Mixin(BlockLilyPad.class)
public abstract class MixinBlockLilyPad {
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() >= @(0)")
    @ModifyExpressionValue(method = "canBlockStay", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$minY(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getMinY(world);
    }

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() < @(256)")
    @ModifyExpressionValue(method = "canBlockStay", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$topY(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getTopY(world);
    }
}
