package sayys.ccapi.mixin.height.gameplay;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGeneratorBonusChest;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import sayys.ccapi.platform.height.HeightManager;

/**
 * The bonus chest may be placed down to one block above the bottom of the world.
 */
@Mixin(WorldGeneratorBonusChest.class)
public abstract class MixinWorldGeneratorBonusChest {
    @Definition(id = "getY", method = "Lnet/minecraft/util/math/BlockPos;getY()I")
    @Expression("?.getY() < @(1)")
    @ModifyExpressionValue(method = "generate", at = @At("MIXINEXTRAS:EXPRESSION"))
    private int ccapi$chestMinY(int original, @Local(argsOnly = true) World world) {
        return HeightManager.getMinY(world) + original;
    }
}
