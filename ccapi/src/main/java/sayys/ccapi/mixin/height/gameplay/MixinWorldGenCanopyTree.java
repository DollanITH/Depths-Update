package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenCanopyTree;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Dark oaks grow anywhere in the world height. The base is held in a local, so the expression
 * matches it directly; the zero comparisons of the method are relative leaf offsets and stay.
 */
@Mixin(WorldGenCanopyTree.class)
public abstract class MixinWorldGenCanopyTree {
    @ModifyConstant(method = "generate", constant = @Constant(intValue = 256))
    private int ccapi$topY(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getTopY(world);
    }

    @Expression("? >= @(1)")
    @ModifyExpressionValue(method = "generate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$baseMinY(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getMinY(world) + original;
    }
}
