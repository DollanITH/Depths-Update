package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.block.BlockChorusFlower;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Chorus plants grow up to the top of the world.
 */
@Mixin(BlockChorusFlower.class)
public abstract class MixinBlockChorusFlower {
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() < @(256)")
    @ModifyExpressionValue(method = "updateTick", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$growthTopY(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getTopY(world);
    }
}
