package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.block.BlockMushroom;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Small mushrooms stay anywhere in the world height instead of breaking below {@code y = 0}.
 */
@Mixin(BlockMushroom.class)
public abstract class MixinBlockMushroom {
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
