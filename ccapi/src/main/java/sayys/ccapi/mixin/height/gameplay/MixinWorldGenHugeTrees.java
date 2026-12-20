package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenHugeTrees;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Two by two trees (mega spruce, mega jungle) grow anywhere in the world height. Every {@code 256}
 * of {@code isSpaceAt} is a top bound and its only zero comparison is the leaf bound.
 */
@Mixin(WorldGenHugeTrees.class)
public abstract class MixinWorldGenHugeTrees {
    @ModifyConstant(method = "isSpaceAt", constant = @Constant(intValue = 256))
    private int ccapi$topY(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getTopY(world);
    }

    @ModifyConstant(
        method = "isSpaceAt",
        constant = @Constant(expandZeroConditions = Constant.Condition.LESS_THAN_ZERO)
    )
    private int ccapi$minY(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getMinY(world);
    }

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() >= @(1)")
    @ModifyExpressionValue(method = "isSpaceAt", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$baseMinY(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getMinY(world) + original;
    }

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() >= @(2)")
    @ModifyExpressionValue(method = "ensureDirtsUnderneath", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$soilMinY(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getMinY(world) + original;
    }
}
