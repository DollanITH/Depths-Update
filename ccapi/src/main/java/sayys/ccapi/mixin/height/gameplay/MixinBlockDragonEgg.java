package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.block.BlockDragonEgg;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * The dragon egg falls down to the bottom of the world, like sand and gravel.
 */
@Mixin(BlockDragonEgg.class)
public abstract class MixinBlockDragonEgg {
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression({"?.getY() >= @(0)", "?.getY() > @(0)"})
    @ModifyExpressionValue(method = "checkFall", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$fallFloor(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getMinY(world);
    }
}
