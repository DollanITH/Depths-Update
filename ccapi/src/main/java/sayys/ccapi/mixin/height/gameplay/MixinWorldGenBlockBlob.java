package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenBlockBlob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Mossy boulders find ground down to the bottom of the world.
 */
@Mixin(WorldGenBlockBlob.class)
public abstract class MixinWorldGenBlockBlob {
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() > @(3)")
    @ModifyExpressionValue(method = "generate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$groundMinY(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getMinY(world) + original;
    }

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() <= @(3)")
    @ModifyExpressionValue(method = "generate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$tooLowY(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getMinY(world) + original;
    }
}
