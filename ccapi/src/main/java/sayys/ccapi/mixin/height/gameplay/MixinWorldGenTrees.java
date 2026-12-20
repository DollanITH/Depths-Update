package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenTrees;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Oak and jungle trees grow anywhere in the world height: the trunk base must be above the bottom
 * of the world and leaves may be placed below {@code y = 0}. The top already follows
 * {@code World#getHeight()}. The method's only zero comparison is the leaf bound.
 */
@Mixin(WorldGenTrees.class)
public abstract class MixinWorldGenTrees {
    @ModifyConstant(method = "generate", constant = @Constant(expandZeroConditions = Constant.Condition.LESS_THAN_ZERO))
    private int ccapi$minY(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getMinY(world);
    }

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() >= @(1)")
    @ModifyExpressionValue(method = "generate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$baseMinY(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getMinY(world) + original;
    }
}
