package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenDoublePlant;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.api.height.HeightLayout;
import sayys.ccapi.platform.height.HeightManager;

/**
 * Double plants in the Nether keep clear of the top of the world, wherever that top is.
 */
@Mixin(WorldGenDoublePlant.class)
public abstract class MixinWorldGenDoublePlant {
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() < @(254)")
    @ModifyExpressionValue(method = "generate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$netherTopY(int original, @Local(argsOnly = true) World world) {
        return original + HeightManager.getTopY(world) - HeightLayout.VANILLA.height();
    }
}
