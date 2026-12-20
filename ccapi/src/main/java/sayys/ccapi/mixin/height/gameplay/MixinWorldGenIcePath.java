package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenIcePath;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Packed ice paths find ground down to the bottom of the world.
 */
@Mixin(WorldGenIcePath.class)
public abstract class MixinWorldGenIcePath {
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() > @(2)")
    @ModifyExpressionValue(method = "generate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$groundMinY(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getMinY(world) + original;
    }
}
