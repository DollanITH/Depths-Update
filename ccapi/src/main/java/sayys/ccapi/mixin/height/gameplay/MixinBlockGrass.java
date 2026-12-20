package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.block.BlockGrass;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * Grass spreads only into loaded chunks across the whole world height. Vanilla skipped its
 * unloaded-chunk check outside {@code 0..255}.
 */
@Mixin(BlockGrass.class)
public abstract class MixinBlockGrass {
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() >= @(0)")
    @ModifyExpressionValue(method = "updateTick", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$minY(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getMinY(world);
    }

    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() < @(256)")
    @ModifyExpressionValue(method = "updateTick", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$topY(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getTopY(world);
    }
}
