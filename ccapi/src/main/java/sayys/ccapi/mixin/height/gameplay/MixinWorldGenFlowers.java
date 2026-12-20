package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenFlowers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.api.height.HeightLayout;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Flowers in the Nether keep one block clear of the top of the world, wherever that top is.
 */
@Mixin(WorldGenFlowers.class)
public abstract class MixinWorldGenFlowers {
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() < @(255)")
    @ModifyExpressionValue(method = "generate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$netherTopY(int original, @Local(argsOnly = true) World world) {
        return original + HeightManager.getTopY(world) - HeightLayout.VANILLA.height();
    }
}
